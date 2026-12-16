package pl.adrianboron.licznikkalorii

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.local.entity.IngredientWithProduct
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.MealWithIngredients
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.ui.details.PortionForm
import pl.adrianboron.licznikkalorii.ui.meals.AddMealForm
import pl.adrianboron.licznikkalorii.ui.meals.MealsFormat

class MealsTest {
    private val bread = Product(id = 1, name = "Chleb", kcal100 = 250.0, protein100 = 8.0, fat100 = 2.0, carbs100 = 48.0)
    private val cheese = Product(id = 2, name = "Ser", kcal100 = 350.0, protein100 = 25.0, fat100 = 27.0, carbs100 = 0.0)
    private val sandwich = MealWithIngredients(
        Meal(id = 1, name = "Kanapka z serem"),
        listOf(
            IngredientWithProduct(MealIngredient(mealId = 1, productId = 1, grams = 80.0), bread),
            IngredientWithProduct(MealIngredient(mealId = 1, productId = 2, grams = 32.5), cheese),
        ),
    )

    @Test
    fun `ingredient count uses polish plural forms`() {
        assertEquals("1 składnik", MealsFormat.ingredients(1))
        assertEquals("3 składniki", MealsFormat.ingredients(3))
        assertEquals("5 składników", MealsFormat.ingredients(5))
        assertEquals("12 składników", MealsFormat.ingredients(12))
        assertEquals("22 składniki", MealsFormat.ingredients(22))
        assertEquals("0 składników", MealsFormat.ingredients(0))
    }

    @Test
    fun `macros are rounded like on the wireframe`() {
        assertEquals("B 18 g • T 12 g • W 40 g", MealsFormat.macros(Nutrition(350.0, 18.2, 11.6, 40.0)))
        assertEquals("B 6,8 g • T 0 g • W 9,5 g", MealsFormat.macros(Nutrition(90.0, 6.75, 0.0, 9.5)))
    }

    @Test
    fun `grams input drops needless decimals`() {
        assertEquals("250", MealsFormat.gramsInput(250.0))
        assertEquals("112,5", MealsFormat.gramsInput(112.5))
    }

    @Test
    fun `adding meal defaults to whole meal`() {
        val form = AddMealForm.wholeMeal(sandwich, MealType.LUNCH)

        assertEquals("112,5", form.portion.grams)
        val total = sandwich.totalNutrition
        assertEquals(total.kcal, form.nutrition!!.kcal, 1e-9)
        assertEquals(200.0 + 113.75, total.kcal, 1e-9)
    }

    @Test
    fun `half portion halves nutrition and invalid portion has none`() {
        val half = AddMealForm(sandwich, PortionForm("56,25"), MealType.LUNCH)
        assertEquals(sandwich.totalNutrition.kcal / 2, half.nutrition!!.kcal, 1e-9)

        assertNull(half.copy(portion = PortionForm("0")).nutrition)
    }
}
