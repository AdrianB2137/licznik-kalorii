package pl.adrianboron.licznikkalorii.data.repository

import kotlinx.coroutines.flow.Flow
import pl.adrianboron.licznikkalorii.data.local.dao.MealDao
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.MealWithIngredients

class MealRepository(private val dao: MealDao) {
    fun observeAll(): Flow<List<MealWithIngredients>> = dao.observeAll()

    fun observe(id: Long): Flow<MealWithIngredients?> = dao.observeById(id)

    /**
     * Zapisuje posiłek ze składnikami (nowy albo zmieniony) i zwraca jego id.
     * `mealId` w składnikach nie ma znaczenia, ustawia go repozytorium.
     */
    suspend fun save(meal: Meal, ingredients: List<MealIngredient>): Long {
        require(meal.name.isNotBlank()) { "Posiłek musi mieć nazwę." }
        require(ingredients.all { it.grams > 0.0 }) { "Gramatura składnika musi być większa od zera." }
        return dao.saveMeal(meal.copy(name = meal.name.trim()), ingredients)
    }

    /**
     * Usuwa posiłek z listy posiłków. Wpisy w dzienniku zostają, z tą samą
     * nazwą i kaloriami co wcześniej.
     */
    suspend fun delete(id: Long) = dao.markDeleted(id)

    /** Przywraca usunięty posiłek na listę (np. po „Cofnij”). */
    suspend fun restore(id: Long) = dao.restore(id)
}
