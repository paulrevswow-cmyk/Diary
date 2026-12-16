package app.dadsdiary.golf

import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound

/** Hole-by-hole pars and scores, stored as comma-separated numbers with blanks for "not set". */
object Holes {
    const val MAX_STROKES = 15

    /** The pars a hole can have: 2 (short and pitch-and-putt holes) up to 6 (a few very long ones). */
    val PARS = listOf(2, 3, 4, 5, 6)

    fun encode(values: List<Int?>): String = values.joinToString(",") { it?.toString() ?: "" }

    fun decode(text: String?): List<Int?> =
        if (text.isNullOrEmpty()) emptyList() else text.split(',').map { it.trim().toIntOrNull()?.takeIf { n -> n > 0 } }

    /** Sum when every entry is filled in, otherwise null. */
    /**
     * The pars as Dad reads them off a scorecard: nine holes a line, with each line's total when
     * every par on it is known. "Holes 1–9: 4 4 3 5 4 4 3 4 5 (36)".
     */
    fun parLines(pars: List<Int?>): List<String> = pars.chunked(9).mapIndexed { i, nine ->
        val first = i * 9 + 1
        val sum = total(nine)?.let { " ($it)" } ?: ""
        "Holes $first–${first + nine.size - 1}: " + nine.joinToString(" ") { it?.toString() ?: "–" } + sum
    }

    fun total(values: List<Int?>): Int? = if (values.isNotEmpty() && values.all { it != null }) values.sumOf { it!! } else null

    /** Resizes to [holes], keeping what's there. */
    fun resize(values: List<Int?>, holes: Int): List<Int?> = List(holes) { values.getOrNull(it) }

    /** "Hole in one!", "Eagle", "Birdie", "Par", "Bogey", "Double bogey", "Triple bogey", "+4". */
    fun name(strokes: Int, par: Int?): String? {
        if (strokes == 1) return "Hole in one!"
        if (par == null) return null
        return when (val d = strokes - par) {
            in Int.MIN_VALUE..-3 -> "Albatross"
            -2 -> "Eagle"
            -1 -> "Birdie"
            0 -> "Par"
            1 -> "Bogey"
            2 -> "Double bogey"
            3 -> "Triple bogey"
            else -> "+$d"
        }
    }

    /** What + does on a hole: an empty hole starts at its par (or 4), otherwise one more stroke. */
    fun plus(current: Int?, par: Int?): Int = if (current == null) par ?: 4 else (current + 1).coerceAtMost(MAX_STROKES)

    /** What − does: one fewer stroke; below 1 the hole is cleared. An empty hole stays empty. */
    fun minus(current: Int?): Int? = current?.let { if (it <= 1) null else it - 1 }
}

/** How many holes a round on this course has: from the hole pars, else the course, else 18. */
fun GolfCourse.holeCount(): Int = Holes.decode(holePars).size.takeIf { it > 0 } ?: holes?.takeIf { it in 1..36 } ?: 18

val GolfCourse.parList: List<Int?> get() = Holes.decode(holePars)

val GolfRound.scoreList: List<Int?> get() = Holes.decode(holeScores)

val GolfRound.byHole: Boolean get() = holeScores != null

/** A total-only round is always complete; a hole-by-hole one once every hole has a score. */
val GolfRound.isComplete: Boolean get() = holeScores == null || Holes.total(scoreList) != null

/** Running totals for a hole-by-hole card. [vsPar] counts only holes with both a score and a par. */
data class CardTotals(val played: Int, val holes: Int, val strokes: Int, val vsPar: Int?, val out: Int?, val back: Int?) {
    companion object {
        fun of(scores: List<Int?>, pars: List<Int?>): CardTotals {
            val withPar = scores.indices.filter { scores[it] != null && pars.getOrNull(it) != null }
            fun half(r: IntRange) = r.filter { it < scores.size }.map { scores[it] }.takeIf { h -> h.isNotEmpty() && h.all { it != null } }?.sumOf { it!! }
            return CardTotals(
                played = scores.count { it != null },
                holes = scores.size,
                strokes = scores.sumOf { it ?: 0 },
                vsPar = if (withPar.isEmpty()) null else withPar.sumOf { scores[it]!! - pars[it]!! },
                out = if (scores.size == 18) half(0..8) else null,
                back = if (scores.size == 18) half(9..17) else null,
            )
        }

        /** "+5", "−2", "Level". */
        fun vsParText(d: Int): String = when {
            d > 0 -> "+$d"
            d < 0 -> "−${-d}"
            else -> "Level"
        }
    }
}
