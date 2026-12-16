package pl.adrianboron.licznikkalorii

import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.MealRepository
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.ui.addproduct.AddProductEvent
import pl.adrianboron.licznikkalorii.ui.addproduct.AddProductViewModel
import pl.adrianboron.licznikkalorii.ui.addproduct.ProductFilter

@OptIn(ExperimentalCoroutinesApi::class)
class AddProductMealsTest {
    private val productDao = FakeProductDao()
    private val mealDao = FakeMealDao(productDao)
    private val diaryDao = FakeDiaryDao()
    private val meals = MealRepository(mealDao)
    private val yesterday = LocalDate.of(2026, 12, 15)

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val oats = productDao.insert(Product(name = "Płatki owsiane", kcal100 = 370.0, protein100 = 13.0, fat100 = 7.0, carbs100 = 60.0))
        val bread = productDao.insert(Product(name = "Chleb", kcal100 = 250.0, protein100 = 8.0, fat100 = 2.0, carbs100 = 48.0))
        meals.save(Meal(name = "Owsianka"), listOf(MealIngredient(mealId = 0, productId = oats, grams = 60.0)))
        meals.save(Meal(name = "Kanapka"), listOf(MealIngredient(mealId = 0, productId = bread, grams = 80.0)))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(pickIngredient: Boolean = false) = AddProductViewModel(
        products = ProductRepository(productDao),
        meals = meals,
        diary = DiaryRepository(diaryDao, productDao, mealDao),
        date = yesterday,
        pickIngredient = pickIngredient,
        now = { LocalTime.of(8, 0) },
    )

    @Test
    fun `meals filter lists meals without products`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.onFilterChange(ProductFilter.MEALS)

        assertEquals(listOf("Kanapka", "Owsianka"), vm.state.value.meals.map { it.meal.name }.sorted())
        assertTrue(vm.state.value.products.isEmpty())
    }

    @Test
    fun `search finds meals and products ignoring polish letters`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.onQueryChange("owsian")

        assertEquals(listOf("Owsianka"), vm.state.value.meals.map { it.meal.name })
        assertEquals(listOf("Płatki owsiane"), vm.state.value.products.map { it.name })
    }

    @Test
    fun `ingredient picking never shows meals`() = runTest {
        val vm = viewModel(pickIngredient = true)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.onQueryChange("owsian")

        assertTrue(vm.state.value.meals.isEmpty())
    }

    @Test
    fun `meal is added to day opened in diary`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        vm.onFilterChange(ProductFilter.MEALS)
        val oatmeal = vm.state.value.meals.single { it.meal.name == "Owsianka" }

        vm.startAddMeal(oatmeal)
        val form = vm.state.value.mealForm
        assertNotNull(form)
        assertEquals(MealType.BREAKFAST, form!!.mealType)
        assertEquals("60", form.portion.grams)

        vm.onMealPortionChange("30")
        vm.confirmAddMeal()

        val event = vm.events.first() as AddProductEvent.MealAdded
        assertEquals(yesterday, event.added.date)
        val entry = diaryDao.entries.value.single()
        assertEquals(yesterday, entry.date)
        assertEquals(30.0, entry.grams, 1e-9)
        assertEquals(111.0, entry.nutrition.kcal, 1e-9)
        assertEquals(null, vm.state.value.mealForm)
    }
}
