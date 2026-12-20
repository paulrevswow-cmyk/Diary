package app.dadsdiary.sos

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.SportsBar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.outlined.SportsBar
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsdiary.data.PubVisit
import app.dadsdiary.golf.Geo
import app.dadsdiary.today.longText
import app.dadsdiary.ui.EmptyState
import app.dadsdiary.ui.ScreenHeader
import app.dadsdiary.ui.SectionTitle
import app.dadsdiary.ui.SpyAlertDialog
import java.time.LocalDate

/**
 * The Holts pub passport: a gold stamp for every Joseph Holt pub he's been to, and the whole list
 * underneath to tick off. Tapping a pub stamps it (or takes the stamp away again).
 */
@Composable
fun PassportScreen(vm: SosViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    val pubs by vm.allPubs.collectAsStateWithLifecycle()
    val visits by vm.visits.collectAsStateWithLifecycle()
    val here by vm.here.collectAsStateWithLifecycle()
    val justStamped by vm.justStamped.collectAsStateWithLifecycle()
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    var showMap by rememberSaveable { mutableStateOf(false) }

    val all = pubs.orEmpty()
    val stamped = Passport.stamped(all, visits)
    val entries = Passport.entries(all, visits, here?.place)

    if (showMap) {
        PubMapScreen(vm, onStamp = { asking = it.key }, onBack = { showMap = false }, modifier = modifier)
    } else Column(modifier.fillMaxSize()) {
        ScreenHeader("Pub passport", onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "count") { Tally(stamped.size, all.size) }
            item(key = "map") {
                androidx.compose.material3.OutlinedButton(
                    onClick = { showMap = true },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).heightIn(min = 52.dp),
                ) {
                    Icon(Icons.Filled.Map, contentDescription = null)
                    Text("  See them on a map", style = MaterialTheme.typography.titleMedium)
                }
            }
            if (stamped.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        Icons.Filled.SportsBar, "No stamps yet",
                        "Tap a pub below once you've been, or stamp it on the SOS page when you're there.",
                    )
                }
            } else {
                // Three stamps to a row, like a passport page.
                items(stamped.chunked(3), key = { row -> "stamps:" + row.first().first.key }) { row ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                        row.forEach { (pub, visit) -> Stamp(pub, visit, fresh = pub.key == justStamped, onClick = { asking = pub.key }, modifier = Modifier.weight(1f)) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            item(key = "top") { TopPubs(visits) }
            item(key = "list-title") {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle("Every Holts pub")
                    Text(
                        if (here != null) "Nearest first. Tap a pub to stamp it." else "Tap a pub to stamp it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
            }
            items(entries, key = { it.pub.key }) { e -> PubRow(e) { asking = e.pub.key } }
        }
    }

    val pub = asking?.let { k -> all.firstOrNull { it.key == k } }
    if (pub != null) {
        val visit = visits.firstOrNull { it.pubKey == pub.key }
        if (visit == null) {
            SpyAlertDialog(
                onDismissRequest = { asking = null },
                title = { Text("Been to the ${pub.name}?") },
                text = { Text("Stamp it in your passport with today's date.", style = MaterialTheme.typography.bodyLarge) },
                confirmButton = { TextButton(onClick = { vm.stamp(pub); asking = null }) { Text("Stamp it") } },
                dismissButton = { TextButton(onClick = { asking = null }) { Text("Cancel") } },
            )
        } else {
            VerdictDialog(
                pub, visit,
                onSave = { rating, note -> vm.setVerdict(pub, rating, note); asking = null },
                onRemove = { vm.unstamp(pub); asking = null },
                onDismiss = { asking = null },
            )
        }
    }
}

/** His verdict on a pub he's stamped: pints out of 5 and a note, or take the stamp out. */
@Composable
private fun VerdictDialog(pub: Pub, visit: PubVisit, onSave: (Int?, String?) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    var rating by rememberSaveable(pub.key) { mutableStateOf(visit.rating) }
    var note by rememberSaveable(pub.key) { mutableStateOf(visit.note.orEmpty()) }
    var confirmRemove by rememberSaveable(pub.key) { mutableStateOf(false) }
    if (confirmRemove) {
        SpyAlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Take the stamp out?") },
            text = { Text("The ${pub.name} comes out of your passport, verdict and all.", style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton(onClick = { confirmRemove = false }) { Text("Keep it") } },
            dismissButton = { TextButton(onClick = onRemove) { Text("Take it out", color = MaterialTheme.colorScheme.error) } },
        )
        return
    }
    SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pub.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stamped on ${LocalDate.parse(visit.date).longText()}.", style = MaterialTheme.typography.bodyLarge)
                Text("YOUR VERDICT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Pints(rating, onRate = { rating = if (rating == it) null else it })
                Text(
                    rating?.let { "$it out of 5 pints. Tap again to clear." } ?: "Tap the pints to rate it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("A note (if you like)", style = MaterialTheme.typography.bodyLarge)
                // A fixed width: a stretching text box in a dialog trips up the screen tests.
                androidx.compose.material3.OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(120) },
                    modifier = Modifier.width(220.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    placeholder = { Text("Best Bitter in Bolton") },
                    maxLines = 3,
                )
                TextButton(onClick = { confirmRemove = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Take the stamp out", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(rating, note) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Five pint glasses to tap: gold up to the rating, outlined after. */
@Composable
private fun Pints(rating: Int?, onRate: (Int) -> Unit) {
    Row {
        (1..5).forEach { n ->
            val on = rating != null && n <= rating
            androidx.compose.material3.IconButton(onClick = { onRate(n) }, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (on) Icons.Filled.SportsBar else Icons.Outlined.SportsBar,
                    contentDescription = "$n out of 5" + if (rating == n) ", chosen" else "",
                    tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}

/** Small gold pints for a rating, for lists. */
@Composable
fun PintsShown(rating: Int, modifier: Modifier = Modifier) {
    Row(modifier.clearAndSetSemantics { contentDescription = "$rating out of 5 pints" }) {
        (1..5).forEach { n ->
            Icon(
                if (n <= rating) Icons.Filled.SportsBar else Icons.Outlined.SportsBar,
                contentDescription = null,
                tint = if (n <= rating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** His best-rated pubs: up to five, highest first (earliest visit first on a tie). */
@Composable
private fun TopPubs(visits: List<PubVisit>) {
    val top = visits.filter { it.rating != null }.sortedWith(compareByDescending<PubVisit> { it.rating }.thenBy { it.date }).take(5)
    if (top.isEmpty()) return
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Your top pubs")
        top.forEachIndexed { i, v ->
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.semantics(mergeDescendants = true) { }) {
                Text("${i + 1}", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(24.dp))
                Column(Modifier.weight(1f)) {
                    Text(v.name, style = MaterialTheme.typography.titleMedium)
                    PintsShown(v.rating ?: 0)
                    v.note?.let { Text("“$it”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

@Composable
private fun Tally(done: Int, of: Int) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("HOLTS PUBS VISITED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(if (of > 0) "$done of $of" else "$done", style = MaterialTheme.typography.headlineMedium)
        if (of > 0) {
            LinearProgressIndicator(
                progress = { done.toFloat() / of },
                modifier = Modifier.fillMaxWidth().height(12.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

/** A round gold passport stamp: the pub's initials, slightly tilted, with its name and date underneath. */
@Composable
private fun Stamp(pub: Pub, visit: PubVisit, fresh: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(if (fresh) 1.8f else 1f) }
    val fade = remember { Animatable(if (fresh) 0f else 1f) }
    LaunchedEffect(fresh) {
        if (fresh) {
            fade.animateTo(1f)
            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }
    val gold = MaterialTheme.colorScheme.primary
    val date = LocalDate.parse(visit.date)
    Column(
        modifier.clickable(onClick = onClick).padding(4.dp).clearAndSetSemantics {
            contentDescription = "${pub.name}, stamped ${date.longText()}" + (visit.rating?.let { ", $it out of 5 pints" } ?: "")
            onClick(label = "Your verdict") { onClick(); true }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(84.dp)
                .graphicsLayer {
                    scaleX = scale.value; scaleY = scale.value; alpha = fade.value
                    rotationZ = Passport.tilt(pub.key)
                }
                .border(3.dp, gold, CircleShape).padding(6.dp).border(1.dp, gold, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("HOLTS", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing * 0.4f), color = gold, maxLines = 1)
                Text(Passport.initials(pub.name), style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black, color = gold, maxLines = 1)
            }
        }
        Text(pub.name, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text(shortDate(date), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun shortDate(d: LocalDate) = d.format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.UK))

@Composable
private fun PubRow(e: PassportEntry, onClick: () -> Unit) {
    val where = listOfNotNull(e.miles?.let(Geo::milesText), Passport.town(e.pub)).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(onClickLabel = if (e.visit == null) "Stamp it" else "Change the stamp", role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // A filled gold circle with a tick once stamped; an empty ring until then.
        if (e.visit != null) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Check, contentDescription = "Stamped", modifier = Modifier.padding(5.dp))
            }
        } else {
            Box(Modifier.size(32.dp).border(2.dp, MaterialTheme.colorScheme.outline, CircleShape).clearAndSetSemantics { contentDescription = "Not yet" })
        }
        Column(Modifier.weight(1f)) {
            Text(e.pub.name, style = MaterialTheme.typography.titleMedium)
            if (where.isNotEmpty()) Text(where, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider()
}
