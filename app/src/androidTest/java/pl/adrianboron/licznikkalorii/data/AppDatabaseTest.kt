package pl.adrianboron.licznikkalorii.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import pl.adrianboron.licznikkalorii.data.local.AppDatabase
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.MealRepository
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository
import pl.adrianboron.licznikkalorii.domain.MealType

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {
    private lateinit var db: AppDatabase
    private lateinit var products: ProductRepository
    private lateinit var meals: MealRepository
    private lateinit var diary: DiaryRepository

    private val today = LocalDate.of(2026, 12, 16)

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        products = ProductRepository(db.productDao())
        meals = MealRepository(db.mealDao())
        diary = DiaryRepository(db.diaryDao(), db.productDao(), db.mealDao())
    }

    @After
    fun tearDown() = db.close()

    private fun product(name: String, kcal: Double, barcode: String? = null, brand: String? = null) =
        Product(name = name, brand = brand, barcode = barcode, kcal100 = kcal, protein100 = 1.0, fat100 = 1.0, carbs100 = 1.0)

    @Test
    fun searchMatchesNameOrBrandIgnoringCase() = runTest {
        products.save(product("Jogurt naturalny", 60.0, brand = "Piątnica"))
        products.save(product("Chleb żytni", 220.0))
        products.save(product("Ser", 350.0, brand = "Jogurtowo"))

        assertEquals(listOf("Jogurt naturalny", "Ser"), products.search("jogurt").first().map { it.name })
        assertEquals(3, products.search("").first().size)
    }

    @Test
    fun savingSameBarcodeUpdatesExistingProductAndKeepsFavorite() = runTest {
        val id = products.save(product("Stara nazwa", 100.0, barcode = "5900000000001"))
        products.setFavorite(id, true)

        val sameId = products.save(product("Nowa nazwa", 120.0, barcode = "5900000000001"))

        assertEquals(id, sameId)
        val saved = products.findByBarcode("5900000000001")!!
        assertEquals("Nowa nazwa", saved.name)
        assertTrue(saved.isFavorite)
        assertEquals(listOf(id), products.observeFavorites().first().map { it.id })
    }

    @Test
    fun recentProductsAreOrderedByLastDiaryEntry() = runTest {
        val bread = products.save(product("Chleb", 250.0))
        val butter = products.save(product("Masło", 740.0))
        val apple = products.save(product("Jabłko", 52.0))
        diary.addProduct(today, MealType.BREAKFAST, bread, 60.0)
        diary.addProduct(today, MealType.BREAKFAST, butter, 10.0)
        diary.addProduct(today, MealType.SNACK, bread, 30.0)

        val recent = products.observeRecent().first().map { it.id }

        assertEquals(listOf(bread, butter), recent)
        assertTrue(apple !in recent)
    }

    @Test
    fun mealIsSavedWithIngredientsAndCanBeEdited() = runTest {
        val oats = products.save(product("Płatki", 370.0))
        val milk = products.save(product("Mleko", 50.0))

        val mealId = meals.save(
            Meal(name = " Owsianka "),
            listOf(MealIngredient(mealId = 0, productId = oats, grams = 50.0), MealIngredient(mealId = 0, productId = milk, grams = 250.0)),
        )
        val saved = meals.observe(mealId).first()!!
        assertEquals("Owsianka", saved.meal.name)
        assertEquals(310.0, saved.totalNutrition.kcal, 1e-9)

        meals.save(saved.meal, listOf(MealIngredient(mealId = 0, productId = oats, grams = 100.0)))
        val edited = meals.observe(mealId).first()!!
        assertEquals(1, edited.ingredients.size)
        assertEquals(370.0, edited.totalNutrition.kcal, 1e-9)
    }

    @Test
    fun diaryDayContainsOnlyEntriesFromThatDateWithTotals() = runTest {
        val bread = products.save(product("Chleb", 250.0))
        val oats = products.save(product("Płatki", 370.0))
        val mealId = meals.save(Meal(name = "Owsianka"), listOf(MealIngredient(mealId = 0, productId = oats, grams = 100.0)))
        diary.addProduct(today, MealType.BREAKFAST, bread, 100.0)
        diary.addMeal(today, MealType.DINNER, mealId, 50.0)
        diary.addProduct(today.minusDays(1), MealType.LUNCH, bread, 500.0)

        val day = diary.observeDay(today).first()

        assertEquals(listOf("Chleb", "Owsianka"), day.sections.flatMap { s -> s.entries.map { it.name } })
        assertEquals(250.0 + 185.0, day.total.kcal, 1e-9)
    }

    @Test
    fun deletedMealDisappearsFromListButStaysInDiaryHistory() = runTest {
        val oats = products.save(product("Płatki", 370.0))
        val mealId = meals.save(Meal(name = "Owsianka"), listOf(MealIngredient(mealId = 0, productId = oats, grams = 100.0)))
        val other = meals.save(Meal(name = "Kanapka"), listOf(MealIngredient(mealId = 0, productId = oats, grams = 10.0)))
        diary.addMeal(today.minusDays(3), MealType.BREAKFAST, mealId, 100.0)

        meals.delete(mealId)

        assertEquals(listOf(other), meals.observeAll().first().map { it.meal.id })
        val history = diary.observeDay(today.minusDays(3)).first()
        assertEquals(listOf("Owsianka"), history.sections.flatMap { s -> s.entries.map { it.name } })
        assertEquals(370.0, history.total.kcal, 1e-9)
    }

    @Test
    fun deletedMealCanBeRestored() = runTest {
        val oats = products.save(product("Płatki", 370.0))
        val mealId = meals.save(Meal(name = "Owsianka"), listOf(MealIngredient(mealId = 0, productId = oats, grams = 60.0)))

        meals.delete(mealId)
        meals.restore(mealId)

        val restored = meals.observeAll().first().single()
        assertEquals("Owsianka", restored.meal.name)
        assertEquals(60.0, restored.totalGrams, 1e-9)
    }

    @Test
    fun diaryHistoryDoesNotChangeWhenProductOrMealIsEditedLater() = runTest {
        val milk = products.save(product("Mleko 2%", 50.0, barcode = "5900000000002"))
        val oats = products.save(product("Płatki", 370.0))
        val mealId = meals.save(Meal(name = "Owsianka"), listOf(MealIngredient(mealId = 0, productId = oats, grams = 100.0)))
        val yesterday = today.minusDays(1)
        diary.addProduct(yesterday, MealType.SNACK, milk, 200.0)
        diary.addMeal(yesterday, MealType.BREAKFAST, mealId, 100.0)

        // Ponowne zeskanowanie produktu z nowymi danymi i zmiana składu posiłku.
        products.save(product("Mleko 3,2%", 60.0, barcode = "5900000000002"))
        meals.save(Meal(id = mealId, name = "Owsianka z bananem"), listOf(MealIngredient(mealId = 0, productId = oats, grams = 50.0), MealIngredient(mealId = 0, productId = milk, grams = 250.0)))

        val history = diary.observeDay(yesterday).first()
        assertEquals(listOf("Owsianka", "Mleko 2%"), history.sections.flatMap { s -> s.entries.map { it.name } })
        assertEquals(370.0 + 100.0, history.total.kcal, 1e-9)

        // Nowy wpis bierze już nowe wartości.
        diary.addProduct(today, MealType.SNACK, milk, 100.0)
        assertEquals(60.0, diary.observeDay(today).first().total.kcal, 1e-9)
    }

    @Test
    fun deletedEntryCanBeRestored() = runTest {
        val bread = products.save(product("Chleb", 250.0))
        val id = diary.addProduct(today, MealType.LUNCH, bread, 100.0)
        val entry = diary.observeDay(today).first().sections.flatMap { it.entries }.single()

        diary.delete(id)
        assertEquals(0.0, diary.observeDay(today).first().total.kcal, 1e-9)

        diary.restore(entry)
        assertEquals(listOf(entry), diary.observeDay(today).first().sections.flatMap { it.entries })
    }

    @Test
    fun editedEntryMovesToOtherMealAndKeepsSnapshotAfterProductChange() = runTest {
        val milk = products.save(product("Mleko 2%", 50.0, barcode = "5900000000003"))
        diary.addProduct(today, MealType.BREAKFAST, milk, 200.0)
        products.save(product("Mleko 3,2%", 60.0, barcode = "5900000000003"))
        val entry = diary.observeDay(today).first().sections.flatMap { it.entries }.single()

        diary.update(entry.withGrams(300.0).copy(mealType = MealType.SNACK))

        val day = diary.observeDay(today).first()
        val snack = day.sections.single { it.mealType == MealType.SNACK }.entries.single()
        assertEquals("Mleko 2%", snack.name)
        assertEquals(150.0, snack.nutrition.kcal, 1e-9)
        assertEquals(emptyList<Any>(), day.sections.single { it.mealType == MealType.BREAKFAST }.entries)
    }

    @Test
    fun dailyTotalsSumEachDayInRange() = runTest {
        val bread = products.save(product("Chleb", 250.0))
        val milk = products.save(product("Mleko", 50.0))
        diary.addProduct(today, MealType.BREAKFAST, bread, 100.0)
        diary.addProduct(today, MealType.DINNER, milk, 200.0)
        diary.addProduct(today.minusDays(2), MealType.LUNCH, bread, 50.0)
        diary.addProduct(today.minusDays(10), MealType.LUNCH, bread, 100.0)

        val totals = diary.observeDailyTotals(today.minusDays(6), today).first()

        assertEquals(listOf(today.minusDays(2), today), totals.map { it.date })
        assertEquals(125.0, totals[0].kcal, 1e-9)
        assertEquals(350.0, totals[1].kcal, 1e-9)
        assertEquals(3.0, totals[1].protein, 1e-9)
    }

    @Test
    fun quickAddUsesAmountFromLatestDayOfProduct() = runTest {
        val milk = products.save(product("Mleko", 50.0))
        diary.addProduct(today.minusDays(5), MealType.BREAKFAST, milk, 250.0)
        diary.addProduct(today.minusDays(1), MealType.BREAKFAST, milk, 30.0)
        diary.addProduct(today.minusDays(3), MealType.BREAKFAST, milk, 200.0)

        val (id, grams) = diary.quickAdd(today, MealType.SNACK, milk)
        assertEquals(30.0, grams, 1e-9)

        val bread = products.save(product("Chleb", 250.0))
        assertEquals(100.0, diary.quickAdd(today, MealType.SNACK, bread).second, 1e-9)
        val entry = diary.observeDay(today).first().sections.single { it.mealType == MealType.SNACK }.entries.first()
        assertEquals(id, entry.id)
    }

    @Test
    fun copyMealCopiesEntriesOfOneMealAndCanBeUndone() = runTest {
        val oats = products.save(product("Płatki", 370.0))
        val milk = products.save(product("Mleko", 50.0))
        val yesterday = today.minusDays(1)
        diary.addProduct(yesterday, MealType.BREAKFAST, oats, 60.0)
        diary.addProduct(yesterday, MealType.BREAKFAST, milk, 200.0)
        diary.addProduct(yesterday, MealType.LUNCH, milk, 100.0)

        val ids = diary.copyMeal(from = yesterday, to = today, mealType = MealType.BREAKFAST)

        val breakfast = diary.observeDay(today).first().sections.single { it.mealType == MealType.BREAKFAST }
        assertEquals(listOf("Płatki", "Mleko"), breakfast.entries.map { it.name })
        assertEquals(listOf(60.0, 200.0), breakfast.entries.map { it.grams })
        assertEquals(ids, breakfast.entries.map { it.id })
        assertEquals(emptyList<Long>(), diary.copyMeal(from = yesterday, to = today, mealType = MealType.SNACK))

        diary.deleteAll(ids)
        assertEquals(0.0, diary.observeDay(today).first().total.kcal, 1e-9)
        assertEquals(3, diary.observeDay(yesterday).first().sections.sumOf { it.entries.size })
    }
}
