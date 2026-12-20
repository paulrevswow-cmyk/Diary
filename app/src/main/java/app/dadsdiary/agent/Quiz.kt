package app.dadsdiary.agent

import android.content.Context
import androidx.core.content.edit
import app.dadsdiary.golf.isComplete
import app.dadsdiary.today.longText
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.random.Random

/** One question of Q's quiz. [quote] is shown under the question, in a card, when set. */
data class Question(
    val prompt: String,
    val quote: String? = null,
    val choices: List<String>,
    val answer: Int,
    /** Said after he answers: the full story. */
    val reveal: String,
)

/**
 * Makes the week's quiz from his own files. The same week always gets the same questions, so
 * coming back to it mid-week finds the same quiz.
 */
object QuizMaker {
    const val QUESTIONS = 5

    /** Get this many right to keep the winning streak going. */
    const val PASS = 3

    fun monday(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** The week's five questions, or null if the files are too thin for a quiz yet. */
    fun make(f: AgentFiles, today: LocalDate): List<Question>? {
        val week = monday(today)
        val random = Random(week.toEpochDay() * 7919 + 17)
        // Last fortnight's reports are too easy: ask about older ones when there are enough.
        val older = f.entries.filter { it.date < today.minusDays(14).toString() }
        val pool = (if (older.size >= 10) older else f.entries)
            .mapNotNull { e -> snippet(e.text, random)?.let { s -> runCatching { LocalDate.parse(e.date) }.getOrNull()?.let { it to s } } }
            .distinctBy { it.second }

        val byType = mutableListOf<MutableList<Question>>()
        if (pool.size >= 3) {
            byType += MutableList(3) { i -> if (i % 2 == 0) whenWritten(pool, random) else whichOne(pool, random) }
        }
        swimQuestion(f, random)?.let { byType += mutableListOf(it) }
        golfQuestion(f, random)?.let { byType += mutableListOf(it) }
        pubQuestion(f, random)?.let { byType += mutableListOf(it) }

        // One of each kind first, then more from his reports.
        val out = mutableListOf<Question>()
        byType.shuffled(random).forEach { list -> list.removeFirstOrNull()?.let(out::add) }
        byType.flatten().forEach { if (out.size < QUESTIONS) out += it }
        if (out.size < QUESTIONS) return null
        return out.take(QUESTIONS).shuffled(random)
    }

    /** A short piece of a report: one of his " / " parts, or the start of it. Null if too short. */
    fun snippet(text: String, random: Random): String? {
        val parts = text.split(" / ", "\n").map { it.trim() }.filter { it.length in 18..110 }
        if (parts.isNotEmpty()) return parts[random.nextInt(parts.size)]
        val flat = text.trim().replace(Regex("\\s+"), " ")
        if (flat.length < 18) return null
        if (flat.length <= 110) return flat
        val cut = flat.take(100).substringBeforeLast(' ')
        return "$cut…"
    }

    private fun whenWritten(pool: List<Pair<LocalDate, String>>, random: Random): Question {
        val picks = pool.shuffled(random).distinctBy { it.first }.take(3)
        val (date, text) = picks.first()
        val choices = picks.map { it.first }.shuffled(random)
        return Question(
            prompt = "When did you write this?",
            quote = text,
            choices = choices.map { it.longText() },
            answer = choices.indexOf(date),
            reveal = "You wrote it on ${date.longText()}.",
        )
    }

    private fun whichOne(pool: List<Pair<LocalDate, String>>, random: Random): Question {
        val picks = pool.shuffled(random).distinctBy { it.first }.take(3)
        val (date, text) = picks.first()
        val choices = picks.map { it.second }.shuffled(random)
        return Question(
            prompt = "Which of these did you write on ${date.longText()}?",
            choices = choices,
            answer = choices.indexOf(text),
            reveal = "That day's report said: \u201c$text\u201d",
        )
    }

    private fun swimQuestion(f: AgentFiles, random: Random): Question? {
        val swim = f.swims.filter { it.metres > 0 }.randomOrNull(random) ?: return null
        val n = NumberFormat.getIntegerInstance(Locale.UK)
        val others = f.swims.map { it.metres }.filter { it != swim.metres && it > 0 }.distinct().shuffled(random).take(2).toMutableList()
        var step = 1
        while (others.size < 2) {
            val guess = swim.metres + (if (step % 2 == 0) -250 else 250) * ((step + 1) / 2)
            if (guess > 0 && guess != swim.metres && guess !in others) others += guess
            step++
        }
        val choices = (others + swim.metres).shuffled(random)
        return Question(
            prompt = "How far did you swim on ${swim.date.longText()}?",
            choices = choices.map { "${n.format(it)} metres" },
            answer = choices.indexOf(swim.metres),
            reveal = "You swam ${n.format(swim.metres)} metres that day.",
        )
    }

    private fun golfQuestion(f: AgentFiles, random: Random): Question? {
        val round = f.rounds.filter { it.isComplete && it.score > 0 }.randomOrNull(random) ?: return null
        val course = f.courses.firstOrNull { it.id == round.courseId }?.name ?: return null
        val date = runCatching { LocalDate.parse(round.date) }.getOrNull() ?: return null
        val others = mutableListOf<Int>()
        val offsets = listOf(-4, -3, -2, 2, 3, 4, 5, -5).shuffled(random)
        for (o in offsets) {
            val s = round.score + o
            if (s > 0 && s !in others && others.size < 2) others += s
        }
        val choices = (others + round.score).shuffled(random)
        return Question(
            prompt = "What did you score at $course on ${date.longText()}?",
            choices = choices.map { it.toString() },
            answer = choices.indexOf(round.score),
            reveal = "You went round in ${round.score}.",
        )
    }

    private fun pubQuestion(f: AgentFiles, random: Random): Question? {
        if (f.pubVisits.size < 2) return null
        val visit = f.pubVisits.random(random)
        val date = runCatching { LocalDate.parse(visit.date) }.getOrNull() ?: return null
        val others = f.pubVisits.filter { it.date != visit.date }.map { it.name }.distinct().shuffled(random).take(2)
        if (others.isEmpty()) return null
        val choices = (others + visit.name).shuffled(random)
        return Question(
            prompt = "Which Holts pub got its stamp on ${date.longText()}?",
            choices = choices,
            answer = choices.indexOf(visit.name),
            reveal = "That was ${visit.name}.",
        )
    }

    /** Weeks in a row passed, counting back from [week] (or the week before, if [week] isn't played yet). */
    fun streak(scores: Map<LocalDate, Int>, week: LocalDate): Int {
        var w = if (week in scores) week else week.minusWeeks(1)
        var run = 0
        while ((scores[w] ?: -1) >= PASS) {
            run++
            w = w.minusWeeks(1)
        }
        return run
    }

    fun verdict(score: Int): String = when (score) {
        5 -> "Perfect. Q is speechless, which has never happened before."
        4 -> "Excellent work, 007. Nearly flawless."
        3 -> "A pass. Q nods, grudgingly."
        2 -> "Not your finest hour. Q suggests a refresher in the files."
        1 -> "Q is concerned. Have you been reading your own reports?"
        else -> "Q is checking you aren't an impostor."
    }
}

/** Each week's score, kept on the phone. */
class QuizScores(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("quiz", Context.MODE_PRIVATE)

    fun all(): Map<LocalDate, Int> = prefs.all.mapNotNull { (k, v) ->
        if (!k.startsWith("week_") || v !is Int) null else runCatching { LocalDate.parse(k.removePrefix("week_")) to v }.getOrNull()
    }.toMap()

    fun save(week: LocalDate, score: Int) = prefs.edit { putInt("week_$week", score) }
}
