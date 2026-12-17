package app.dadsdiary.swim

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Column chart of metres per bar. One series, so one colour and no legend.
 * Bars are capped at 24dp wide with 4dp rounded tops, square at the baseline;
 * gridlines are hairlines. Tapping a bar selects it (the screen shows its exact
 * figure above the chart); the swim list below is the table view.
 */
@Composable
fun SwimChart(
    bars: List<ChartBar>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    /** This month or year: drawn brighter than the rest. */
    current: Int? = null,
) {
    val bestColor = MaterialTheme.colorScheme.onSurfaceVariant
    val best = bars.indices.filter { bars[it].metres > 0 }.maxByOrNull { bars[it].metres }
    val measurer = rememberTextMeasurer()
    val barColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val baselineColor = MaterialTheme.colorScheme.outline
    val axisText = TextStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    val ticks = SwimStats.niceTicks(bars.maxOfOrNull { it.metres } ?: 0)
    val top = ticks.last().toFloat()

    Canvas(
        modifier.fillMaxWidth().height(220.dp)
            .semantics { contentDescription = description }
            .pointerInput(bars) {
                detectTapGestures { pos ->
                    val left = 48.dp.toPx()
                    val slot = (size.width - left) / bars.size
                    val i = ((pos.x - left) / slot).toInt()
                    onSelect(if (pos.x >= left && i in bars.indices && i != selected) i else null)
                }
            },
    ) {
        val left = 48.dp.toPx()
        val bottomLabels = 24.dp.toPx()
        val plotTop = 8.dp.toPx()
        val plotBottom = size.height - bottomLabels
        val plotHeight = plotBottom - plotTop
        val slot = (size.width - left) / bars.size
        val barWidth = minOf(24.dp.toPx(), slot * 0.6f)
        val radius = 4.dp.toPx()

        // Gridlines and y labels.
        for (t in ticks) {
            val y = plotBottom - plotHeight * (t / top)
            drawLine(gridColor, Offset(left, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            val label = measurer.measure(SwimStats.axisLabel(t, ticks.last()), axisText)
            drawText(label, topLeft = Offset(left - 6.dp.toPx() - label.size.width, y - label.size.height / 2f))
        }

        // Use short labels (J F M…, '17 '18…) when the long ones won't fit.
        val longFits = bars.all { measurer.measure(it.label, axisText).size.width < slot - 4.dp.toPx() }
        bars.forEachIndexed { i, bar ->
            val cx = left + slot * i + slot / 2f
            if (bar.metres > 0) {
                val h = plotHeight * (bar.metres / top)
                // The current bar is full gold; the others a little softer so it stands out.
                // A tapped bar takes over: it's full, the rest fade right back.
                val alpha = when {
                    selected != null -> if (selected == i) 1f else 0.35f
                    current == null || current == i -> 1f
                    else -> 0.7f
                }
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = cx - barWidth / 2, top = plotBottom - h, right = cx + barWidth / 2, bottom = plotBottom,
                            topLeftCornerRadius = CornerRadius(radius), topRightCornerRadius = CornerRadius(radius),
                            bottomLeftCornerRadius = CornerRadius.Zero, bottomRightCornerRadius = CornerRadius.Zero,
                        ),
                    )
                }
                drawPath(path, barColor.copy(alpha = alpha))
            }
            val text = measurer.measure(if (longFits) bar.label else bar.shortLabel, axisText)
            drawText(text, topLeft = Offset(cx - text.size.width / 2f, plotBottom + 4.dp.toPx()))
        }
        // The best bar's height, as a dashed line right across: is this month near it?
        if (best != null) {
            val y = plotBottom - plotHeight * (bars[best].metres / top)
            drawLine(
                bestColor, Offset(left, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
        }
        // Baseline.
        drawLine(baselineColor, Offset(left, plotBottom), Offset(size.width, plotBottom), strokeWidth = 1.dp.toPx())
    }
}

