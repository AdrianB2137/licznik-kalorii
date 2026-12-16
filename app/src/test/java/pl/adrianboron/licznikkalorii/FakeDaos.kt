package pl.adrianboron.licznikkalorii

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import pl.adrianboron.licznikkalorii.data.local.dao.DiaryDao
import pl.adrianboron.licznikkalorii.data.local.dao.MealDao
import pl.adrianboron.licznikkalorii.data.local.dao.ProductDao
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry
import pl.adrianboron.licznikkalorii.data.local.entity.IngredientWithProduct
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.MealWithIngredients
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.domain.DailyTotal
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.sum

/** Prosta baza produktów w pamięci do testów jednostkowych. */
internal class FakeProductDao : ProductDao {
    val products = mutableListOf<Product>()

    override suspend fun insert(product: Product): Long {
        val id = (products.maxOfOrNull { it.id } ?: 0) + 1
        products += product.copy(id = id)
        return id
    }

    override suspend fun update(product: Product) {
        products.replaceAll { if (it.id == product.id) product else it }
    }

    override suspend fun getById(id: Long) = products.find { it.id == id }
    override suspend fun getByBarcode(barcode: String) = products.find { it.barcode == barcode }
    override fun observeById(id: Long): Flow<Product?> = flowOf(products.find { it.id == id })
    override fun search(query: String): Flow<List<Product>> = flowOf(products.toList())
    override fun observeFavorites(): Flow<List<Product>> = flowOf(products.filter { it.isFavorite })
    override fun observeRecent(limit: Int): Flow<List<Product>> = flowOf(emptyList())
    override suspend fun setFavorite(id: Long, favorite: Boolean) {
        products.replaceAll { if (it.id == id) it.copy(isFavorite = favorite) else it }
    }
}

/** Posiłki w pamięci; składniki łączy z produktami z [products]. */
internal class FakeMealDao(private val products: FakeProductDao) : MealDao {
    val meals = MutableStateFlow<List<Meal>>(emptyList())
    val ingredients = mutableListOf<MealIngredient>()

    override suspend fun insertMeal(meal: Meal): Long {
        val id = (meals.value.maxOfOrNull { it.id } ?: 0) + 1
        meals.value = meals.value + meal.copy(id = id)
        return id
    }

    override suspend fun updateMeal(meal: Meal) {
        meals.value = meals.value.map { if (it.id == meal.id) meal else it }
    }

    override suspend fun insertIngredients(ingredients: List<MealIngredient>) {
        ingredients.forEach { this.ingredients += it.copy(id = this.ingredients.size + 1L) }
    }

    override suspend fun deleteIngredients(mealId: Long) {
        ingredients.removeAll { it.mealId == mealId }
    }

    override suspend fun markDeleted(id: Long) {
        meals.value = meals.value.map { if (it.id == id) it.copy(isDeleted = true) else it }
    }

    override suspend fun restore(id: Long) {
        meals.value = meals.value.map { if (it.id == id) it.copy(isDeleted = false) else it }
    }

    override fun observeAll(): Flow<List<MealWithIngredients>> =
        meals.map { list -> list.filterNot { it.isDeleted }.map { withIngredients(it) } }

    override fun observeById(id: Long): Flow<MealWithIngredients?> =
        meals.map { list -> list.find { it.id == id }?.let { withIngredients(it) } }

    override suspend fun getById(id: Long): MealWithIngredients? = meals.value.find { it.id == id }?.let { withIngredients(it) }

    private suspend fun withIngredients(meal: Meal) = MealWithIngredients(
        meal,
        ingredients.filter { it.mealId == meal.id }.map { IngredientWithProduct(it, products.getById(it.productId)!!) },
    )
}

/** Wpisy dziennika w pamięci. */
internal class FakeDiaryDao : DiaryDao {
    val entries = MutableStateFlow<List<DiaryEntry>>(emptyList())

    override suspend fun insert(entry: DiaryEntry): Long {
        val id = if (entry.id != 0L) entry.id else (entries.value.maxOfOrNull { it.id } ?: 0) + 1
        entries.value = entries.value.filterNot { it.id == id } + entry.copy(id = id)
        return id
    }

    override suspend fun insertAll(entries: List<DiaryEntry>): List<Long> = entries.map { insert(it) }

    override suspend fun deleteByIds(ids: List<Long>) {
        entries.value = entries.value.filterNot { it.id in ids }
    }

    override suspend fun getByDateAndMeal(date: LocalDate, mealType: MealType): List<DiaryEntry> =
        entries.value.filter { it.date == date && it.mealType == mealType }.sortedBy { it.id }

    override suspend fun update(entry: DiaryEntry) {
        entries.value = entries.value.map { if (it.id == entry.id) entry else it }
    }

    override suspend fun delete(id: Long) {
        entries.value = entries.value.filterNot { it.id == id }
    }

    override fun observeByDate(date: LocalDate): Flow<List<DiaryEntry>> =
        entries.map { list -> list.filter { it.date == date }.sortedBy { it.id } }

    override suspend fun lastGramsOfProduct(productId: Long): Double? =
        entries.value.filter { it.productId == productId }
            .maxWithOrNull(compareBy<DiaryEntry> { it.date }.thenBy { it.id })
            ?.grams

    override fun observeDailyTotals(from: LocalDate, to: LocalDate): Flow<List<DailyTotal>> =
        entries.map { list ->
            list.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
                .groupBy { it.date }
                .toSortedMap()
                .map { (date, dayEntries) ->
                    val sum = dayEntries.map { it.nutrition }.sum()
                    DailyTotal(date, sum.kcal, sum.protein, sum.fat, sum.carbs)
                }
        }
}
