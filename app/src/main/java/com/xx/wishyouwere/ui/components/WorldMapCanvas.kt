package com.xx.wishyouwere.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridOn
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.data.MapAtlasData
import com.xx.wishyouwere.data.MapAtlasRepository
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

const val MAX_MAP_ZOOM = 16.0f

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
 * Shared in-memory cache for the high-resolution base map bitmap so multiple map views
 * (play drawer, revealed postcard back, summary, album) reuse a single decoded bitmap
 * without redundant memory allocations or OOM spikes during card flips.
 */
private object WorldMapBitmapCache {
    @Volatile
    private var cached: ImageBitmap? = null

    fun loadOrGet(context: Context): ImageBitmap? {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val decoded = runCatching {
                val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                context.applicationContext.assets.open("world_map.webp").use {
                    BitmapFactory.decodeStream(it, null, opts)?.asImageBitmap()
                }
            }.getOrNull()
            if (decoded != null) {
                cached = decoded
            }
            return decoded
        }
    }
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
 * Computes a clean vintage cartographic scale bar width (in pixels) and label (e.g. "100 km" or "50 mi")
 * given the horizontal km-per-pixel at the viewport center latitude.
 */
fun computeScaleBarSpec(
    kmPerPx: Double,
    maxBarPx: Float,
    useMiles: Boolean = false,
): Pair<Float, String> {
    if (kmPerPx <= 0.0 || maxBarPx <= 12f) return 48f to if (useMiles) "100 mi" else "100 km"
    val safeMaxPx = maxBarPx.coerceAtLeast(24f)
    val unitPerPx = if (useMiles) kmPerPx * 0.621371 else kmPerPx
    val maxUnits = unitPerPx * safeMaxPx
    val steps = listOf(5, 10, 25, 50, 100, 250, 500, 1000, 2000, 5000)
    val chosen = steps.lastOrNull { it <= maxUnits } ?: steps.first()
    val widthPx = (chosen / unitPerPx).toFloat().coerceIn(24f, safeMaxPx)
    val label = if (useMiles) "$chosen mi" else "$chosen km"
    return widthPx to label
}

