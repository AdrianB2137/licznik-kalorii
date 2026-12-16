package pl.adrianboron.licznikkalorii.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry
import pl.adrianboron.licznikkalorii.data.repository.DiaryDay
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.ui.diary.DiaryUiState
import pl.adrianboron.licznikkalorii.ui.screens.DiaryContent
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** Najważniejsza ścieżka dodawania i usuwania musi działać z TalkBackiem. */
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 16)
    private val milk = DiaryEntry(
        id = 7, date = today, mealType = MealType.BREAKFAST, productId = 1, name = "Mleko",
        grams = 200.0, kcal100 = 50.0, protein100 = 3.0, fat100 = 2.0, carbs100 = 5.0,
    )

    private fun setDiary(onAdd: () -> Unit = {}, onDelete: (DiaryEntry) -> Unit = {}) {
        compose.setContent {
            LicznikKaloriiTheme(darkTheme = true) {
                DiaryContent(
                    state = DiaryUiState(date = today, today = today, day = DiaryDay.of(today, listOf(milk)), goalKcal = 2000, isLoading = false),
                    onPreviousDay = {},
                    onNextDay = {},
                    onSelectDate = {},
                    onDelete = onDelete,
                    onEntryClick = {},
                    onAddClick = onAdd,
                    onSetGoalClick = {},
                )
            }
        }
    }

    @Test
    fun addButtonHasLabelForScreenReader() {
        var clicked = false
        setDiary(onAdd = { clicked = true })

        compose.onNodeWithContentDescription("Dodaj produkt").assertHasClickAction().performClick()
        compose.waitForIdle()
        assertEquals(true, clicked)
    }

    @Test
    fun entryCanBeDeletedWithoutSwiping() {
        var deleted: DiaryEntry? = null
        setDiary(onDelete = { deleted = it })

        // Wiersz wpisu (scalony z tekstem „Mleko”) ma akcję „Usuń”, którą TalkBack pokazuje w menu akcji.
        val actions = compose.onNodeWithText("Mleko").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        val delete = actions.single { it.label == "Usuń" }
        compose.runOnIdle { delete.action() }
        assertEquals(milk, deleted)
    }

    @Test
    fun mealMenusAndDayNavigationHaveLabels() {
        setDiary()

        compose.onNodeWithContentDescription("Więcej: Śniadanie").assertHasClickAction()
        compose.onNodeWithContentDescription("Poprzedni dzień").assertHasClickAction()
        compose.onNodeWithContentDescription("Następny dzień").assertHasClickAction()
        compose.onNodeWithContentDescription("Wybierz dzień").assertHasClickAction()
    }
}
