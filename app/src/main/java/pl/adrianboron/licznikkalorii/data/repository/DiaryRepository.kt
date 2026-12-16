package pl.adrianboron.licznikkalorii.data.repository

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.adrianboron.licznikkalorii.data.local.dao.DiaryDao
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntryWithFood
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.domain.sum

/** Wpisy jednej pory posiłku (np. śniadania) z ich sumą. */
data class DiarySection(
    val mealType: MealType,
    val entries: List<DiaryEntryWithFood>,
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
        fun of(date: LocalDate, entries: List<DiaryEntryWithFood>): DiaryDay {
            val byType = entries.groupBy { it.entry.mealType }
            return DiaryDay(
                date = date,
                sections = MealType.entries.map { DiarySection(it, byType[it].orEmpty()) },
            )
        }
    }
}

class DiaryRepository(private val dao: DiaryDao) {
    fun observeDay(date: LocalDate): Flow<DiaryDay> =
        dao.observeByDate(date).map { DiaryDay.of(date, it) }

    suspend fun addProduct(date: LocalDate, mealType: MealType, productId: Long, grams: Double): Long =
        dao.insert(DiaryEntry.forProduct(date, mealType, productId, grams))

    suspend fun addMeal(date: LocalDate, mealType: MealType, mealId: Long, grams: Double): Long =
        dao.insert(DiaryEntry.forMeal(date, mealType, mealId, grams))

    suspend fun update(entry: DiaryEntry) = dao.update(entry)

    suspend fun delete(id: Long) = dao.delete(id)
}
