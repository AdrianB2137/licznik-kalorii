package pl.adrianboron.licznikkalorii.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry

@Dao
interface DiaryDao {
    @Insert
    suspend fun insert(entry: DiaryEntry): Long

    @Update
    suspend fun update(entry: DiaryEntry)

    @Query("DELETE FROM diary_entries WHERE id = :id")
    suspend fun delete(id: Long)

    /** Wpisy z danego dnia w kolejności dodania. */
    @Query("SELECT * FROM diary_entries WHERE date = :date ORDER BY id")
    fun observeByDate(date: LocalDate): Flow<List<DiaryEntry>>
}
