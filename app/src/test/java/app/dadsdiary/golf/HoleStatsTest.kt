package app.dadsdiary.golf

import app.dadsdiary.data.GolfRound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HoleStatsTest {
    private fun card(id: Long, vararg s: Int?) =
        GolfRound(id = id, courseId = 1, date = "2026-06-0$id", score = s.sumOf { it ?: 0 }, holeScores = Holes.encode(s.toList()))
    private val pars = listOf(4, 3, 5)

    @Test
    fun averagesBestAndVsParForEachHole() {
        val stats = HoleStats.of(listOf(card(1, 5, 3, 7), card(2, 6, 4, 5)), pars)!!
        assertEquals(2, stats.rounds)
        val h1 = stats.holes[0]
        assertEquals(1, h1.hole); assertEquals(5.5, h1.average, 0.0); assertEquals(5, h1.best); assertEquals(1.5, h1.vsPar!!, 0.0)
        assertEquals(0.5, stats.holes[1].vsPar!!, 0.0)
        assertEquals(1, stats.hardest!!.hole) // +1.5
        assertEquals(2, stats.easiest!!.hole) // +0.5 (hole 3 is +1.0)
    }

    @Test
    fun unfinishedCardsCountForTheHolesTheyHave() {
        val stats = HoleStats.of(listOf(card(1, 5, 3, 7), card(2, 4, null, null)), pars)!!
        assertEquals(2, stats.holes[0].times)
        assertEquals(1, stats.holes[1].times)
        assertEquals(4.5, stats.holes[0].average, 0.0)
    }

    @Test
    fun totalOnlyRoundsAndEmptyCardsGiveNothing() {
        val total = GolfRound(id = 3, courseId = 1, date = "2026-06-03", score = 90)
        assertNull(HoleStats.of(listOf(total), pars))
        assertNull(HoleStats.of(listOf(card(1, null, null, null)), pars))
    }

    @Test
    fun withoutParsHardestIsTheHighestAverage() {
        val stats = HoleStats.of(listOf(card(1, 5, 3, 7)), emptyList())!!
        assertNull(stats.holes[0].vsPar)
        assertEquals(3, stats.hardest!!.hole)
        assertEquals(2, stats.easiest!!.hole)
    }

    @Test
    fun noHardestOrEasiestWhenEveryHoleIsMuchTheSame() {
        val stats = HoleStats.of(listOf(card(1, 5, 4, 6)), pars)!! // +1, +1, +1
        assertNull(stats.hardest)
        assertNull(stats.easiest)
    }

    @Test
    fun wording() {
        assertEquals("4", HoleStats.number(4.0))
        assertEquals("4.5", HoleStats.number(4.5))
        assertEquals("+0.8", HoleStats.vsParText(0.8))
        assertEquals("−0.3", HoleStats.vsParText(-0.3))
        assertEquals("level", HoleStats.vsParText(0.0))
        assertEquals("Hole 7 (par 4): you average 5.8, 1.8 over par", HoleStats.describe(HoleStat(7, 4, 5, 5.8, 4)))
        assertEquals("Hole 2: you average 3", HoleStats.describe(HoleStat(2, null, 1, 3.0, 3)))
    }
}
