package pl.adrianboron.licznikkalorii

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.adrianboron.licznikkalorii.domain.DailyTotal
import pl.adrianboron.licznikkalorii.domain.StatsRange
import pl.adrianboron.licznikkalorii.domain.StatsSummary
import pl.adrianboron.licznikkalorii.ui.stats.StatsFormat

class StatsSummaryTest {
    private val today = LocalDate.of(2026, 12, 16)

    private fun total(daysAgo: Long, kcal: Double, protein: Double = 0.0) =
        DailyTotal(today.minusDays(daysAgo), kcal, protein, 0.0, 0.0)

    @Test
    fun `week has seven days ending today with gaps for days without entries`() {
        val summary = StatsSummary.of(StatsRange.WEEK, today, listOf(total(0, 1800.0), total(3, 2100.0)), null)

        assertEquals(7, summary.days.size)
        assertEquals(LocalDate.of(2026, 12, 10), summary.days.first().date)
        assertEquals(today, summary.days.last().date)
        assertEquals(listOf(null, null, null, 2100.0, null, null, 1800.0), summary.days.map { it.kcal })
        assertEquals(2, summary.loggedDays)
    }

    @Test
    fun `average skips days without entries`() {
        val totals = listOf(total(0, 1800.0, protein = 90.0), total(1, 2200.0, protein = 110.0))

        val average = StatsSummary.of(StatsRange.WEEK, today, totals, null).average!!

        assertEquals(2000.0, average.kcal, 0.001)
        assertEquals(100.0, average.protein, 0.001)
    }

    @Test
    fun `days within ten percent of goal count as in goal`() {
        val totals = listOf(
            total(0, 1800.0), // dokładnie -10%
            total(1, 2200.0), // dokładnie +10%
            total(2, 1799.0), // za mało
            total(3, 2201.0), // za dużo
            total(4, 2000.0),
        )

        val summary = StatsSummary.of(StatsRange.WEEK, today, totals, goalKcal = 2000)

        assertEquals(3, summary.daysInGoal)
        assertEquals("3 z 5 dni", StatsFormat.daysInGoal(summary))
        assertEquals("5 z 7 dni", StatsFormat.loggedDays(summary))
    }

    @Test
    fun `without goal days in goal are unknown`() {
        val summary = StatsSummary.of(StatsRange.WEEK, today, listOf(total(0, 2000.0)), goalKcal = null)

        assertNull(summary.daysInGoal)
        assertNull(StatsFormat.daysInGoal(summary))
    }

    @Test
    fun `entries outside the range are ignored`() {
        val totals = listOf(total(7, 3000.0), total(-1, 3000.0), total(6, 1000.0))

        val summary = StatsSummary.of(StatsRange.WEEK, today, totals, null)

        assertEquals(1, summary.loggedDays)
        assertEquals(1000.0, summary.average!!.kcal, 0.001)
    }

    @Test
    fun `empty period has no average`() {
        val summary = StatsSummary.of(StatsRange.MONTH, today, emptyList(), 2000)

        assertTrue(summary.isEmpty)
        assertNull(summary.average)
        assertEquals(30, summary.days.size)
        assertEquals(0, summary.daysInGoal)
    }

    @Test
    fun `month axis labels every seventh day counting back from today`() {
        val summary = StatsSummary.of(StatsRange.MONTH, today, emptyList(), null)
        val labels = summary.days.mapIndexed { i, d -> StatsFormat.axisLabel(StatsRange.MONTH, i, d.date) }

        assertEquals("16.12", labels.last())
        assertEquals("9.12", labels[22])
        assertEquals(5, labels.count { it != null })
    }

    @Test
    fun `week axis shows short polish day names`() {
        // 16 grudnia 2026 to środa.
        assertEquals("śr", StatsFormat.axisLabel(StatsRange.WEEK, 6, today))
    }
}
