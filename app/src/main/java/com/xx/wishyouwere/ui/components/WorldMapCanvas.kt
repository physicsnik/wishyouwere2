package com.xx.wishyouwere.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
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
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.StampTerracotta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

data class MapArc(
    val from: LatLon,
    val to: LatLon,
    val color: Color = StampTerracotta,
)

data class ColoredMapPin(
    val id: String,
    val latLon: LatLon,
    val color: Color,
)

fun footprintPinColor(bestScore: Int): Color = when {
    bestScore >= 900 -> ForestGreen
    bestScore >= 650 -> AmberGold
    else -> StampTerracotta
}

/**
 * Returns the primary radar center X plus any wrapped X centers shifted by ±mapWidth
 * when the radar ellipse crosses the East (+180°) or West (-180°) edge of the equirectangular map.
 */
fun computeRadarWrappedCentersX(
    centerX: Float,
    rx: Float,
    mapLeft: Float,
    mapWidth: Float,
): List<Float> {
    if (mapWidth <= 0f) return listOf(centerX)
    val centers = mutableListOf(centerX)
    if (centerX + rx > mapLeft + mapWidth) {
        centers.add(centerX - mapWidth)
    }
    if (centerX - rx < mapLeft) {
        centers.add(centerX + mapWidth)
    }
    return centers
}

/**
 * Nudges a pin by (dLat, dLon) degrees while clamping latitude to map bounds
 * and wrapping longitude seamlessly across the ±180° antimeridian.
 */
