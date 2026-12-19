package app.dadsdiary.swim

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.dadsdiary.ui.SectionTitle
import app.dadsdiary.ui.SpyCard

/**
 * "The long swim": all his metres as one trip round the Irish Sea, with the stops passed in gold,
 * a swimmer where he's got to, and the stops still ahead. The full route folds away to keep the
 * Training page short.
 */
@Composable
fun SwimJourneyCard(totalMetres: Long, poolMetres: Int) {
    val p = SwimJourney.position(totalMetres)
    var showRoute by rememberSaveable { mutableStateOf(false) }
    SpyCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("THE LONG SWIM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                SectionTitle(SwimJourney.TITLE + if (p.lapsDone > 0) ", lap ${p.lapsDone + 1}" else "")
                Text(
                    "Every metre you've swum, laid end to end from Salford Quays.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(SwimJourney.summary(p), style = MaterialTheme.typography.titleMedium)
                val channels = SwimJourney.channels(totalMetres)
                val lengths = totalMetres / poolMetres.coerceAtLeast(1)
                Text(
                    (if (channels > 0) "That's the English Channel ${times(channels)}, or " else "That's ") +
                        "${"%,d".format(lengths)} lengths of a $poolMetres m pool.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (showRoute) Route(p)
            TextButton(onClick = { showRoute = !showRoute }) { Text(if (showRoute) "Hide the route" else "Show the route") }
        }
    }
}

private fun times(n: Long) = when (n) {
    1L -> "once"
    2L -> "twice"
    else -> "%,d times".format(n)
}

/** The stops down the left with a line joining them: gold where he's been, grey ahead. */
@Composable
private fun Route(p: JourneyPosition) {
    val gold = MaterialTheme.colorScheme.primary
    val grey = MaterialTheme.colorScheme.outlineVariant
    Column {
        SwimJourney.STOPS.forEachIndexed { i, stop ->
            val reached = i <= p.lastStop
            // The line leaving this stop is gold only if he's gone past the next one too.
            val lineBelow = when {
                i == SwimJourney.STOPS.lastIndex -> null
                i < p.lastStop -> gold
                else -> grey
            }
            RouteRow(
                dotFilled = reached, lineAbove = if (i == 0) null else if (reached) gold else grey,
                lineBelow = if (i == p.lastStop && i != SwimJourney.STOPS.lastIndex) gold else lineBelow,
            ) {
                Text(stop.name, style = MaterialTheme.typography.titleMedium, fontWeight = if (reached) FontWeight.Bold else null)
                Text(
                    if (i == 0) "Start" else "${"%,d".format(stop.km)} km · ${stop.via}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (i == p.lastStop && i != SwimJourney.STOPS.lastIndex) {
                // The swimmer, between the last stop reached and the next.
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(Modifier.width(36.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxHeight().width(36.dp)) {
                            val x = size.width / 2
                            drawLine(gold, Offset(x, 0f), Offset(x, size.height / 2), strokeWidth = 4.dp.toPx())
                            drawLine(grey, Offset(x, size.height / 2), Offset(x, size.height), strokeWidth = 4.dp.toPx())
                        }
                        Icon(Icons.Filled.Pool, contentDescription = null, tint = gold, modifier = Modifier.size(28.dp))
                    }
                    Text(
                        "You are here: ${SwimJourney.kmText(p.kmToNext)} to go",
                        style = MaterialTheme.typography.bodyLarge,
                        color = gold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteRow(dotFilled: Boolean, lineAbove: Color?, lineBelow: Color?, content: @Composable () -> Unit) {
    val gold = MaterialTheme.colorScheme.primary
    val ring = MaterialTheme.colorScheme.outline
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Canvas(Modifier.width(36.dp).fillMaxHeight().clearAndSetSemantics { }) {
            val x = size.width / 2
            val dotY = 14.dp.toPx()
            val r = 7.dp.toPx()
            lineAbove?.let { drawLine(it, Offset(x, 0f), Offset(x, dotY - r), strokeWidth = 4.dp.toPx()) }
            lineBelow?.let { drawLine(it, Offset(x, dotY + r), Offset(x, size.height), strokeWidth = 4.dp.toPx()) }
            if (dotFilled) drawCircle(gold, r, Offset(x, dotY)) else drawCircle(ring, r, Offset(x, dotY), style = Stroke(2.dp.toPx()))
        }
        Column(Modifier.padding(start = 10.dp, bottom = 12.dp)) { content() }
    }
}
