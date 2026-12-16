package pl.adrianboron.licznikkalorii

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
import pl.adrianboron.licznikkalorii.domain.MacroGoals
import pl.adrianboron.licznikkalorii.ui.diary.DiaryFormat

class DiaryFormatTest {
    private val today = LocalDate.of(2026, 12, 16) // środa

    @Test
    fun `title names today, yesterday and tomorrow`() {
        assertEquals("Dzisiaj, 16 gru", DiaryFormat.dateTitle(today, today))
        assertEquals("Wczoraj, 15 gru", DiaryFormat.dateTitle(today.minusDays(1), today))
        assertEquals("Jutro, 17 gru", DiaryFormat.dateTitle(today.plusDays(1), today))
    }

    @Test
    fun `title uses weekday for other days and year only when different`() {
        assertEquals("Poniedziałek, 14 gru", DiaryFormat.dateTitle(LocalDate.of(2026, 12, 14), today))
        assertEquals("Środa, 31 gru 2025", DiaryFormat.dateTitle(LocalDate.of(2025, 12, 31), today))
    }

    @Test
    fun `grams and kcal are rounded for display`() {
        assertEquals("250 g", DiaryFormat.grams(250.0))
        assertEquals("72,5 g", DiaryFormat.grams(72.5))
        assertEquals("33,3 g", DiaryFormat.grams(33.333))
        assertEquals("310 kcal", DiaryFormat.kcal(309.6))
    }

    @Test
    fun `macro goals split calories 20-30-50`() {
        // 2000 kcal: 400 kcal białka / 4, 600 kcal tłuszczu / 9, 1000 kcal węglowodanów / 4
        assertEquals(MacroGoals(protein = 100, fat = 67, carbs = 250), MacroGoals.forGoal(2000))
        assertEquals(MacroGoals(protein = 135, fat = 90, carbs = 338), MacroGoals.forGoal(2705))
    }
}
