package app.dadsdiary.swim

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.pow

data class SwimTotals(
    val week: Long,
    val month: Long,
    val year: Long,
    val allTime: Long,
    val swimsThisYear: Int,
    val swimsAllTime: Int,
)

/** One bar of the chart. */
data class ChartBar(val label: String, val shortLabel: String, val fullLabel: String, val metres: Long, val swims: Int)

object SwimStats {
    /** Totals for this week (Monday to today), this month, this year and all time. */
    fun totals(swims: List<DaySwim>, today: LocalDate): SwimTotals {
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        fun sumFrom(start: LocalDate) = swims.filter { it.date in start..today }.sumOf { it.metres.toLong() }
        val yearStart = today.withDayOfYear(1)
        return SwimTotals(
            week = sumFrom(weekStart),
            month = sumFrom(today.withDayOfMonth(1)),
            year = sumFrom(yearStart),
            allTime = swims.sumOf { it.metres.toLong() },
            swimsThisYear = swims.count { it.date in yearStart..today },
            swimsAllTime = swims.size,
        )
    }

    private val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    /** Twelve bars, January to December of [year]. */
    fun monthly(swims: List<DaySwim>, year: Int): List<ChartBar> {
        val inYear = swims.filter { it.date.year == year }.groupBy { it.date.monthValue }
        return (1..12).map { m ->
            val list = inYear[m].orEmpty()
            ChartBar(months[m - 1].take(3), months[m - 1].take(1), "${months[m - 1]} $year", list.sumOf { it.metres.toLong() }, list.size)
        }
    }

    /** One bar per year from the first swim's year to [lastYear], including years with no swims. */
    fun yearly(swims: List<DaySwim>, lastYear: Int): List<ChartBar> {
        if (swims.isEmpty()) return emptyList()
        val byYear = swims.groupBy { it.date.year }
        val first = minOf(byYear.keys.min(), lastYear)
        return (first..lastYear).map { y ->
            val list = byYear[y].orEmpty()
            ChartBar(y.toString(), "'" + (y % 100).toString().padStart(2, '0'), y.toString(), list.sumOf { it.metres.toLong() }, list.size)
        }
    }

    /** Years that have swims, plus the current year, newest last. */
    fun years(swims: List<DaySwim>, currentYear: Int): List<Int> =
        (swims.map { it.date.year } + currentYear).distinct().sorted()

    /** Clean gridline values from 0 up to at least [max]: the smallest step of 1, 2 or 5 × 10ⁿ that needs at most 5 steps. */
    fun niceTicks(max: Long): List<Long> {
        if (max <= 0) return listOf(0, 1_000)
        val mag = 10.0.pow(kotlin.math.floor(kotlin.math.log10(max / 5.0).coerceAtLeast(0.0))).toLong()
        val step = listOf(1L, 2L, 5L, 10L, 20L, 50L).map { it * mag }.first { (max + it - 1) / it <= 5 }
        val top = ((max + step - 1) / step) * step
        return (0..top step step).toList()
    }

    /** Axis label: in full under 10,000, compact above ("20K"). */
    fun axisLabel(value: Long, maxTick: Long): String = when {
        maxTick < 10_000 -> "%,d".format(value)
        value % 1_000 == 0L -> "${value / 1_000}K"
        else -> "%.1fK".format(value / 1_000.0)
    }
}
