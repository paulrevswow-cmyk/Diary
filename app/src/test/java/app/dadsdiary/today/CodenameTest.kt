package app.dadsdiary.today

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CodenameTest {
    @Test
    fun sameDaySameName() {
        val d = LocalDate.of(2026, 12, 19)
        assertEquals(Codename.of(d), Codename.of(LocalDate.parse("2026-12-19")))
        assertTrue(Codename.of(d).startsWith("OPERATION "))
        assertNotEquals(Codename.of(d), Codename.of(d.plusDays(1)))
    }

    @Test
    fun noRepeatsForYears() {
        val start = LocalDate.of(2026, 1, 1)
        // The festive days have their own names, the same every year.
        val names = (0L until 40L * 41L).map { start.plusDays(it) }.filter { app.dadsdiary.ui.Festive.codename(it) == null }.map { Codename.of(it) }
        assertEquals(names.size, names.toSet().size)
        // Neither word sticks around on the next day.
        names.zipWithNext().forEach { (a, b) ->
            val (_, a1, a2) = a.split(" ")
            val (_, b1, b2) = b.split(" ")
            assertNotEquals(a1, b1)
            assertNotEquals(a2, b2)
        }
        // Dates before 1970 work too.
        assertTrue(Codename.of(LocalDate.of(1950, 3, 1)).startsWith("OPERATION "))
    }

    @Test
    fun christmasHasItsOwnNames() {
        assertEquals("OPERATION MISTLETOE", Codename.of(LocalDate.of(2026, 12, 25)))
        assertEquals("OPERATION MISTLETOE", Codename.of(LocalDate.of(2027, 12, 25)))
        assertEquals("OPERATION AULD LANG SYNE", Codename.of(LocalDate.of(2026, 12, 31)))
        assertTrue(app.dadsdiary.ui.Festive.cardDay(LocalDate.of(2026, 12, 24)))
        assertTrue(!app.dadsdiary.ui.Festive.cardDay(LocalDate.of(2026, 12, 27)))
        assertTrue(app.dadsdiary.ui.Festive.snowing(LocalDate.of(2026, 12, 1)))
        assertTrue(!app.dadsdiary.ui.Festive.snowing(LocalDate.of(2027, 1, 1)))
    }
}
