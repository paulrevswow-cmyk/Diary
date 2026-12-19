package app.dadsdiary.golf

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsdiary.data.GolfCourse
import app.dadsdiary.data.GolfRound
import app.dadsdiary.today.longText
import app.dadsdiary.ui.PickDateDialog
import app.dadsdiary.ui.ScreenHeader
import java.time.LocalDate

private val listSaver = androidx.compose.runtime.saveable.Saver<List<Int?>, String>(
    save = { Holes.encode(it) + ";" + it.size },
    restore = { s -> s.substringBeforeLast(';').let(Holes::decode).let { Holes.resize(it, s.substringAfterLast(';').toInt()) } },
)

/** Set the par of every hole with big buttons, [Holes.PARS]. */
@Composable
fun HoleParsScreen(course: GolfCourse, onSave: (List<Int?>) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    var pars by rememberSaveable(stateSaver = listSaver) { mutableStateOf(Holes.resize(course.parList, course.holeCount())) }
    val total = Holes.total(pars)

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Par for each hole", onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
            item(key = "top") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(course.name, style = MaterialTheme.typography.titleMedium)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf(9, 18).forEachIndexed { i, n ->
                            SegmentedButton(
                                modifier = Modifier.heightIn(min = 48.dp),
                                selected = pars.size == n,
                                onClick = { pars = Holes.resize(pars, n) },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                                icon = {}, // no tick: the gold fill shows the choice, and leaves room for big text
                            ) { Text("$n holes") }
                        }
                    }
                    Text(
                        total?.let { "Par $it for the course" } ?: "${pars.count { it != null }} of ${pars.size} holes set",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider()
            }
            items(pars.indices.toList(), key = { it }) { i ->
                // The hole's name above a full-width row of par buttons, so five fit even with large text.
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Hole ${i + 1}", style = MaterialTheme.typography.titleMedium)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        Holes.PARS.forEachIndexed { j, p ->
                            SegmentedButton(
                                selected = pars[i] == p,
                                onClick = { pars = pars.toMutableList().also { it[i] = if (it[i] == p) null else p } },
                                shape = SegmentedButtonDefaults.itemShape(j, Holes.PARS.size),
                                icon = {}, // no tick: the gold fill shows the choice, and leaves room for big text
                                modifier = Modifier.heightIn(min = 52.dp).semantics { contentDescription = "Hole ${i + 1}, par $p" },
                            ) { Text("$p", style = MaterialTheme.typography.titleMedium) }
                        }
                    }
                }
                HorizontalDivider()
            }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Cancel") }
            Button(onClick = { onSave(pars) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) { Text("Save") }
        }
    }
}

/**
 * A scorecard filled in hole by hole. Every tap is saved straight away, so it can be used on the
 * course; it's "in progress" until every hole has a score.
 */
@Composable
fun CardScreen(
    course: GolfCourse,
    round: GolfRound,
    handicap: Double?,
    today: LocalDate,
    vm: GolfViewModel,
    onSetPars: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pars = remember(course.holePars, round.id) { Holes.resize(course.parList, round.scoreList.size) }
    var scores by rememberSaveable(round.id, stateSaver = listSaver) { mutableStateOf(round.scoreList) }
    var current by remember(round.id) { mutableStateOf(round) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var confirmScrub by rememberSaveable { mutableStateOf(false) }

    var cheer by remember { mutableStateOf<Celebration?>(null) }
    var cheerSeq by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    fun set(i: Int, value: Int?) {
        Celebration.of(scores[i], value, pars.getOrNull(i))?.let { cheer = it; cheerSeq++ }
        scores = scores.toMutableList().also { it[i] = value }
        vm.saveCard(current, scores)
    }
    val back = {
        vm.leaveCard(current, scores)
        onBack()
    }
    androidx.activity.compose.BackHandler { back() }

    val totals = CardTotals.of(scores, pars)
    val complete = totals.played == totals.holes
    val verdict = if (complete) {
        Handicap.verdict(totals.strokes, current.handicap ?: handicap, course.holes, course.par, course.courseRating, course.slope)
    } else {
        null
    }

    androidx.compose.foundation.layout.Box(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(course.name, back)
        // The running total stays in view while scrolling through the holes.
        app.dadsdiary.ui.SpyCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Column(
                Modifier.padding(12.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${totals.strokes}", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "  " + (if (complete) "total" else "after ${totals.played} of ${totals.holes} holes") +
                            (totals.vsPar?.let { " · ${CardTotals.vsParText(it)}" } ?: ""),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                if (totals.out != null || totals.back != null) {
                    Text(
                        listOfNotNull(totals.out?.let { "Out $it" }, totals.back?.let { "In $it" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                when {
                    verdict != null -> Text(verdict.text + ": net ${verdict.net}.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    complete -> Text("Round complete.", style = MaterialTheme.typography.titleMedium)
                    else -> Text("Saved as you go. Come back to it any time.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "date") {
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "Change the date") { pickingDate = true }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(LocalDate.parse(current.date).longText(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                if (pars.all { it == null }) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "The par of each hole isn't set yet. With it, each hole shows birdie, par or bogey.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = onSetPars, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Set the par for each hole") }
                    }
                }
                HorizontalDivider()
            }
            items(scores.indices.toList(), key = { it }) { i ->
                HoleRow(i + 1, pars.getOrNull(i), scores[i], onMinus = { set(i, Holes.minus(scores[i])) }, onPlus = { set(i, Holes.plus(scores[i], pars.getOrNull(i))) })
                HorizontalDivider()
            }
            item(key = "done") {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = back, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                        Text(if (complete) "Done" else "Done for now", style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(onClick = { confirmScrub = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text("Scrub this round", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    cheer?.let { CelebrationBurst(it, cheerSeq, onDone = { cheer = null }) }
    }

    if (pickingDate) {
        PickDateDialog(
            initial = LocalDate.parse(current.date),
            today = today,
            onPicked = {
                pickingDate = false
                current = current.copy(date = it.toString())
                vm.saveCard(current, scores)
            },
            onDismiss = { pickingDate = false },
        )
    }
    if (confirmScrub) {
        app.dadsdiary.ui.SpyAlertDialog(
            onDismissRequest = { confirmScrub = false },
            title = { Text("Scrub this round?") },
            text = { Text("Every hole's score on this card will be removed.", style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(onClick = { confirmScrub = false; vm.deleteRound(current.id); onBack() }) {
                    Text("Scrub it", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmScrub = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun HoleRow(number: Int, par: Int?, strokes: Int?, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text("Hole $number", style = MaterialTheme.typography.titleMedium)
            Text(par?.let { "Par $it" } ?: "Par not set", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            strokes?.let { Holes.name(it, par) }?.let { name ->
                val good = par != null && strokes <= par || strokes == 1
                Text(name, style = MaterialTheme.typography.bodyMedium, color = if (good) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        }
        FilledTonalIconButton(onClick = onMinus, enabled = strokes != null, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Filled.Remove, contentDescription = "One fewer on hole $number", Modifier.size(30.dp))
        }
        Text(
            strokes?.toString() ?: "–",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(56.dp).semantics { contentDescription = strokes?.let { "$it on hole $number" } ?: "Hole $number not played" },
        )
        FilledTonalIconButton(onClick = onPlus, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Filled.Add, contentDescription = "One more on hole $number", Modifier.size(30.dp))
        }
    }
}
