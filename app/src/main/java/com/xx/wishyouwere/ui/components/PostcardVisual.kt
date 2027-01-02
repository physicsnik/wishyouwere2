package com.xx.wishyouwere.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import com.xx.wishyouwere.game.GeoMath
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.data.PhotoLoadResult
import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardMode
import com.xx.wishyouwere.data.WikimediaPhotoMeta
import com.xx.wishyouwere.data.WikimediaPhotoRepository
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.OnAccentLight
import com.xx.wishyouwere.ui.theme.StampTerracotta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed class VisualState {
    data object Loading : VisualState()
    data class Ready(val bitmap: Bitmap, val meta: WikimediaPhotoMeta? = null) : VisualState()
    data class Error(val message: String) : VisualState()
}

/**
 * Renders either the bundled Cartoon WebP postcard OR a live/cached Wikimedia Commons photo.
 */
@Composable
fun PostcardVisual(
    card: PostcardEntry,
    mode: PostcardMode,
    wikiRepo: WikimediaPhotoRepository,
    showModeBadge: Boolean = true,
    allowPhotoCycle: Boolean = false,
    enableZoom: Boolean = false,
    onMetaLoaded: (WikimediaPhotoMeta?) -> Unit = {},
    onSwitchToCartoon: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var candidateIndex by remember(card.id, mode) { mutableIntStateOf(0) }
    var retryToken by remember(card.id, mode) { mutableIntStateOf(0) }
    var visualState by remember(card.id, mode, candidateIndex, retryToken) {
        mutableStateOf<VisualState>(VisualState.Loading)
    }
    var zoomScale by remember(card.id, mode, candidateIndex) { mutableFloatStateOf(1f) }
    var zoomOffset by remember(card.id, mode, candidateIndex) { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(enableZoom) {
        if (!enableZoom) {
            zoomScale = 1f
            zoomOffset = Offset.Zero
        }
    }

    fun clampZoomOffset(raw: Offset, s: Float, size: IntSize): Offset {
        if (s <= 1.01f || size.width == 0 || size.height == 0) return Offset.Zero
        val maxX = ((s - 1f) * size.width) / 2f
        val maxY = ((s - 1f) * size.height) / 2f
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY),
        )
    }

    LaunchedEffect(card.id, mode, candidateIndex, retryToken) {
        visualState = VisualState.Loading
        if (mode == PostcardMode.CARTOON) {
            onMetaLoaded(null)
            val bmp = withContext(Dispatchers.IO) {
                val path = card.assetPath ?: "cards/${card.id}.webp"
                runCatching {
                    context.assets.open(path).use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
            visualState = if (bmp != null) {
                VisualState.Ready(bmp, null)
            } else {
                VisualState.Error("Bundled artwork missing for ${card.id}.")
            }
        } else {
            when (val res = wikiRepo.loadPhoto(card, candidateIndex = candidateIndex, forceNetworkRefresh = retryToken > 0)) {
                is PhotoLoadResult.Success -> {
                    onMetaLoaded(res.meta)
                    visualState = VisualState.Ready(res.bitmap, res.meta)
                }
                is PhotoLoadResult.Failure -> {
                    onMetaLoaded(null)
                    visualState = VisualState.Error(res.message)
                }
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceVariant),
    ) {
        when (val state = visualState) {
            is VisualState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        color = if (mode == PostcardMode.CARTOON) colors.primary else colors.secondary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (mode == PostcardMode.WIKIMEDIA) {
                            "Fetching photo from Wikimedia Commons…"
                        } else {
                            "Developing postcard…"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            is VisualState.Ready -> {
                val imageBmp = remember(state.bitmap) { state.bitmap.asImageBitmap() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .onSizeChanged { boxSize = it }
                        .then(
                            if (enableZoom) {
                                Modifier
                                    .pointerInput(card.id, mode, candidateIndex) {
                                        detectTransformGestures { centroid, pan, zoom, _ ->
                                            val oldScale = zoomScale
                                            val nextScale = (oldScale * zoom).coerceIn(1f, 4.0f)
                                            if (oldScale <= 1.01f && nextScale <= 1.01f) return@detectTransformGestures
                                            val center = Offset(boxSize.width / 2f, boxSize.height / 2f)
                                            val rel = centroid - center - zoomOffset
                                            val ratio = nextScale / oldScale
                                            val nextRaw = zoomOffset + pan - rel * (ratio - 1f)
                                            zoomScale = nextScale
                                            zoomOffset = clampZoomOffset(nextRaw, nextScale, boxSize)
                                        }
                                    }
                                    .pointerInput(card.id, mode, candidateIndex) {
                                        detectTapGestures(
                                            onDoubleTap = { tap ->
                                                if (zoomScale > 1.15f) {
                                                    zoomScale = 1f
                                                    zoomOffset = Offset.Zero
                                                } else {
                                                    val nextScale = 2.4f
                                                    val cx = boxSize.width / 2f
                                                    val cy = boxSize.height / 2f
                                                    val raw = Offset((cx - tap.x) * (nextScale - 1f), (cy - tap.y) * (nextScale - 1f))
                                                    zoomScale = nextScale
                                                    zoomOffset = clampZoomOffset(raw, nextScale, boxSize)
                                                }
                                            },
                                        )
                                    }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Image(
                        bitmap = imageBmp,
                        contentDescription = "Mystery postcard scene",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = zoomOffset.x
                                translationY = zoomOffset.y
                            },
                    )
                }
            }

            is VisualState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.errorContainer)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Photo Unavailable",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { retryToken++ },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestGreen,
                                contentColor = OnAccentLight,
                            ),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry")
                        }
                        if (onSwitchToCartoon != null) {
                            OutlinedButton(
                                onClick = onSwitchToCartoon,
                                border = BorderStroke(1.dp, colors.primary),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Palette,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cartoons", color = colors.primary)
                            }
                        }
                    }
                }
            }
        }

        if (showModeBadge) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color(0xCC231E1A),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (mode == PostcardMode.CARTOON) Icons.Filled.Palette else Icons.Filled.PhotoCamera,
                        contentDescription = null,
                        tint = OnAccentLight,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (mode == PostcardMode.CARTOON) "CARTOON" else "WIKIMEDIA",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnAccentLight,
                    )
                }
            }
        }

        if (allowPhotoCycle && mode == PostcardMode.WIKIMEDIA) {
            val readyMeta = (visualState as? VisualState.Ready)?.meta
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                shape = CircleShape,
                color = Color(0xCC231E1A),
            ) {
                IconButton(
                    onClick = { candidateIndex++ },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Try another Wikimedia photo",
                        tint = OnAccentLight,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (readyMeta != null && readyMeta.totalCandidates > 1) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xAA231E1A),
                ) {
                    Text(
                        text = "Photo ${readyMeta.candidateIndex + 1}/${readyMeta.totalCandidates}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnAccentLight,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }

        if (enableZoom && visualState is VisualState.Ready) {
            if (zoomScale > 1.05f) {
                Surface(
                    onClick = {
                        zoomScale = 1f
                        zoomOffset = Offset.Zero
                    },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("postcard_zoom_reset_button"),
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xD9231E1A),
                ) {
                    Text(
                        text = String.format(java.util.Locale.US, "🔍 %.1f× · Reset", zoomScale),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = OnAccentLight,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            } else {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0x99231E1A),
                ) {
                    Text(
                        text = "🔍 Pinch / 2× tap to inspect",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnAccentLight,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PostcardThumb(
    card: PostcardEntry,
    mode: PostcardMode,
    wikiRepo: WikimediaPhotoRepository,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var bitmap by remember(card.id, mode) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(card.id, mode) {
        bitmap = if (mode == PostcardMode.CARTOON) {
            withContext(Dispatchers.IO) {
                val path = card.thumbPath ?: card.assetPath ?: "thumbs/${card.id}.webp"
                runCatching {
                    context.assets.open(path).use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
        } else {
            wikiRepo.loadCachedThumb(card)
        }
    }

    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val currentBmp = bitmap
        if (currentBmp != null) {
            Image(
                bitmap = remember(currentBmp) { currentBmp.asImageBitmap() },
                contentDescription = card.city,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (mode == PostcardMode.WIKIMEDIA) Icons.Filled.PhotoCamera else Icons.Filled.Palette,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (mode == PostcardMode.WIKIMEDIA) "Photo" else "Art",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Wraps PostcardVisual with interactive 3D rotation flip animation,
 * revealing a vintage postcard back with CancellationStamp ink postmark on score reveal.
 */
@Composable
fun FlippablePostcard(
    card: PostcardEntry,
    mode: PostcardMode,
    wikiRepo: WikimediaPhotoRepository,
    isFlipped: Boolean,
    onFlip: () -> Unit,
    score: Int? = null,
    showModeBadge: Boolean = true,
    allowPhotoCycle: Boolean = false,
    onMetaLoaded: (WikimediaPhotoMeta?) -> Unit = {},
    onSwitchToCartoon: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 600),
        label = "postcardFlip",
    )

    val isBackVisible = rotation > 90f

    Box(
        modifier = modifier
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
            .clickable { onFlip() },
    ) {
        if (!isBackVisible) {
            PostcardVisual(
                card = card,
                mode = mode,
                wikiRepo = wikiRepo,
                showModeBadge = showModeBadge,
                allowPhotoCycle = allowPhotoCycle,
                onMetaLoaded = onMetaLoaded,
                onSwitchToCartoon = onSwitchToCartoon,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Render Back of Postcard (rotated 180f so text is right side up when flipped)
            val colors = MaterialTheme.colorScheme
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f }
                    .background(colors.surface)
                    .padding(16.dp),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Left Column: Note & Destination Details
                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .padding(end = 8.dp),
                        ) {
                            Text(
                                text = "Greetings from ${card.city}!",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${card.country} · ${card.continent}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = GeoMath.formatLatLon(card.lat, card.lon),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondary,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            if (card.fact.isNotBlank()) {
                                Text(
                                    text = card.fact,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurface,
                                )
                            }
                        }

                        // Vertical divider line
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxSize()
                                .background(colors.outline),
                        )

                        // Right Column: Stamp & Cancellation Postmark
                        Column(
                            modifier = Modifier
                                .weight(0.9f)
                                .padding(start = 8.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            // Postage Stamp Box
                            Surface(
                                modifier = Modifier.size(54.dp, 64.dp),
                                shape = RoundedCornerShape(2.dp),
                                color = colors.surfaceVariant,
                                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f)),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "AIR MAIL\nPOSTAGE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.primary,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Cancellation Ink Postmark Stamp (if score is present)
                            if (score != null) {
                                CancellationStamp(
                                    city = card.city,
                                    score = score,
                                    size = 110.dp,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap card to flip back",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }
    }
}

