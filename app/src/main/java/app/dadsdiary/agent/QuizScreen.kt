package app.dadsdiary.agent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsdiary.sound.Sfx
import app.dadsdiary.sound.SoundEffects
import app.dadsdiary.ui.EmptyState
import app.dadsdiary.ui.ScreenHeader
import app.dadsdiary.ui.SectionTitle
import app.dadsdiary.ui.SpyCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private sealed interface QuizLoad {
    data object Loading : QuizLoad
    data object TooFew : QuizLoad
    data class Ready(val questions: List<Question>) : QuizLoad
}

/** Q's weekly quiz: five questions from his own files, a score and a winning streak. */
@Composable
fun QuizScreen(onBack: () -> Unit, modifier: Modifier = Modifier, today: LocalDate = LocalDate.now()) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scores = remember { QuizScores(context) }
    val week = remember(today) { QuizMaker.monday(today) }
    val load by produceState<QuizLoad>(QuizLoad.Loading) {
        value = QuizMaker.make(AgentFiles.load(context), today)?.let { QuizLoad.Ready(it) } ?: QuizLoad.TooFew
    }
    var saved by remember { mutableStateOf(scores.all()) }
    var started by rememberSaveable { mutableStateOf(false) }
    // His answers so far, as "0,2,1".
    var answerText by rememberSaveable { mutableStateOf("") }
    val answers = answerText.split(',').filter { it.isNotEmpty() }.map { it.toInt() }
    var revealed by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Q's quiz", onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (val l = load) {
                QuizLoad.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                QuizLoad.TooFew -> EmptyState(
                    Icons.Filled.Quiz,
                    "Not enough in the files yet",
                    "Q makes his questions from your reports, swims, golf and pubs. File a few more and he'll have a quiz ready.",
                )
                is QuizLoad.Ready -> {
                    val played = saved[week]
                    val questions = l.questions
                    when {
                        played != null && !started -> Result(played, QuizMaker.streak(saved, week), saved.size)
                        !started -> Intro(week, QuizMaker.streak(saved, week), onStart = { started = true })
                        answers.size == questions.size && !revealed -> {
                            val score = questions.indices.count { answers[it] == questions[it].answer }
                            LaunchedEffect(Unit) {
                                scores.save(week, score)
                                saved = scores.all()
                                if (score == questions.size) SoundEffects.play(context, Sfx.Fanfare)
                                started = false
                            }
                        }
                        else -> {
                            // The question being asked: the next unanswered one, or the one just answered.
                            val i = if (revealed) answers.size - 1 else answers.size
                            QuestionPage(
                                number = i + 1,
                                total = questions.size,
                                q = questions[i],
                                chosen = if (revealed) answers[i] else null,
                                onChoose = { c -> answerText = (answers + c).joinToString(","); revealed = true },
                                onNext = { revealed = false },
                                last = i == questions.lastIndex,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Intro(week: LocalDate, streak: Int, onStart: () -> Unit) {
    val day = DateTimeFormatter.ofPattern("d MMMM", Locale.UK)
    Text("WEEK OF ${week.format(day).uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    SectionTitle("Q has some questions")
    Text(
        "Five questions from your own files. Get ${QuizMaker.PASS} or more right to keep your winning streak going.",
        style = MaterialTheme.typography.bodyLarge,
    )
    if (streak > 0) Text(streakText(streak), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) { Text("Start the quiz") }
}

@Composable
private fun QuestionPage(
    number: Int,
    total: Int,
    q: Question,
    chosen: Int?,
    onChoose: (Int) -> Unit,
    onNext: () -> Unit,
    last: Boolean,
) {
    Text("QUESTION $number OF $total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    LinearProgressIndicator(progress = { number / total.toFloat() }, modifier = Modifier.fillMaxWidth())
    Text(q.prompt, style = MaterialTheme.typography.titleLarge)
    q.quote?.let {
        SpyCard(Modifier.fillMaxWidth()) {
            Text("\u201c$it\u201d", style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic), modifier = Modifier.padding(16.dp))
        }
    }
    val colors = MaterialTheme.colorScheme
    q.choices.forEachIndexed { i, choice ->
        val right = chosen != null && i == q.answer
        val wrong = chosen != null && i == chosen && i != q.answer
        OutlinedButton(
            onClick = { if (chosen == null) onChoose(i) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            border = BorderStroke(if (right || wrong) 3.dp else 1.dp, if (right) colors.primary else if (wrong) colors.error else colors.outline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    right -> Icon(Icons.Filled.CheckCircle, contentDescription = "Right answer", tint = colors.primary, modifier = Modifier.size(28.dp))
                    wrong -> Icon(Icons.Filled.Cancel, contentDescription = "Your answer, wrong", tint = colors.error, modifier = Modifier.size(28.dp))
                }
                Text(choice, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            }
        }
    }
    if (chosen != null) {
        Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (chosen == q.answer) "Correct." else "Not quite.",
                style = MaterialTheme.typography.titleLarge,
                color = if (chosen == q.answer) colors.primary else colors.error,
            )
            Text(q.reveal, style = MaterialTheme.typography.bodyLarge)
        }
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
            Text(if (last) "See your score" else "Next question")
        }
    }
}

@Composable
private fun Result(score: Int, streak: Int, played: Int) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("THIS WEEK'S SCORE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text("$score out of ${QuizMaker.QUESTIONS}", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        Text(QuizMaker.verdict(score), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
    SpyCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (streak > 0) streakText(streak) else "No winning streak yet. Pass next week to start one.", style = MaterialTheme.typography.bodyLarge)
            Text("Quizzes played: $played", style = MaterialTheme.typography.bodyLarge)
            Text("A fresh quiz arrives on Monday.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun streakText(weeks: Int) = if (weeks == 1) "Winning streak: 1 week" else "Winning streak: $weeks weeks in a row"
