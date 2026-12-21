package app.dadsdiary.agent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsdiary.photos.PhotoImage
import app.dadsdiary.ui.EmptyState
import app.dadsdiary.ui.ScreenHeader
import app.dadsdiary.ui.SpyAlertDialog
import app.dadsdiary.ui.capture
import app.dadsdiary.ui.sharePicture
import app.dadsdiary.ui.theme.Spy
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** The year in review, as a top-secret dossier he can send to the family. */
@Composable
fun DebriefScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val files by produceState<AgentFiles?>(null) { value = AgentFiles.load(context) }
    val default = remember { Debrief.defaultYear(LocalDate.now()) }
    var year by rememberSaveable { mutableIntStateOf(default) }
    val layer = rememberGraphicsLayer()
    val profile = remember { AgentProfile(context) }

    Column(modifier.fillMaxSize()) {
        ScreenHeader("Mission debrief", onBack)
        val f = files
        if (f == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        val years = remember(f) { Debrief.years(f, default) }
        if (years.size > 1) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(years, key = { it }) { y ->
                    FilterChip(
                        selected = y == year,
                        onClick = { year = y },
                        label = { Text(y.toString(), style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
        val d = remember(f, year) { Debrief.of(year, f) }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (d.isEmpty) {
                EmptyState(Icons.Filled.Inventory2, "Nothing on file for $year", "File reports, log swims and play golf, and the year's debrief will fill itself in.")
            } else {
                val agent = profile.name.ifBlank { "Agent ${profile.number}" }
                DebriefDossier(d, agent, profile.codename, Modifier.fillMaxWidth().capture(layer))
                Button(
                    onClick = { scope.launch { sharePicture(context, layer, "mission-debrief-$year.png", "My $year mission debrief") } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Text("  Send it as a picture")
                }
            }
        }
    }
}

/** The dossier itself, black and gold whatever the look, since it's made to be sent on. */
@Composable
fun DebriefDossier(d: Debrief, agent: String, codename: String, modifier: Modifier = Modifier) {
    val gold = Spy.Gold
    val ivory = Spy.Ivory
    val type = MaterialTheme.typography
    val n = NumberFormat.getIntegerInstance(Locale.UK)
    val day = DateTimeFormatter.ofPattern("d MMMM", Locale.UK)
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Spy.Graphite, Spy.Black)))
            .border(2.dp, gold, RoundedCornerShape(16.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
            Text("TOP SECRET · EYES ONLY", style = type.labelSmall.copy(color = Spy.Alert))
            Text("Mission debrief", style = type.headlineMedium.copy(color = ivory))
            Text(d.year.toString(), style = type.displaySmall.copy(color = gold))
            Text("$agent · codename $codename", style = type.bodyMedium.copy(color = Spy.Silver))
        }

        if (d.reports > 0) {
            Section("REPORTS") {
                Big("${n.format(d.reports)} ${if (d.reports == 1) "report" else "reports"} filed")
                Line("${n.format(d.words)} words written")
                if (d.longestRun > 1) Line("Longest run: ${d.longestRun} days in a row")
            }
        }
        if (d.weatherDays > 0) {
            Section("CONDITIONS IN THE FIELD") {
                Big("${d.wetDays} wet ${if (d.wetDays == 1) "day" else "days"} out of ${d.weatherDays}")
                d.hottest?.let { Line("Hottest: ${kotlin.math.round(it.highC).toInt()}°C on ${LocalDate.parse(it.date).format(day)}") }
                d.coldest?.let { Line("Coldest: ${kotlin.math.round(it.lowC).toInt()}°C on ${LocalDate.parse(it.date).format(day)}") }
            }
        }
        if (d.swims > 0) {
            Section("TRAINING") {
                Big("${n.format(d.swims)} ${if (d.swims == 1) "swim" else "swims"} · ${km(d.metres)} km")
                d.bestMonth?.let { (m, metres) -> Line("Best month: ${m.getDisplayName(TextStyle.FULL, Locale.UK)} (${km(metres)} km)") }
                d.longestSwim?.let { Line("Longest swim: ${n.format(it.metres)} m on ${it.date.format(day)}") }
                if (d.channels > 0) Line("That's the English Channel ${times(d.channels)}")
            }
        }
        if (d.rounds > 0) {
            Section("GOLF") {
                Big("${d.rounds} ${if (d.rounds == 1) "round" else "rounds"} on ${d.coursesPlayed} ${if (d.coursesPlayed == 1) "course" else "courses"}")
                d.bestRound?.let { Line("Best round: ${it.score} at ${it.course}, ${it.date.format(day)}") }
            }
        }
        if (d.pubsStamped.isNotEmpty()) {
            Section("HOLTS PUBS") {
                val count = d.pubsStamped.size
                Big("$count new ${if (count == 1) "stamp" else "stamps"} in the passport")
                Line(listed(d.pubsStamped.map { it.name }, 5))
                d.favouritePub?.let { Line("Pick of the year: ${it.name}, ${it.rating} out of 5 pints") }
            }
        }
        if (d.medals.isNotEmpty()) {
            Section("COMMENDATIONS") {
                Big("${d.medals.size} ${if (d.medals.size == 1) "medal" else "medals"} awarded")
                Line(listed(d.medals.map { it.name }, 6))
            }
        }
        if (d.photoCount > 0) {
            Section("SURVEILLANCE") {
                Big("${d.photoCount} ${if (d.photoCount == 1) "photo" else "photos"} taken")
                PhotoGrid(d.photos.map { File(LocalContext.current.filesDir, "photos/" + it.file) })
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(gold.copy(alpha = 0.6f)))
        Text("Verdict: mission accomplished.", style = type.titleMedium.copy(color = ivory))
        // A rubber stamp, slightly askew.
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(
                "LICENCE RENEWED\nFOR ${d.year + 1}",
                style = type.titleLarge.copy(color = gold),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .rotate(-6f)
                    .border(3.dp, gold, RoundedCornerShape(6.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun Section(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = Spy.Gold), modifier = Modifier.semantics { heading() })
        content()
    }
}

@Composable
private fun Big(text: String) = Text(text, style = MaterialTheme.typography.titleLarge.copy(color = Spy.Ivory))

@Composable
private fun Line(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge.copy(color = Spy.Silver))

/** Three photos to a row, square. */
@Composable
private fun PhotoGrid(files: List<File>) {
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        files.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { file ->
                    PhotoImage(file, maxSide = 400, modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp)))
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private fun km(metres: Long): String = String.format(Locale.UK, "%,.1f", metres / 1000.0)

private fun times(n: Long) = when (n) {
    1L -> "once"
    2L -> "twice"
    else -> "$n times"
}

/** "A, B and C", or "A, B, C and 4 more" past [max]. */
internal fun listed(names: List<String>, max: Int): String {
    if (names.size <= 1) return names.firstOrNull().orEmpty()
    if (names.size <= max) return names.dropLast(1).joinToString(", ") + " and " + names.last()
    return names.take(max).joinToString(", ") + " and ${names.size - max} more"
}

/** Shown once, from New Year's Eve, when the year's debrief is ready. */
@Composable
fun DebriefReadyDialog(year: Int, onOpen: () -> Unit, onDismiss: () -> Unit) {
    SpyAlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Inventory2, contentDescription = null) },
        title = { Text("Your $year debrief is ready") },
        text = {
            Text(
                "HQ has put your year in the field into one file: reports, swims, golf, pubs and medals. You can send it to the family as a picture.",
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        confirmButton = { TextButton(onClick = onOpen) { Text("Read it") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Later") } },
    )
}
