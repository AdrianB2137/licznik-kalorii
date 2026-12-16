package pl.adrianboron.licznikkalorii.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry
import pl.adrianboron.licznikkalorii.domain.DailyTotal
import pl.adrianboron.licznikkalorii.domain.MealType

@Dao
interface DiaryDao {
    @Insert
    suspend fun insert(entry: DiaryEntry): Long

    @Insert
    suspend fun insertAll(entries: List<DiaryEntry>): List<Long>

    @Update
    suspend fun update(entry: DiaryEntry)

    @Query("DELETE FROM diary_entries WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /** Wpisy jednej pory posiłku z danego dnia, w kolejności dodania. */
    @Query("SELECT * FROM diary_entries WHERE date = :date AND mealType = :mealType ORDER BY id")
    suspend fun getByDateAndMeal(date: LocalDate, mealType: MealType): List<DiaryEntry>

    @Query("DELETE FROM diary_entries WHERE id = :id")
    suspend fun delete(id: Long)

    /** Wpisy z danego dnia w kolejności dodania. */
    @Query("SELECT * FROM diary_entries WHERE date = :date ORDER BY id")
    fun observeByDate(date: LocalDate): Flow<List<DiaryEntry>>

    /** Gramatura ostatniego wpisu produktu (najpóźniejszy dzień, potem najnowszy wpis). */
    @Query("SELECT grams FROM diary_entries WHERE productId = :productId ORDER BY date DESC, id DESC LIMIT 1")
    suspend fun lastGramsOfProduct(productId: Long): Double?

    /** Suma kcal i makroskładników dla każdego dnia z wpisami w zakresie [from]..[to]. */
    @Query(
        """
        SELECT date,
            SUM(kcal100 * grams / 100.0) AS kcal,
            SUM(protein100 * grams / 100.0) AS protein,
            SUM(fat100 * grams / 100.0) AS fat,
            SUM(carbs100 * grams / 100.0) AS carbs
        FROM diary_entries
        WHERE date BETWEEN :from AND :to
        GROUP BY date
        ORDER BY date
        """,
    )
    fun observeDailyTotals(from: LocalDate, to: LocalDate): Flow<List<DailyTotal>>
}
