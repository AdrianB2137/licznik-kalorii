package pl.adrianboron.licznikkalorii.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import pl.adrianboron.licznikkalorii.data.local.dao.DiaryDao
import pl.adrianboron.licznikkalorii.data.local.dao.MealDao
import pl.adrianboron.licznikkalorii.data.local.dao.ProductDao
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.Product

@Database(
    entities = [Product::class, Meal::class, MealIngredient::class, DiaryEntry::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun mealDao(): MealDao
    abstract fun diaryDao(): DiaryDao

    companion object {
        private const val NAME = "licznik-kalorii.db"

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .build()
    }
}
