package pl.adrianboron.licznikkalorii

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry
import pl.adrianboron.licznikkalorii.data.local.entity.IngredientWithProduct
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.MealWithIngredients
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.repository.DiaryDay
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.domain.sum

class NutritionCalculationTest {
    private val day = LocalDate.of(2026, 12, 16)

    // Wartości na 100 g.
    private val oats = Product(id = 1, name = "Płatki owsiane", kcal100 = 370.0, protein100 = 13.0, fat100 = 7.0, carbs100 = 60.0)
    private val milk = Product(id = 2, name = "Mleko 2%", kcal100 = 50.0, protein100 = 3.4, fat100 = 2.0, carbs100 = 4.8)

    private val porridge = MealWithIngredients(
        meal = Meal(id = 10, name = "Owsianka"),
        ingredients = listOf(
            IngredientWithProduct(MealIngredient(mealId = 10, productId = 1, grams = 50.0), oats),
            IngredientWithProduct(MealIngredient(mealId = 10, productId = 2, grams = 250.0), milk),
        ),
    )

    @Test
    fun `product nutrition scales with grams`() {
        assertNutrition(Nutrition(185.0, 6.5, 3.5, 30.0), oats.nutritionFor(50.0))
        assertNutrition(Nutrition(555.0, 19.5, 10.5, 90.0), oats.nutritionFor(150.0))
        assertNutrition(Nutrition.ZERO, oats.nutritionFor(0.0))
    }

    @Test
    fun `nutrition values add up`() {
        val total = listOf(Nutrition(1.0, 2.0, 3.0, 4.0), Nutrition(10.0, 20.0, 30.0, 40.0)).sum()

        assertNutrition(Nutrition(11.0, 22.0, 33.0, 44.0), total)
        assertNutrition(Nutrition.ZERO, emptyList<Nutrition>().sum())
    }

    @Test
    fun `meal total is the sum of its ingredients`() {
        // 50 g płatków (185 kcal) + 250 ml mleka (125 kcal)
        assertEquals(300.0, porridge.totalGrams, DELTA)
        assertNutrition(Nutrition(310.0, 15.0, 8.5, 42.0), porridge.totalNutrition)
    }

    @Test
    fun `part of a meal is proportional to its weight`() {
        assertNutrition(Nutrition(155.0, 7.5, 4.25, 21.0), porridge.nutritionFor(150.0))
        assertNutrition(porridge.totalNutrition, porridge.nutritionFor(300.0))
    }

    @Test
    fun `empty meal has zero nutrition`() {
        val empty = MealWithIngredients(Meal(id = 11, name = "Pusty"), emptyList())

        assertNutrition(Nutrition.ZERO, empty.nutritionFor(100.0))
    }

    @Test
    fun `diary entry remembers name and nutrition of product or meal`() {
        val productEntry = DiaryEntry.forProduct(day, MealType.SNACK, milk, grams = 200.0)
        val mealEntry = DiaryEntry.forMeal(day, MealType.BREAKFAST, porridge, grams = 150.0)

        assertEquals("Mleko 2%", productEntry.name)
        assertEquals(2L, productEntry.productId)
        assertNutrition(Nutrition(100.0, 6.8, 4.0, 9.6), productEntry.nutrition)
        assertEquals("Owsianka", mealEntry.name)
        assertEquals(10L, mealEntry.mealId)
        assertNutrition(Nutrition(155.0, 7.5, 4.25, 21.0), mealEntry.nutrition)
    }

    @Test
    fun `changing grams of an entry rescales its nutrition`() {
        val entry = DiaryEntry.forMeal(day, MealType.BREAKFAST, porridge, grams = 300.0)

        assertNutrition(Nutrition(155.0, 7.5, 4.25, 21.0), entry.withGrams(150.0).nutrition)
    }

    @Test
    fun `diary day groups entries by meal type and sums them`() {
        val entries = listOf(
            DiaryEntry.forMeal(day, MealType.BREAKFAST, porridge, 300.0),
            DiaryEntry.forProduct(day, MealType.SNACK, milk, 100.0),
            DiaryEntry.forProduct(day, MealType.SNACK, oats, 20.0),
        )

        val diaryDay = DiaryDay.of(day, entries)

        assertEquals(MealType.entries, diaryDay.sections.map { it.mealType })
        assertEquals(listOf(1, 0, 0, 2), diaryDay.sections.map { it.entries.size })
        assertNutrition(Nutrition(124.0, 6.0, 3.4, 16.8), diaryDay.sections.last().total)
        assertNutrition(Nutrition(434.0, 21.0, 11.9, 58.8), diaryDay.total)
    }

    @Test
    fun `diary entry must point to exactly one food and have positive grams`() {
        fun entry(productId: Long?, mealId: Long?, grams: Double) = DiaryEntry(
            date = day, mealType = MealType.LUNCH, productId = productId, mealId = mealId, name = "x",
            grams = grams, kcal100 = 1.0, protein100 = 0.0, fat100 = 0.0, carbs100 = 0.0,
        )
        assertThrows(IllegalArgumentException::class.java) { entry(null, null, 100.0) }
        assertThrows(IllegalArgumentException::class.java) { entry(1, 10, 100.0) }
        assertThrows(IllegalArgumentException::class.java) { entry(1, null, 0.0) }
    }

    @Test
    fun `meal without ingredients cannot be added to diary`() {
        val empty = MealWithIngredients(Meal(id = 11, name = "Pusty"), emptyList())

        assertThrows(IllegalArgumentException::class.java) {
            DiaryEntry.forMeal(day, MealType.LUNCH, empty, 100.0)
        }
    }

    private fun assertNutrition(expected: Nutrition, actual: Nutrition) {
        assertEquals("kcal", expected.kcal, actual.kcal, DELTA)
        assertEquals("białko", expected.protein, actual.protein, DELTA)
        assertEquals("tłuszcz", expected.fat, actual.fat, DELTA)
        assertEquals("węglowodany", expected.carbs, actual.carbs, DELTA)
    }

    private companion object {
        const val DELTA = 1e-9
    }
}
