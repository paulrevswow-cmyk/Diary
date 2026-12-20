package app.dadsdiary.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.dadsdiary.ui.theme.Spy

/**
 * The opening titles: the gun barrel turns and swings in on black, then rushes forward as it fades
 * into the app. Under a second, only once each time the app starts, and skipped when the phone's
 * animations are turned off. The app is already there underneath, so nothing waits for it.
 */
@Composable
fun OpeningTitles(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var done by rememberSaveable {
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        mutableStateOf(scale == 0f)
    }
    Box(Modifier.fillMaxSize()) {
        content()
        if (!done) {
            val progress = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                progress.animateTo(1f, tween(DURATION_MS, easing = LinearEasing))
                done = true
            }
            val p = progress.value
            // 0 to 0.6: the barrel turns into place. 0.6 to 1: it rushes forward and fades away.
            val turn = FastOutSlowInEasing.transform((p / 0.6f).coerceAtMost(1f))
            val fade = ((p - 0.6f) / 0.4f).coerceIn(0f, 1f)
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = 1f - fade }.background(Spy.Black).clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                // December: snow falling past the barrel.
                if (Festive.snowing(java.time.LocalDate.now())) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { snow(t = 1.5f + p * 1.2f) }
                }
                GunBarrel(
                    Modifier.graphicsLayer {
                        val size = 0.55f + 0.45f * turn + 2.5f * fade * fade
                        scaleX = size
                        scaleY = size
                        rotationZ = -120f * (1f - turn)
                    },
                    size = 200.dp,
                )
            }
        }
    }
}

private const val DURATION_MS = 900
