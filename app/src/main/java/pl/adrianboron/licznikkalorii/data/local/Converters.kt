package pl.adrianboron.licznikkalorii.data.local

import androidx.room.TypeConverter
import java.time.LocalDate
import pl.adrianboron.licznikkalorii.domain.MealType

/** Zamiana typów, których SQLite nie zna. Data jest zapisywana jako numer dnia. */
class Converters {
    @TypeConverter
    fun dateToEpochDay(date: LocalDate): Long = date.toEpochDay()

    @TypeConverter
    fun epochDayToDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    @TypeConverter
    fun mealTypeToName(type: MealType): String = type.name

    @TypeConverter
    fun nameToMealType(name: String): MealType = MealType.valueOf(name)
}
