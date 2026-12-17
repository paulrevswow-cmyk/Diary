package app.dadsdiary.swim

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToLong

enum class GoalPeriod(val label: String, val each: String) {
    Week("This week", "a week"),
    Month("This month", "a month"),
    Year("This year", "a year"),
}

/** Distance targets in metres; null means no goal for that period. */
data class SwimGoals(val week: Int? = null, val month: Int? = null, val year: Int? = null) {
    fun target(p: GoalPeriod): Int? = when (p) {
        GoalPeriod.Week -> week
        GoalPeriod.Month -> month
        GoalPeriod.Year -> year
    }
    val isEmpty: Boolean get() = week == null && month == null && year == null
}

data class GoalProgress(
    val period: GoalPeriod,
    val target: Long,
    val done: Long,
    /** Where he'd be by the end of today if he spread the target evenly over the period. */
    val pace: Long,
) {
    val met: Boolean get() = done >= target
    val toGo: Long get() = (target - done).coerceAtLeast(0)
    val fraction: Float get() = if (target <= 0) 1f else (done.toFloat() / target).coerceIn(0f, 1f)

    /** "Goal met", "500 m to go · on track", or "500 m to go · about 300 m behind". */
    fun status(): String {
        if (met) return "Goal met"
        val behind = SwimGoalMaths.roundTo(pace - done, 50)
        val paceText = if (behind < 50) "on track" else "about ${"%,d".format(behind)} m behind"
        return "${"%,d".format(toGo)} m to go · $paceText"
    }
}

object SwimGoalMaths {
    fun progress(goals: SwimGoals, totals: SwimTotals, today: LocalDate): List<GoalProgress> =
        GoalPeriod.entries.mapNotNull { p ->
            val target = goals.target(p)?.toLong() ?: return@mapNotNull null
            val done = when (p) {
                GoalPeriod.Week -> totals.week
                GoalPeriod.Month -> totals.month
                GoalPeriod.Year -> totals.year
            }
            val (elapsed, days) = when (p) {
                GoalPeriod.Week -> today.dayOfWeek.value to 7
                GoalPeriod.Month -> today.dayOfMonth to today.lengthOfMonth()
                GoalPeriod.Year -> today.dayOfYear to today.lengthOfYear()
            }
            GoalProgress(p, target, done, (target * elapsed.toDouble() / days).roundToLong())
        }

    /**
     * Weeks in a row (Monday to Sunday) he has met the weekly goal: this week counts once it's met,
     * otherwise counting starts from last week, so an unfinished week doesn't break the run.
     */
    fun weekStreak(swims: List<DaySwim>, weekly: Int?, today: LocalDate): Int {
        if (weekly == null || weekly <= 0 || swims.isEmpty()) return 0
        val byWeek = swims.groupBy { monday(it.date) }.mapValues { (_, l) -> l.sumOf { it.metres.toLong() } }
        val thisWeek = monday(today)
        var streak = if ((byWeek[thisWeek] ?: 0) >= weekly) 1 else 0
        var week = thisWeek.minusWeeks(1)
        val earliest = byWeek.keys.min()
        while (!week.isBefore(earliest) && (byWeek[week] ?: 0) >= weekly) {
            streak++
            week = week.minusWeeks(1)
        }
        return streak
    }

    /**
     * What he's been doing lately, to help pick a goal: the average of the last 12 full weeks,
     * the last 12 full months, and last year's total. Null when there's nothing to go on.
     */
    fun lately(swims: List<DaySwim>, p: GoalPeriod, today: LocalDate): Long? {
        fun sum(from: LocalDate, toExclusive: LocalDate) =
            swims.filter { !it.date.isBefore(from) && it.date.isBefore(toExclusive) }.sumOf { it.metres.toLong() }
        val total = when (p) {
            GoalPeriod.Week -> monday(today).let { sum(it.minusWeeks(12), it) / 12 }
            GoalPeriod.Month -> today.withDayOfMonth(1).let { sum(it.minusMonths(12), it) / 12 }
            GoalPeriod.Year -> today.withDayOfYear(1).let { sum(it.minusYears(1), it) }
        }
        return roundTo(total, if (p == GoalPeriod.Year) 1_000 else 50).takeIf { it > 0 }
    }

    /** "2,000" or "2000" or "2,000 m" → 2000; blank → null (no goal); anything else → -1. */
    fun parse(text: String): Int? {
        val digits = text.trim().removeSuffix("m").trim().replace(",", "").replace(" ", "")
        if (digits.isEmpty()) return null
        val n = digits.toIntOrNull() ?: return -1
        return if (n in 1..10_000_000) n else -1
    }

    fun roundTo(x: Long, step: Int): Long = if (x <= 0) 0 else ((x + step / 2) / step) * step

    private fun monday(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}
