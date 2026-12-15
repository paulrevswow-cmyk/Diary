package app.dadsdiary.today

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val longFormat = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.UK)

/** "Tuesday 15 December 2026" */
fun LocalDate.longText(): String = format(longFormat)

/** "Today", "Yesterday", or null for any other day. */
fun LocalDate.relativeText(today: LocalDate): String? = when (this) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> null
}
