package com.example.androidreal_timestockwatchlist.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Line chart used both as the list sparkline and as the detail chart (with [filled]). */
@Composable
fun Sparkline(
    points: List<Float>,
    color: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    strokeWidth: Dp = 1.5.dp,
) {
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val min = points.min()
        val max = points.max()
        val range = (max - min).takeIf { it > 0f }
        val stepX = size.width / (points.size - 1)
        val inset = strokeWidth.toPx()
        val usableHeight = size.height - 2 * inset

        fun yFor(value: Float): Float =
            if (range == null) size.height / 2 else inset + usableHeight * (1f - (value - min) / range)

        val line = Path().apply {
            points.forEachIndexed { i, v ->
                val x = i * stepX
                if (i == 0) moveTo(x, yFor(v)) else lineTo(x, yFor(v))
            }
        }
        if (filled) {
            val area = Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(
                area,
                Brush.verticalGradient(
                    listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0f)),
                    startY = 0f,
                    endY = size.height,
                ),
            )
        }
        drawPath(line, color, style = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Dot on the latest price.
        drawCircle(color, radius = strokeWidth.toPx() * 1.6f, center = Offset(size.width, yFor(points.last())))
    }
}
