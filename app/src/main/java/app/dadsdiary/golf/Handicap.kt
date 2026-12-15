package app.dadsdiary.golf

import kotlin.math.abs
import kotlin.math.floor

/** How a round went against Dad's handicap. [vsHandicap] < 0 means he beat it. */
data class RoundVerdict(val courseHandicap: Int, val net: Int, val vsHandicap: Int) {
    /** "3 better than your handicap", "Right on your handicap", "2 over your handicap". */
    val text: String
        get() = when {
            vsHandicap < 0 -> "${-vsHandicap} better than your handicap"
            vsHandicap == 0 -> "Right on your handicap"
            else -> "$vsHandicap over your handicap"
        }
}

/**
 * World Handicap System sums, as used by England Golf and the other home unions.
 *
 * Course handicap = index × slope ÷ 113 + (course rating − par), rounded. For a 9-hole course,
 * half the index is used with the course's 9-hole rating and par. With no rating or slope,
 * the index is simply rounded, which is near enough on an average course.
 * Net score = gross − course handicap. Playing to handicap means net = par.
 */
object Handicap {
    const val STANDARD_SLOPE = 113
    const val MAX_INDEX = 54.0

    /** WHS rounds .5 upwards (unlike Kotlin's round(), which rounds to even). */
    fun roundHalfUp(x: Double): Int = floor(x + 0.5 + 1e-9).toInt()

    fun courseHandicap(index: Double, holes: Int?, par: Int?, rating: Double?, slope: Int?): Int {
        val i = if (holes != null && holes <= 9) index / 2 else index
        if (rating == null || slope == null || par == null) return roundHalfUp(i)
        return roundHalfUp(i * slope / STANDARD_SLOPE + (rating - par))
    }

    /** Null when the course's par isn't known (or there's no handicap), as there's nothing to compare with. */
    fun verdict(score: Int, index: Double?, holes: Int?, par: Int?, rating: Double?, slope: Int?): RoundVerdict? {
        if (index == null || par == null) return null
        val ch = courseHandicap(index, holes, par, rating, slope)
        val net = score - ch
        return RoundVerdict(ch, net, net - par)
    }

    /** The WHS score differential for an 18-hole round (without the daily adjustment), to one decimal place. */
    fun differential(score: Int, holes: Int?, rating: Double?, slope: Int?): Double? {
        if (rating == null || slope == null || (holes != null && holes <= 9)) return null
        return Math.round((score - rating) * STANDARD_SLOPE / slope * 10) / 10.0
    }

    /** "18.4", or "+1.2" for a plus handicap (stored as −1.2). */
    fun format(index: Double): String = if (index < 0) "+%.1f".format(abs(index)) else "%.1f".format(index)

    /** Reads what Dad typed: "18.4", "18,4", "+1.2". Null if it isn't a sensible index. */
    fun parse(text: String): Double? {
        val t = text.trim().replace(',', '.')
        if (t.isEmpty()) return null
        val plus = t.startsWith("+")
        val n = t.removePrefix("+").toDoubleOrNull() ?: return null
        if (n.isNaN() || n < 0 || n > MAX_INDEX || (plus && n > 10)) return null
        val rounded = Math.round(n * 10) / 10.0
        return if (plus) -rounded else rounded
    }
}