@Composable
fun WorldMapCanvas(
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    fitWorldInitially: Boolean = false,
    showAtlasLabels: Boolean = true,
    useMiles: Boolean = false,
    guessPin: LatLon? = null,
    targetPin: LatLon? = null,
    extraArcs: List<MapArc> = emptyList(),
    highlightedArcIndex: Int? = null,
    arcProgress: Float = 1f,
    exactPinPulseProgress: Float = 0f,
    focusTarget: LatLon? = null,
    focusZoom: Float = 4.5f,
    focusRequestKey: Int = 0,
    ghostPins: List<LatLon> = emptyList(),
    stampedPins: List<Pair<String, LatLon>> = emptyList(),
    coloredStampedPins: List<ColoredMapPin> = emptyList(),
    hintRadarCenter: LatLon? = null,
    hintRadarRadiusKm: Double = 1500.0,
    onDropPin: ((LatLon) -> Unit)? = null,
    onStampedPinTap: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val pinHitRadiusPx = remember(density) { with(density) { 28.dp.toPx() } }
    var imgBmp by remember { mutableStateOf<ImageBitmap?>(null) }
    var atlasData by remember { mutableStateOf(MapAtlasData()) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val bmp = WorldMapBitmapCache.loadOrGet(context)
            val atlas = MapAtlasRepository.load(context)
            bmp to atlas
        }
        imgBmp = loaded.first
        atlasData = loaded.second
    }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var initializedFit by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var showGrid by remember { mutableStateOf(false) }

    val scaleBarTextPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(235, 38, 30, 24)
            textSize = with(density) { 9.5f * density.density }
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }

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

    fun focusOnLatLon(target: LatLon, targetScale: Float = 7.5f) {
        val size = containerSize
        if (size.width == 0 || size.height == 0) return
        val nextScale = targetScale.coerceIn(minZoomFor(size), MAX_MAP_ZOOM)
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
    val latestAtlasData by rememberUpdatedState(atlasData)
    val latestShowCityDots by rememberUpdatedState(showAtlasLabels)
    val citySnapRadiusPx = remember(density) { with(density) { 18.dp.toPx() } }

    LaunchedEffect(focusRequestKey, focusTarget, containerSize) {
        if (focusRequestKey > 0 && containerSize.width > 0) {
            if (focusTarget != null) {
                focusOnLatLon(focusTarget, targetScale = focusZoom)
            } else {
                scale = minZoomFor(containerSize)
                offset = Offset.Zero
            }
        }
    }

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
                                val newScale = (oldScale * zoom).coerceIn(minS, MAX_MAP_ZOOM)
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val rel = centroid - center - latestOffset
                                val ratio = newScale / oldScale
                                val nextRaw = latestOffset + pan - rel * (ratio - 1f)
                                scale = newScale
                                offset = clampOffset(nextRaw, newScale, size)
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { tap ->
                                    val size = latestSize
                                    if (size.width == 0 || size.height == 0) return@detectTapGestures
                                    val oldScale = latestScale
                                    val minS = minZoomFor(size)
                                    val nextScale = if (oldScale >= MAX_MAP_ZOOM * 0.8f) {
                                        minS
                                    } else {
                                        (oldScale * 2.4f).coerceIn(minS, MAX_MAP_ZOOM)
                                    }
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val rel = tap - center - latestOffset
                                    val ratio = nextScale / oldScale
                                    val nextRaw = if (nextScale <= minS + 0.01f) {
                                        Offset.Zero
                                    } else {
                                        latestOffset - rel * (ratio - 1f)
                                    }
                                    scale = nextScale
                                    offset = clampOffset(nextRaw, nextScale, size)
                                },
                                onTap = { tap ->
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
                                    // Subtle magnetic snap to unlabeled major city dots when zoomed in (disabled in Expert Mode)
                                    var chosenLatLon: LatLon? = null
                                    if (latestShowCityDots && latestAtlasData.cities.isNotEmpty()) {
                                        val effZoom = drawW / size.width.toFloat().coerceAtLeast(1f)
                                        val visibleCities = MapAtlasRepository.visibleCitiesForZoom(latestAtlasData.cities, effZoom)
                                        var bestCityDistSq = citySnapRadiusPx * citySnapRadiusPx
                                        for (city in visibleCities) {
                                            val (cnx, cny) = GeoMath.latLonToNormalized(city.lat, city.lon)
                                            val cx = left + cnx * drawW
                                            val cy = top + cny * drawH
                                            val dx = tap.x - cx
                                            val dy = tap.y - cy
                                            val dSq = dx * dx + dy * dy
                                            if (dSq <= bestCityDistSq) {
                                                bestCityDistSq = dSq
                                                chosenLatLon = LatLon(city.lat, city.lon)
                                            }
                                        }
                                    }
                                    val ll = chosenLatLon ?: screenToLatLon(tap, size, latestScale, latestOffset)
                                    if (ll != null) {
                                        view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        com.xx.wishyouwere.game.AudioEffects.playPinDropSfx()
                                        cb(ll)
                                    }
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
            if (cw <= 1f || ch <= 1f) return@Canvas

            val (baseW, baseH) = computeBaseSize(IntSize(cw.roundToInt(), ch.roundToInt()))
            val drawW = baseW * scale
            val drawH = baseH * scale
            val left = (cw - drawW) / 2f + offset.x
            val top = (ch - drawH) / 2f + offset.y
            val effectiveZoom = drawW / cw.coerceAtLeast(1f)

            val bitmap = imgBmp
            if (bitmap != null) {
                drawImage(
                    image = bitmap,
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
                val step = if (effectiveZoom >= 6.0f) 10 else if (effectiveZoom >= 3.0f) 15 else 30
                for (lon in -180..180 step step) {
                    val (nx, _) = GeoMath.latLonToNormalized(0.0, lon.toDouble())
                    val x = left + nx * drawW
                    if (x < -2f || x > cw + 2f) continue
                    drawLine(
                        color = if (lon == 0) majorColor else gridColor,
                        start = Offset(x, top),
                        end = Offset(x, top + drawH),
                        strokeWidth = if (lon == 0) 2.2f else 1.1f,
                    )
                }
                for (lat in -60..80 step step) {
                    val (_, ny) = GeoMath.latLonToNormalized(lat.toDouble(), 0.0)
                    val y = top + ny * drawH
                    if (y < -2f || y > ch + 2f) continue
                    drawLine(
                        color = if (lat == 0) majorColor else gridColor,
                        start = Offset(left, y),
                        end = Offset(left + drawW, y),
                        strokeWidth = if (lat == 0) 2.2f else 1.1f,
                    )
                }
            }

            // Subtle unlabeled major city dots when zoomed in (no country names or city/capital text labels)
            if (interactive && showAtlasLabels && atlasData.cities.isNotEmpty()) {
                val visibleCities = MapAtlasRepository.visibleCitiesForZoom(atlasData.cities, effectiveZoom)
                val dotOuterR = (if (effectiveZoom >= 5.0f) 3.2f else 2.5f) * density.density
                val dotInnerR = (if (effectiveZoom >= 5.0f) 1.8f else 1.4f) * density.density

                for (city in visibleCities) {
                    val (nx, ny) = GeoMath.latLonToNormalized(city.lat, city.lon)
                    val sx = left + nx * drawW
                    val sy = top + ny * drawH
                    if (sx < -12f || sx > cw + 12f || sy < -12f || sy > ch + 12f) continue

                    if (city.cap) {
                        drawCircle(Color(0xFFFAF4E6), radius = dotOuterR + 0.7f * density.density, center = Offset(sx, sy))
                        drawCircle(Color(0xFF3E3026), radius = dotOuterR, center = Offset(sx, sy), style = Stroke(width = 1.1f * density.density))
                        drawCircle(Color(0xFFB34A37), radius = dotInnerR * 0.78f, center = Offset(sx, sy))
                    } else {
                        drawCircle(Color(0xFFFAF4E6), radius = dotOuterR * 0.88f, center = Offset(sx, sy))
                        drawCircle(Color(0xFF4F4236), radius = dotInnerR, center = Offset(sx, sy))
                    }
                }
            }

            // Optional Airmail Hint 1,500 km radar circle (wraps seamlessly across ±180° map edges)
            if (hintRadarCenter != null) {
                val centerPt = toScreen(hintRadarCenter)
                val degLat = hintRadarRadiusKm / 111.0
                val degLon = (hintRadarRadiusKm / (111.0 * max(0.25, abs(cos(Math.toRadians(hintRadarCenter.lat)))))).coerceAtMost(45.0)
                val rx = ((degLon / 360.0) * drawW).toFloat().coerceAtLeast(18f)
                val ry = ((degLat / 180.0) * drawH).toFloat().coerceAtLeast(18f)
                val radarSize = Size(rx * 2f, ry * 2f)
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

            val clampedArcProgress = arcProgress.coerceIn(0f, 1f)
            allArcs.forEachIndexed { arcIdx, arc ->
                val isDimmed = highlightedArcIndex != null && highlightedArcIndex != arcIdx
                val isFocusedArc = highlightedArcIndex != null && highlightedArcIndex == arcIdx
                val drawColor = if (isDimmed) arc.color.copy(alpha = 0.24f) else arc.color
                val strokeW = when {
                    isFocusedArc -> 5.8f
                    isDimmed -> 2.6f
                    else -> 4f
                }

                val segs = GeoMath.greatCircleSegments(arc.from.lat, arc.from.lon, arc.to.lat, arc.to.lon)
                val totalPoints = segs.sumOf { it.size }.coerceAtLeast(2)
                val maxPointsToDraw = ((totalPoints - 1) * clampedArcProgress).roundToInt().coerceAtLeast(1)
                var consumed = 0
                var leadingTip: Offset? = null

                segs.forEach { seg ->
                    if (consumed > maxPointsToDraw) return@forEach
                    val path = Path()
                    var addedAny = false
                    seg.forEachIndexed { idx, (nx, ny) ->
                        if (consumed <= maxPointsToDraw) {
                            val p = Offset(left + nx * drawW, top + ny * drawH)
                            if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                            leadingTip = p
                            addedAny = true
                        }
                        consumed++
                    }
                    if (addedAny) {
                        drawPath(
                            path = path,
                            color = drawColor,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round, pathEffect = dash),
                        )
                    }
                }
                if (clampedArcProgress in 0.03f..0.97f && leadingTip != null && !isDimmed) {
                    val tip = leadingTip!!
                    drawCircle(Color(0xFFFBF6EC), radius = 7.5f, center = tip)
                    drawCircle(AmberGold, radius = 4.5f, center = tip)
                }
                if (extraArcs.isNotEmpty()) {
                    val pinAlpha = if (isDimmed) 0.28f else 1f
                    drawMapPin(toScreen(arc.from), StampTerracotta.copy(alpha = pinAlpha), radius = if (isFocusedArc) 8.5f else 6.5f)
                    drawMapPin(toScreen(arc.to), ForestGreen.copy(alpha = pinAlpha), radius = if (isFocusedArc) 10.5f else 8f)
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
                val targetPt = toScreen(targetPin)
                if (exactPinPulseProgress in 0.01f..0.99f) {
                    val pulseR = 12f + exactPinPulseProgress * 46f
                    val pulseAlpha = (1f - exactPinPulseProgress).coerceIn(0f, 1f)
                    drawCircle(
                        color = AmberGold.copy(alpha = pulseAlpha * 0.35f),
                        radius = pulseR,
                        center = targetPt,
                    )
                    drawCircle(
                        color = AmberGold.copy(alpha = pulseAlpha),
                        radius = pulseR,
                        center = targetPt,
                        style = Stroke(width = 3.5f),
                    )
                }
                drawMapPin(targetPt, ForestGreen, radius = 11f)
            }
            if (guessPin != null && extraArcs.isEmpty()) {
                drawMapPin(toScreen(guessPin), StampTerracotta, radius = 11f)
            }

            // Live Vintage Cartographic Scale Bar (top-center on interactive maps)
            if (interactive && cw > 220f && ch > 60f) {
                val centerLatLon = screenToLatLon(Offset(cw / 2f, ch / 2f), IntSize(cw.roundToInt(), ch.roundToInt()), scale, offset)
                    ?: LatLon(0.0, 0.0)
                val degPerPx = (GeoMath.LON_MAX - GeoMath.LON_MIN) / drawW.toDouble().coerceAtLeast(1.0)
                val kmPerPx = degPerPx * 111.32 * max(0.22, abs(cos(Math.toRadians(centerLatLon.lat))))
                val maxBarPx = (cw * 0.24f).coerceIn(64f, 130f)
                val (barPx, scaleLabel) = computeScaleBarSpec(kmPerPx, maxBarPx, useMiles)

                val bx = (cw - barPx) / 2f
                val by = 12f * density.density
                val barH = 4.5f * density.density
                drawRoundRect(
                    color = Color(0xD8FAF4E8),
                    topLeft = Offset(bx - 8f * density.density, by - 4f * density.density),
                    size = Size(barPx + 16f * density.density, barH + 16f * density.density),
                    cornerRadius = CornerRadius(6f * density.density),
                )
                val segsCount = 4
                val segW = barPx / segsCount
                for (i in 0 until segsCount) {
                    drawRect(
                        color = if (i % 2 == 0) Color(0xFF3E3127) else Color(0xFFFAF4E8),
                        topLeft = Offset(bx + i * segW, by),
                        size = Size(segW, barH),
                    )
                }
                drawRect(
                    color = Color(0xFF3E3127),
                    topLeft = Offset(bx, by),
                    size = Size(barPx, barH),
                    style = Stroke(width = 1f * density.density),
                )
                drawContext.canvas.nativeCanvas.drawText(
                    scaleLabel,
                    cw / 2f,
                    by + barH + 10.5f * density.density,
                    scaleBarTextPaint,
                )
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
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row {
                        IconButton(
                            onClick = {
                                val next = (scale * 1.55f).coerceIn(minZoomFor(containerSize), MAX_MAP_ZOOM)
                                scale = next
                                offset = clampOffset(offset, next, containerSize)
                            },
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Zoom in", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                val next = (scale / 1.55f).coerceIn(minZoomFor(containerSize), MAX_MAP_ZOOM)
                                scale = next
                                offset = clampOffset(offset, next, containerSize)
                            },
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                        }
                    }
                    Row {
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
