package com.xx.wishyouwere.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.game.Scoring

/**
 * Draws an authentic vintage postmark cancellation ink stamp with circular borders,
 * wavy postal lines, city label, and accuracy tier.
 */
@Composable
fun CancellationStamp(
    city: String,
    score: Int,
    modifier: Modifier = Modifier,
    stampColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
    size: Dp = 120.dp,
) {
    val stampText = Scoring.stampLabel(score).uppercase()

    Canvas(modifier = modifier.size(size)) {
        val w = size.toPx()
        val h = size.toPx()
        val centerX = w * 0.4f
        val centerY = h * 0.5f
        val radius = w * 0.35f

        // Outer circular postmark ring
        drawCircle(
            color = stampColor,
            radius = radius,
            center = Offset(centerX, centerY),
            style = Stroke(width = 3.5f),
        )

        // Inner dashed ring
        drawCircle(
            color = stampColor,
            radius = radius * 0.78f,
            center = Offset(centerX, centerY),
            style = Stroke(
                width = 1.8f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f),
            ),
        )

        // Center city text & score label using native canvas
        drawContext.canvas.nativeCanvas.apply {
            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.argb(
                    (stampColor.alpha * 255).toInt(),
                    (stampColor.red * 255).toInt(),
                    (stampColor.green * 255).toInt(),
                    (stampColor.blue * 255).toInt(),
                )
                textSize = radius * 0.28f
                textAlign = android.graphics.Paint.Align.CENTER
                isFakeBoldText = true
            }

            drawText(
                city.uppercase(),
                centerX,
                centerY - radius * 0.12f,
                paint,
            )

            paint.textSize = radius * 0.22f
            drawText(
                "$score PTS",
                centerX,
                centerY + radius * 0.25f,
                paint,
            )

            paint.textSize = radius * 0.16f
            paint.isFakeBoldText = false
            drawText(
                stampText,
                centerX,
                centerY + radius * 0.50f,
                paint,
            )
        }

        // Wavy cancellation lines on the right side of the postmark
        val waveStartX = centerX + radius + 4f
        val waveEndX = w * 0.98f
        val waveYCenter = centerY
        val waveSpacing = radius * 0.35f

        for (i in -2..2) {
            val yOffset = waveYCenter + (i * waveSpacing)
            val path = Path().apply {
                moveTo(waveStartX, yOffset)
                var currentX = waveStartX
                var toggle = true
                while (currentX < waveEndX) {
                    val nextX = (currentX + 16f).coerceAtMost(waveEndX)
                    val cpY = if (toggle) yOffset - 5f else yOffset + 5f
                    quadraticTo(currentX + 8f, cpY, nextX, yOffset)
                    currentX = nextX
                    toggle = !toggle
                }
            }
            drawPath(
                path = path,
                color = stampColor,
                style = Stroke(width = 2.2f, cap = StrokeCap.Round),
            )
        }
    }
}
