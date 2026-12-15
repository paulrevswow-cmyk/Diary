package app.dadsdiary.golf

import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound

data class CourseSummary(
    val course: GolfCourse,
    /** From where the phone is; null if either place isn't known. */
    val miles: Double?,
    /** Newest first. */
    val rounds: List<GolfRound>,
) {
    val played: Boolean get() = course.playedBefore || rounds.isNotEmpty()
    /** Rounds with a full score; in-progress hole-by-hole cards don't count towards best or average. */
    val completeRounds: List<GolfRound> get() = rounds.filter { it.isComplete }
    val bestScore: Int? get() = completeRounds.minOfOrNull { it.score }
    val averageScore: Double? get() = completeRounds.takeIf { it.isNotEmpty() }?.map { it.score }?.average()
    val lastPlayed: String? get() = rounds.firstOrNull()?.date
}

object GolfStats {
    /** How [round] went, using Dad's handicap on the day (or [current] if it wasn't recorded). */
    fun verdict(round: GolfRound, course: GolfCourse, current: Double?): RoundVerdict? =
        if (!round.isComplete) null else Handicap.verdict(round.score, round.handicap ?: current, course.holes, course.par, course.courseRating, course.slope)

    /** His best round against his handicap on this course. */
    fun bestVerdict(s: CourseSummary, current: Double?): RoundVerdict? =
        s.rounds.mapNotNull { verdict(it, s.course, current) }.minByOrNull { it.vsHandicap }

    fun summarise(courses: List<GolfCourse>, rounds: List<GolfRound>, here: Place?): List<CourseSummary> {
        val byCourse = rounds.sortedWith(compareByDescending<GolfRound> { it.date }.thenByDescending { it.id }).groupBy { it.courseId }
        return courses.map { c ->
            val at = if (c.lat != null && c.lon != null) Place(c.lat, c.lon) else null
            CourseSummary(c, if (here != null && at != null) Geo.miles(here, at) else null, byCourse[c.id].orEmpty())
        }
    }
}

enum class CourseFilter(val label: String) { All("All nearby"), Played("Played"), NotPlayed("Not played") }

/**
 * What the list shows. Nearby lists are by distance; courses with no known location (added by hand)
 * come last. Played courses are listed wherever they are, Dad's favourites first.
 */
fun List<CourseSummary>.shown(filter: CourseFilter, hidden: Boolean = false): List<CourseSummary> {
    val visible = filter { it.course.hidden == hidden }
    fun nearby(s: CourseSummary) = s.miles == null || s.miles <= Geo.SEARCH_MILES
    val byDistance = compareBy<CourseSummary, Double?>(nullsLast()) { it.miles }.thenBy { it.course.name.lowercase() }
    return when (filter) {
        CourseFilter.All -> visible.filter(::nearby).sortedWith(byDistance)
        CourseFilter.NotPlayed -> visible.filter { nearby(it) && !it.played }.sortedWith(byDistance)
        CourseFilter.Played -> visible.filter { it.played }.sortedWith(
            compareByDescending<CourseSummary> { it.course.myRating ?: 0 }.thenByDescending { it.lastPlayed ?: "" }.then(byDistance),
        )
    }
}
