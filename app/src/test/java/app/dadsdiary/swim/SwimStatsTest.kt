package app.dadsdiary.swim

import app.dadsdiary.data.Swim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SwimStatsTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun swim(date: String, m: Int) = DaySwim(d(date), m)

    // Tuesday 15 December 2026
    private val today = d("2026-12-15")

    @Test
    fun totalsUseMondayWeekAndCalendarMonthYear() {
        val swims = listOf(
            swim("2026-12-15", 1000), // today
            swim("2026-12-14", 500),  // Monday this week
            swim("2026-12-13", 250),  // Sunday last week
            swim("2026-12-01", 100),  // this month
            swim("2026-11-30", 50),   // this year
            swim("2025-12-15", 7),    // last year
        )
        val t = SwimStats.totals(swims, today)
        assertEquals(1500, t.week)
        assertEquals(1850, t.month)
        assertEquals(1900, t.year)
        assertEquals(1907, t.allTime)
        assertEquals(5, t.swimsThisYear)
        assertEquals(6, t.swimsAllTime)
    }

    @Test
    fun totalsIgnoreFutureDates() {
        val t = SwimStats.totals(listOf(swim("2026-12-16", 999)), today)
        assertEquals(0, t.week)
        assertEquals(999, t.allTime)
    }

    @Test
    fun monthlyHasTwelveBars() {
        val bars = SwimStats.monthly(
            listOf(swim("2019-03-01", 1000), swim("2019-03-20", 500), swim("2019-12-31", 25), swim("2020-03-01", 9)),
            2019,
        )
        assertEquals(12, bars.size)
        assertEquals(ChartBar("Mar", "M", "March 2019", 1500, 2), bars[2])
        assertEquals(25, bars[11].metres)
        assertEquals(0, bars[0].metres)
    }

    @Test
    fun yearlyFillsGapsUpToThisYear() {
        val bars = SwimStats.yearly(listOf(swim("2017-08-02", 500), swim("2019-01-01", 100)), 2021)
        assertEquals(listOf("2017", "2018", "2019", "2020", "2021"), bars.map { it.label })
        assertEquals(listOf(500L, 0L, 100L, 0L, 0L), bars.map { it.metres })
        assertEquals("'17", bars[0].shortLabel)
        assertTrue(SwimStats.yearly(emptyList(), 2026).isEmpty())
    }

    @Test
    fun yearsIncludeCurrentYear() {
        assertEquals(listOf(2017, 2024, 2026), SwimStats.years(listOf(swim("2024-01-01", 1), swim("2017-01-01", 1)), 2026))
    }

    @Test
    fun niceTicks() {
        assertEquals(listOf(0L, 50_000L, 100_000L, 150_000L, 200_000L, 250_000L), SwimStats.niceTicks(209_050))
        assertEquals(listOf(0L, 5_000L, 10_000L, 15_000L, 20_000L, 25_000L), SwimStats.niceTicks(23_450))
        assertEquals(listOf(0L, 500L, 1_000L, 1_500L), SwimStats.niceTicks(1_120))
        assertEquals(listOf(0L, 1_000L), SwimStats.niceTicks(0))
        SwimStats.niceTicks(123_456).let { assertTrue(it.size in 3..6 && it.last() >= 123_456) }
    }

    @Test
    fun axisLabels() {
        assertEquals("1,500", SwimStats.axisLabel(1_500, 1_500))
        assertEquals("50K", SwimStats.axisLabel(50_000, 250_000))
        assertEquals("2.5K", SwimStats.axisLabel(2_500, 10_000))
    }

    @Test
    fun rowsGroupIntoOneSwimPerDay() {
        val rows = listOf(
            Swim(date = "2020-01-02", metres = 1150, lengths = 46, poolMetres = 25),
            Swim(date = "2020-01-01", metres = 500),
            Swim(date = "2020-01-01", metres = 250),
        )
        assertEquals(
            listOf(DaySwim(d("2020-01-02"), 1150, 46, 25), DaySwim(d("2020-01-01"), 750)),
            rows.toDaySwims(),
        )
    }
}
