package app.dadsdiary.golf

import androidx.core.net.toUri
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsdiary.data.GolfRound
import app.dadsdiary.today.longText
import app.dadsdiary.ui.ScreenHeader
import java.time.LocalDate

private sealed interface CourseDialog {
    data object Details : CourseDialog
    data class Round(val id: Long?) : CourseDialog
    data object Delete : CourseDialog
}

@Composable
fun CourseScreen(s: CourseSummary, handicap: Double?, vm: GolfViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = s.course
    val context = LocalContext.current
    var dialogKey by rememberSaveable { mutableStateOf("") }
    val dialog: CourseDialog? = when {
        dialogKey == "details" -> CourseDialog.Details
        dialogKey == "delete" -> CourseDialog.Delete
        dialogKey == "round:new" -> CourseDialog.Round(null)
        dialogKey.startsWith("round:") -> CourseDialog.Round(dialogKey.removePrefix("round:").toLongOrNull())
        else -> null
    }

    // Full-screen pages within a course: "pars", or "card:<round id>".
    var page by rememberSaveable { mutableStateOf("") }
    if (page == "pars") {
        androidx.activity.compose.BackHandler { page = "" }
        HoleParsScreen(c, onSave = { vm.saveHolePars(c.id, it); page = "" }, onBack = { page = "" }, modifier = modifier)
        return
    }
    if (page.startsWith("card:")) {
        val id = page.removePrefix("card:").toLong()
        val round = s.rounds.firstOrNull { it.id == id }
        if (round == null) {
            // Just created (still on its way from the database), or scrubbed.
            Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                ScreenHeader(c.name) { page = "" }
                androidx.compose.material3.CircularProgressIndicator(Modifier.padding(24.dp))
            }
        } else {
            CardScreen(c, round, handicap, vm.today(), vm, onSetPars = { page = "pars" }, onBack = { page = "" }, modifier = modifier)
        }
        return
    }

    Column(modifier.fillMaxSize()) {
        ScreenHeader(c.name, onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "where") {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val where = listOfNotNull(s.miles?.let { Geo.milesText(it) + " away" }, c.town)
                    if (where.isNotEmpty()) Text(where.joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
                    if (c.privateClub) {
                        Text("Members only: ring ahead to ask about playing as a visitor.", style = MaterialTheme.typography.bodyMedium)
                    }
                    // Directions gets a row of its own: three buttons side by side squeezed its label out.
                    if (c.lat != null && c.lon != null) {
                        Button(
                            onClick = { openDirections(context, c.lat, c.lon, c.name) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        ) {
                            Icon(Icons.Filled.Directions, contentDescription = null)
                            Text("  Get directions", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    if (c.website != null || c.phone != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            c.website?.let { w -> Action("Website", Icons.Filled.Language, Modifier.weight(1f)) { open(context, Intent(Intent.ACTION_VIEW, w.toUri())) } }
                            c.phone?.let { p -> Action("Ring", Icons.Filled.Phone, Modifier.weight(1f)) { open(context, Intent(Intent.ACTION_DIAL, ("tel:" + p.filter { it.isDigit() || it == '+' }).toUri())) } }
                        }
                    }
                }
            }

            item(key = "scorecard") {
                Card("The scorecard") {
                    if (scorecardLine(s) == null && c.yards == null) {
                        Text(
                            "Not filled in yet. Copy the par, course rating and slope from the scorecard (or the club's website) " +
                                "for the tees you play. They're needed to compare your rounds with your handicap.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else {
                        Fact("Par", c.par?.toString())
                        Fact("Holes", c.holes?.toString())
                        Fact("Course rating", c.courseRating?.toString())
                        Fact("Slope", c.slope?.toString())
                        Fact("Yards", c.yards?.let { "%,d".format(it) })
                        handicap?.let { hi ->
                            Fact("Your strokes here", Handicap.courseHandicap(hi, c.holes, c.par, c.courseRating, c.slope).toString())
                        }
                    }
                    c.notes?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    val pars = c.parList
                    if (pars.any { it != null }) {
                        Holes.parLines(pars).forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    }
                    OutlinedButton(onClick = { dialogKey = "details" }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(if (scorecardLine(s) == null) "Fill in from the scorecard" else "Change the details")
                    }
                    OutlinedButton(onClick = { page = "pars" }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(if (pars.any { it != null }) "Change the par for each hole" else "Set the par for each hole")
                    }
                }
            }

            item(key = "verdict") {
                Card("Your verdict") {
                    Text(
                        c.myRating?.let { "You rate it $it out of 10" } ?: "Tap a number to rate it out of 10",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    RatingPicker(c.myRating) { vm.setMyRating(c.id, it) }
                    if (s.rounds.isEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                .clickable(role = Role.Switch) { vm.setPlayedBefore(c.id, !c.playedBefore) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("I've played here", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Switch(checked = s.played, onCheckedChange = null)
                        }
                    } else {
                        // With rounds logged it's played for certain: a plain mark, not a switch that can't be moved.
                        Row(
                            Modifier.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Played here: your rounds are below", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }

            HoleStats.of(s.rounds, c.parList)?.let { stats ->
                item(key = "hole-stats") { HoleStatsCard(stats) }
            }

            item(key = "rounds-heading") {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your rounds", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp).semantics { heading() })
                    if (s.rounds.isNotEmpty()) {
                        val avg = s.averageScore?.let { " · Average %.1f".format(it) } ?: ""
                        Text(playedLine(s) + avg, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 4.dp))
                    }
                    when {
                        handicap == null && s.rounds.isNotEmpty() ->
                            Hint("Set your handicap on the Golf page to see how each round compares with it.")
                        c.par == null && s.rounds.isNotEmpty() ->
                            Hint("Add the course's par (Change the details) to compare your rounds with your handicap.")
                    }
                    Button(onClick = { vm.startCard(c) { id -> page = "card:$id" } }, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("  Score hole by hole", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(onClick = { dialogKey = "round:new" }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text("Log a total score")
                    }
                }
                HorizontalDivider()
            }
            items(s.rounds, key = { it.id }) { r ->
                RoundRow(r, GolfStats.verdict(r, c, handicap)) { if (r.byHole) page = "card:${r.id}" else dialogKey = "round:${r.id}" }
            }

            item(key = "footer") {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { vm.setHidden(c.id, !c.hidden); if (!c.hidden) onBack() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(if (c.hidden) "Show this course in the list again" else "Hide this course (not a real course, or not for you)")
                    }
                    if (c.osmId == null) {
                        TextButton(onClick = { dialogKey = "delete" }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            Text("Shred this course", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    when (dialog) {
        CourseDialog.Details -> DetailsDialog(c, onSave = { vm.saveDetails(c.id, it); dialogKey = "" }, onDismiss = { dialogKey = "" })
        is CourseDialog.Round -> RoundDialog(
            existing = dialog.id?.let { id -> s.rounds.firstOrNull { it.id == id } },
            course = c,
            handicap = handicap,
            today = vm.today(),
            onSave = { vm.saveRound(it); dialogKey = "" },
            onDelete = { vm.deleteRound(it); dialogKey = "" },
            onDismiss = { dialogKey = "" },
        )
        CourseDialog.Delete -> AlertDialog(
            onDismissRequest = { dialogKey = "" },
            title = { Text("Shred ${c.name}?") },
            text = { Text("The course and all ${s.rounds.size} rounds logged there will be removed.", style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton(onClick = { dialogKey = ""; vm.deleteCourse(c.id); onBack() }) { Text("Shred it", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { dialogKey = "" }) { Text("Cancel") } },
        )
        null -> Unit
    }
}

@Composable
private fun HoleStatsCard(stats: HoleStats) {
    Card("Hole by hole") {
        val rounds = if (stats.rounds == 1) "your 1 round" else "your ${stats.rounds} rounds"
        Text("From $rounds scored hole by hole here.", style = MaterialTheme.typography.bodyLarge)
        stats.hardest?.let { Highlight("Hardest", it) }
        stats.easiest?.let { Highlight("Easiest", it) }
        val usePar = stats.holes.any { it.par != null }
        HoleRow(listOfNotNull("Hole", "Par".takeIf { usePar }, "Avg", "±Par".takeIf { usePar }, "Best"), header = true, description = null)
        HorizontalDivider()
        stats.holes.forEach { h ->
            HoleRow(
                listOfNotNull(
                    h.hole.toString(),
                    (h.par?.toString() ?: "–").takeIf { usePar },
                    HoleStats.number(h.average),
                    (h.vsPar?.let(HoleStats::vsParText) ?: "–").takeIf { usePar },
                    h.best.toString(),
                ),
                header = false,
                description = HoleStats.describe(h) + ". Best ${h.best}.",
            )
        }
    }
}

@Composable
private fun Highlight(label: String, h: HoleStat) {
    Text(
        "$label is " + HoleStats.describe(h).replaceFirstChar { it.lowercase() },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun HoleRow(cells: List<String>, header: Boolean, description: String?) {
    val style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyLarge
    val mod = Modifier.fillMaxWidth().padding(vertical = 2.dp).let { m ->
        when {
            description != null -> m.clearAndSetSemantics { contentDescription = description }
            else -> m.clearAndSetSemantics { }
        }
    }
    Row(mod) {
        cells.forEach { Text(it, style = style, modifier = Modifier.weight(1f)) }
    }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth().padding(12.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            content()
        }
    }
}

@Composable
private fun Fact(label: String, value: String?) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value ?: "not known", style = if (value == null) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
}

@Composable
private fun Action(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 52.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
        Icon(icon, contentDescription = null)
        Text(" $label", style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** 1 to 10 in two rows of big buttons. Tapping the chosen number again clears it. */
@Composable
private fun RatingPicker(value: Int?, onChange: (Int?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in listOf(1..5, 6..10)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (n in row) {
                    val chosen = value == n
                    val m = Modifier.weight(1f).heightIn(min = 52.dp).semantics {
                        selected = chosen
                        contentDescription = "$n out of 10"
                    }
                    if (chosen) {
                        Button(onClick = { onChange(null) }, modifier = m, contentPadding = PaddingValues(0.dp)) {
                            Text("$n", style = MaterialTheme.typography.titleLarge)
                        }
                    } else {
                        OutlinedButton(onClick = { onChange(n) }, modifier = m, contentPadding = PaddingValues(0.dp)) {
                            Text("$n", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundRow(r: GolfRound, v: RoundVerdict?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Change this round", onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(LocalDate.parse(r.date).longText(), style = MaterialTheme.typography.bodyLarge)
            if (!r.isComplete) {
                val played = r.scoreList.count { it != null }
                Text("In progress: $played of ${r.scoreList.size} holes. Tap to carry on.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            } else if (r.byHole) {
                Text("Scored hole by hole", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (v != null) {
                Text(v.text, style = MaterialTheme.typography.bodyMedium, color = if (v.vsHandicap <= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    netText(v.net, v.courseHandicap, r.handicap),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            r.notes?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        Text(if (r.isComplete) "${r.score}" else "${r.score}…", style = MaterialTheme.typography.headlineMedium)
    }
    HorizontalDivider()
}

private fun open(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}

private fun openDirections(context: Context, lat: Double, lon: Double, name: String) {
    val geo = Intent(Intent.ACTION_VIEW, "geo:0,0?q=$lat,$lon(${Uri.encode(name)})".toUri())
    try {
        context.startActivity(geo)
    } catch (_: ActivityNotFoundException) {
        open(context, Intent(Intent.ACTION_VIEW, "https://www.google.com/maps/dir/?api=1&destination=$lat,$lon".toUri()))
    }
}

/** "Net 69: 19 shots off for handicap 18.4". A plus handicap adds shots instead. */
internal fun netText(net: Int, shots: Int, index: Double?): String {
    val n = kotlin.math.abs(shots)
    val change = when {
        shots == 0 -> "no shots off"
        shots > 0 -> "$n shot${if (n == 1) "" else "s"} off"
        else -> "$n shot${if (n == 1) "" else "s"} added"
    }
    return "Net $net: $change" + (index?.let { " for handicap ${Handicap.format(it)}" } ?: "")
}
