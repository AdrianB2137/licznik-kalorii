package pl.adrianboron.licznikkalorii

import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.MealRepository
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository
import pl.adrianboron.licznikkalorii.data.repository.QUICK_ADD_DEFAULT_GRAMS
import pl.adrianboron.licznikkalorii.data.repository.quickAddGrams
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.ui.addproduct.AddProductEvent
import pl.adrianboron.licznikkalorii.ui.addproduct.AddProductViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class QuickAddTest {
    private val productDao = FakeProductDao()
    private val mealDao = FakeMealDao(productDao)
    private val diaryDao = FakeDiaryDao()
    private val diary = DiaryRepository(diaryDao, productDao, mealDao)
    private val today = LocalDate.of(2026, 12, 16)
    private var milk = 0L
    private var bread = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        runBlocking {
            milk = productDao.insert(Product(name = "Mleko", kcal100 = 50.0, protein100 = 3.0, fat100 = 2.0, carbs100 = 5.0))
            bread = productDao.insert(Product(name = "Chleb", kcal100 = 250.0, protein100 = 8.0, fat100 = 2.0, carbs100 = 48.0))
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `default amount is last amount or 100 g`() {
        assertEquals(30.0, quickAddGrams(30.0), 0.0)
        assertEquals(QUICK_ADD_DEFAULT_GRAMS, quickAddGrams(null), 0.0)
        assertEquals(100.0, QUICK_ADD_DEFAULT_GRAMS, 0.0)
    }

    @Test
    fun `last entry is the latest day, not the latest added`() = runTest {
        diary.addProduct(today, MealType.BREAKFAST, milk, 30.0)
        // Później dopisany wczorajszy wpis nie jest „ostatnim” wpisem produktu.
        diary.addProduct(today.minusDays(1), MealType.BREAKFAST, milk, 250.0)
        diary.addProduct(today, MealType.DINNER, bread, 80.0)

        assertEquals(30.0, diaryDao.lastGramsOfProduct(milk)!!, 0.0)
    }

    private fun viewModel(pickIngredient: Boolean = false, time: LocalTime = LocalTime.of(7, 30)) = AddProductViewModel(
        products = ProductRepository(productDao),
        meals = MealRepository(mealDao),
        diary = diary,
        date = today,
        pickIngredient = pickIngredient,
        now = { time },
    )

    @Test
    fun `plus adds last amount at meal for current time and can be undone`() = runTest {
        diary.addProduct(today.minusDays(3), MealType.DINNER, milk, 30.0)
        val vm = viewModel(time = LocalTime.of(7, 30))
        val events = mutableListOf<AddProductEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }

        vm.quickAdd(productDao.getById(milk)!!)
        vm.quickAdd(productDao.getById(bread)!!)

        val added = diaryDao.entries.value.filter { it.date == today }
        assertEquals(listOf(30.0, 100.0), added.map { it.grams })
        assertEquals(listOf(MealType.BREAKFAST, MealType.BREAKFAST), added.map { it.mealType })
        assertEquals(
            listOf("Dodano 30 g: Mleko", "Dodano 100 g: Chleb"),
            events.map { (it as AddProductEvent.QuickAdded).message },
        )

        vm.undoQuickAdd((events.first() as AddProductEvent.QuickAdded).entryId)
        assertEquals(listOf("Chleb"), diaryDao.entries.value.filter { it.date == today }.map { it.name })
    }

    @Test
    fun `plus does nothing when picking an ingredient`() = runTest {
        val vm = viewModel(pickIngredient = true)

        vm.quickAdd(productDao.getById(milk)!!)

        assertEquals(emptyList<Any>(), diaryDao.entries.value)
    }
}
