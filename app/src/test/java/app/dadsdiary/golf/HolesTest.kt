package app.dadsdiary.golf

import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HolesTest {
    @Test
    fun encodeAndDecode() {
        val v = listOf(4, null, 5, 3)
        assertEquals("4,,5,3", Holes.encode(v))
        assertEquals(v, Holes.decode("4,,5,3"))
        assertEquals(listOf<Int?>(null, null), Holes.decode(","))
        assertEquals(emptyList<Int?>(), Holes.decode(null))
        assertEquals(listOf(4, null), Holes.decode("4,0"))
    }

    @Test
    fun totalOnlyWhenComplete() {
        assertEquals(12, Holes.total(listOf(4, 3, 5)))
        assertNull(Holes.total(listOf(4, null, 5)))
        assertNull(Holes.total(emptyList()))
    }

    @Test
    fun resizeKeepsWhatsThere() {
        assertEquals(listOf(4, 3, null, null), Holes.resize(listOf(4, 3), 4))
        assertEquals(listOf(4), Holes.resize(listOf(4, 3), 1))
    }

    @Test
    fun plusStartsAtParAndMinusClears() {
        assertEquals(5, Holes.plus(null, 5))
        assertEquals(4, Holes.plus(null, null))
        assertEquals(6, Holes.plus(5, 4))
        assertEquals(Holes.MAX_STROKES, Holes.plus(Holes.MAX_STROKES, 4))
        assertEquals(3, Holes.minus(4))
        assertNull(Holes.minus(1))
        assertNull(Holes.minus(null))
    }

    @Test
    fun parsFromTwoToSix() {
        assertEquals(listOf(2, 3, 4, 5, 6), Holes.PARS)
        assertEquals(2, Holes.plus(null, 2))
        assertEquals("Birdie", Holes.name(5, 6))
        assertEquals("Bogey", Holes.name(3, 2))
    }

    @Test
    fun namesForEachScore() {
        assertEquals("Hole in one!", Holes.name(1, 3))
        assertEquals("Eagle", Holes.name(3, 5))
        assertEquals("Birdie", Holes.name(3, 4))
        assertEquals("Par", Holes.name(4, 4))
        assertEquals("Bogey", Holes.name(5, 4))
        assertEquals("Double bogey", Holes.name(6, 4))
        assertEquals("Triple bogey", Holes.name(7, 4))
        assertEquals("+5", Holes.name(9, 4))
        assertNull(Holes.name(5, null))
    }

    @Test
    fun cardTotals() {
        val pars = List(18) { 4 }
        val scores: List<Int?> = List(9) { 5 } + listOf(4, 4, null) + List(6) { null }
        val t = CardTotals.of(scores, pars)
        assertEquals(11, t.played)
        assertEquals(53, t.strokes)
        assertEquals(9, t.vsPar)
        assertEquals(45, t.out)
        assertNull(t.back)
        assertEquals("+9", CardTotals.vsParText(9))
        assertEquals("−2", CardTotals.vsParText(-2))
        assertEquals("Level", CardTotals.vsParText(0))
        // Holes with no par don't count towards "against par".
        assertNull(CardTotals.of(listOf(5, 4), listOf(null, null)).vsPar)
    }

    @Test
    fun holeCountAndCompleteness() {
        assertEquals(9, GolfCourse(name = "a", holePars = Holes.encode(List(9) { 4 })).holeCount())
        assertEquals(9, GolfCourse(name = "a", holes = 9).holeCount())
        assertEquals(18, GolfCourse(name = "a").holeCount())
        assertTrue(GolfRound(courseId = 1, date = "2026-06-01", score = 90).isComplete)
        assertFalse(GolfRound(courseId = 1, date = "2026-06-01", score = 9, holeScores = "5,4,").isComplete)
        assertTrue(GolfRound(courseId = 1, date = "2026-06-01", score = 12, holeScores = "5,4,3").isComplete)
    }

    @Test
    fun parLinesReadLikeAScorecard() {
        val pars = listOf(4, 4, 3, 5, 4, 4, 3, 4, 5, 4, 3, 4, 5, 4, 4, 3, 5, null)
        assertEquals(
            listOf("Holes 1–9: 4 4 3 5 4 4 3 4 5 (36)", "Holes 10–18: 4 3 4 5 4 4 3 5 –"),
            Holes.parLines(pars),
        )
        assertEquals(listOf("Holes 1–9: 3 3 3 3 3 3 3 3 3 (27)"), Holes.parLines(List(9) { 3 }))
    }
}
