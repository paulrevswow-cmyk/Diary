package app.dadsdiary.golf

import androidx.compose.material.icons.filled.GolfCourse
import androidx.compose.ui.semantics.contentDescription

import androidx.compose.ui.semantics.clearAndSetSemantics

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material3.Surface

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.animation.AnimatedContent
import app.dadsdiary.ui.Transitions
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.dadsdiary.today.longText
import java.time.Instant
import java.time.ZoneId

private enum class ListDialog { Handicap, AddCourse }

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun GolfScreen(modifier: Modifier = Modifier, vm: GolfViewModel = viewModel()) {
    val courses by vm.courses.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val here by vm.here.collectAsStateWithLifecycle()
    val handicap by vm.handicap.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var filter by rememberSaveable { mutableStateOf(CourseFilter.All) }
    var showHidden by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<ListDialog?>(null) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        askedOnce = true
        if (r.values.any { it }) vm.locate() else vm.permissionDenied()
    }
    val ask = { askPermission.launch(LocationFinder.PERMISSIONS) }

    LaunchedEffect(Unit) { if (vm.hasPermission()) vm.locate() else vm.permissionDenied() }

    val list = courses ?: run {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    // A course's page slides in over the list, and away again on Back.
    AnimatedContent(
        targetState = openId?.takeIf { id -> list.any { it.course.id == id } },
        transitionSpec = { if (targetState != null) Transitions.open else Transitions.back },
        label = "course",
    ) { shownId ->
    val open = shownId?.let { id -> list.firstOrNull { it.course.id == id } }
    if (open != null) {
        BackHandler { openId = null }
        CourseScreen(open, handicap, vm, onBack = { openId = null }, modifier = modifier)
    } else {

    val shown = list.shown(filter)
    val hidden = list.shown(filter, hidden = true)

    val busy = status == Status.Locating || status == Status.Scanning
    val scanAgain = { if (vm.hasPermission()) vm.locate(scanAnyway = true) else ask() }

    // Pull the list down to scan again.
    // The pull spinner springs back straight away: the "Finding where you are…" card at the top
    // already shows the scan's progress, and two spinners at once looked muddled.
    PullToRefreshBox(isRefreshing = false, onRefresh = { if (!busy) scanAgain() }, modifier = modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item(key = "title") {
            app.dadsdiary.ui.TabHeader("MISSION LOG · THE LINKS", "Golf courses")
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp)) {
                Text(whereText(here), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Pull down to scan again.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item(key = "handicap") { HandicapCard(handicap) { dialog = ListDialog.Handicap } }
        item(key = "status") { StatusCard(status, askedOnce, here != null, ask, vm::locate, vm::dismissStatus) }
        item(key = "filter") {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                CourseFilter.entries.forEachIndexed { i, f ->
                    SegmentedButton(
                        modifier = Modifier.heightIn(min = 48.dp),
                        selected = filter == f,
                        onClick = { filter = f },
                        shape = SegmentedButtonDefaults.itemShape(i, CourseFilter.entries.size),
                        icon = {}, // no tick: the gold fill shows the choice, and leaves room for big text
                    ) { Text(f.label, style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                when {
                    filter == CourseFilter.Played -> app.dadsdiary.ui.EmptyState(
                        Icons.Filled.GolfCourse, "No courses played yet",
                        "Open a course and log a round, or tick \"I've played here\".",
                    )
                    list.isEmpty() -> app.dadsdiary.ui.EmptyState(Icons.Filled.GolfCourse, "No courses found yet", "Once the phone knows where you are, courses nearby appear here.")
                    else -> app.dadsdiary.ui.EmptyState(Icons.Filled.GolfCourse, "No courses to show", "Try All nearby to see every course.")
                }
            }
        }
        items(shown, key = { it.course.id }) { s -> CourseRow(s, handicap) { openId = s.course.id } }

        item(key = "actions") {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = scanAgain,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Text("  Scan again for courses")
                }
                TextButton(onClick = { dialog = ListDialog.AddCourse }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("  Add a course that's missing")
                }
                if (hidden.isNotEmpty()) {
                    TextButton(onClick = { showHidden = !showHidden }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text(if (showHidden) "Put the hidden courses away" else "Show hidden courses (${hidden.size})")
                    }
                }
            }
        }
        if (showHidden) items(hidden, key = { "h" + it.course.id }) { s -> CourseRow(s, handicap) { openId = s.course.id } }
    }
    }

    when (dialog) {
        ListDialog.Handicap -> HandicapDialog(handicap, onSave = { vm.setHandicap(it); dialog = null }, onDismiss = { dialog = null })
        ListDialog.AddCourse -> AddCourseDialog(
            onAdd = { name -> dialog = null; vm.addCourse(name) { openId = it } },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }
    }
    }
}

private val RADIUS = "${Geo.SEARCH_MILES.toInt()} miles"

private fun whereText(here: Here?): String = when {
    here == null -> "Within $RADIUS of where you are"
    here.live -> "Within $RADIUS of where you are now"
    else -> "Within $RADIUS of where you were on " +
        Instant.ofEpochMilli(here.at).atZone(ZoneId.systemDefault()).toLocalDate().longText()
}

@Composable
private fun HandicapCard(handicap: Double?, onChange: () -> Unit) {
    app.dadsdiary.ui.SpyCard(Modifier.fillMaxWidth().padding(12.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text("Your handicap", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(handicap?.let(Handicap::format) ?: "Not set yet", style = MaterialTheme.typography.headlineSmall)
            }
            Button(onClick = onChange, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (handicap == null) "Set it" else "Change") }
        }
    }
}