fun nudgeLatLon(pin: LatLon, dLat: Double, dLon: Double): LatLon {
    val nextLat = (pin.lat + dLat).coerceIn(GeoMath.LAT_MIN, GeoMath.LAT_MAX)
    var nextLon = pin.lon + dLon
    while (nextLon > 180.0) nextLon -= 360.0
    while (nextLon < -180.0) nextLon += 360.0
    return LatLon(lat = nextLat, lon = nextLon)
}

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
    coloredStampedPins: List<ColoredMapPin> = emptyList(),
    hintRadarCenter: LatLon? = null,
    hintRadarRadiusKm: Double = 1500.0,
    onDropPin: ((LatLon) -> Unit)? = null,
    onStampedPinTap: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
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
    var showGrid by remember { mutableStateOf(false) }
    var precisionLoupeEnabled by remember { mutableStateOf(true) }

    // Floating pin magnifier state during long-press fine adjustment
    var loupeLatLon by remember { mutableStateOf<LatLon?>(null) }

    fun computeBaseSize(size: IntSize): Pair<Float, Float> {
        val cw = size.width.toFloat().coerceAtLeast(1f)
        val ch = size.height.toFloat().coerceAtLeast(1f)
        return if (interactive && !fitWorldInitially) {
            val baseH = ch
            val baseW = ch * GeoMath.MAP_ASPECT_RATIO
            baseW to baseH
        } else {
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

    fun screenToLatLon(pt: Offset, size: IntSize, curScale: Float, curOffset: Offset): LatLon? {
        if (size.width == 0 || size.height == 0) return null
        val (baseW, baseH) = computeBaseSize(size)
        val drawW = baseW * curScale
        val drawH = baseH * curScale
        val left = (size.width - drawW) / 2f + curOffset.x
        val top = (size.height - drawH) / 2f + curOffset.y
        val nx = (pt.x - left) / drawW
        val ny = (pt.y - top) / drawH
        return if (nx in 0f..1f && ny in 0f..1f) GeoMath.normalizedToLatLon(nx, ny) else null
    }

    fun focusOnLatLon(target: LatLon, targetScale: Float = 4.5f) {
        val size = containerSize
        if (size.width == 0 || size.height == 0) return
        val nextScale = targetScale.coerceIn(minZoomFor(size), 6.0f)
        val (baseW, baseH) = computeBaseSize(size)
        val drawW = baseW * nextScale
        val drawH = baseH * nextScale
        val (nx, ny) = GeoMath.latLonToNormalized(target.lat, target.lon)
        val desiredOffset = Offset(
            x = (0.5f - nx) * drawW,
            y = (0.5f - ny) * drawH,
        )
        scale = nextScale
        offset = clampOffset(desiredOffset, nextScale, size)
    }

    val latestSize by rememberUpdatedState(containerSize)
    val latestScale by rememberUpdatedState(scale)
    val latestOffset by rememberUpdatedState(offset)
    val latestOnDropPin by rememberUpdatedState(onDropPin)
    val latestStampedPins by rememberUpdatedState(stampedPins)
    val latestColoredPins by rememberUpdatedState(coloredStampedPins)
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
                                val combinedPins = buildList {
                                    latestColoredPins.forEach { add(it.id to it.latLon) }
                                    latestStampedPins.forEach { add(it) }
                                }
                                if (pinTapCb != null && combinedPins.isNotEmpty()) {
                                    var bestId: String? = null
                                    var bestDistSq = pinHitRadiusPx * pinHitRadiusPx
                                    for ((id, ll) in combinedPins) {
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
                                        view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                        pinTapCb(bestId)
                                        return@detectTapGestures
                                    }
                                }

                                val cb = latestOnDropPin ?: return@detectTapGestures
                                val ll = screenToLatLon(tap, size, latestScale, latestOffset)
                                if (ll != null) {
                                    view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    com.xx.wishyouwere.game.AudioEffects.playPinDropSfx()
                                    cb(ll)
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startOffset ->
                                    val cb = latestOnDropPin ?: return@detectDragGesturesAfterLongPress
                                    val ll = screenToLatLon(startOffset, latestSize, latestScale, latestOffset)
                                    if (ll != null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        loupeLatLon = ll
                                        cb(ll)
                                    }
                                },
                                onDrag = { change, _ ->
                                    val cb = latestOnDropPin ?: return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    val ll = screenToLatLon(change.position, latestSize, latestScale, latestOffset)
                                    if (ll != null) {
                                        loupeLatLon = ll
                                        cb(ll)
                                    }
                                },
                                onDragEnd = {
                                    if (loupeLatLon != null) {
                                        com.xx.wishyouwere.game.AudioEffects.playPinDropSfx()
                                    }
                                    loupeLatLon = null
                                },
                                onDragCancel = {
                                    loupeLatLon = null
                                },
                            )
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

            // Optional cartographer latitude/longitude graticule grid
            if (showGrid) {
                val gridColor = Color(0x55231E1A)
                val majorColor = Color(0x88B94B38)
                for (lon in -150..180 step 30) {
                    val (nx, _) = GeoMath.latLonToNormalized(0.0, lon.toDouble())
                    val x = left + nx * drawW
                    drawLine(
                        color = if (lon == 0) majorColor else gridColor,
                        start = Offset(x, top),
                        end = Offset(x, top + drawH),
                        strokeWidth = if (lon == 0) 2.2f else 1.2f,
                    )
                }
                for (lat in -60..60 step 30) {
                    val (_, ny) = GeoMath.latLonToNormalized(lat.toDouble(), 0.0)
                    val y = top + ny * drawH
                    drawLine(
                        color = if (lat == 0) majorColor else gridColor,
                        start = Offset(left, y),
                        end = Offset(left + drawW, y),
                        strokeWidth = if (lat == 0) 2.2f else 1.2f,
                    )
                }
            }

            // Optional Airmail Hint 1,500 km radar circle (wraps seamlessly across ±180° map edges)
            if (hintRadarCenter != null) {
                val centerPt = toScreen(hintRadarCenter)
                val degLat = hintRadarRadiusKm / 111.0
                val degLon = (hintRadarRadiusKm / (111.0 * max(0.25, abs(cos(Math.toRadians(hintRadarCenter.lat)))))).coerceAtMost(45.0)
                val rx = ((degLon / 360.0) * drawW).toFloat().coerceAtLeast(18f)
                val ry = ((degLat / 180.0) * drawH).toFloat().coerceAtLeast(18f)
                val radarSize = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f)
                val wrappedCentersX = computeRadarWrappedCentersX(
                    centerX = centerPt.x,
                    rx = rx,
                    mapLeft = left,
                    mapWidth = drawW,
                )
                clipRect(
                    left = left,
                    top = top,
                    right = left + drawW,
                    bottom = top + drawH,
                ) {
                    wrappedCentersX.forEach { cx ->
                        val radarOvalTopLeft = Offset(cx - rx, centerPt.y - ry)
                        drawOval(
                            color = AmberGold.copy(alpha = 0.22f),
                            topLeft = radarOvalTopLeft,
                            size = radarSize,
                        )
                        drawOval(
                            color = AmberGold,
                            topLeft = radarOvalTopLeft,
                            size = radarSize,
                            style = Stroke(
                                width = 3.5f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                            ),
                        )
                    }
                }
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

            coloredStampedPins.forEach { pin ->
                drawMapPin(toScreen(pin.latLon), pin.color, radius = 8.5f)
            }

            if (targetPin != null && extraArcs.isEmpty()) {
                drawMapPin(toScreen(targetPin), ForestGreen, radius = 11f)
            }
            if (guessPin != null && extraArcs.isEmpty()) {
                drawMapPin(toScreen(guessPin), StampTerracotta, radius = 11f)
            }
        }

        // Floating Pin Precision Loupe (active on long-press drag OR while fine-tuning a placed pin)
        val isPlacingPin = interactive && onDropPin != null
        val focus = loupeLatLon ?: if (isPlacingPin && precisionLoupeEnabled) guessPin else null
        if (focus != null && imgBmp != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .size(90.dp)
                        .clip(CircleShape)
                        .clickable(enabled = isPlacingPin) {
                            focusOnLatLon(focus, targetScale = max(scale, 4.5f))
                        },
                    shape = CircleShape,
                    color = Color(0xFFB3CDD5),
                    border = BorderStroke(2.4.dp, StampTerracotta),
                    shadowElevation = 8.dp,
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                    ) {
                        val (nx, ny) = GeoMath.latLonToNormalized(focus.lat, focus.lon)
                        val srcW = (imgBmp.width * 0.065f).roundToInt().coerceAtLeast(16)
                        val srcH = (imgBmp.height * 0.065f * (size.height / size.width)).roundToInt().coerceAtLeast(16)
                        val sx = ((nx * imgBmp.width) - srcW / 2f).roundToInt().coerceIn(0, (imgBmp.width - srcW).coerceAtLeast(0))
                        val sy = ((ny * imgBmp.height) - srcH / 2f).roundToInt().coerceIn(0, (imgBmp.height - srcH).coerceAtLeast(0))
                        drawImage(
                            image = imgBmp,
                            srcOffset = IntOffset(sx, sy),
                            srcSize = IntSize(srcW, srcH),
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                        )
                        val c = Offset(size.width / 2f, size.height / 2f)
                        // Subtle 25 km exact-pin target ring + crisp crosshair
                        drawCircle(
                            color = AmberGold.copy(alpha = 0.85f),
                            radius = 12f,
                            center = c,
                            style = Stroke(width = 1.6f),
                        )
                        drawLine(StampTerracotta, Offset(c.x - 16f, c.y), Offset(c.x + 16f, c.y), strokeWidth = 2.2f)
                        drawLine(StampTerracotta, Offset(c.x, c.y - 16f), Offset(c.x, c.y + 16f), strokeWidth = 2.2f)
                        drawCircle(Color(0xFFFBF6EC), radius = 4f, center = c)
                        drawCircle(StampTerracotta, radius = 2.4f, center = c)
                    }
                }
                if (loupeLatLon == null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Text(
                            text = "Tap to zoom · Hold drag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // Precision Micro-Nudge Crosshair Bar for exact 1000/1000 pins
        val activePin = guessPin
        if (isPlacingPin && precisionLoupeEnabled && activePin != null && loupeLatLon == null) {
            val colors = MaterialTheme.colorScheme
            val stepDeg = (0.45 / scale.coerceAtLeast(1f)).coerceIn(0.05, 0.45)
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
                shape = RoundedCornerShape(14.dp),
                color = colors.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, colors.outline),
                shadowElevation = 3.dp,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDropPin?.invoke(nudgeLatLon(activePin, 0.0, -stepDeg))
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Nudge pin west", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDropPin?.invoke(nudgeLatLon(activePin, stepDeg, 0.0))
                        },
                    ) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Nudge pin north", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDropPin?.invoke(nudgeLatLon(activePin, -stepDeg, 0.0))
                        },
                    ) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Nudge pin south", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDropPin?.invoke(nudgeLatLon(activePin, 0.0, stepDeg))
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Nudge pin east", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                    }
                }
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
                    if (isPlacingPin && activePin != null) {
                        IconButton(
                            onClick = { focusOnLatLon(activePin, targetScale = 4.5f) },
                        ) {
                            Icon(
                                Icons.Filled.MyLocation,
                                contentDescription = "Zoom and center on your pin",
                                tint = StampTerracotta,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = { precisionLoupeEnabled = !precisionLoupeEnabled },
                        ) {
                            Icon(
                                Icons.Filled.CenterFocusStrong,
                                contentDescription = "Toggle precision loupe and nudge controls",
                                tint = if (precisionLoupeEnabled) AmberGold else colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = { showGrid = !showGrid },
                    ) {
                        Icon(
                            Icons.Filled.GridOn,
                            contentDescription = "Toggle latitude and longitude grid",
                            tint = if (showGrid) colors.primary else colors.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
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
