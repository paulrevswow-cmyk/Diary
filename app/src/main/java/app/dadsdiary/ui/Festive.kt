package app.dadsdiary.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.MonthDay
import kotlin.math.sin

/** Christmas in the field: when it snows, and the card from HQ. */
object Festive {
    /** Snow on the opening titles all through December. */
    fun snowing(date: LocalDate): Boolean = date.monthValue == 12

    /** Christmas Eve to Boxing Day: the card from HQ (once a year). */
    fun cardDay(date: LocalDate): Boolean = date.monthValue == 12 && date.dayOfMonth in 24..26

    /** Special operation names for the big days. */
    fun codename(date: LocalDate): String? = when (MonthDay.from(date)) {
        MonthDay.of(12, 24) -> "OPERATION SILENT NIGHT"
        MonthDay.of(12, 25) -> "OPERATION MISTLETOE"
        MonthDay.of(12, 26) -> "OPERATION COLD TURKEY"
        MonthDay.of(12, 31) -> "OPERATION AULD LANG SYNE"
        else -> null
    }
}

/**
 * Snowflakes drawn for a moment [t] seconds into the fall. Each flake has its own size, speed
 * and drift, from its number, so the same [t] always looks the same.
 */
fun DrawScope.snow(t: Float, flakes: Int = 70, color: Color = Color.White) {
    repeat(flakes) { i ->
        val seed = (i * 7919) % 1000 / 1000f
        val seed2 = (i * 104729) % 1000 / 1000f
        val r = (1.5f + 3.5f * seed2).dp.toPx()
        val speed = 0.06f + 0.12f * seed // screens per second
        val y = ((seed2 + t * speed) % 1f) * (size.height + 2 * r) - r
        val x = (seed + 0.03f * sin(t * (0.8f + seed) + i)) * size.width
        drawCircle(color.copy(alpha = 0.55f + 0.4f * seed2), r, Offset(x, y))
    }
}

/** HQ's Christmas card, with snow falling over it. */
@Composable
fun ChristmasCard(onDismiss: () -> Unit) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        // Snows for a minute, then settles, so the phone isn't kept busy.
        while (t < 60f) withFrameNanos { t = (it - start) / 1e9f }
    }
    SpyAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Season's greetings, Agent", textAlign = TextAlign.Center) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth().height(130.dp).clipToBounds().clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                    GunBarrel(size = 110.dp)
                    Canvas(Modifier.matchParentSize()) { snow(t, flakes = 40) }
                }
                Text(
                    "Merry Christmas from everyone at HQ. Put your feet up: the files can wait till Boxing Day.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "Q has hidden the mince pies. Shaken, not stirred.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cheers, Q") } },
    )
}
