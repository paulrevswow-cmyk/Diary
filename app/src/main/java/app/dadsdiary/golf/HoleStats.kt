package app.dadsdiary.golf

import app.dadsdiary.data.GolfRound
import java.util.Locale

/** How Dad does on one hole of a course, over every round he's scored hole by hole there. */
data class HoleStat(
    /** 1-based, as on the scorecard. */
    val hole: Int,
    val par: Int?,
    /** How many rounds have a score for this hole. */
    val times: Int,
    val average: Double,
    val best: Int,
) {
    /** Average strokes over (+) or under (−) par; null when the par isn't set. */
    val vsPar: Double? get() = par?.let { average - it }
}

data class HoleStats(
    /** Rounds with at least one hole scored. */
    val rounds: Int,
    /** Only holes he has a score for, in hole order. */
    val holes: List<HoleStat>,
    val hardest: HoleStat?,
    val easiest: HoleStat?,
) {
    companion object {
        /**
         * From the hole-by-hole rounds; total-only rounds can't say anything about single holes.
         * Unfinished cards count for the holes they have. Null when there's nothing to show.
         * Hardest and easiest compare holes against their par where every scored hole has one,
         * otherwise by plain average; they're left out when there's no real difference.
         */
        fun of(rounds: List<GolfRound>, pars: List<Int?>): HoleStats? {
            val cards = rounds.filter { it.byHole }.map { it.scoreList }.filter { s -> s.any { it != null } }
            if (cards.isEmpty()) return null
            val size = maxOf(pars.size, cards.maxOf { it.size })
            val holes = (0 until size).mapNotNull { i ->
                val scores = cards.mapNotNull { it.getOrNull(i) }
                if (scores.isEmpty()) null
                else HoleStat(i + 1, pars.getOrNull(i), scores.size, scores.average(), scores.min())
            }
            val usePar = holes.all { it.par != null }
            val key: (HoleStat) -> Double = if (usePar) { h -> h.vsPar!! } else { h -> h.average }
            val hardest = holes.maxByOrNull(key)
            val easiest = holes.minByOrNull(key)
            val differ = hardest != null && easiest != null && key(hardest) - key(easiest) >= 0.5
            return HoleStats(
                rounds = cards.size,
                holes = holes,
                hardest = hardest.takeIf { differ },
                easiest = easiest.takeIf { differ },
            )
        }

        /** "4.5", "4" (whole numbers without the .0). */
        fun number(x: Double): String =
            if (x == Math.rint(x)) x.toLong().toString() else String.format(Locale.UK, "%.1f", x)

        /** "+0.8", "−0.3", "level". */
        fun vsParText(d: Double): String = when {
            kotlin.math.abs(d) < 0.05 -> "level"
            d > 0 -> "+" + number(d)
            else -> "−" + number(-d)
        }

        /** "Hole 7 (par 4): you average 5.8, 1.8 over par". */
        fun describe(h: HoleStat): String {
            val par = h.par?.let { " (par $it)" } ?: ""
            val vs = h.vsPar?.let { d ->
                when {
                    kotlin.math.abs(d) < 0.05 -> ", level with par"
                    d > 0 -> ", ${number(d)} over par"
                    else -> ", ${number(-d)} under par"
                }
            } ?: ""
            return "Hole ${h.hole}$par: you average ${number(h.average)}$vs"
        }
    }
}