@Composable
private fun StatusCard(
    status: Status,
    askedOnce: Boolean,
    haveOldPlace: Boolean,
    ask: () -> Unit,
    retry: () -> Unit,
    dismiss: () -> Unit,
) {
    val context = LocalContext.current
    when (status) {
        Status.Idle -> Unit
        Status.Locating, Status.Scanning -> Note {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(28.dp))
                Text(
                    if (status == Status.Locating) "Finding where you are…" else "Scanning for golf courses within $RADIUS… This can take a minute.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        Status.NeedPermission -> Note {
            Text(
                if (haveOldPlace) "To measure distances from where you are now, allow the app to use your location."
                else "To find golf courses near you, allow the app to use your location. It stays on your phone; only the search area is sent.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(onClick = ask, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Allow location") }
            if (askedOnce) {
                Text(
                    "If no question appears, open the phone's settings for this app, tap Permissions, then Location, and choose Allow.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(
                    onClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                        } catch (_: ActivityNotFoundException) {
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text("Open the phone's settings") }
            }
        }
        Status.LocationOff -> Note {
            Text("Location is switched off on the phone. Turn it on (swipe down from the top of the screen), then tap Try again.", style = MaterialTheme.typography.bodyLarge)
            Button(onClick = retry, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Try again") }
        }
        is Status.Problem -> Note {
            Text(status.message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = retry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Try again") }
                TextButton(onClick = dismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("OK") }
            }
        }
        is Status.Scanned -> Note {
            Text(
                "Scan complete: ${status.total} course${if (status.total == 1) "" else "s"} within $RADIUS" +
                    if (status.new > 0) ", ${status.new} new." else ".",
                style = MaterialTheme.typography.bodyLarge,
            )
            TextButton(onClick = dismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("OK") }
        }
    }
}

@Composable
private fun Note(content: @Composable () -> Unit) {
    app.dadsdiary.ui.SpyCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

/** "Par 72 · 18 holes · Rating 71.3 · Slope 130", or null if none of it is known. */
fun scorecardLine(s: CourseSummary): String? = listOfNotNull(
    s.course.par?.let { "Par $it" },
    s.course.holes?.let { "$it holes" },
    s.course.courseRating?.let { "Rating $it" },
    s.course.slope?.let { "Slope $it" },
).joinToString(" · ").ifEmpty { null }

@Composable
private fun CourseRow(s: CourseSummary, handicap: Double?, onClick: () -> Unit) {
    val c = s.course
    app.dadsdiary.ui.SpyCard(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)
            .clickable(onClickLabel = "Open this course", onClick = onClick),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            // Name with his rating as a gold badge beside it; the details get the full width below.
            Row(verticalAlignment = Alignment.Top) {
                Text(c.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                c.myRating?.let { RatingBadge(it) }
            }
            val where = listOfNotNull(s.miles?.let(Geo::milesText), c.town, if (c.privateClub) "Members only" else null)
            if (where.isNotEmpty()) Text(where.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            Text(
                scorecardLine(s) ?: "Scorecard not filled in",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (s.played) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    val n = s.rounds.size
                    Text(
                        if (n > 0) "Played · $n round${if (n == 1) "" else "s"}" else "Played",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                s.bestScore?.let { best ->
                    val verdict = GolfStats.bestVerdict(s, handicap)?.let { ": ${it.text}" } ?: ""
                    Text("Best score $best$verdict", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** His score for the course out of 10, as a gold "8/10" badge. */
@Composable
private fun RatingBadge(rating: Int) {
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.padding(start = 10.dp).clearAndSetSemantics { contentDescription = "You rate it $rating out of 10" },
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp), verticalAlignment = Alignment.Bottom) {
            Text("$rating", style = MaterialTheme.typography.titleLarge)
            Text("/10", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 1.dp, bottom = 3.dp))
        }
    }
}

/** "Played · 3 rounds · Best score 84". */
fun playedLine(s: CourseSummary): String {
    val n = s.rounds.size
    val parts = mutableListOf("Played")
    if (n > 0) parts += "$n round${if (n == 1) "" else "s"}"
    s.bestScore?.let { parts += "Best score $it" }
    return parts.joinToString(" · ")
}
