package pl.adrianboron.licznikkalorii.ui.stats

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import pl.adrianboron.licznikkalorii.domain.StatsRange
import pl.adrianboron.licznikkalorii.domain.StatsSummary

/** Teksty ekranu Statystyki. */
object StatsFormat {
    private val polish: Locale = Locale.forLanguageTag("pl-PL")
    private val dayMonth = DateTimeFormatter.ofPattern("d.MM", polish)

    /** Dwuliterowe skróty dni tygodnia, od poniedziałku. */
    private val weekdays = listOf("pn", "wt", "śr", "cz", "pt", "sb", "nd")

    /** Podpis słupka: dla tygodnia skrót dnia („pn”), dla miesiąca co 7. dzień „d.MM”. */
    fun axisLabel(range: StatsRange, index: Int, date: LocalDate): String? = when (range) {
        StatsRange.WEEK -> weekdays[date.dayOfWeek.value - 1]
        StatsRange.MONTH -> if ((range.days - 1 - index) % 7 == 0) date.format(dayMonth) else null
    }

    fun kcal(value: Double): String = "${value.roundToInt()} kcal"

    /** „5 z 7 dni”. */
    fun loggedDays(summary: StatsSummary): String =
        "${summary.loggedDays} z ${summary.range.days} ${days(summary.range.days)}"

    /** „3 z 5 dni” — dni w normie spośród dni z wpisami. */
    fun daysInGoal(summary: StatsSummary): String? = summary.daysInGoal?.let {
        "$it z ${summary.loggedDays} ${days(summary.loggedDays)}"
    }

    private fun days(count: Int) = if (count == 1) "dnia" else "dni"

    /** Opis wykresu dla czytnika ekranu. */
    fun chartDescription(summary: StatsSummary): String {
        val logged = summary.days.filter { it.kcal != null }
        if (logged.isEmpty()) return "Wykres kalorii: brak wpisów w ostatnich ${summary.range.label}"
        val max = logged.maxBy { it.kcal!! }
        val goal = summary.goalKcal?.let { ", cel $it kcal" } ?: ""
        return "Wykres kalorii z ostatnich ${summary.range.label}$goal. " +
            "Dni z wpisami: ${summary.loggedDays}. Najwięcej ${kcal(max.kcal!!)} " +
            "dnia ${max.date.format(dayMonth)}."
    }
}
