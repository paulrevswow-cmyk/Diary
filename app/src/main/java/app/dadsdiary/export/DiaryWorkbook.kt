package app.dadsdiary.export

import app.dadsdiary.data.BackupFile
import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound
import app.dadsdiary.golf.GolfStats
import app.dadsdiary.golf.Handicap
import app.dadsdiary.golf.Holes
import app.dadsdiary.golf.isComplete
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Lays the app's data out like Dad's original spreadsheet (Diary, Exercise, Ste P Sayings), plus golf. */
object DiaryWorkbook {
    fun sheets(data: BackupFile): List<Sheet> {
        fun day(date: LocalDate) = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)

        // The weather goes in a fourth column, after his own three, when there is any.
        val weather = data.weather.orEmpty().associateBy { it.date }
        val withWeather = weather.isNotEmpty()
        val diary = Sheet(
            name = "Diary",
            rows = listOf(listOf(Cell.Text("Date"), Cell.Text("Day"), Cell.Text("My Diary Entry")) + if (withWeather) listOf(Cell.Text("Weather")) else emptyList()) +
                data.diary.sortedBy { it.date }.map {
                    val d = LocalDate.parse(it.date)
                    val w = weather[it.date]?.let { x ->
                        app.dadsdiary.weather.Weather.line(app.dadsdiary.data.DayWeather(x.date, x.code, x.highC, x.lowC, x.rainMm, 0))
                    }
                    listOf(Cell.Date(d), Cell.Text(day(d)), Cell.Text(it.text)) + if (withWeather) listOf(Cell.Text(w.orEmpty())) else emptyList()
                },
            widths = listOf(12.0, 11.0, 100.0) + if (withWeather) listOf(24.0) else emptyList(),
            wrapColumns = setOf(2),
        )
        val swims = data.swims.sortedBy { it.date }
        val exercise = Sheet(
            name = "Exercise",
            rows = listOf(listOf(Cell.Text("Date"), Cell.Text("Day"), Cell.Text("Distance mtrs"), Cell.Text("Lengths"), Cell.Text("Pool mtrs"))) +
                swims.map {
                    val d = LocalDate.parse(it.date)
                    listOf(
                        Cell.Date(d), Cell.Text(day(d)), Cell.Number(it.metres.toLong()),
                        it.lengths?.let { l -> Cell.Number(l.toLong()) } ?: Cell.Blank,
                        it.poolMetres?.let { p -> Cell.Number(p.toLong()) } ?: Cell.Blank,
                    )
                } +
                // Yearly totals, worked out here so they're always right.
                listOf(emptyList<Cell>()) +
                swims.groupBy { it.date.take(4) }.toSortedMap().map { (year, list) ->
                    listOf(Cell.Blank, Cell.Text("$year total"), Cell.Number(list.sumOf { it.metres.toLong() }))
                } +
                listOf(listOf(Cell.Blank, Cell.Text("TOTAL"), Cell.Number(swims.sumOf { it.metres.toLong() }))),
            widths = listOf(12.0, 11.0, 14.0, 9.0, 10.0),
        )
        val sayings = Sheet(
            name = "Ste P Sayings",
            rows = listOf(listOf(Cell.Text("Ste P sayings"))) + data.sayings.map { listOf(Cell.Text(it.text)) },
            widths = listOf(100.0),
            wrapColumns = setOf(0),
        )
        // The pub passport, once there's a stamp in it.
        val pubs = data.pubs.orEmpty().sortedBy { it.date }.takeIf { it.isNotEmpty() }?.let { visits ->
            Sheet(
                name = "Pub passport",
                rows = listOf(listOf(Cell.Text("First visit"), Cell.Text("Holts pub"), Cell.Text("Pints (out of 5)"), Cell.Text("Verdict"))) +
                    visits.map {
                        listOf(Cell.Date(LocalDate.parse(it.date)), Cell.Text(it.name), num(it.rating), it.note?.let { n -> Cell.Text(n) } ?: Cell.Blank)
                    },
                widths = listOf(12.0, 32.0, 14.0, 50.0),
            )
        }
        return listOf(diary, exercise, sayings) + golf(data.golf) + listOfNotNull(pubs)
    }

    private fun num(n: Number?): Cell = when (n) {
        null -> Cell.Blank
        is Double -> Cell.Decimal(n)
        else -> Cell.Number(n.toLong())
    }

    private fun golf(g: BackupFile.GolfSection?): List<Sheet> {
        if (g == null || (g.courses.isEmpty() && g.rounds.isEmpty())) return emptyList()
        // Plain ids just to tie rounds to courses within this export.
        val courses = g.courses.mapIndexed { i, c ->
            c.ref to GolfCourse(
                id = i + 1L, name = c.name, town = c.town, holes = c.holes, par = c.par, courseRating = c.courseRating,
                slope = c.slope, yards = c.yards, myRating = c.myRating, playedBefore = c.playedBefore, notes = c.notes, hidden = c.hidden,
                holePars = c.holePars?.let(Holes::encode),
            )
        }.toMap()
        val rounds = g.rounds.mapIndexed { i, r ->
            GolfRound(
                id = i + 1L, courseId = courses.getValue(r.course).id, date = r.date, score = r.score, handicap = r.handicap,
                notes = r.notes, holeScores = r.holeScores?.let(Holes::encode),
            )
        }
        val byId = courses.values.associateBy { it.id }

        val roundSheet = Sheet(
            name = "Golf rounds",
            rows = listOf(
                listOf("Date", "Day", "Course", "Score", "Par", "Handicap index", "Course handicap", "Net score", "Against handicap", "Notes", "Hole by hole").map { Cell.Text(it) },
            ) + rounds.sortedBy { it.date }.map { r ->
                val c = byId.getValue(r.courseId)
                val v = GolfStats.verdict(r, c, g.handicap)
                val d = LocalDate.parse(r.date)
                listOf(
                    Cell.Date(d), Cell.Text(d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)), Cell.Text(c.name),
                    num(r.score), num(c.par), (r.handicap ?: g.handicap)?.let { Cell.Text(Handicap.format(it)) } ?: Cell.Blank,
                    num(v?.courseHandicap), num(v?.net),
                    when {
                        !r.isComplete -> Cell.Text("In progress")
                        v != null -> Cell.Text(v.text)
                        else -> Cell.Blank
                    },
                    r.notes?.let { Cell.Text(it) } ?: Cell.Blank,
                    // "5 4 6 – 3": blanks shown as a dash.
                    r.holeScores?.let { h -> Cell.Text(Holes.decode(h).joinToString(" ") { it?.toString() ?: "–" }) } ?: Cell.Blank,
                )
            },
            widths = listOf(12.0, 11.0, 34.0, 8.0, 6.0, 10.0, 10.0, 9.0, 28.0, 40.0, 50.0),
            wrapColumns = setOf(9),
        )
        val summaries = GolfStats.summarise(courses.values.toList(), rounds, null)
            .filter { !it.course.hidden }
            .sortedWith(compareByDescending<app.dadsdiary.golf.CourseSummary> { it.played }.thenBy { it.course.name.lowercase() })
        val courseSheet = Sheet(
            name = "Golf courses",
            rows = listOf(
                listOf("Course", "Town", "Holes", "Par", "Course rating", "Slope", "Yards", "Played", "Rounds", "Best score", "Average score", "My rating /10", "Notes", "Hole pars").map { Cell.Text(it) },
            ) + summaries.map { s ->
                val c = s.course
                listOf(
                    Cell.Text(c.name), c.town?.let { Cell.Text(it) } ?: Cell.Blank, num(c.holes), num(c.par), num(c.courseRating),
                    num(c.slope), num(c.yards), Cell.Text(if (s.played) "Yes" else "No"), num(s.rounds.size.takeIf { it > 0 }),
                    num(s.bestScore), num(s.averageScore?.let { Math.round(it * 10) / 10.0 }), num(c.myRating),
                    c.notes?.let { Cell.Text(it) } ?: Cell.Blank,
                    c.holePars?.let { h -> Cell.Text(Holes.decode(h).joinToString(" ") { it?.toString() ?: "–" }) } ?: Cell.Blank,
                )
            },
            widths = listOf(34.0, 16.0, 7.0, 6.0, 9.0, 7.0, 8.0, 8.0, 8.0, 9.0, 10.0, 10.0, 40.0, 40.0),
            wrapColumns = setOf(12),
        )
        return listOf(roundSheet, courseSheet)
    }
}
