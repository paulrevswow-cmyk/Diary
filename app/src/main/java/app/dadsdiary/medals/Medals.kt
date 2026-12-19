package app.dadsdiary.medals

import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound
import app.dadsdiary.data.PubVisit
import app.dadsdiary.golf.parList
import app.dadsdiary.golf.scoreList
import app.dadsdiary.swim.DaySwim
import app.dadsdiary.swim.SwimJourney
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

enum class MedalGroup(val label: String) {
    Swimming("Swimming"),
    Files("Reports and sayings"),
    Golf("Golf"),
    Pubs("Holts pubs"),
}

/** A commendation: [how] says what earns it, shown before it's earned. */
data class Medal(val id: String, val name: String, val group: MedalGroup, val how: String)

/** Everything the medals are worked out from. */
data class MedalFacts(
    val swims: List<DaySwim> = emptyList(),
    val reportDates: List<LocalDate> = emptyList(),
    val rounds: List<GolfRound> = emptyList(),
    val courses: List<GolfCourse> = emptyList(),
    val pubVisits: List<PubVisit> = emptyList(),
    /** How many Holts pubs there are, for "every pub". */
    val pubsInList: Int = 0,
    val sayings: Int = 0,
    val weeklyGoal: Int? = null,
    val today: LocalDate = LocalDate.now(),
    /** Only what happened on or after this day counts (null: everything). [sayings] is already counted from it. */
    val since: LocalDate? = null,
)

/**
 * Spy-style awards for milestones, all worked out from what's already in the app, so nothing new
 * is stored except which ones he's already been told about. Each comes with the date it was
 * earned where that can be worked out (null otherwise).
 */
object Medals {
    /** Medals count from this day on: swims, reports, rounds and pubs before it don't count. */
    val START: LocalDate = LocalDate.of(2026, 11, 25)

    val ALL = listOf(
        Medal("first_swim", "Licence to Swim", MedalGroup.Swimming, "Log your first swim"),
        Medal("channel", "Channel Crossing", MedalGroup.Swimming, "Swim the width of the English Channel, 33.8 km, in all"),
        Medal("swim_100k", "Agent of the Deep", MedalGroup.Swimming, "Swim 100 km in all"),
        Medal("swim_250k", "From Russia with Lengths", MedalGroup.Swimming, "Swim 250 km in all"),
        Medal("swim_500k", "Deep Cover", MedalGroup.Swimming, "Swim 500 km in all"),
        Medal("swim_1000k", "Diamonds Are Forever", MedalGroup.Swimming, "Swim 1,000 km in all"),
        Medal("month_10", "Double-O Ten", MedalGroup.Swimming, "Swim 10 times in one month"),
        Medal("goal_4", "Mission Consistent", MedalGroup.Swimming, "Meet your weekly swim goal 4 weeks running"),
        Medal("goal_12", "Iron Routine", MedalGroup.Swimming, "Meet your weekly swim goal 12 weeks running"),
        Medal("isle_of_man", "Manx Landing", MedalGroup.Swimming, "Swim 200 km, as far as the Isle of Man"),
        Medal("irish_sea", "Round the Irish Sea", MedalGroup.Swimming, "Swim 795 km, all the way round the Irish Sea"),
        Medal("reports_100", "Field Agent", MedalGroup.Files, "File 100 reports"),
        Medal("reports_365", "A Year in the Field", MedalGroup.Files, "File 365 reports"),
        Medal("reports_1000", "Station Chief", MedalGroup.Files, "File 1,000 reports"),
        Medal("report_run_30", "Never Off Duty", MedalGroup.Files, "File a report every day for 30 days"),
        Medal("sayings_25", "Keeper of the Sayings", MedalGroup.Files, "Add 25 sayings to the Ste P dossier"),
        Medal("first_round", "On the Links", MedalGroup.Golf, "Log a round of golf"),
        Medal("pars_9", "Par Excellence", MedalGroup.Golf, "Score par or better on 9 holes in one round"),
        Medal("birdie", "Birdie Watcher", MedalGroup.Golf, "Score a birdie: one under par on a hole"),
        Medal("eagle", "Eagle Eye", MedalGroup.Golf, "Score an eagle: two under par on a hole"),
        Medal("ace", "The Man with the Golden Tee", MedalGroup.Golf, "Score a hole in one"),
        Medal("courses_5", "Course Collector", MedalGroup.Golf, "Play 5 different courses"),
        Medal("pub_1", "Safe House", MedalGroup.Pubs, "Stamp your first Holts pub in the passport"),
        Medal("pub_10", "The Regular", MedalGroup.Pubs, "Stamp 10 Holts pubs"),
        Medal("pub_25", "Holts Inspector", MedalGroup.Pubs, "Stamp 25 Holts pubs"),
        Medal("pub_all", "The Full Set", MedalGroup.Pubs, "Stamp every Holts pub"),
    )

