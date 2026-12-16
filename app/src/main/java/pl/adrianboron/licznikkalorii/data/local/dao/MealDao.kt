package pl.adrianboron.licznikkalorii.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.MealWithIngredients

@Dao
interface MealDao {
    @Insert
    suspend fun insertMeal(meal: Meal): Long

    @Update
    suspend fun updateMeal(meal: Meal)

    @Insert
    suspend fun insertIngredients(ingredients: List<MealIngredient>)

    @Query("DELETE FROM meal_ingredients WHERE mealId = :mealId")
    suspend fun deleteIngredients(mealId: Long)

    /** Ukrywa posiłek na liście. Wpisy w dzienniku nadal go widzą. */
    @Query("UPDATE meals SET isDeleted = 1 WHERE id = :id")
    suspend fun markDeleted(id: Long)

    /** Cofa [markDeleted]. */
    @Query("UPDATE meals SET isDeleted = 0 WHERE id = :id")
    suspend fun restore(id: Long)

    /**
     * Zapisuje nowy posiłek (gdy `meal.id == 0`) albo zmienia istniejący,
     * zastępując wszystkie jego składniki. Zwraca id posiłku.
     */
    @Transaction
    suspend fun saveMeal(meal: Meal, ingredients: List<MealIngredient>): Long {
        val mealId = if (meal.id == 0L) {
            insertMeal(meal)
        } else {
            updateMeal(meal)
            deleteIngredients(meal.id)
            meal.id
        }
        insertIngredients(ingredients.map { it.copy(id = 0, mealId = mealId) })
        return mealId
    }

    @Transaction
    @Query("SELECT * FROM meals WHERE isDeleted = 0 ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<MealWithIngredients>>

    /** Zwraca też usunięty posiłek, bo może go wskazywać wpis w dzienniku. */
    @Transaction
    @Query("SELECT * FROM meals WHERE id = :id")
    fun observeById(id: Long): Flow<MealWithIngredients?>

    @Transaction
    @Query("SELECT * FROM meals WHERE id = :id")
    suspend fun getById(id: Long): MealWithIngredients?
}
