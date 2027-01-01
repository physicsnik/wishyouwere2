package com.xx.wishyouwere.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.StampTerracotta
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val originXFrac: Float,
    val originYFrac: Float,
    val vx: Float,
    val vy: Float,
    val width: Float,
    val height: Float,
    val spinDeg: Float,
    val startRotDeg: Float,
    val color: Color,
    val isCircle: Boolean,
)

/**
 * Festive vintage-palette confetti burst + embossed golden seal celebration overlay.
 * Used for Perfect 1000/1000 Exact Pins and 40-Card Survival Gauntlet Victories.
 */
@Composable
fun CelebrationOverlay(
    visible: Boolean,
    emoji: String,
    title: String,
    subtitle: String,
    rewardPill: String,
    durationMs: Int = 2600,
    particleCount: Int = 56,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    val particles = remember(particleCount, title) {
        val rng = Random(title.hashCode() xor particleCount)
        val palette = listOf(
            AmberGold,
            StampTerracotta,
            ForestGreen,
            Color(0xFFF3D27A),
            Color(0xFF4F7A8A),
            Color(0xFFE79A5B),
        )
        List(particleCount) { idx ->
            val angle = rng.nextDouble(0.0, PI * 2.0)
            val speed = rng.nextDouble(0.24, 0.85)
            ConfettiParticle(
                originXFrac = 0.5f + rng.nextFloat() * 0.16f - 0.08f,
                originYFrac = 0.34f + rng.nextFloat() * 0.12f - 0.06f,
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed - 0.38).toFloat(),
                width = rng.nextDouble(7.0, 14.0).toFloat(),
                height = rng.nextDouble(5.0, 10.0).toFloat(),
                spinDeg = rng.nextDouble(-540.0, 540.0).toFloat(),
                startRotDeg = rng.nextDouble(0.0, 360.0).toFloat(),
                color = palette[idx % palette.size],
                isCircle = idx % 4 == 0,
            )
        }
    }

    LaunchedEffect(visible, title) {
        if (visible) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            )
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(180)) + scaleIn(
            initialScale = 0.84f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ),
        exit = fadeOut(animationSpec = tween(260)) + scaleOut(targetScale = 0.94f),
        modifier = modifier.fillMaxSize(),
    ) {
        val t = progress.value
        val colors = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("celebration_overlay")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val fadeAlpha = when {
                    t < 0.72f -> 1f
                    else -> ((1f - t) / 0.28f).coerceIn(0f, 1f)
                }
                particles.forEach { p ->
                    val px = size.width * (p.originXFrac + p.vx * t * 0.9f)
                    val py = size.height * (p.originYFrac + p.vy * t * 0.85f + 0.55f * t * t)
                    if (py in -30f..(size.height + 30f) && px in -30f..(size.width + 30f)) {
                        val c = p.color.copy(alpha = fadeAlpha * 0.95f)
                        rotate(degrees = p.startRotDeg + p.spinDeg * t, pivot = Offset(px, py)) {
                            if (p.isCircle) {
                                drawCircle(color = c, radius = p.width * 0.45f, center = Offset(px, py))
                            } else {
                                drawRect(
                                    color = c,
                                    topLeft = Offset(px - p.width / 2f, py - p.height / 2f),
                                    size = Size(p.width, p.height),
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 360.dp),
                shape = RoundedCornerShape(22.dp),
                color = colors.surface.copy(alpha = 0.97f),
                border = BorderStroke(2.2.dp, AmberGold),
                shadowElevation = 14.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = emoji,
                        style = MaterialTheme.typography.displaySmall,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = AmberGold.copy(alpha = 0.2f),
                        border = BorderStroke(1.2.dp, AmberGold),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rewardPill,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}
