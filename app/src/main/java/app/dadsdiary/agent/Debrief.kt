package app.dadsdiary.agent

import app.dadsdiary.data.DayWeather
import app.dadsdiary.data.Photo
import app.dadsdiary.weather.WeatherSearch
import app.dadsdiary.data.PubVisit
import app.dadsdiary.golf.isComplete
import app.dadsdiary.medals.Medal
import app.dadsdiary.medals.Medals
import app.dadsdiary.swim.DaySwim
import app.dadsdiary.swim.SwimJourney
import java.time.LocalDate
import java.time.Month

/** The best round of the year, and where. */
data class BestRound(val score: Int, val course: String, val date: LocalDate)

/** A year in the field, for the end-of-year debrief. */
data class Debrief(
    val year: Int,
    val reports: Int,
    val words: Int,
    /** Most days in a row with a report. */
    val longestRun: Int,
    val swims: Int,
    val metres: Long,
    val bestMonth: Pair<Month, Long>?,
    val longestSwim: DaySwim?,
    val rounds: Int,
    val bestRound: BestRound?,
    val coursesPlayed: Int,
    val pubsStamped: List<PubVisit>,
    /** The best-rated pub stamped this year. */
    val favouritePub: PubVisit?,
    val medals: List<Medal>,
    val photoCount: Int,
    /** Up to six photos, spread through the year. */
    val photos: List<Photo>,
    /** Report days with weather filed, and how many of them were wet. */
    val weatherDays: Int = 0,
    val wetDays: Int = 0,
    val hottest: DayWeather? = null,
    val coldest: DayWeather? = null,
) {
    val isEmpty: Boolean get() = reports == 0 && swims == 0 && rounds == 0 && pubsStamped.isEmpty() && photoCount == 0
    val channels: Long get() = metres / SwimJourney.CHANNEL_METRES

    companion object {
        fun of(year: Int, f: AgentFiles): Debrief {
            fun inYear(date: String) = date.startsWith("$year-")
            val entries = f.entries.filter { inYear(it.date) }
            val days = f.reportDates.filter { it.year == year }
            val swims = f.swims.filter { it.date.year == year }
            val rounds = f.rounds.filter { inYear(it.date) && it.isComplete && it.score > 0 }
            val courses = f.courses.associateBy { it.id }
            val best = rounds.minWithOrNull(compareBy({ it.score }, { it.date }))
            val pubs = f.pubVisits.filter { inYear(it.date) }.sortedBy { it.date }
            val reported = entries.map { it.date }.toSet()
            val weather = f.weather.filter { inYear(it.date) && it.date in reported }
            val photos = f.photos.filter { inYear(it.date) }.sortedWith(compareBy({ it.date }, { it.addedAt }))
            return Debrief(
                year = year,
                reports = entries.size,
                words = entries.sumOf { e -> e.text.split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) } },
                longestRun = longestRun(days),
                swims = swims.size,
                metres = swims.sumOf { it.metres.toLong() },
                bestMonth = swims.groupBy { it.date.month }.mapValues { (_, s) -> s.sumOf { it.metres.toLong() } }
                    .maxByOrNull { it.value }?.toPair(),
                longestSwim = swims.maxWithOrNull(compareBy<DaySwim> { it.metres }.thenByDescending { it.date }),
                rounds = rounds.size,
                bestRound = best?.let { BestRound(it.score, courses[it.courseId]?.name ?: "A course", LocalDate.parse(it.date)) },
                coursesPlayed = rounds.map { it.courseId }.distinct().size,
                pubsStamped = pubs,
                favouritePub = pubs.filter { it.rating != null }.maxWithOrNull(compareBy<PubVisit> { it.rating }.thenByDescending { it.date }),
                medals = Medals.ALL.filter { m -> f.medals[m.id]?.year == year },
                photoCount = photos.size,
                photos = spread(photos, 6),
                weatherDays = weather.size,
                wetDays = weather.count { WeatherSearch.matches(listOf("rain"), it) || WeatherSearch.matches(listOf("snow"), it) },
                hottest = weather.maxWithOrNull(compareBy<DayWeather> { it.highC }.thenBy { it.date }),
                coldest = weather.minWithOrNull(compareBy<DayWeather> { it.lowC }.thenBy { it.date }),
            )
        }

        /** Most days in a row in [sortedDays]. */
        fun longestRun(sortedDays: List<LocalDate>): Int {
            var best = 0
            var run = 0
            var last: LocalDate? = null
            for (d in sortedDays.distinct()) {
                run = if (last != null && d == last.plusDays(1)) run + 1 else 1
                best = maxOf(best, run)
                last = d
            }
            return best
        }

        /** Up to [n] items picked evenly through [list], first and last included. */
        fun <T> spread(list: List<T>, n: Int): List<T> {
            if (list.size <= n) return list
            return (0 until n).map { i -> list[i * (list.size - 1) / (n - 1)] }
        }

        /** The year the debrief opens on: this year in December, otherwise last year. */
        fun defaultYear(today: LocalDate): Int = if (today.monthValue == 12) today.year else today.year - 1

        /** The year whose debrief should be announced today, if any: from New Year's Eve to the end of January. */
        fun announceYear(today: LocalDate): Int? = when {
            today.monthValue == 12 && today.dayOfMonth == 31 -> today.year
            today.monthValue == 1 -> today.year - 1
            else -> null
        }

        /** Years with anything in the files, newest first, always including [default]. */
        fun years(f: AgentFiles, default: Int): List<Int> {
            val years = sortedSetOf(default)
            f.reportDates.forEach { years += it.year }
            f.swims.forEach { years += it.date.year }
            f.rounds.forEach { r -> r.date.take(4).toIntOrNull()?.let { years += it } }
            f.pubVisits.forEach { p -> p.date.take(4).toIntOrNull()?.let { years += it } }
            return years.filter { it <= default }.sortedDescending()
        }
    }
}
