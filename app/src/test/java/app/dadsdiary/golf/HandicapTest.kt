package app.dadsdiary.golf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HandicapTest {
    @Test
    fun courseHandicapUsesSlopeAndRating() {
        // 18.4 × 130 / 113 + (71.3 − 72) = 20.47 → 20
        assertEquals(20, Handicap.courseHandicap(18.4, 18, 72, 71.3, 130))
        // An average course: just the index, rounded.
        assertEquals(18, Handicap.courseHandicap(18.4, 18, 72, 72.0, 113))
        // .5 rounds up, as the World Handicap System does.
        assertEquals(19, Handicap.courseHandicap(18.5, 18, 72, 72.0, 113))
        assertEquals(13, Handicap.courseHandicap(12.5, null, null, null, null))
    }

    @Test
    fun withoutRatingOrSlopeTheIndexIsUsed() {
        assertEquals(18, Handicap.courseHandicap(18.4, 18, 72, null, 130))
        assertEquals(18, Handicap.courseHandicap(18.4, 18, 72, 71.0, null))
    }

    @Test
    fun nineHoleCoursesUseHalfTheIndex() {
        // 18.4 / 2 × 120 / 113 + (34.5 − 35) = 9.27 → 9
        assertEquals(9, Handicap.courseHandicap(18.4, 9, 35, 34.5, 120))
    }

    @Test
    fun plusHandicapsGiveStrokesBack() {
        assertEquals(-2, Handicap.courseHandicap(-2.0, 18, 72, 72.0, 113))
    }

    @Test
    fun verdictComparesNetScoreWithPar() {
        val better = Handicap.verdict(88, 18.4, 18, 72, 71.3, 130)!!
        assertEquals(20, better.courseHandicap)
        assertEquals(68, better.net)
        assertEquals(-4, better.vsHandicap)
        assertEquals("4 better than your handicap", better.text)
        assertEquals("Right on your handicap", Handicap.verdict(92, 18.4, 18, 72, 71.3, 130)!!.text)
        assertEquals("3 over your handicap", Handicap.verdict(95, 18.4, 18, 72, 71.3, 130)!!.text)
    }

    @Test
    fun noVerdictWithoutParOrHandicap() {
        assertNull(Handicap.verdict(90, 18.4, 18, null, 71.3, 130))
        assertNull(Handicap.verdict(90, null, 18, 72, 71.3, 130))
    }

    @Test
    fun differential() {
        // (90 − 71.3) × 113 / 130 = 16.25 → 16.3
        assertEquals(16.3, Handicap.differential(90, 18, 71.3, 130)!!, 0.0001)
        assertNull(Handicap.differential(45, 9, 34.5, 120))
        assertNull(Handicap.differential(90, 18, null, 130))
    }

    @Test
    fun parseAndFormat() {
        assertEquals(18.4, Handicap.parse(" 18.4 ")!!, 0.0)
        assertEquals(18.4, Handicap.parse("18,4")!!, 0.0)
        assertEquals(-1.2, Handicap.parse("+1.2")!!, 0.0)
        assertEquals(54.0, Handicap.parse("54")!!, 0.0)
        assertNull(Handicap.parse("55"))
        assertNull(Handicap.parse("eighteen"))
        assertNull(Handicap.parse(""))
        assertNull(Handicap.parse("-3"))
        assertEquals("18.4", Handicap.format(18.4))
        assertEquals("+1.2", Handicap.format(-1.2))
        assertEquals("0.0", Handicap.format(0.0))
    }
}
