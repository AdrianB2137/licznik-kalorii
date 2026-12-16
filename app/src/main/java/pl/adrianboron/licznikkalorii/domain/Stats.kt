package pl.adrianboron.licznikkalorii.domain

import java.time.LocalDate

/** Suma jednego dnia z dziennika (wiersz zapytania z grupowaniem po dacie). */
data class DailyTotal(
    val date: LocalDate,
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
) {
    val nutrition: Nutrition get() = Nutrition(kcal, protein, fat, carbs)
}

/** Okres na ekranie Statystyki. Zawsze kończy się dzisiaj. */
enum class StatsRange(val days: Int, val label: String) {
    WEEK(7, "7 dni"),
    MONTH(30, "30 dni"),
    ;

    fun firstDay(today: LocalDate): LocalDate = today.minusDays(days - 1L)
}

/** Słupek wykresu: dzień i jego kcal (`null`, gdy dzień nie ma wpisów). */
data class StatsDay(val date: LocalDate, val kcal: Double?)

/**
 * Podsumowanie okresu. Średnie liczymy tylko z dni z wpisami, bo dzień
 * bez wpisów to zwykle dzień, którego ktoś nie zapisał, a nie dzień głodówki.
 */
data class StatsSummary(
    val range: StatsRange,
    val days: List<StatsDay>,
    val average: Nutrition?,
    val goalKcal: Int?,
    val daysInGoal: Int?,
) {
    val loggedDays: Int get() = days.count { it.kcal != null }
    val isEmpty: Boolean get() = loggedDays == 0

    companion object {
        /** Dzień jest „w normie”, gdy kcal mieszczą się w ±10% celu. */
        const val GOAL_TOLERANCE = 0.10

        fun isInGoal(kcal: Double, goalKcal: Int): Boolean =
            kcal >= goalKcal * (1 - GOAL_TOLERANCE) && kcal <= goalKcal * (1 + GOAL_TOLERANCE)

        fun of(range: StatsRange, today: LocalDate, totals: List<DailyTotal>, goalKcal: Int?): StatsSummary {
            val first = range.firstDay(today)
            val inRange = totals.filter { !it.date.isBefore(first) && !it.date.isAfter(today) && it.kcal > 0.0 }
            val byDate = inRange.associateBy { it.date }
            val days = (0 until range.days).map { offset ->
                val date = first.plusDays(offset.toLong())
                StatsDay(date, byDate[date]?.kcal)
            }
            val average = if (inRange.isEmpty()) null else inRange.map { it.nutrition }.sum() * (1.0 / inRange.size)
            val daysInGoal = goalKcal?.let { goal -> inRange.count { isInGoal(it.kcal, goal) } }
            return StatsSummary(range, days, average, goalKcal, daysInGoal)
        }
    }
}
