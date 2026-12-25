package pl.adrianboron.licznikkalorii

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import pl.adrianboron.licznikkalorii.data.local.AppDatabase
import pl.adrianboron.licznikkalorii.data.remote.OpenFoodFactsApi
import pl.adrianboron.licznikkalorii.data.remote.OpenFoodFactsSearchApi
import pl.adrianboron.licznikkalorii.data.repository.BarcodeRepository
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.MealRepository
import pl.adrianboron.licznikkalorii.data.repository.OnlineSearchRepository
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository
import pl.adrianboron.licznikkalorii.data.repository.ProfileRepository

private val Context.profileDataStore by preferencesDataStore(name = "profile")

/** Jedna instancja bazy i repozytoriów na całą aplikację. */
class AppContainer(private val context: Context) {
    private val database by lazy { AppDatabase.create(context) }

    val productRepository by lazy { ProductRepository(database.productDao()) }
    val mealRepository by lazy { MealRepository(database.mealDao()) }
    val diaryRepository by lazy {
        DiaryRepository(database.diaryDao(), database.productDao(), database.mealDao())
    }
    val profileRepository by lazy { ProfileRepository(context.profileDataStore) }
    private val openFoodFacts by lazy { OpenFoodFactsApi.create() }
    val barcodeRepository by lazy { BarcodeRepository(productRepository, openFoodFacts) }
    val onlineSearchRepository by lazy { OnlineSearchRepository(productRepository, OpenFoodFactsSearchApi.create()) }
}
