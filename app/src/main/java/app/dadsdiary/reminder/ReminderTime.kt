package app.dadsdiary.reminder

import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object ReminderTime {
    val DEFAULT: LocalTime = LocalTime.of(20, 0)

    /** The next time the reminder should go off: today if [time] is still to come, otherwise tomorrow. */
    fun next(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
        val today = now.toLocalDate().atTime(time).atZone(now.zone)
        return if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(time).atZone(now.zone)
    }

    /** "8:00 pm", "7:30 am". */
    fun text(time: LocalTime): String = time.format(DateTimeFormatter.ofPattern("h:mm a", Locale.UK)).lowercase(Locale.UK)

    fun toMinutes(time: LocalTime): Int = time.hour * 60 + time.minute
    fun fromMinutes(minutes: Int): LocalTime = minutes.coerceIn(0, 24 * 60 - 1).let { LocalTime.of(it / 60, it % 60) }
}
