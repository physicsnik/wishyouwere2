package com.xx.wishyouwere.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
    val unitPerPx = if (useMiles) kmPerPx * 0.621371 else kmPerPx
    val maxUnits = unitPerPx * maxBarPx
    val steps = listOf(5, 10, 25, 50, 100, 250, 500, 1000, 2000, 5000)
    val chosen = steps.lastOrNull { it <= maxUnits } ?: steps.first()
    val widthPx = (chosen / unitPerPx).toFloat().coerceIn(24f, maxBarPx)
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
    val view = androidx.compose.ui.platform.LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val pinHitRadiusPx = remember(density) { with(density) { 28.dp.toPx() } }
    var mapBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var atlasData by remember { mutableStateOf(MapAtlasData()) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val bmp = runCatching {
                val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                context.assets.open("world_map.webp").use { BitmapFactory.decodeStream(it, null, opts) }
            }.getOrNull()
            val atlas = MapAtlasRepository.load(context)
            bmp to atlas
        }
        mapBitmap = loaded.first
        atlasData = loaded.second
    }

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var initializedFit by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var showGrid by remember { mutableStateOf(false) }
    var precisionLoupeEnabled by remember { mutableStateOf(true) }
    var labelsVisible by remember(showAtlasLabels) { mutableStateOf(showAtlasLabels) }
    var snappedCityName by remember { mutableStateOf<String?>(null) }

    // Floating pin magnifier state during long-press fine adjustment
    var loupeLatLon by remember { mutableStateOf<LatLon?>(null) }

    val scaleBarTextPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(235, 38, 30, 24)
            textSize = with(density) { 9.5f * density.density }
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }

    // Pre-allocated native Paints for crisp vector typography at up to 16x zoom
    val countryFillPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(175, 78, 67, 54)
            textSize = with(density) { 9.5f * density.density }
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
    }
    val countryHaloPaint = remember(density) {
        Paint(countryFillPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = with(density) { 2.6f * density.density }
            strokeJoin = Paint.Join.ROUND
            color = android.graphics.Color.argb(215, 245, 237, 219)
        }
    }
    val capitalFillPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(235, 38, 30, 24)
            textSize = with(density) { 10.5f * density.density }
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
    }
    val cityFillPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(220, 56, 46, 38)
            textSize = with(density) { 9.5f * density.density }
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.LEFT
        }
    }
    val cityHaloPaint = remember(density) {
        Paint(capitalFillPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = with(density) { 2.8f * density.density }
            strokeJoin = Paint.Join.ROUND
            color = android.graphics.Color.argb(230, 250, 245, 232)
        }
    }
    val loupeCityFillPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(235, 34, 26, 20)
            textSize = with(density) { 8.5f * density.density }
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
    }
    val loupeCityHaloPaint = remember(density) {
        Paint(loupeCityFillPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = with(density) { 2.4f * density.density }
            strokeJoin = Paint.Join.ROUND
            color = android.graphics.Color.argb(235, 251, 246, 236)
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
    val latestLabelsVisible by rememberUpdatedState(labelsVisible)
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
                                    // Optional magnetic city-dot snap when city labels are visible (disabled in Expert Mode)
                                    var chosenLatLon: LatLon? = null
                                    var snappedName: String? = null
                                    if (latestLabelsVisible && latestAtlasData.cities.isNotEmpty()) {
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
                                                snappedName = city.name
                                            }
                                        }
                                    }
                                    val ll = chosenLatLon ?: screenToLatLon(tap, size, latestScale, latestOffset)
                                    if (ll != null) {
                                        snappedCityName = snappedName
                                        view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        com.xx.wishyouwere.game.AudioEffects.playPinDropSfx()
                                        cb(ll)
                                    }
                                },
                            )
                        }
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startOffset ->
                                    val cb = latestOnDropPin ?: return@detectDragGesturesAfterLongPress
                                    val ll = screenToLatLon(startOffset, latestSize, latestScale, latestOffset)
                                    if (ll != null) {
                                        snappedCityName = null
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
            val effectiveZoom = drawW / cw.coerceAtLeast(1f)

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

            // Dynamic scale-aware vector atlas overlay (countries + 520 major cities & capitals)
            if (interactive && labelsVisible && (atlasData.countries.isNotEmpty() || atlasData.cities.isNotEmpty())) {
                val occupied = ArrayList<RectF>(96)
                val padPx = 3f * density.density
                val nativeCanvas = drawContext.canvas.nativeCanvas

                // 1. Major Cities & Capitals (prioritized so major cities always get crisp labels)
                val visibleCities = MapAtlasRepository.visibleCitiesForZoom(atlasData.cities, effectiveZoom)
                val dotOuterR = (if (effectiveZoom >= 5.0f) 3.4f else 2.8f) * density.density
                val dotInnerR = (if (effectiveZoom >= 5.0f) 2.0f else 1.6f) * density.density

                for (city in visibleCities) {
                    val (nx, ny) = GeoMath.latLonToNormalized(city.lat, city.lon)
                    val sx = left + nx * drawW
                    val sy = top + ny * drawH
                    if (sx < -60f || sx > cw + 60f || sy < -30f || sy > ch + 30f) continue

                    val textPaint = if (city.cap) capitalFillPaint else cityFillPaint
                    val labelW = textPaint.measureText(city.name)
                    val labelH = textPaint.textSize
                    val labelX = sx + dotOuterR + 3.5f * density.density
                    val labelY = sy + labelH * 0.34f
                    val rect = RectF(
                        sx - dotOuterR - padPx,
                        sy - labelH * 0.65f - padPx,
                        labelX + labelW + padPx,
                        sy + labelH * 0.55f + padPx,
                    )

                    var collides = false
                    for (i in 0 until occupied.size) {
                        if (RectF.intersects(occupied[i], rect)) {
                            collides = true
                            break
                        }
                    }

                    // Always draw subtle dot for visible capitals/tier-1 cities; draw text if uncollided
                    if (!collides || city.tier == 1) {
                        if (city.cap) {
                            drawCircle(Color(0xFFFAF4E6), radius = dotOuterR + 0.8f * density.density, center = Offset(sx, sy))
                            drawCircle(Color(0xFF3E3026), radius = dotOuterR, center = Offset(sx, sy), style = Stroke(width = 1.2f * density.density))
                            drawCircle(Color(0xFFB34A37), radius = dotInnerR * 0.78f, center = Offset(sx, sy))
                        } else {
                            drawCircle(Color(0xFFFAF4E6), radius = dotOuterR * 0.92f, center = Offset(sx, sy))
                            drawCircle(Color(0xFF4F4236), radius = dotInnerR, center = Offset(sx, sy))
                        }
                    }
                    if (!collides) {
                        occupied.add(rect)
                        cityHaloPaint.textSize = textPaint.textSize
                        cityHaloPaint.typeface = textPaint.typeface
                        nativeCanvas.drawText(city.name, labelX, labelY, cityHaloPaint)
                        nativeCanvas.drawText(city.name, labelX, labelY, textPaint)
                    }
                }

                // 2. Country Labels (spaced uppercase serif, gently recedes when deeply zoomed into cities)
                if (effectiveZoom in 1.15f..11.5f) {
                    val countryAlpha = when {
                        effectiveZoom > 8.5f -> ((11.5f - effectiveZoom) / 3.0f * 150f).toInt().coerceIn(0, 150)
                        else -> 165
                    }
                    countryFillPaint.alpha = countryAlpha
                    countryHaloPaint.alpha = (countryAlpha * 1.25f).toInt().coerceAtMost(215)

                    val visibleCountries = MapAtlasRepository.visibleCountriesForZoom(atlasData.countries, effectiveZoom)
                    for (country in visibleCountries) {
                        val (nx, ny) = GeoMath.latLonToNormalized(country.lat, country.lon)
                        val sx = left + nx * drawW
                        val sy = top + ny * drawH
                        if (sx < -80f || sx > cw + 80f || sy < -30f || sy > ch + 30f) continue

                        val upper = country.name.uppercase()
                        val textW = countryFillPaint.measureText(upper)
                        val textH = countryFillPaint.textSize
                        val rect = RectF(
                            sx - textW / 2f - padPx,
                            sy - textH * 0.7f - padPx,
                            sx + textW / 2f + padPx,
                            sy + textH * 0.45f + padPx,
                        )
                        var collides = false
                        for (i in 0 until occupied.size) {
                            if (RectF.intersects(occupied[i], rect)) {
                                collides = true
                                break
                            }
                        }
                        if (!collides) {
                            occupied.add(rect)
                            nativeCanvas.drawText(upper, sx, sy, countryHaloPaint)
                            nativeCanvas.drawText(upper, sx, sy, countryFillPaint)
                        }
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
            if (interactive && cw > 220f) {
                val centerLatLon = screenToLatLon(Offset(cw / 2f, ch / 2f), IntSize(cw.roundToInt(), ch.roundToInt()), scale, offset)
                    ?: LatLon(0.0, 0.0)
                val degPerPx = (GeoMath.LON_MAX - GeoMath.LON_MIN) / drawW.toDouble().coerceAtLeast(1.0)
                val kmPerPx = degPerPx * 111.32 * max(0.22, abs(cos(Math.toRadians(centerLatLon.lat))))
                val maxBarPx = (cw * 0.24f).coerceIn(64f, 130f)
                val (barPx, scaleLabel) = computeScaleBarSpec(kmPerPx, maxBarPx, useMiles)

                val bx = (cw - barPx) / 2f
                val by = 12f * density.density
                val barH = 4.5f * density.density
                // Soft parchment pill backdrop
                drawRoundRect(
                    color = Color(0xD8FAF4E8),
                    topLeft = Offset(bx - 8f * density.density, by - 4f * density.density),
                    size = Size(barPx + 16f * density.density, barH + 16f * density.density),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f * density.density),
                )
                // Alternating dark/ivory cartographic ruler segments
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
                        .size(96.dp)
                        .clip(CircleShape)
                        .clickable(enabled = isPlacingPin) {
                            val nextTargetScale = if (scale < 7.0f) 7.5f else 12.5f
                            focusOnLatLon(focus, targetScale = nextTargetScale)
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
                        // High-magnification 1:1 square crop from 4032x1624 HD base map (~11.5 deg span)
                        val srcW = (imgBmp.width * 0.032f).roundToInt().coerceIn(20, imgBmp.width)
                        val srcH = (srcW * (size.height / size.width.coerceAtLeast(1f))).roundToInt().coerceIn(20, imgBmp.height)
                        val sx = ((nx * imgBmp.width) - srcW / 2f).roundToInt().coerceIn(0, (imgBmp.width - srcW).coerceAtLeast(0))
                        val sy = ((ny * imgBmp.height) - srcH / 2f).roundToInt().coerceIn(0, (imgBmp.height - srcH).coerceAtLeast(0))
                        drawImage(
                            image = imgBmp,
                            srcOffset = IntOffset(sx, sy),
                            srcSize = IntSize(srcW, srcH),
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                        )

                        // Render nearby major cities right inside the magnified loupe!
                        if (labelsVisible && atlasData.cities.isNotEmpty()) {
                            val nc = drawContext.canvas.nativeCanvas
                            val loupeOccupied = ArrayList<RectF>(12)
                            for (city in atlasData.cities) {
                                val (cnx, cny) = GeoMath.latLonToNormalized(city.lat, city.lon)
                                val bmpX = cnx * imgBmp.width
                                val bmpY = cny * imgBmp.height
                                if (bmpX < sx - 4 || bmpX > sx + srcW + 4 || bmpY < sy - 4 || bmpY > sy + srcH + 4) continue
                                val lx = ((bmpX - sx) / srcW.toFloat()) * size.width
                                val ly = ((bmpY - sy) / srcH.toFloat()) * size.height
                                val dotR = if (city.cap) 3.0f * density.density else 2.2f * density.density
                                drawCircle(Color(0xFFFAF4E6), radius = dotR + 0.8f * density.density, center = Offset(lx, ly))
                                drawCircle(
                                    if (city.cap) StampTerracotta else Color(0xFF42362C),
                                    radius = dotR * 0.72f,
                                    center = Offset(lx, ly),
                                )
                                val tw = loupeCityFillPaint.measureText(city.name)
                                val th = loupeCityFillPaint.textSize
                                val tx = lx + dotR + 2.5f * density.density
                                val ty = ly + th * 0.32f
                                val rect = RectF(tx, ly - th * 0.6f, tx + tw, ly + th * 0.5f)
                                if (loupeOccupied.none { RectF.intersects(it, rect) }) {
                                    loupeOccupied.add(rect)
                                    nc.drawText(city.name, tx, ty, loupeCityHaloPaint)
                                    nc.drawText(city.name, tx, ty, loupeCityFillPaint)
                                }
                            }
                        }

                        // True-to-scale 25 km exact-pin (1000/1000) bullseye ring at focus latitude
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val degPerSrcPxLon = (GeoMath.LON_MAX - GeoMath.LON_MIN) / imgBmp.width.toDouble()
                        val degPerSrcPxLat = (GeoMath.LAT_MAX - GeoMath.LAT_MIN) / imgBmp.height.toDouble()
                        val exactLatDeg = 25.0 / 111.0
                        val exactLonDeg = 25.0 / (111.0 * max(0.25, abs(cos(Math.toRadians(focus.lat)))))
                        val exactRx = ((exactLonDeg / degPerSrcPxLon) / srcW * size.width).toFloat().coerceIn(5f, size.width * 0.32f)
                        val exactRy = ((exactLatDeg / degPerSrcPxLat) / srcH * size.height).toFloat().coerceIn(5f, size.height * 0.32f)
                        drawOval(
                            color = AmberGold.copy(alpha = 0.22f),
                            topLeft = Offset(c.x - exactRx, c.y - exactRy),
                            size = Size(exactRx * 2f, exactRy * 2f),
                        )
                        drawOval(
                            color = AmberGold,
                            topLeft = Offset(c.x - exactRx, c.y - exactRy),
                            size = Size(exactRx * 2f, exactRy * 2f),
                            style = Stroke(width = 1.6f),
                        )
                        drawLine(StampTerracotta, Offset(c.x - 16f, c.y), Offset(c.x + 16f, c.y), strokeWidth = 2.0f)
                        drawLine(StampTerracotta, Offset(c.x, c.y - 16f), Offset(c.x, c.y + 16f), strokeWidth = 2.0f)
                        drawCircle(Color(0xFFFBF6EC), radius = 3.8f, center = c)
                        drawCircle(StampTerracotta, radius = 2.2f, center = c)
                    }
                }
                if (loupeLatLon == null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Text(
                            text = snappedCityName?.let { "📍 $it · 25km ring" } ?: "Tap zoom · Gold = 25km",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // Precision Micro-Nudge Crosshair Bar for exact 1000/1000 pins (scales down to ~3 km/tap at 16x zoom)
        val activePin = guessPin
        if (isPlacingPin && precisionLoupeEnabled && activePin != null && loupeLatLon == null) {
            val colors = MaterialTheme.colorScheme
            val stepDeg = (0.45 / scale.coerceAtLeast(1f)).coerceIn(0.025, 0.45)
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
                            snappedCityName = null
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDropPin?.invoke(nudgeLatLon(activePin, 0.0, -stepDeg))
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Nudge pin west", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = {
                            snappedCityName = null
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDropPin?.invoke(nudgeLatLon(activePin, stepDeg, 0.0))
                        },
                    ) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Nudge pin north", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = {
                            snappedCityName = null
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDropPin?.invoke(nudgeLatLon(activePin, -stepDeg, 0.0))
                        },
                    ) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Nudge pin south", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = {
                            snappedCityName = null
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDropPin?.invoke(nudgeLatLon(activePin, 0.0, stepDeg))
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Nudge pin east", tint = colors.onSurface, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Toggleable City/Country Atlas Labels pill (hidden in Expert Mode where showAtlasLabels = false)
        if (interactive && showAtlasLabels) {
            val colors = MaterialTheme.colorScheme
            Surface(
                onClick = { labelsVisible = !labelsVisible },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("map_atlas_labels_toggle"),
                shape = RoundedCornerShape(999.dp),
                color = if (labelsVisible) colors.surface.copy(alpha = 0.94f) else colors.surfaceVariant.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, if (labelsVisible) colors.secondary else colors.outline),
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationCity,
                        contentDescription = "Toggle city and country map labels",
                        tint = if (labelsVisible) colors.secondary else colors.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (labelsVisible) "Cities ON" else "Cities OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (labelsVisible) colors.onSurface else colors.onSurfaceVariant,
                    )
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
                if (isPlacingPin && activePin != null) {
                    // Compact 2x3 control pad keeps all 6 buttons at 48dp touch targets without clipping short viewports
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
                                onClick = { focusOnLatLon(activePin, targetScale = if (scale < 7.0f) 7.5f else 12.5f) },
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
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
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
