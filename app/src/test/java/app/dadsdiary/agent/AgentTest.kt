package app.dadsdiary.agent

import app.dadsdiary.data.DiaryEntry
import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound
import app.dadsdiary.data.Photo
import app.dadsdiary.data.PubVisit
import app.dadsdiary.swim.DaySwim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.dadsdiary.today.longText
import java.time.LocalDate
import java.time.Month
import kotlin.random.Random

class AgentTest {
    private fun entry(date: String, text: String) = DiaryEntry(date = date, text = text, createdAt = 0, updatedAt = 0)

    private val start = LocalDate.of(2025, 11, 20)

    /** Forty days of reports from 20 November 2025, a swim every other day, two rounds, three pubs, two photos. */
    private val files = AgentFiles(
        entries = (0 until 40).map { i ->
            entry(start.plusDays(i.toLong()).toString(), "Morning swim at the baths number $i / Fish and chips with the lads on day $i / Rain")
        },
        swims = (0 until 40 step 2).map { DaySwim(start.plusDays(it.toLong()), 1000 + it * 10) },
        rounds = listOf(
            GolfRound(id = 1, courseId = 7, date = "2025-12-05", score = 92),
            GolfRound(id = 2, courseId = 7, date = "2026-01-03", score = 88),
        ),
        courses = listOf(GolfCourse(id = 7, name = "Heaton Park")),
        pubVisits = listOf(
            PubVisit(pubKey = "a", name = "The Ape & Apple", date = "2025-12-01", rating = 4),
            PubVisit(pubKey = "b", name = "The Rain Bar", date = "2025-12-20", rating = 5),
            PubVisit(pubKey = "c", name = "The Lamb", date = "2026-01-02"),
        ),
        photos = listOf(Photo(date = "2025-12-25", file = "x.jpg", addedAt = 1), Photo(date = "2026-01-01", file = "y.jpg", addedAt = 2)),
        medals = mapOf("first_swim" to LocalDate.of(2025, 11, 20), "channel" to LocalDate.of(2026, 1, 2)),
    )

    @Test
    fun ranksAndClearance() {
        assertEquals("Cadet", AgentId.rank(0))
        assertEquals("Field Agent", AgentId.rank(50))
        assertEquals("Double-O Agent", AgentId.rank(999))
        assertEquals("Head of Section", AgentId.rank(1000))
        assertEquals("Restricted", AgentId.clearance(2))
        assertEquals("Eyes Only", AgentId.clearance(26))
    }

    @Test
    fun idCardFigures() {
        val f = AgentId.facts(files)
        assertEquals(40, f.reports)
        assertEquals(2, f.rounds)
        assertEquals(3, f.pubs)
        assertEquals(2, f.medals)
        assertEquals(2025, f.since)
        assertEquals(files.swims.sumOf { it.metres } / 1000.0, f.km, 0.0001)
    }

    @Test
    fun codenamesAreNeverFestiveAndTheStripIsFixedLength() {
        val r = Random(1)
        repeat(200) {
            val c = AgentId.newCodename(r)
            assertFalse(c.startsWith("OPERATION"))
            assertEquals(2, c.split(' ').size)
        }
        val line = AgentId.machineLine("007", "VELVET KIPPER")
        assertEquals(30, line.length)
        assertEquals("<<007<<VELVET<KIPPER<<<<<<<<<<", line)
    }

    @Test
    fun debriefCountsOnlyTheYear() {
        val d = Debrief.of(2025, files)
        assertEquals(40, d.reports) // 20 Nov to 29 Dec
        assertEquals(40, d.longestRun)
        assertEquals(1, d.rounds)
        assertEquals(92, d.bestRound?.score)
        assertEquals("Heaton Park", d.bestRound?.course)
        assertEquals(listOf("The Ape & Apple", "The Rain Bar"), d.pubsStamped.map { it.name })
        assertEquals("The Rain Bar", d.favouritePub?.name)
        assertEquals(listOf("first_swim"), d.medals.map { it.id })
        assertEquals(1, d.photoCount)
        assertFalse(d.isEmpty)
        assertTrue(d.words > 0)
        assertNotNull(d.bestMonth)

        val next = Debrief.of(2026, files)
        assertEquals(88, next.bestRound?.score)
        assertEquals(listOf("channel"), next.medals.map { it.id })
        assertTrue(Debrief.of(2019, files).isEmpty)
    }

