package app.dadsdiary.settings

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.dadsdiary.ui.AppTextSize
import app.dadsdiary.ui.GunBarrel
import kotlinx.coroutines.delay

/** Taps in a row, each within this long of the last, that set it off. */
private const val TAPS = 7
private const val TAP_GAP_MS = 1_500L

/**
 * The Q Branch emblem at the foot of the page. Nothing to see here… unless it's tapped seven
 * times in a row, when the self-destruct sequence starts. (It's a joke: nothing is touched.)
 */
@Composable
fun QBranchEmblem(modifier: Modifier = Modifier) {
    var taps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }
    var destructing by remember { mutableStateOf(false) }
    Box(
        modifier
            .size(72.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                val now = System.currentTimeMillis()
                taps = if (now - lastTap <= TAP_GAP_MS) taps + 1 else 1
                lastTap = now
                if (taps >= TAPS) { taps = 0; destructing = true }
            }
            .semantics { contentDescription = "Q Branch emblem" },
        contentAlignment = Alignment.Center,
    ) {
        GunBarrel(Modifier, size = 56.dp)
    }
    if (destructing) SelfDestruct(onDone = { destructing = false })
}

@Composable
private fun SelfDestruct(onDone: () -> Unit) {
    var count by remember { mutableIntStateOf(5) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        while (count > 0) {
            app.dadsdiary.sound.SoundEffects.play(context, app.dadsdiary.sound.Sfx.Beep)
            delay(1_000)
            count--
        }
        app.dadsdiary.sound.SoundEffects.play(context, app.dadsdiary.sound.Sfx.Boom)
    }
    val flash by rememberInfiniteTransition(label = "alarm").animateFloat(
        initialValue = 0.35f, targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "flash",
    )
    val alarmRed = Color(0xFFB00020)
    Dialog(
        onDismissRequest = { if (count == 0) onDone() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        AppTextSize {
            Box(
                Modifier.fillMaxSize().background(if (count > 0) alarmRed.copy(alpha = flash) else Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(28.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (count > 0) {
                        Text(
                            "SELF-DESTRUCT SEQUENCE ACTIVATED",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            "$count",
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = MaterialTheme.typography.displayLarge.fontSize * 2),
                            color = Color.White,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Black,
                        )
                        Text("This message will self-destruct.", style = MaterialTheme.typography.bodyLarge, color = Color.White, textAlign = TextAlign.Center)
                    } else {
                        GunBarrel(Modifier, size = 120.dp)
                        Text(
                            "Only joking, Agent.",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            "Your files are safe. Q sends his apologies.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        )
                        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Text("Phew", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}
