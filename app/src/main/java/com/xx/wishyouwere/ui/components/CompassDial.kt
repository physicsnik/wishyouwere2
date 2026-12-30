package com.xx.wishyouwere.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.StampTerracotta

/**
 * Draws an interactive vintage brass compass dial with animated 360° rotating needle pointing
 * towards the target destination bearing.
 */
@Composable
fun CompassDial(
    bearingDeg: Double,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
    dialColor: Color = AmberGold,
    needleColor: Color = StampTerracotta,
) {
    val cardinalColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f).toArgb()
    val animatedBearing by animateFloatAsState(
        targetValue = bearingDeg.toFloat(),
        animationSpec = tween(durationMillis = 800),
        label = "compassRotation",
    )

    Canvas(modifier = modifier.size(size)) {
        val w = size.toPx()
        val h = size.toPx()
        val center = Offset(w / 2f, h / 2f)
        val radius = w * 0.42f

        // Outer brass ring
        drawCircle(
            color = dialColor,
            radius = radius,
            center = center,
            style = Stroke(width = 3f),
        )

        // Inner dashed ring
        drawCircle(
            color = dialColor.copy(alpha = 0.5f),
            radius = radius * 0.82f,
            center = center,
            style = Stroke(width = 1.5f),
        )

        // Cardinal direction markings (N, E, S, W)
        drawContext.canvas.nativeCanvas.apply {
            val paint = android.graphics.Paint().apply {
                color = cardinalColor
                textSize = radius * 0.28f
                textAlign = android.graphics.Paint.Align.CENTER
                isFakeBoldText = true
            }

            drawText("N", center.x, center.y - radius * 0.52f, paint)
            drawText("S", center.x, center.y + radius * 0.72f, paint)
            drawText("E", center.x + radius * 0.65f, center.y + radius * 0.10f, paint)
            drawText("W", center.x - radius * 0.65f, center.y + radius * 0.10f, paint)
        }

        // Animated rotating compass needle pointing to target bearing
        rotate(degrees = animatedBearing, pivot = center) {
            val nLen = radius * 0.75f
            val nWidth = radius * 0.22f

            // North/Bearing pointer (Red/Terracotta)
            val northPath = Path().apply {
                moveTo(center.x, center.y - nLen)
                lineTo(center.x + nWidth, center.y)
                lineTo(center.x, center.y)
                close()
            }
            drawPath(path = northPath, color = needleColor)

            val northShadePath = Path().apply {
                moveTo(center.x, center.y - nLen)
                lineTo(center.x - nWidth, center.y)
                lineTo(center.x, center.y)
                close()
            }
            drawPath(path = northShadePath, color = needleColor.copy(alpha = 0.75f))

            // South pointer (Dark Charcoal)
            val southPath = Path().apply {
                moveTo(center.x, center.y + nLen)
                lineTo(center.x + nWidth, center.y)
                lineTo(center.x, center.y)
                close()
            }
            drawPath(path = southPath, color = Color(0xFF38283A))

            val southShadePath = Path().apply {
                moveTo(center.x, center.y + nLen)
                lineTo(center.x - nWidth, center.y)
                lineTo(center.x, center.y)
                close()
            }
            drawPath(path = southShadePath, color = Color(0xFF231E1A))
        }

        // Center brass pivot dot
        drawCircle(color = dialColor, radius = radius * 0.18f, center = center)
        drawCircle(color = Color(0xFF231E1A), radius = radius * 0.08f, center = center)
    }
}
