package app.dadsdiary.golf

import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GolfStatsTest {
    private val here = Place(52.0, -1.0)
    private val near = GolfCourse(id = 1, name = "Near", lat = 52.05, lon = -1.0, par = 72, courseRating = 72.0, slope = 113, myRating = 6)
    private val mid = GolfCourse(id = 2, name = "Mid", lat = 52.2, lon = -1.0, playedBefore = true, myRating = 9)
    private val far = GolfCourse(id = 3, name = "Far", lat = 54.0, lon = -1.0, par = 70)
    private val byHand = GolfCourse(id = 4, name = "By hand")
    private val hidden = GolfCourse(id = 5, name = "Driving range", lat = 52.01, lon = -1.0, hidden = true)
    private val rounds = listOf(
        GolfRound(id = 1, courseId = 1, date = "2026-05-01", score = 95, handicap = 20.0),
        GolfRound(id = 2, courseId = 1, date = "2026-06-01", score = 89, handicap = 18.0),
        GolfRound(id = 3, courseId = 3, date = "2025-08-10", score = 99),
    )
    private val all = GolfStats.summarise(listOf(near, mid, far, byHand, hidden), rounds, here)

    @Test
    fun summaries() {
        val n = all.first { it.course.id == 1L }
        assertEquals(3.5, n.miles!!, 0.1)
        assertEquals(listOf(2L, 1L), n.rounds.map { it.id })
        assertTrue(n.played)
        assertEquals(89, n.bestScore)
        assertEquals(92.0, n.averageScore!!, 0.0)
        assertEquals("2026-06-01", n.lastPlayed)
        assertTrue(all.first { it.course.id == 2L }.played)
        assertNull(all.first { it.course.id == 4L }.miles)
    }

    @Test
    fun bestVerdictUsesTheHandicapOnTheDay() {
        val n = all.first { it.course.id == 1L }
        // 95 off 20 = net 75 (+3); 89 off 18 = net 71 (−1).
        val best = GolfStats.bestVerdict(n, current = 10.0)!!
        assertEquals(-1, best.vsHandicap)
        // A round logged without a handicap uses today's.
        val f = all.first { it.course.id == 3L }
        assertEquals(99 - 15 - 70, GolfStats.bestVerdict(f, current = 15.0)!!.vsHandicap)
        assertNull(GolfStats.bestVerdict(f, current = null))
    }

    @Test
    fun nearbyListIsByDistanceWithHandAddedLast() {
        assertEquals(listOf("Near", "Mid", "By hand"), all.shown(CourseFilter.All).map { it.course.name })
        assertEquals(listOf("By hand"), all.shown(CourseFilter.NotPlayed).map { it.course.name })
        assertEquals(listOf("Driving range"), all.shown(CourseFilter.All, hidden = true).map { it.course.name })
    }

    @Test
    fun nearbyMeansWithinTwentyMiles() {
        val at19 = GolfCourse(id = 7, name = "19 miles", lat = 52.275, lon = -1.0)
        val at21 = GolfCourse(id = 8, name = "21 miles", lat = 52.305, lon = -1.0)
        val list = GolfStats.summarise(listOf(at19, at21), emptyList(), here)
        assertEquals(listOf("19 miles"), list.shown(CourseFilter.All).map { it.course.name })
    }

    @Test
    fun playedListIncludesFarCoursesFavouritesFirst() {
        assertEquals(listOf("Mid", "Near", "Far"), all.shown(CourseFilter.Played).map { it.course.name })
        assertFalse(all.shown(CourseFilter.Played).any { it.course.hidden })
    }

    @Test
    fun inProgressCardsDontCount() {
        val card = GolfRound(id = 9, courseId = 1, date = "2026-07-01", score = 30, handicap = 18.0, holeScores = "5,5,5,5,5,5,,,")
        val s = GolfStats.summarise(listOf(near), rounds + card, here).first { it.course.id == 1L }
        assertEquals(3, s.rounds.size)
        assertEquals(89, s.bestScore)
        assertEquals(92.0, s.averageScore!!, 0.0)
        assertNull(GolfStats.verdict(card, near, 18.0))
        assertEquals("2026-07-01", s.lastPlayed)
    }
}
