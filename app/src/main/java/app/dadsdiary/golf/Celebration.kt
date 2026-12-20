package app.dadsdiary.golf

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/** A score worth a fanfare. */
enum class Celebration(val shout: String, val line: String) {
    Birdie("BIRDIE!", "One under par. Shaken, not stirred."),
    Eagle("EAGLE!", "Two under par. Licence to thrill."),
    Albatross("ALBATROSS!", "Three under. Nobody does it better."),
    HoleInOne("HOLE IN ONE!", "The man with the golden tee."),
    ;

    companion object {
        /**
         * What to celebrate when a hole's score goes from [before] to [after]: only when it gets
         * better and lands under par (or is a hole in one), so taking a stroke off a bad hole
         * doesn't set it off, and each step down from par cheers once.
         */
        fun of(before: Int?, after: Int?, par: Int?): Celebration? {
            if (after == null || (before != null && after >= before)) return null
            if (after == 1) return HoleInOne
            if (par == null) return null
            return when (after - par) {
                -1 -> Birdie
                -2 -> Eagle
                in Int.MIN_VALUE..-3 -> Albatross
                else -> null
            }
        }
    }
}

/**
 * A gold burst with the shout in the middle, over the scorecard for a moment. It ignores taps, so
 * the scorecard can still be used under it. [seq] goes up with each new celebration.
 */
@Composable
fun CelebrationBurst(celebration: Celebration, seq: Int, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val pop = remember(seq) { Animatable(0.3f) }
    val rays = remember(seq) { Animatable(0f) }
    val fade = remember(seq) { Animatable(1f) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(seq) {
        app.dadsdiary.sound.SoundEffects.play(
            context,
            if (celebration == Celebration.HoleInOne || celebration == Celebration.Albatross) app.dadsdiary.sound.Sfx.BigFanfare else app.dadsdiary.sound.Sfx.Fanfare,
        )
        launch { pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        launch { rays.animateTo(1f, tween(900, easing = LinearEasing)) }
        delay(if (celebration == Celebration.HoleInOne) 2_600 else 1_600)
        fade.animateTo(0f, tween(400))
        onDone()
    }
    val gold = MaterialTheme.colorScheme.primary
    val big = celebration == Celebration.HoleInOne || celebration == Celebration.Albatross
    Box(modifier.fillMaxSize().graphicsLayer { alpha = fade.value }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(if (big) 340.dp else 280.dp)) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension / 2
            val n = if (big) 24 else 16
            repeat(n) { i ->
                val a = (i * 2 * Math.PI / n).toFloat()
                val from = r * (0.35f + 0.45f * rays.value)
                val to = r * (0.5f + 0.5f * rays.value)
                val d = Offset(cos(a), sin(a))
                drawLine(
                    gold.copy(alpha = 1f - rays.value * 0.7f), c + d * from, c + d * to,
                    strokeWidth = (if (i % 2 == 0) 6 else 3).dp.toPx(), cap = StrokeCap.Round,
                )
            }
        }
        // A plain Box, not a Surface: a Surface would swallow taps meant for the scorecard.
        val shape = RoundedCornerShape(18.dp)
        Box(
            Modifier
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .shadow(8.dp, shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape)
                .border(3.dp, gold, shape)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    celebration.shout,
                    style = if (big) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineLarge,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    color = gold,
                    textAlign = TextAlign.Center,
                )
                Text(celebration.line, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            }
        }
    }
}
