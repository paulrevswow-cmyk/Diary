package app.dadsdiary.today

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DateTextTest {
    private val today = LocalDate.of(2026, 12, 15)

    @Test
    fun longText() {
        assertEquals("Tuesday 15 December 2026", today.longText())
        assertEquals("Wednesday 2 August 2017", LocalDate.of(2017, 8, 2).longText())
    }

    @Test
    fun relativeText() {
        assertEquals("Today", today.relativeText(today))
        assertEquals("Yesterday", today.minusDays(1).relativeText(today))
        assertNull(today.minusDays(2).relativeText(today))
    }
}
