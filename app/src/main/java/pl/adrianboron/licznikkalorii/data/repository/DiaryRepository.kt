package pl.adrianboron.licznikkalorii.data.repository

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.adrianboron.licznikkalorii.data.local.dao.DiaryDao
import pl.adrianboron.licznikkalorii.data.local.dao.MealDao
import pl.adrianboron.licznikkalorii.data.local.dao.ProductDao
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry
import pl.adrianboron.licznikkalorii.domain.DailyTotal
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.domain.sum

/** Wpisy jednej pory posiłku (np. śniadania) z ich sumą. */
data class DiarySection(
    val mealType: MealType,
    val entries: List<DiaryEntry>,
) {
    val total: Nutrition get() = entries.map { it.nutrition }.sum()
}

/** Cały dzień w dzienniku: wszystkie pory posiłków (także puste) i suma dnia. */
data class DiaryDay(
    val date: LocalDate,
    val sections: List<DiarySection>,
) {
    val total: Nutrition get() = sections.map { it.total }.sum()

    companion object {
        fun of(date: LocalDate, entries: List<DiaryEntry>): DiaryDay {
            val byType = entries.groupBy { it.mealType }
            return DiaryDay(
                date = date,
                sections = MealType.entries.map { DiarySection(it, byType[it].orEmpty()) },
            )
        }

        fun empty(date: LocalDate) = of(date, emptyList())
    }
}

/** Ilość przy szybkim dodawaniu produktu, którego nie ma jeszcze w dzienniku. */
const val QUICK_ADD_DEFAULT_GRAMS = 100.0

/** Ilość do szybkiego dodania: jak ostatnio, a bez historii [QUICK_ADD_DEFAULT_GRAMS]. */
fun quickAddGrams(lastGrams: Double?): Double = lastGrams?.takeIf { it > 0.0 } ?: QUICK_ADD_DEFAULT_GRAMS

class DiaryRepository(
    private val dao: DiaryDao,
    private val productDao: ProductDao,
    private val mealDao: MealDao,
) {
    fun observeDay(date: LocalDate): Flow<DiaryDay> =
        dao.observeByDate(date).map { DiaryDay.of(date, it) }

    /** Sumy dni z wpisami od [from] do [to] włącznie. */
    fun observeDailyTotals(from: LocalDate, to: LocalDate): Flow<List<DailyTotal>> =
        dao.observeDailyTotals(from, to)

    /** Dodaje produkt do dziennika, zapamiętując jego obecne wartości odżywcze. */
    suspend fun addProduct(date: LocalDate, mealType: MealType, productId: Long, grams: Double): Long {
        val product = requireNotNull(productDao.getById(productId)) { "Nie ma produktu $productId" }
        return dao.insert(DiaryEntry.forProduct(date, mealType, product, grams))
    }

    /** Dodaje część własnego posiłku, zapamiętując jego obecny skład. */
    suspend fun addMeal(date: LocalDate, mealType: MealType, mealId: Long, grams: Double): Long {
        val meal = requireNotNull(mealDao.getById(mealId)) { "Nie ma posiłku $mealId" }
        return dao.insert(DiaryEntry.forMeal(date, mealType, meal, grams))
    }

    /**
     * Szybkie dodanie produktu ilością z jego ostatniego wpisu
     * (albo [QUICK_ADD_DEFAULT_GRAMS], gdy jeszcze go nie jedzono).
     * Zwraca id wpisu i użytą gramaturę.
     */
    suspend fun quickAdd(date: LocalDate, mealType: MealType, productId: Long): Pair<Long, Double> {
        val grams = quickAddGrams(dao.lastGramsOfProduct(productId))
        return addProduct(date, mealType, productId, grams) to grams
    }

    /**
     * Kopiuje wpisy pory [mealType] z dnia [from] do dnia [to]: te same nazwy,
     * gramatury i zapamiętane wartości na 100 g. Zwraca id nowych wpisów
     * (pusta lista, gdy w [from] nic nie było).
     */
    suspend fun copyMeal(from: LocalDate, to: LocalDate, mealType: MealType): List<Long> {
        val source = dao.getByDateAndMeal(from, mealType)
        if (source.isEmpty()) return emptyList()
        return dao.insertAll(source.map { it.copy(id = 0, date = to) })
    }

    /** Usuwa kilka wpisów naraz, np. cofając kopiowanie. */
    suspend fun deleteAll(ids: List<Long>) = dao.deleteByIds(ids)

    suspend fun update(entry: DiaryEntry) = dao.update(entry)

    suspend fun delete(id: Long) = dao.delete(id)

    /** Przywraca usunięty wpis (np. po „Cofnij”), z tym samym id. */
    suspend fun restore(entry: DiaryEntry) {
        dao.insert(entry)
    }
}
