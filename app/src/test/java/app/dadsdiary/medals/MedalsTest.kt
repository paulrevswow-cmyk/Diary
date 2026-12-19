package app.dadsdiary.medals

import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound
import app.dadsdiary.data.PubVisit
import app.dadsdiary.golf.Holes
import app.dadsdiary.swim.DaySwim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MedalsTest {
    private val start = LocalDate.of(2026, 1, 5) // a Monday
    private val today = LocalDate.of(2026, 12, 17)

    @Test
    fun idsAreUnique() {
        assertEquals(Medals.ALL.size, Medals.ALL.map { it.id }.toSet().size)
    }

    @Test
    fun swimmingMarksAndTheDayTheyWereCrossed() {
        // 2 km a day: the Channel (33.8 km) falls on day 17, 100 km on day 50.
        val swims = (0 until 60).map { DaySwim(start.plusDays(it.toLong()), 2000) }
        val e = Medals.earned(MedalFacts(swims = swims, today = today))
        assertEquals(start, e["first_swim"])
        assertEquals(start.plusDays(16), e["channel"])
        assertEquals(start.plusDays(49), e["swim_100k"])
        assertFalse("swim_250k" in e)
        assertEquals(LocalDate.of(2026, 1, 14), e["month_10"]) // the 10th swim of January
    }

    @Test
    fun weeklyGoalRuns() {
        val swims = (0 until 5).map { DaySwim(start.plusWeeks(it.toLong()), 2000) } // five weeks in a row
        assertEquals(start.plusWeeks(3).plusDays(6), Medals.weeklyRunReached(swims, 2000, 4, today))
        assertNull(Medals.weeklyRunReached(swims, 2000, 12, today))
        assertNull(Medals.weeklyRunReached(swims, 3000, 4, today))
        val e = Medals.earned(MedalFacts(swims = swims, weeklyGoal = 2000, today = today))
        assertTrue("goal_4" in e)
    }

    @Test
    fun reportsAndRuns() {
        val days = (0 until 120).map { start.plusDays(it.toLong()) }
        val e = Medals.earned(MedalFacts(reportDates = days, sayings = 30, today = today))
        assertEquals(start.plusDays(99), e["reports_100"])
        assertEquals(start.plusDays(29), e["report_run_30"])
        assertTrue("sayings_25" in e)
        assertNull(e["sayings_25"])
        assertNull(Medals.dailyRunReached(listOf(start, start.plusDays(2)), 2))
    }

    @Test
    fun golfFromHoleScores() {
        val course = GolfCourse(id = 1, name = "Oak", holePars = Holes.encode(listOf(4, 3, 5, 4, 4, 3, 4, 5, 4)))
        val pars = listOf(4, 3, 5, 4, 4, 3, 4, 5, 4)
        val r1 = GolfRound(id = 1, courseId = 1, date = "2026-05-01", score = 40, holeScores = Holes.encode(pars.map { it + 1 }))
        val r2 = GolfRound(id = 2, courseId = 1, date = "2026-06-01", score = 33, holeScores = Holes.encode(listOf(3, 1, 3) + pars.drop(3)))
        val e = Medals.earned(MedalFacts(rounds = listOf(r2, r1), courses = listOf(course), today = today))
        assertEquals(LocalDate.of(2026, 5, 1), e["first_round"])
        assertEquals(LocalDate.of(2026, 6, 1), e["birdie"])
        assertEquals(LocalDate.of(2026, 6, 1), e["eagle"]) // 3 on a par 5
        assertEquals(LocalDate.of(2026, 6, 1), e["ace"])
        assertEquals(LocalDate.of(2026, 6, 1), e["pars_9"])
        assertFalse("courses_5" in e)
    }

    @Test
    fun onlyWhatHappenedSinceTheStartCounts() {
        val start = Medals.START
        assertEquals(LocalDate.of(2026, 11, 25), start)
        val before = start.minusDays(1)
        val course = GolfCourse(id = 1, name = "Oak", holePars = Holes.encode(listOf(4, 3, 5)))
        val e = Medals.earned(
            MedalFacts(
                swims = listOf(DaySwim(before, 40_000), DaySwim(start, 1_000)),
                reportDates = (1L..200L).map { before.minusDays(it) } + start,
                rounds = listOf(GolfRound(id = 1, courseId = 1, date = before.toString(), score = 10, holeScores = Holes.encode(listOf(1, 3, 5)))),
                courses = listOf(course),
                pubVisits = listOf(PubVisit(pubKey = "a", name = "A", date = before.toString())),
                today = LocalDate.of(2026, 12, 19),
                since = start,
            ),
        )
        assertEquals(start, e["first_swim"]) // the swim on the day, not the one before
        assertFalse("channel" in e) // 40 km the day before doesn't count
        assertFalse("reports_100" in e)
        assertFalse("first_round" in e)
        assertFalse("ace" in e)
        assertFalse("pub_1" in e)
    }

    @Test
    fun pubStamps() {
        val visits = (1..10).map { PubVisit(pubKey = "p$it", name = "Pub $it", date = "2026-11-%02d".format(it)) }
        val e = Medals.earned(MedalFacts(pubVisits = visits, pubsInList = 10, today = today))
        assertEquals(LocalDate.of(2026, 11, 1), e["pub_1"])
        assertEquals(LocalDate.of(2026, 11, 10), e["pub_10"])
        assertEquals(LocalDate.of(2026, 11, 10), e["pub_all"])
    }
}
