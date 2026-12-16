package pl.adrianboron.licznikkalorii

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.repository.MealRepository
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository
import pl.adrianboron.licznikkalorii.ui.meals.NewMealViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class NewMealTest {
    private val productDao = FakeProductDao()
    private val mealDao = FakeMealDao(productDao)
    private val meals = MealRepository(mealDao)
    private val products = ProductRepository(productDao)

    private var bread = 0L
    private var cheese = 0L

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        bread = productDao.insert(Product(name = "Chleb", kcal100 = 250.0, protein100 = 8.0, fat100 = 2.0, carbs100 = 48.0))
        cheese = productDao.insert(Product(name = "Ser", kcal100 = 350.0, protein100 = 25.0, fat100 = 27.0, carbs100 = 0.0))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(mealId: Long? = null) = NewMealViewModel(mealId, meals, products)

    @Test
    fun `picked product is added with 100 g and asks for amount`() {
        val vm = viewModel()

        vm.addIngredient(bread)

        val state = vm.state.value
        assertEquals(listOf(100.0), state.ingredients.map { it.grams })
        assertEquals("Chleb", state.gramsEdit?.productName)
        assertEquals("100", state.gramsEdit?.portion?.grams)
        assertTrue(state.isDirty)
    }

    @Test
    fun `grams change updates total and invalid amount is rejected`() {
        val vm = viewModel()
        vm.addIngredient(bread)
        vm.onGramsChange("80")
        vm.confirmGrams()
        vm.addIngredient(cheese)
        vm.onGramsChange("0")
        vm.confirmGrams()

        assertNotNull(vm.state.value.gramsEdit?.portion?.visibleError)

        vm.onGramsChange("30")
        vm.confirmGrams()
        val state = vm.state.value
        assertNull(state.gramsEdit)
        assertEquals(listOf(80.0, 30.0), state.ingredients.map { it.grams })
        assertEquals(200.0 + 105.0, state.total.kcal, 1e-9)
    }

    @Test
    fun `cancelling amount keeps 100 g`() {
        val vm = viewModel()
        vm.addIngredient(bread)
        vm.onGramsChange("55")

        vm.cancelGramsEdit()

        assertEquals(100.0, vm.state.value.ingredients.single().grams, 1e-9)
    }

    @Test
    fun `same product can be removed by its row`() {
        val vm = viewModel()
        vm.addIngredient(bread)
        vm.confirmGrams()
        vm.addIngredient(bread)
        vm.confirmGrams()
        val first = vm.state.value.ingredients.first().key

        vm.removeIngredient(first)

        assertEquals(1, vm.state.value.ingredients.size)
        assertFalse(vm.state.value.ingredients.any { it.key == first })
    }

    @Test
    fun `save requires name and ingredient`() = runTest {
        val vm = viewModel()

        vm.save()
        assertEquals("Podaj nazwę posiłku", vm.state.value.visibleNameError)
        assertNotNull(vm.state.value.visibleIngredientsError)

        vm.onNameChange("  Kanapka ")
        vm.addIngredient(bread)
        vm.confirmGrams()
        vm.save()

        val id = vm.saved.first()
        val saved = meals.observe(id).first()!!
        assertEquals("Kanapka", saved.meal.name)
        assertEquals(100.0, saved.totalGrams, 1e-9)
        assertFalse(vm.state.value.isDirty)
    }

    @Test
    fun `editing loads meal and saves under the same id`() = runTest {
        val id = meals.save(
            Meal(name = "Kanapka"),
            listOf(MealIngredient(mealId = 0, productId = bread, grams = 80.0), MealIngredient(mealId = 0, productId = cheese, grams = 30.0)),
        )
        val vm = viewModel(id)
        val loaded = vm.state.value
        assertTrue(loaded.isEditing)
        assertEquals("Kanapka", loaded.name)
        assertEquals(listOf(80.0, 30.0), loaded.ingredients.map { it.grams })
        assertFalse(loaded.isDirty)

        vm.onNameChange("Kanapka z serem")
        vm.removeIngredient(loaded.ingredients.last().key)
        vm.save()

        assertEquals(id, vm.saved.first())
        val all = meals.observeAll().first()
        assertEquals(1, all.size)
        assertEquals("Kanapka z serem", all.single().meal.name)
        assertEquals(listOf(80.0), all.single().ingredients.map { it.ingredient.grams })
    }
}
