package com.xx.wishyouwere.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.game.GeoMath
import com.xx.wishyouwere.game.LatLon
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.StampTerracotta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

data class MapArc(
    val from: LatLon,
    val to: LatLon,
    val color: Color = StampTerracotta,
)

@Composable
fun WorldMapCanvas(
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    fitWorldInitially: Boolean = false,
    guessPin: LatLon? = null,
    targetPin: LatLon? = null,
    extraArcs: List<MapArc> = emptyList(),
    ghostPins: List<LatLon> = emptyList(),
    stampedPins: List<Pair<String, LatLon>> = emptyList(),
    onDropPin: ((LatLon) -> Unit)? = null,
    onStampedPinTap: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val pinHitRadiusPx = remember(density) { with(density) { 28.dp.toPx() } }
    var mapBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(Unit) {
        mapBitmap = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("world_map.webp").use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var initializedFit by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    fun computeBaseSize(size: IntSize): Pair<Float, Float> {
        val cw = size.width.toFloat().coerceAtLeast(1f)
        val ch = size.height.toFloat().coerceAtLeast(1f)
        return if (interactive && !fitWorldInitially) {
            // Height-fit so countries are large and easy to tap on portrait phones
            val baseH = ch
            val baseW = ch * GeoMath.MAP_ASPECT_RATIO
            baseW to baseH
        } else {
            // Width-fit so the entire world + all great-circle arcs stay cleanly visible
            val baseW = cw
            val baseH = cw / GeoMath.MAP_ASPECT_RATIO
            baseW to baseH
        }
    }

    fun clampOffset(raw: Offset, curScale: Float, size: IntSize): Offset {
        if (size.width == 0 || size.height == 0) return Offset.Zero
        val (baseW, baseH) = computeBaseSize(size)
        val maxX = max(0f, (baseW * curScale - size.width) / 2f)
        val maxY = max(0f, (baseH * curScale - size.height) / 2f)
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY),
        )
    }

    fun minZoomFor(size: IntSize): Float {
        if (!interactive || size.width == 0 || size.height == 0) return 1f
        if (fitWorldInitially) return 1f
        val (baseW, _) = computeBaseSize(size)
        return (size.width.toFloat() / baseW).coerceIn(0.25f, 1f)
    }

    val latestSize by rememberUpdatedState(containerSize)
    val latestScale by rememberUpdatedState(scale)
    val latestOffset by rememberUpdatedState(offset)
    val latestOnDropPin by rememberUpdatedState(onDropPin)
    val latestStampedPins by rememberUpdatedState(stampedPins)
    val latestOnStampedPinTap by rememberUpdatedState(onStampedPinTap)

    val imgBmp = remember(mapBitmap) { mapBitmap?.asImageBitmap() }

    Box(
        modifier = modifier
            .background(Color(0xFFB3CDD5))
            .clipToBounds()
            .onSizeChanged { newSize ->
                containerSize = newSize
                if (fitWorldInitially && !initializedFit && newSize.width > 0) {
                    scale = 1f
                    offset = Offset.Zero
                    initializedFit = true
                } else {
                    offset = clampOffset(offset, scale, newSize)
                }
            }
            .then(
                if (interactive) {
                    Modifier
                        .pointerInput(Unit) {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val size = latestSize
                                if (size.width == 0 || size.height == 0) return@detectTransformGestures
                                val oldScale = latestScale
                                val minS = minZoomFor(size)
                                val newScale = (oldScale * zoom).coerceIn(minS, 6.0f)
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val rel = centroid - center - latestOffset
                                val ratio = newScale / oldScale
                                val nextRaw = latestOffset + pan - rel * (ratio - 1f)
                                scale = newScale
                                offset = clampOffset(nextRaw, newScale, size)
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { tap ->
                                val size = latestSize
                                if (size.width == 0 || size.height == 0) return@detectTapGestures
                                val (baseW, baseH) = computeBaseSize(size)
                                val drawW = baseW * latestScale
                                val drawH = baseH * latestScale
                                val left = (size.width - drawW) / 2f + latestOffset.x
                                val top = (size.height - drawH) / 2f + latestOffset.y

                                val pinTapCb = latestOnStampedPinTap
                                val pins = latestStampedPins
                                if (pinTapCb != null && pins.isNotEmpty()) {
                                    var bestId: String? = null
                                    var bestDistSq = pinHitRadiusPx * pinHitRadiusPx
                                    for ((id, ll) in pins) {
                                        val (pnx, pny) = GeoMath.latLonToNormalized(ll.lat, ll.lon)
                                        val px = left + pnx * drawW
                                        val py = top + pny * drawH
                                        val dx = tap.x - px
                                        val dy = tap.y - py
                                        val distSq = dx * dx + dy * dy
                                        if (distSq <= bestDistSq) {
                                            bestDistSq = distSq
                                            bestId = id
                                        }
                                    }
                                    if (bestId != null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        pinTapCb(bestId)
                                        return@detectTapGestures
                                    }
                                }

                                val cb = latestOnDropPin ?: return@detectTapGestures
                                val nx = (tap.x - left) / drawW
                                val ny = (tap.y - top) / drawH
                                if (nx in 0f..1f && ny in 0f..1f) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    com.xx.wishyouwere.game.AudioEffects.playPinDropSfx()
                                    cb(GeoMath.normalizedToLatLon(nx, ny))
                                }
                            }
                        }
                } else {
                    Modifier
                },
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cw = size.width
            val ch = size.height
            val (baseW, baseH) = computeBaseSize(IntSize(cw.roundToInt(), ch.roundToInt()))
            val drawW = baseW * scale
            val drawH = baseH * scale
            val left = (cw - drawW) / 2f + offset.x
            val top = (ch - drawH) / 2f + offset.y

            if (imgBmp != null) {
                drawImage(
                    image = imgBmp,
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
                )
            }

            fun toScreen(ll: LatLon): Offset {
                val (nx, ny) = GeoMath.latLonToNormalized(ll.lat, ll.lon)
                return Offset(left + nx * drawW, top + ny * drawH)
            }

            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
            val allArcs = buildList {
                addAll(extraArcs)
                if (guessPin != null && targetPin != null) {
                    add(MapArc(guessPin, targetPin, StampTerracotta))
                }
            }

            allArcs.forEach { arc ->
                val segs = GeoMath.greatCircleSegments(arc.from.lat, arc.from.lon, arc.to.lat, arc.to.lon)
                segs.forEach { seg ->
                    val path = Path()
                    seg.forEachIndexed { idx, (nx, ny) ->
                        val p = Offset(left + nx * drawW, top + ny * drawH)
                        if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                    drawPath(
                        path = path,
                        color = arc.color,
                        style = Stroke(width = 4f, cap = StrokeCap.Round, pathEffect = dash),
                    )
                }
                if (extraArcs.isNotEmpty()) {
                    drawMapPin(toScreen(arc.from), StampTerracotta, radius = 6.5f)
                    drawMapPin(toScreen(arc.to), ForestGreen, radius = 8f)
                }
            }

            ghostPins.forEach { gp ->
                drawMapPin(toScreen(gp), Color(0xAA7A6A7A), radius = 9f)
            }

            stampedPins.forEach { (_, ll) ->
                drawMapPin(toScreen(ll), ForestGreen, radius = 8.5f)
            }

            if (targetPin != null && extraArcs.isEmpty()) {
                drawMapPin(toScreen(targetPin), ForestGreen, radius = 11f)
            }
            if (guessPin != null && extraArcs.isEmpty()) {
                drawMapPin(toScreen(guessPin), StampTerracotta, radius = 11f)
            }
        }

        if (interactive) {
            val colors = MaterialTheme.colorScheme
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                shape = RoundedCornerShape(12.dp),
                color = colors.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, colors.outline),
                shadowElevation = 2.dp,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IconButton(
                        onClick = {
                            val next = (scale * 1.45f).coerceIn(minZoomFor(containerSize), 6.0f)
                            scale = next
                            offset = clampOffset(offset, next, containerSize)
                        },
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Zoom in", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            val next = (scale / 1.45f).coerceIn(minZoomFor(containerSize), 6.0f)
                            scale = next
                            offset = clampOffset(offset, next, containerSize)
                        },
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            val fitWorld = minZoomFor(containerSize)
                            scale = fitWorld
                            offset = Offset.Zero
                        },
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = "Fit whole world", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawMapPin(
    center: Offset,
    color: Color,
    radius: Float,
) {
    drawCircle(
        color = Color(0x55000000),
        radius = radius + 2.5f,
        center = Offset(center.x, center.y + 2f),
    )
    drawCircle(
        color = Color(0xFFFBF6EC),
        radius = radius + 2f,
        center = center,
    )
    drawCircle(
        color = color,
        radius = radius - 1f,
        center = center,
    )
    drawCircle(
        color = Color(0xFFFBF6EC),
        radius = radius * 0.34f,
        center = center,
    )
}
