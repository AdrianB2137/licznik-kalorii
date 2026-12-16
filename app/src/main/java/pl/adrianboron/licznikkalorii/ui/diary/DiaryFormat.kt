package pl.adrianboron.licznikkalorii.ui.diary

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import pl.adrianboron.licznikkalorii.domain.MealType

/** Teksty ekranu Dziennik. */
object DiaryFormat {
    private val polish: Locale = Locale.forLanguageTag("pl-PL")
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", polish)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", polish)
    private val weekday = DateTimeFormatter.ofPattern("EEEE", polish)

    /**
     * Tytuł dnia: „Dzisiaj, 13 gru”, „Wczoraj, 12 gru”, „Jutro, 14 gru”,
     * a dla innych dni nazwa dnia tygodnia, np. „Środa, 10 gru”. Rok
     * pokazujemy tylko wtedy, gdy jest inny niż bieżący.
     */
    fun dateTitle(date: LocalDate, today: LocalDate): String {
        val prefix = when (date) {
            today -> "Dzisiaj"
            today.minusDays(1) -> "Wczoraj"
            today.plusDays(1) -> "Jutro"
            else -> date.format(weekday).replaceFirstChar { it.uppercase(polish) }
        }
        val formatter = if (date.year == today.year) dayMonth else dayMonthYear
        return "$prefix, ${date.format(formatter).removeSuffix(".")}"
    }

    /** 250.0 -> "250 g", 72.5 -> "72,5 g". */
    fun grams(value: Double): String {
        val rounded = (value * 10).roundToInt() / 10.0
        val text = if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString().replace('.', ',')
        return "$text g"
    }

    fun kcal(value: Double): String = "${value.roundToInt()} kcal"

    /** „Skopiowano 1 pozycję”, „2 pozycje”, „5 pozycji”, „22 pozycje”. */
    fun copied(count: Int): String {
        val lastTwo = count % 100
        val last = count % 10
        val noun = when {
            count == 1 -> "pozycję"
            last in 2..4 && lastTwo !in 12..14 -> "pozycje"
            else -> "pozycji"
        }
        return "Skopiowano $count $noun"
    }

    /** „Wczoraj (15 gru) w sekcji Śniadanie nie było wpisów.” */
    fun nothingToCopy(mealType: MealType, previous: LocalDate, today: LocalDate): String {
        val day = dateTitle(previous, today).replace(", ", " (") + ")"
        return "$day w sekcji ${mealType.label} nie było wpisów."
    }
}
