package app.dadsdiary.swim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SwimGoalsTest {
    // Thursday 17 December 2026: day 4 of the week, day 17 of 31, day 351 of 365.
    private val today = LocalDate.of(2026, 12, 17)
    private fun swim(d: LocalDate, m: Int) = DaySwim(d, m)
    private fun totals(week: Long, month: Long = 0, year: Long = 0) = SwimTotals(week, month, year, year, 0, 0)

    @Test
    fun progressAndPace() {
        val p = SwimGoalMaths.progress(SwimGoals(week = 2000), totals(week = 500), today).single()
        assertEquals(GoalPeriod.Week, p.period)
        assertEquals(1143, p.pace) // 2000 × 4/7
        assertEquals(1500, p.toGo)
        assertEquals(0.25f, p.fraction, 0.001f)
        assertFalse(p.met)
        assertEquals("1,500 m to go · about 650 m behind", p.status())
    }

    @Test
    fun onTrackAndMet() {
        assertEquals("500 m to go · on track", SwimGoalMaths.progress(SwimGoals(week = 2000), totals(week = 1500), today).single().status())
        val met = SwimGoalMaths.progress(SwimGoals(week = 2000), totals(week = 2500), today).single()
        assertTrue(met.met)
        assertEquals(1f, met.fraction, 0f)
        assertEquals("Goal met", met.status())
    }

    @Test
    fun onlyTheGoalsThatAreSet() {
        val list = SwimGoalMaths.progress(SwimGoals(month = 8000, year = 100_000), totals(0, 4000, 90_000), today)
        assertEquals(listOf(GoalPeriod.Month, GoalPeriod.Year), list.map { it.period })
        assertTrue(SwimGoalMaths.progress(SwimGoals(), totals(0), today).isEmpty())
    }

    @Test
    fun streakCountsFullWeeksAndThisWeekOnceMet() {
        val mon = LocalDate.of(2026, 12, 14)
        val swims = listOf(
            swim(mon.minusWeeks(1), 2000), // last week: met
            swim(mon.minusWeeks(2), 1200), swim(mon.minusWeeks(2).plusDays(2), 900), // met over two swims
            swim(mon.minusWeeks(3), 500), // missed: the run stops here
            swim(mon.minusWeeks(4), 3000),
        )
        assertEquals(2, SwimGoalMaths.weekStreak(swims, 2000, today))
        assertEquals(3, SwimGoalMaths.weekStreak(swims + swim(today, 2000), 2000, today))
        assertEquals(0, SwimGoalMaths.weekStreak(swims, null, today))
    }

    @Test
    fun latelyHelpsPickAGoal() {
        val mon = LocalDate.of(2026, 12, 14)
        val swims = (1..12).map { swim(mon.minusWeeks(it.toLong()), 1900) } + swim(today, 5000)
        assertEquals(1900L, SwimGoalMaths.lately(swims, GoalPeriod.Week, today))
        assertNull(SwimGoalMaths.lately(emptyList(), GoalPeriod.Year, today))
    }

    @Test
    fun parsing() {
        assertEquals(2000, SwimGoalMaths.parse("2,000"))
        assertEquals(2000, SwimGoalMaths.parse(" 2000 m "))
        assertNull(SwimGoalMaths.parse(""))
        assertEquals(-1, SwimGoalMaths.parse("0"))
        assertEquals(-1, SwimGoalMaths.parse("lots"))
    }
}
