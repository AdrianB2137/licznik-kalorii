package pl.adrianboron.licznikkalorii

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.ui.details.PortionForm
import pl.adrianboron.licznikkalorii.ui.details.ProductDetailsUiState

class ProductDetailsTest {
    private val yogurt = Product(id = 1, name = "Jogurt naturalny", kcal100 = 61.0, protein100 = 4.5, fat100 = 3.0, carbs100 = 6.0)

    @Test
    fun `meal type is suggested by time of day`() {
        assertEquals(MealType.BREAKFAST, MealType.forTime(LocalTime.of(7, 30)))
        assertEquals(MealType.BREAKFAST, MealType.forTime(LocalTime.of(10, 59)))
        assertEquals(MealType.LUNCH, MealType.forTime(LocalTime.of(11, 0)))
        assertEquals(MealType.LUNCH, MealType.forTime(LocalTime.of(15, 59)))
        assertEquals(MealType.DINNER, MealType.forTime(LocalTime.of(18, 0)))
        assertEquals(MealType.SNACK, MealType.forTime(LocalTime.of(22, 0)))
        assertEquals(MealType.SNACK, MealType.forTime(LocalTime.of(2, 0)))
    }

    @Test
    fun `portion accepts decimal comma and rejects out of range`() {
        assertEquals(150.0, PortionForm("150").gramsValue!!, 1e-9)
        assertEquals(12.5, PortionForm("12,5").gramsValue!!, 1e-9)
        assertNull(PortionForm("0").gramsValue)
        assertNull(PortionForm("6000").gramsValue)
        assertNull(PortionForm("1,,5").gramsValue)
    }

    @Test
    fun `empty portion shows error only after trying to add`() {
        assertNull(PortionForm("").visibleError)
        assertNotNull(PortionForm("", showError = true).visibleError)
        assertNotNull(PortionForm("0").visibleError)
        assertNull(PortionForm("150").visibleError)
    }

    @Test
    fun `portion nutrition follows grams`() {
        val state = ProductDetailsUiState(product = yogurt, portion = PortionForm("150"), isLoading = false)

        val portion = state.portionNutrition!!
        assertEquals(91.5, portion.kcal, 1e-9)
        assertEquals(6.75, portion.protein, 1e-9)
        assertEquals(4.5, portion.fat, 1e-9)
        assertEquals(9.0, portion.carbs, 1e-9)
        assertNull(state.copy(portion = PortionForm("")).portionNutrition)
    }

    @Test
    fun `missing product is reported only after loading`() {
        assertEquals(false, ProductDetailsUiState(isLoading = true).notFound)
        assertEquals(true, ProductDetailsUiState(isLoading = false).notFound)
    }
}
