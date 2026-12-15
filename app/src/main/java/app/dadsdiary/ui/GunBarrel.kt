package app.dadsdiary.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsdiary.ui.theme.Spy

/** A spy-film style view down a rifled barrel: dark rings, spiral grooves, a gold rim. Decorative only. */
@Composable
fun GunBarrel(modifier: Modifier = Modifier, size: Dp = 180.dp) {
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = center
        drawCircle(Brush.radialGradient(listOf(Spy.Steel, Spy.Graphite, Spy.Black), c, r), r, c)
        // Rings getting smaller down the barrel.
        for (i in 1..5) {
            drawCircle(Spy.Black.copy(alpha = 0.55f), r * (1f - i * 0.14f), c, style = Stroke(width = r * 0.035f))
        }
        // Rifling: eight curved grooves.
        for (k in 0 until 8) {
            rotate(k * 45f, c) {
                val p = Path().apply {
                    moveTo(c.x, c.y - r * 0.95f)
                    quadraticTo(c.x + r * 0.55f, c.y - r * 0.55f, c.x + r * 0.12f, c.y - r * 0.2f)
                }
                drawPath(p, Spy.Black.copy(alpha = 0.6f), style = Stroke(width = r * 0.04f))
            }
        }
        drawCircle(Spy.Black, r * 0.2f, c)
        drawCircle(Spy.Gold, r * 0.2f, c, style = Stroke(width = r * 0.03f))
        drawCircle(Spy.Gold, r - r * 0.025f, c, style = Stroke(width = r * 0.05f))
        drawCircle(Spy.PaleGold, r * 0.04f, Offset(c.x, c.y))
    }
}