    @Test
    fun debriefHelpers() {
        val d = LocalDate.of(2026, 3, 1)
        assertEquals(3, Debrief.longestRun(listOf(d, d.plusDays(1), d.plusDays(2), d.plusDays(5), d.plusDays(6))))
        assertEquals(0, Debrief.longestRun(emptyList()))
        assertEquals(listOf(0, 3, 6, 9), Debrief.spread((0..9).toList(), 4))
        assertEquals(listOf(1, 2), Debrief.spread(listOf(1, 2), 6))
        assertEquals(2026, Debrief.defaultYear(LocalDate.of(2026, 12, 20)))
        assertEquals(2025, Debrief.defaultYear(LocalDate.of(2026, 6, 1)))
        assertEquals(2026, Debrief.announceYear(LocalDate.of(2026, 12, 31)))
        assertEquals(2026, Debrief.announceYear(LocalDate.of(2027, 1, 20)))
        assertNull(Debrief.announceYear(LocalDate.of(2026, 12, 30)))
        assertNull(Debrief.announceYear(LocalDate.of(2027, 2, 1)))
        assertEquals(listOf(2026, 2025), Debrief.years(files, 2026))
        assertEquals("A, B and C", listed(listOf("A", "B", "C"), 5))
        assertEquals("A, B and 2 more", listed(listOf("A", "B", "C", "D"), 2))
        assertEquals(Month.DECEMBER, Debrief.of(2025, files).bestMonth?.first)
    }

    @Test
    fun quizIsTheSameAllWeekAndAnswersAreRight() {
        val tuesday = LocalDate.of(2026, 1, 20)
        val q1 = QuizMaker.make(files, tuesday)!!
        val q2 = QuizMaker.make(files, tuesday.plusDays(4))!!
        assertEquals(q1, q2)
        assertEquals(QuizMaker.QUESTIONS, q1.size)
        q1.forEach { q ->
            assertTrue(q.choices.size >= 2)
            assertEquals(q.choices.size, q.choices.toSet().size)
            assertTrue(q.answer in q.choices.indices)
        }
        // A swim, golf and pub question all come up when there's something to ask.
        assertTrue(q1.any { it.prompt.startsWith("How far did you swim") })
        assertTrue(q1.any { it.prompt.startsWith("What did you score at Heaton Park") })
        assertTrue(q1.any { it.prompt.startsWith("Which Holts pub") })
        val swim = q1.first { it.prompt.startsWith("How far") }
        val day = files.swims.first { swim.prompt.endsWith(it.date.longText() + "?") }
        assertEquals("${java.text.NumberFormat.getIntegerInstance(java.util.Locale.UK).format(day.metres)} metres", swim.choices[swim.answer])
        // Another week, another quiz.
        assertTrue(QuizMaker.make(files, tuesday.plusWeeks(1)) != q1)
    }

    @Test
    fun noQuizFromThinFiles() {
        assertNull(QuizMaker.make(AgentFiles(entries = listOf(entry("2026-01-01", "Short day at the office, nothing much"))), LocalDate.of(2026, 2, 1)))
        assertNull(QuizMaker.make(AgentFiles(), LocalDate.of(2026, 2, 1)))
    }

    @Test
    fun snippets() {
        val r = Random(3)
        assertEquals("Fish and chips with the lads", QuizMaker.snippet("Rain / Fish and chips with the lads / Tea", r))
        assertNull(QuizMaker.snippet("Rain", r))
        val long = "word ".repeat(60)
        assertTrue(QuizMaker.snippet(long, r)!!.endsWith("…"))
    }

    @Test
    fun winningStreak() {
        val w = LocalDate.of(2026, 1, 19)
        val scores = mapOf(w to 4, w.minusWeeks(1) to 3, w.minusWeeks(2) to 5, w.minusWeeks(3) to 1, w.minusWeeks(4) to 5)
        assertEquals(3, QuizMaker.streak(scores, w))
        // Not played this week yet: the streak so far still stands.
        assertEquals(3, QuizMaker.streak(scores, w.plusWeeks(1)))
        assertEquals(0, QuizMaker.streak(scores, w.plusWeeks(2)))
        assertEquals(0, QuizMaker.streak(mapOf(w to 2), w))
    }

    @Test
    fun debriefWeather() {
        val withWeather = files.copy(
            weather = listOf(
                app.dadsdiary.data.DayWeather("2025-12-01", 61, 9.0, 4.0, 2.0, 0),
                app.dadsdiary.data.DayWeather("2025-12-02", 0, 12.5, -1.0, 0.0, 0),
                app.dadsdiary.data.DayWeather("2025-12-03", 73, 1.0, -3.0, 5.0, 0),
                // No report that day: left out.
                app.dadsdiary.data.DayWeather("2025-06-01", 0, 30.0, 15.0, 0.0, 0),
            ),
        )
        val d = Debrief.of(2025, withWeather)
        assertEquals(3, d.weatherDays)
        assertEquals(2, d.wetDays)
        assertEquals("2025-12-02", d.hottest?.date)
        assertEquals("2025-12-03", d.coldest?.date)
        assertEquals(0, Debrief.of(2025, files).weatherDays)
    }
}
