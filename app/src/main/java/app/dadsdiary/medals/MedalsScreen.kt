package app.dadsdiary.medals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsdiary.today.longText
import app.dadsdiary.ui.ScreenHeader
import app.dadsdiary.ui.SectionTitle
import app.dadsdiary.ui.SpyAlertDialog
import java.time.LocalDate

/** The medal case: every commendation, earned ones in gold with the day, the rest with how to earn them. */
@Composable
fun MedalsScreen(earned: Map<String, LocalDate?>, onBack: () -> Unit, modifier: Modifier = Modifier) {
    BackHandler(onBack = onBack)
    // The earned medal tapped on, to show what it was awarded for.
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    Column(modifier.fillMaxSize()) {
        ScreenHeader("Commendations", onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "tally") { Tally(Medals.ALL.count { it.id in earned }, Medals.ALL.size) }
            MedalGroup.entries.forEach { group ->
                val medals = Medals.ALL.filter { it.group == group }
                item(key = "title:${group.name}") {
                    SectionTitle(group.label, Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp))
                }
                // Two to a row, the pair the same height.
                items(medals.chunked(2), key = { row -> "row:" + row.first().id }) { row ->
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { m ->
                            MedalTile(
                                m, m.id in earned, earned[m.id], Modifier.weight(1f).fillMaxHeight(),
                                onClick = if (m.id in earned) ({ opened = m.id }) else null,
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    Medals.ALL.firstOrNull { it.id == opened }?.let { m ->
        MedalDetails(m, earned[m.id], onDismiss = { opened = null })
    }
}

/** What an earned medal was awarded for, and when. */
@Composable
private fun MedalDetails(medal: Medal, date: LocalDate?, onDismiss: () -> Unit) {
    SpyAlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.MilitaryTech, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp)) },
        title = { Text(medal.name, textAlign = TextAlign.Center) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("AWARDED FOR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(medal.how + ".", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "AWARDED ON",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(date?.longText() ?: "Earned", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Only what you've done since ${Medals.START.longText()} counts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun Tally(done: Int, of: Int) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).semantics(mergeDescendants = true) { },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("MEDALS EARNED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text("$done of $of", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Counting everything from ${Medals.START.longText()}.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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

@Composable
private fun MedalTile(medal: Medal, won: Boolean, date: LocalDate?, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val gold = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val line = when {
        won && date != null -> "Awarded ${date.longText()}"
        won -> "Awarded"
        else -> medal.how
    }
    val shape = RoundedCornerShape(14.dp)
    val color = MaterialTheme.colorScheme.surfaceContainerLow
    val border = androidx.compose.foundation.BorderStroke(if (won) 2.dp else 1.dp, if (won) gold else MaterialTheme.colorScheme.outlineVariant)
    val content: @Composable () -> Unit = {
        Column(
            Modifier.clearAndSetSemantics {
                contentDescription = "${medal.name}. " + if (won) "$line." else "Not yet earned. ${medal.how}."
            }.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier.size(52.dp).border(2.dp, if (won) gold else MaterialTheme.colorScheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (won) Icons.Filled.MilitaryTech else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = if (won) gold else dim,
                    modifier = Modifier.size(if (won) 32.dp else 24.dp),
                )
            }
            Text(
                medal.name,
                style = MaterialTheme.typography.titleMedium,
                color = if (won) MaterialTheme.colorScheme.onSurface else dim,
                textAlign = TextAlign.Center,
            )
            Text(line, style = MaterialTheme.typography.bodyMedium, color = dim, textAlign = TextAlign.Center)
        }
    }
    // Earned ones open to show what they were awarded for; the rest already say how to earn them.
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = color, border = border, content = content)
    } else {
        Surface(modifier = modifier, shape = shape, color = color, border = border, content = content)
    }
}

/** "Commendation awarded": shown when medals have been earned since Dad last looked. */
@Composable
fun NewMedalsDialog(medals: List<Medal>, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { app.dadsdiary.sound.SoundEffects.play(context, app.dadsdiary.sound.Sfx.Fanfare) }
    val shown = medals.take(6)
    SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (medals.size == 1) "Commendation awarded" else "${medals.size} commendations awarded") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (medals.size == 1) "For services to the Mission Log, Agent:" else "For services to the Mission Log, Agent, you've been awarded:",
                    style = MaterialTheme.typography.bodyLarge,
                )
                shown.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.MilitaryTech, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(m.name, style = MaterialTheme.typography.titleMedium)
                            Text(m.how, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (medals.size > shown.size) {
                    Text("…and ${medals.size - shown.size} more.", style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        confirmButton = { TextButton(onClick = onOpen) { Text("See my medals") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Carry on") } },
    )
}
