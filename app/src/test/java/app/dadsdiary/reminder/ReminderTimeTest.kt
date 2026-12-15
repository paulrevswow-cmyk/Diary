package app.dadsdiary.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderTimeTest {
    private val uk = ZoneId.of("Europe/London")
    private fun at(s: String) = ZonedDateTime.of(java.time.LocalDateTime.parse(s), uk)

    @Test
    fun laterTodayOrTomorrow() {
        assertEquals(at("2026-12-15T20:00"), ReminderTime.next(at("2026-12-15T09:30"), LocalTime.of(20, 0)))
        assertEquals(at("2026-12-16T20:00"), ReminderTime.next(at("2026-12-15T20:00"), LocalTime.of(20, 0)))
        assertEquals(at("2026-12-16T20:00"), ReminderTime.next(at("2026-12-15T21:15"), LocalTime.of(20, 0)))
        assertEquals(at("2027-01-01T20:00"), ReminderTime.next(at("2026-12-31T22:00"), LocalTime.of(20, 0)))
    }

    @Test
    fun keepsTheClockTimeWhenTheClocksChange() {
        // The clocks go forward on 29 March 2026: still 8 pm local time, an hour less in between.
        val next = ReminderTime.next(at("2026-03-28T21:00"), LocalTime.of(20, 0))
        assertEquals(at("2026-03-29T20:00"), next)
        assertEquals(1, next.offset.totalSeconds / 3600)
    }

    @Test
    fun text() {
        assertEquals("8:00 pm", ReminderTime.text(LocalTime.of(20, 0)))
        assertEquals("7:30 am", ReminderTime.text(LocalTime.of(7, 30)))
        assertEquals("12:05 pm", ReminderTime.text(LocalTime.of(12, 5)))
    }

    @Test
    fun minutes() {
        assertEquals(1200, ReminderTime.toMinutes(LocalTime.of(20, 0)))
        assertEquals(LocalTime.of(20, 0), ReminderTime.fromMinutes(1200))
        assertEquals(LocalTime.of(23, 59), ReminderTime.fromMinutes(9999))
    }
}