    /**
     * The medals earned, by id, with the day each was earned. A medal that's earned but whose day
     * can't be worked out (the sayings one) maps to null.
     */
    fun earned(f: MedalFacts): Map<String, LocalDate?> {
        val out = linkedMapOf<String, LocalDate?>()
        fun award(id: String, date: LocalDate?) { out[id] = date }

        // Swimming: running total, and the day it crossed each mark.
        val since = f.since
        val swims = f.swims.filter { since == null || !it.date.isBefore(since) }.sortedBy { it.date }
        swims.firstOrNull()?.let { award("first_swim", it.date) }
        fun swumBy(metres: Long): LocalDate? {
            var sum = 0L
            for (s in swims) { sum += s.metres; if (sum >= metres) return s.date }
            return null
        }
        swumBy(SwimJourney.CHANNEL_METRES)?.let { award("channel", it) }
        swumBy(100_000)?.let { award("swim_100k", it) }
        swumBy(250_000)?.let { award("swim_250k", it) }
        swumBy(500_000)?.let { award("swim_500k", it) }
        swumBy(1_000_000)?.let { award("swim_1000k", it) }
        swumBy(SwimJourney.STOPS.first { it.name.startsWith("Douglas") }.km * 1000L)?.let { award("isle_of_man", it) }
        swumBy(SwimJourney.LAP_KM * 1000L)?.let { award("irish_sea", it) }
        swims.groupBy { YearMonth.from(it.date) }.toSortedMap().values.firstOrNull { it.size >= 10 }
            ?.let { award("month_10", it.sortedBy { s -> s.date }[9].date) }
        f.weeklyGoal?.takeIf { it > 0 }?.let { goal ->
            weeklyRunReached(swims, goal, 4, f.today)?.let { award("goal_4", it) }
            weeklyRunReached(swims, goal, 12, f.today)?.let { award("goal_12", it) }
        }

        // Reports.
        val days = f.reportDates.filter { since == null || !it.isBefore(since) }.distinct().sorted()
        days.getOrNull(99)?.let { award("reports_100", it) }
        days.getOrNull(364)?.let { award("reports_365", it) }
        days.getOrNull(999)?.let { award("reports_1000", it) }
        dailyRunReached(days, 30)?.let { award("report_run_30", it) }
        if (f.sayings >= 25) award("sayings_25", null)

        // Golf.
        val sinceText = since?.toString()
        val rounds = f.rounds.filter { sinceText == null || it.date >= sinceText }.sortedWith(compareBy({ it.date }, { it.id }))
        rounds.firstOrNull()?.let { award("first_round", LocalDate.parse(it.date)) }
        val pars = f.courses.associate { it.id to it.parList }
        fun firstRound(test: (scores: List<Int?>, pars: List<Int?>) -> Boolean): LocalDate? =
            rounds.firstOrNull { r -> r.holeScores != null && test(r.scoreList, pars[r.courseId].orEmpty()) }?.let { LocalDate.parse(it.date) }
        fun holes(s: List<Int?>, p: List<Int?>) = s.indices.mapNotNull { i -> s[i]?.let { score -> p.getOrNull(i)?.let { par -> score to par } } }
        firstRound { s, p -> holes(s, p).count { (score, par) -> score <= par } >= 9 }?.let { award("pars_9", it) }
        firstRound { s, p -> holes(s, p).any { (score, par) -> score <= par - 1 } }?.let { award("birdie", it) }
        firstRound { s, p -> holes(s, p).any { (score, par) -> score <= par - 2 } }?.let { award("eagle", it) }
        firstRound { s, _ -> s.any { it == 1 } }?.let { award("ace", it) }
        val seen = mutableSetOf<Long>()
        rounds.firstOrNull { seen.add(it.courseId); seen.size >= 5 }?.let { award("courses_5", LocalDate.parse(it.date)) }

        // Pubs.
        val visits = f.pubVisits.filter { sinceText == null || it.date >= sinceText }.sortedBy { it.date }.map { LocalDate.parse(it.date) }
        visits.getOrNull(0)?.let { award("pub_1", it) }
        visits.getOrNull(9)?.let { award("pub_10", it) }
        visits.getOrNull(24)?.let { award("pub_25", it) }
        if (f.pubsInList > 0) visits.getOrNull(f.pubsInList - 1)?.let { award("pub_all", it) }

        return out
    }

    /** The Sunday ending the first run of [weeks] weeks in a row at or over [goal] (today, if this week completes it). */
    fun weeklyRunReached(swims: List<DaySwim>, goal: Int, weeks: Int, today: LocalDate): LocalDate? {
        if (swims.isEmpty()) return null
        val byWeek = swims.groupBy { monday(it.date) }.mapValues { (_, l) -> l.sumOf { it.metres.toLong() } }
        var week = byWeek.keys.min()
        val last = monday(today)
        var run = 0
        while (!week.isAfter(last)) {
            if ((byWeek[week] ?: 0) >= goal) {
                run++
                if (run >= weeks) return if (week == last) today else week.plusDays(6)
            } else if (week != last) {
                run = 0
            }
            week = week.plusWeeks(1)
        }
        return null
    }

    /** The day a run of [n] days in a row first reached [n]. */
    fun dailyRunReached(sortedDays: List<LocalDate>, n: Int): LocalDate? {
        var run = 0
        var prev: LocalDate? = null
        for (d in sortedDays) {
            run = if (prev != null && d == prev.plusDays(1)) run + 1 else 1
            if (run >= n) return d
            prev = d
        }
        return null
    }

    private fun monday(d: LocalDate) = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}
