package pl.adrianboron.licznikkalorii

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.ui.details.PortionForm
import pl.adrianboron.licznikkalorii.ui.diary.EntryEdit

class DiaryEditTest {
    private val yogurt = Product(id = 3, name = "Jogurt", kcal100 = 61.0, protein100 = 4.5, fat100 = 3.0, carbs100 = 6.0)
    private val entry = DiaryEntry.forProduct(LocalDate.of(2026, 12, 16), MealType.LUNCH, yogurt, 150.0).copy(id = 7)

    @Test
    fun `edit starts with current grams and meal type`() {
        val edit = EntryEdit.of(entry)

        assertEquals("150", edit.portion.grams)
        assertEquals(MealType.LUNCH, edit.mealType)
        assertEquals(91.5, edit.nutrition!!.kcal, 1e-9)
    }

    @Test
    fun `edited entry keeps id, date and per 100 g values`() {
        val edited = EntryEdit(entry, PortionForm("200"), MealType.DINNER).edited()!!

        assertEquals(7L, edited.id)
        assertEquals(entry.date, edited.date)
        assertEquals(MealType.DINNER, edited.mealType)
        assertEquals(200.0, edited.grams, 1e-9)
        assertEquals(122.0, edited.nutrition.kcal, 1e-9)
        assertEquals(entry.kcal100, edited.kcal100, 1e-9)
    }

    @Test
    fun `invalid amount gives no entry and no summary`() {
        val edit = EntryEdit(entry, PortionForm("0"), MealType.LUNCH)

        assertNull(edit.edited())
        assertNull(edit.nutrition)
    }

    @Test
    fun `unchanged edit equals original entry`() {
        assertEquals(entry, EntryEdit.of(entry).edited())
    }
}
