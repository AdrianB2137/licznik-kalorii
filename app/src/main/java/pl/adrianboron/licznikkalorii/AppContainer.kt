package pl.adrianboron.licznikkalorii

import android.content.Context
import pl.adrianboron.licznikkalorii.data.local.AppDatabase
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.MealRepository
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository

/** Jedna instancja bazy i repozytoriów na całą aplikację. */
class AppContainer(context: Context) {
    private val database by lazy { AppDatabase.create(context) }

    val productRepository by lazy { ProductRepository(database.productDao()) }
    val mealRepository by lazy { MealRepository(database.mealDao()) }
    val diaryRepository by lazy { DiaryRepository(database.diaryDao()) }
}
