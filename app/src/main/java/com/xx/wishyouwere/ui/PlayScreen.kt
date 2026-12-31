package com.xx.wishyouwere.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.data.CardGuessResult
import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardMode
import com.xx.wishyouwere.data.WikimediaPhotoMeta
import com.xx.wishyouwere.data.WikimediaPhotoRepository
import com.xx.wishyouwere.game.BonusTriviaEngine
import com.xx.wishyouwere.game.GeoMath
import com.xx.wishyouwere.game.LatLon
import com.xx.wishyouwere.game.PostcardShareRenderer
import com.xx.wishyouwere.game.ProgressiveHintHelper
import com.xx.wishyouwere.game.Scoring
import com.xx.wishyouwere.game.SurvivalRules
import com.xx.wishyouwere.ui.components.PostcardVisual
import com.xx.wishyouwere.ui.components.WorldMapCanvas
import com.xx.wishyouwere.ui.components.CompassDial
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.OnAccentLight
import com.xx.wishyouwere.ui.theme.StampTerracotta

@Composable
fun PlayScreen(
    deck: List<PostcardEntry>,
    startIndex: Int,
    initialResults: List<CardGuessResult>,
    mode: PostcardMode,
    isDaily: Boolean,
    issueNumber: Int?,
    useMiles: Boolean,
    wikiRepo: WikimediaPhotoRepository,
    allCards: List<PostcardEntry> = deck,
    headerTitle: String? = null,
    speedRunSeconds: Int? = null,
    isExpertMode: Boolean = false,
    isSurvivalMode: Boolean = false,
    favorites: Set<String> = emptySet(),
    answeredTriviaIds: Set<String> = emptySet(),
    onToggleFavorite: (String) -> Unit = {},
    onBonusTriviaCorrect: (String, Int) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onSwitchToCartoon: () -> Unit,
    onCardStamped: (CardGuessResult, Boolean) -> Unit,
    onFinishDeck: (List<CardGuessResult>) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val accent = if (mode == PostcardMode.CARTOON) StampTerracotta else ForestGreen
    val textAccent = if (mode == PostcardMode.CARTOON) colors.primary else colors.secondary
    val maxCardScore = if (isExpertMode) Scoring.MAX_EXPERT_CARD_SCORE else Scoring.MAX_CARD_SCORE

    var currentIndex by remember { mutableStateOf(startIndex.coerceIn(0, (deck.size - 1).coerceAtLeast(0))) }
    var results by remember { mutableStateOf(initialResults) }
    var selectedPin by remember(currentIndex) { mutableStateOf<LatLon?>(null) }
    var isDrawerOpen by remember(currentIndex) { mutableStateOf(false) }
    var showHint by remember(currentIndex) { mutableStateOf(false) }
    var continentHintUsed by remember(currentIndex) { mutableStateOf(false) }
    var radarHintUsed by remember(currentIndex) { mutableStateOf(false) }
    var currentPhotoMeta by remember(currentIndex, mode) { mutableStateOf<WikimediaPhotoMeta?>(null) }
    var speedRunFinished by remember { mutableStateOf(false) }
    var remainingFuelKm by remember { mutableDoubleStateOf(SurvivalRules.INITIAL_FUEL_KM) }
    var lastFuelGain by remember(currentIndex) { mutableIntStateOf(0) }

    val safeIndex = currentIndex.coerceIn(0, (deck.size - 1).coerceAtLeast(0))
    val card = deck[safeIndex]
    val currentResult = results.firstOrNull { it.cardId == card.id }
    val isStamped = currentResult != null
    val activeRadarCenter = remember(card.id, radarHintUsed) {
        if (radarHintUsed && !isExpertMode) ProgressiveHintHelper.offsetRadarCenter(card) else null
    }
    val currentHintPenalty = (if (continentHintUsed) ProgressiveHintHelper.CONTINENT_HINT_COST else 0) +
        (if (radarHintUsed) ProgressiveHintHelper.RADAR_HINT_COST else 0)

    val flipRotation by animateFloatAsState(
        targetValue = if (isStamped) 180f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "postcard_flip",
    )

    // Preload the upcoming Wikimedia Commons photo while the player studies the current card
    LaunchedEffect(safeIndex, mode, deck) {
        if (mode == PostcardMode.WIKIMEDIA && safeIndex + 1 < deck.size) {
            wikiRepo.prefetchPhoto(deck[safeIndex + 1])
        }
    }

    LaunchedEffect(isStamped) {
        if (isStamped) {
            isDrawerOpen = false
        }
    }

    LaunchedEffect(speedRunSeconds) {
        if (speedRunSeconds != null && speedRunSeconds <= 0 && !speedRunFinished) {
            speedRunFinished = true
            isDrawerOpen = false
            onFinishDeck(results)
        }
    }

    fun confirmStamp() {
        val pin = selectedPin ?: return
        val distKm = GeoMath.haversineKm(pin.lat, pin.lon, card.lat, card.lon)
        val rawScore = Scoring.scoreFromDistanceKm(distKm, isExpertMode = isExpertMode)
        val score = (rawScore - currentHintPenalty).coerceAtLeast(0)
        val newRes = CardGuessResult(
            cardId = card.id,
            guessLat = pin.lat,
            guessLon = pin.lon,
            distanceKm = distKm,
            score = score,
            modeKey = mode.key,
        )
        val updated = results.filterNot { it.cardId == card.id } + newRes
        results = updated

        val isBullseye = distKm <= SurvivalRules.BULLSEYE_THRESHOLD_KM
        var lowFuel = false
        if (isSurvivalMode) {
            val bonus = if (isBullseye) SurvivalRules.BULLSEYE_BONUS_FUEL_KM else 0.0
            lastFuelGain = bonus.toInt()
            remainingFuelKm = (remainingFuelKm - distKm + bonus).coerceAtLeast(0.0)
            lowFuel = remainingFuelKm <= 3000.0
            if (lowFuel) {
                com.xx.wishyouwere.game.AudioEffects.playFuelWarningSfx()
            }
        }
        val allDone = updated.size >= deck.size || (isSurvivalMode && remainingFuelKm <= 0.0)

        // Distinct tactile feedback: bullseye confirm, low-fuel reject, or classic stamp thud
        when {
            isBullseye && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                com.xx.wishyouwere.game.AudioEffects.playAchievementSfx()
            }
            lowFuel && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                view.performHapticFeedback(HapticFeedbackConstants.REJECT)
            }
            else -> {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
        com.xx.wishyouwere.game.AudioEffects.playPostmarkStampSfx()
        onCardStamped(newRes, allDone)
    }

    val runningScore = results.sumOf { it.score }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val totalHeight = this.maxHeight
        val isSplitLayout = this.maxWidth >= 680.dp || (this.maxWidth > this.maxHeight && this.maxWidth >= 560.dp)

        LaunchedEffect(isSplitLayout) {
            if (isSplitLayout) {
                isDrawerOpen = false
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.onBackground,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headerTitle ?: (if (isDaily && issueNumber != null) "Issue #$issueNumber" else "Practice"),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Card ${currentIndex + 1} of ${deck.size} · ${mode.shortLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (speedRunSeconds != null) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = StampTerracotta,
                        ) {
                            Text(
                                text = "⏱️ ${speedRunSeconds}s",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    if (isSurvivalMode) {
                        val fuelColor = when {
                            remainingFuelKm <= 3000 -> StampTerracotta
                            remainingFuelKm <= 6500 -> AmberGold
                            else -> ForestGreen
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = fuelColor,
                        ) {
                            Text(
                                text = "⛽ ${Scoring.formatDistance(remainingFuelKm, useMiles)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline),
                    ) {
                        Text(
                            text = "$runningScore pts",
                            style = MaterialTheme.typography.labelLarge,
                            color = textAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            if (isSurvivalMode) {
                val fuelPct = (remainingFuelKm / SurvivalRules.INITIAL_FUEL_KM).toFloat().coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { fuelPct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = when {
                        fuelPct <= 0.2f -> StampTerracotta
                        fuelPct <= 0.45f -> AmberGold
                        else -> ForestGreen
                    },
                    trackColor = colors.surfaceVariant,
                )
                if (lastFuelGain > 0 && isStamped) {
                    Text(
                        text = "🎯 Dead-On Bonus: +${Scoring.formatDistance(SurvivalRules.BULLSEYE_BONUS_FUEL_KM, useMiles)} fuel!",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ForestGreen,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 4.dp),
                    )
                }
            }

            // Main stage: Side-by-side Split View on tablets/landscape, Vertical + Drawer on phones
            if (isSplitLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("play_split_layout"),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left pane: Postcard + Clues
                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                modifier = Modifier
                                    .aspectRatio(4f / 5f, matchHeightConstraintsFirst = true)
                                    .graphicsLayer {
                                        rotationY = flipRotation
                                        cameraDistance = 14f * density.density
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                border = BorderStroke(1.5.dp, colors.outline),
                                shadowElevation = 6.dp,
                            ) {
                                if (flipRotation <= 90f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(10.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    ) {
                                        PostcardVisual(
                                            card = card,
                                            mode = mode,
                                            wikiRepo = wikiRepo,
                                            showModeBadge = true,
                                            allowPhotoCycle = true,
                                            onMetaLoaded = { currentPhotoMeta = it },
                                            onSwitchToCartoon = onSwitchToCartoon,
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { rotationY = 180f },
                                    ) {
                                        currentResult?.let { res ->
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(colors.surface)
                                                    .verticalScroll(rememberScrollState())
                                                    .padding(14.dp),
                                            ) {
                                                Text(
                                                    text = "POSTMARK · ${card.dateLabel.uppercase()} ${card.year}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = card.city,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.onSurface,
                                                )
                                                Text(
                                                    text = if (card.region.isNotBlank()) "${card.region}, ${card.country}" else card.country,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.onSurfaceVariant,
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = "${Scoring.stampLabel(res.score)} · ${res.score} / $maxCardScore pts",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (res.score >= 700) colors.secondary else colors.primary,
                                                )
                                                Text(
                                                    text = "Off by ${Scoring.formatDistance(res.distanceKm, useMiles)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.onSurfaceVariant,
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = card.fact,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!isStamped && !isExpertMode) {
                            Spacer(modifier = Modifier.height(8.dp))
                            if (showHint || continentHintUsed || radarHintUsed) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.surface,
                                    border = BorderStroke(1.dp, colors.outline),
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        if (showHint) {
                                            Text(card.hint, style = MaterialTheme.typography.labelSmall, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (continentHintUsed) {
                                            Text("🧭 ${ProgressiveHintHelper.hemisphereAndContinent(card)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = colors.secondary)
                                        }
                                        if (radarHintUsed) {
                                            Text("📡 1,500 km radar active on map", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AmberGold)
                                        }
                                    }
                                }
                            }
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            showHint = !showHint
                                            if (showHint) com.xx.wishyouwere.game.AudioEffects.playHintRevealSfx()
                                        },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (showHint) AmberGold.copy(alpha = 0.16f) else colors.surface,
                                    border = BorderStroke(1.dp, colors.outline),
                                ) {
                                    Text(
                                        text = if (showHint) "Hide Clue" else "💡 Clue",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(enabled = !continentHintUsed) {
                                            continentHintUsed = true
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            com.xx.wishyouwere.game.AudioEffects.playHintRevealSfx()
                                        },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (continentHintUsed) colors.secondary.copy(alpha = 0.16f) else colors.surface,
                                    border = BorderStroke(1.dp, if (continentHintUsed) colors.secondary else colors.outline),
                                ) {
                                    Text(
                                        text = if (continentHintUsed) "Region ✓" else "Region (-${ProgressiveHintHelper.CONTINENT_HINT_COST})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (continentHintUsed) colors.secondary else colors.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(enabled = !radarHintUsed) {
                                            radarHintUsed = true
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            com.xx.wishyouwere.game.AudioEffects.playHintRevealSfx()
                                        },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (radarHintUsed) AmberGold.copy(alpha = 0.2f) else colors.surface,
                                    border = BorderStroke(1.dp, if (radarHintUsed) AmberGold else colors.outline),
                                ) {
                                    Text(
                                        text = if (radarHintUsed) "Radar ✓" else "Radar (-${ProgressiveHintHelper.RADAR_HINT_COST})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (radarHintUsed) AmberGold else colors.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Right pane: Live Interactive World Map + Confirm / Next actions
                    Column(
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, colors.outline),
                            shadowElevation = 4.dp,
                        ) {
                            WorldMapCanvas(
                                modifier = Modifier.fillMaxSize(),
                                interactive = !isStamped,
                                fitWorldInitially = true,
                                guessPin = if (isStamped) currentResult?.let { LatLon(it.guessLat, it.guessLon) } else selectedPin,
                                targetPin = if (isStamped) LatLon(card.lat, card.lon) else null,
                                hintRadarCenter = if (!isStamped) activeRadarCenter else null,
                                hintRadarRadiusKm = ProgressiveHintHelper.RADAR_RADIUS_KM,
                                onDropPin = { pin -> if (!isStamped) selectedPin = pin },
                            )
                        }

                        if (!isStamped) {
                            Button(
                                onClick = { confirmStamp() },
                                enabled = selectedPin != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("split_confirm_stamp_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = OnAccentLight,
                                    disabledContainerColor = colors.surfaceVariant,
                                    disabledContentColor = colors.onSurfaceVariant,
                                ),
                            ) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (selectedPin != null) "Confirm Stamp" else "Tap the map to drop pin",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            val outOfFuel = isSurvivalMode && remainingFuelKm <= 0.0
                            val isLast = currentIndex >= deck.lastIndex || outOfFuel
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val curResult = currentResult
                                        val caption = Scoring.buildSingleCardShareText(
                                            cardCity = card.city,
                                            cardCountry = card.country,
                                            score = curResult?.score ?: 1000,
                                            distanceKm = curResult?.distanceKm ?: 0.0,
                                            useMiles = useMiles,
                                        )
                                        scope.launch {
                                            PostcardShareRenderer.shareRenderedPostcard(
                                                context = context,
                                                card = card,
                                                mode = mode,
                                                score = curResult?.score,
                                                distanceKm = curResult?.distanceKm,
                                                useMiles = useMiles,
                                                captionText = caption,
                                                subject = "WishYouWere Postcard from ${card.city}, ${card.country}",
                                            )
                                        }
                                    },
                                    modifier = Modifier.height(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.outline),
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share postcard image", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                                }

                                Button(
                                    onClick = {
                                        if (isLast) {
                                            onFinishDeck(results)
                                        } else {
                                            com.xx.wishyouwere.game.AudioEffects.playCardFlipSfx()
                                            currentIndex = (currentIndex + 1).coerceAtMost(deck.lastIndex)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (outOfFuel) StampTerracotta else ForestGreen,
                                        contentColor = OnAccentLight,
                                    ),
                                ) {
                                    Text(
                                        text = when {
                                            outOfFuel -> "Out of Fuel · Summary"
                                            isLast -> "View Summary"
                                            else -> "Next Postcard"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            } else {
            // Compact Portrait stage
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 5f)
                        .graphicsLayer {
                            rotationY = flipRotation
                            cameraDistance = 14f * density.density
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.5.dp, colors.outline),
                    shadowElevation = 6.dp,
                ) {
                    if (flipRotation <= 90f) {
                        // FRONT: Mystery Postcard
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        ) {
                            PostcardVisual(
                                card = card,
                                mode = mode,
                                wikiRepo = wikiRepo,
                                showModeBadge = true,
                                allowPhotoCycle = true,
                                onMetaLoaded = { currentPhotoMeta = it },
                                onSwitchToCartoon = onSwitchToCartoon,
                            )
                        }
                    } else {
                        // BACK: Revealed Postmark, Distance, Arc Map & Attribution
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationY = 180f },
                        ) {
                            currentResult?.let { res ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.surface)
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "POSTMARK · ${card.dateLabel.uppercase()} ${card.year}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = card.city,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = colors.onSurface,
                                        )
                                        Text(
                                            text = if (card.region.isNotBlank()) "${card.region}, ${card.country}" else card.country,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val isFav = favorites.contains(card.id)
                                        IconButton(onClick = { onToggleFavorite(card.id) }) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                contentDescription = "Star postcard",
                                                tint = if (isFav) AmberGold else colors.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.Transparent,
                                            border = BorderStroke(1.5.dp, colors.primary),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                            ) {
                                                Text(
                                                    text = card.iso2,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = colors.primary,
                                                )
                                                Text(
                                                    text = "${res.score}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = colors.outline)
                                Spacer(modifier = Modifier.height(10.dp))

                                val bearingDeg = remember(res.guessLat, res.guessLon, card.lat, card.lon) {
                                    GeoMath.initialBearingDeg(res.guessLat, res.guessLon, card.lat, card.lon)
                                }
                                val compassDir = remember(bearingDeg) { GeoMath.compassDirection(bearingDeg) }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = Scoring.stampLabel(res.score),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (res.score >= 700) colors.secondary else colors.primary,
                                        )
                                        Text(
                                            text = "Off by ${Scoring.formatDistance(res.distanceKm, useMiles)} · Head $compassDir",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${res.score} / $maxCardScore pts",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onSurface,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    CompassDial(
                                        bearingDeg = bearingDeg,
                                        size = 58.dp,
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (res.score / maxCardScore.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = when {
                                        res.score >= 850 -> colors.secondary
                                        res.score >= 550 -> AmberGold
                                        else -> colors.primary
                                    },
                                    trackColor = colors.surfaceVariant,
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                // Mini arc reveal map
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(GeoMath.MAP_ASPECT_RATIO),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, colors.outline),
                                ) {
                                    WorldMapCanvas(
                                        interactive = false,
                                        guessPin = LatLon(res.guessLat, res.guessLon),
                                        targetPin = LatLon(card.lat, card.lon),
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "● Your pin   ● Actual",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                    Text(
                                        text = GeoMath.formatLatLon(card.lat, card.lon),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = card.fact,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurface,
                                )

                                // Interactive Postcard Secrets Bonus Trivia (+100 Passport pts)
                                val trivia = remember(card.id, allCards.size) {
                                    BonusTriviaEngine.generateForCard(card, if (allCards.size >= 4) allCards else deck)
                                }
                                var selectedTriviaIdx by remember(card.id) { mutableStateOf<Int?>(null) }
                                val alreadyRewarded = answeredTriviaIds.contains(card.id)

                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.background,
                                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f)),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "🧠 POSTCARD SECRET BONUS",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = AmberGold,
                                            )
                                            Text(
                                                text = if (alreadyRewarded) "Claimed ✓" else "+${trivia.rewardPoints} Passport pts",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (alreadyRewarded) colors.secondary else colors.primary,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = trivia.prompt,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface,
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            trivia.options.forEachIndexed { idx, opt ->
                                                val isPicked = selectedTriviaIdx == idx
                                                val isCorrect = idx == trivia.correctIndex
                                                val revealed = selectedTriviaIdx != null
                                                val bgColor = when {
                                                    revealed && isCorrect -> colors.secondary.copy(alpha = 0.18f)
                                                    revealed && isPicked && !isCorrect -> colors.error.copy(alpha = 0.15f)
                                                    else -> colors.surface
                                                }
                                                val borderColor = when {
                                                    revealed && isCorrect -> colors.secondary
                                                    revealed && isPicked && !isCorrect -> colors.error
                                                    else -> colors.outline
                                                }
                                                Surface(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable(enabled = !revealed) {
                                                            selectedTriviaIdx = idx
                                                            if (idx == trivia.correctIndex && !alreadyRewarded) {
                                                                com.xx.wishyouwere.game.AudioEffects.playAchievementSfx()
                                                                onBonusTriviaCorrect(card.id, trivia.rewardPoints)
                                                            }
                                                        },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = bgColor,
                                                    border = BorderStroke(1.dp, borderColor),
                                                ) {
                                                    Text(
                                                        text = opt,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.onSurface,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = colors.outline.copy(alpha = 0.7f))
                                Spacer(modifier = Modifier.height(8.dp))

                                // License & Attribution footer
                                if (mode == PostcardMode.WIKIMEDIA && currentPhotoMeta != null) {
                                    val meta = currentPhotoMeta!!
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = "Photo: ${meta.artist}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "License: ${meta.license}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                        if (meta.sourcePageUrl.startsWith("https://")) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        runCatching {
                                                            context.startActivity(
                                                                Intent(Intent.ACTION_VIEW, Uri.parse(meta.sourcePageUrl)),
                                                            )
                                                        }
                                                    }
                                                    .padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "View on Wikimedia Commons",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.secondary,
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                    contentDescription = "Open source page",
                                                    tint = colors.secondary,
                                                    modifier = Modifier.size(12.dp),
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = card.attribution.ifBlank { "WishYouWere Postcard" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                            }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Optional poetic clue pill on unflipped front (hidden in Expert Mode)
                if (!isStamped && !isDrawerOpen) {
                    if (isExpertMode) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = StampTerracotta.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, StampTerracotta.copy(alpha = 0.5f)),
                        ) {
                            Text(
                                text = "🔥 Expert Mode · No clues · +20% pts",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    } else {
                        AnimatedVisibility(
                            visible = showHint || continentHintUsed || radarHintUsed,
                            enter = fadeIn(),
                            exit = fadeOut(),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.outline),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (showHint) {
                                        Text(
                                            text = card.hint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurface,
                                        )
                                    }
                                    if (continentHintUsed) {
                                        Text(
                                            text = "🧭 ${ProgressiveHintHelper.hemisphereAndContinent(card)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.secondary,
                                        )
                                    }
                                    if (radarHintUsed) {
                                        Text(
                                            text = "📡 Radar zone active on map (1,500 km radius)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = AmberGold,
                                        )
                                    }
                                }
                            }
                        }

                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        showHint = !showHint
                                        if (showHint) com.xx.wishyouwere.game.AudioEffects.playHintRevealSfx()
                                    },
                                shape = RoundedCornerShape(999.dp),
                                color = if (showHint) AmberGold.copy(alpha = 0.16f) else colors.surface,
                                border = BorderStroke(1.dp, colors.outline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = AmberGold, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (showHint) "Hide" else "Clue",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface,
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(enabled = !continentHintUsed) {
                                        continentHintUsed = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        com.xx.wishyouwere.game.AudioEffects.playHintRevealSfx()
                                    },
                                shape = RoundedCornerShape(999.dp),
                                color = if (continentHintUsed) colors.secondary.copy(alpha = 0.16f) else colors.surface,
                                border = BorderStroke(1.dp, if (continentHintUsed) colors.secondary else colors.outline),
                            ) {
                                Text(
                                    text = if (continentHintUsed) "Region ✓" else "Region (-${ProgressiveHintHelper.CONTINENT_HINT_COST})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (continentHintUsed) colors.secondary else colors.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }

                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(enabled = !radarHintUsed) {
                                        radarHintUsed = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        com.xx.wishyouwere.game.AudioEffects.playHintRevealSfx()
                                    },
                                shape = RoundedCornerShape(999.dp),
                                color = if (radarHintUsed) AmberGold.copy(alpha = 0.2f) else colors.surface,
                                border = BorderStroke(1.dp, if (radarHintUsed) AmberGold else colors.outline),
                            ) {
                                Text(
                                    text = if (radarHintUsed) "Radar ✓" else "Radar (-${ProgressiveHintHelper.RADAR_HINT_COST})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (radarHintUsed) AmberGold else colors.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Bottom action bar when map drawer is closed
            if (!isStamped) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (selectedPin != null) "Pin placed" else "Open World Map",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                            )
                            Text(
                                text = selectedPin?.let { GeoMath.formatLatLon(it.lat, it.lon) }
                                    ?: "Pin where this postcard came from",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = { isDrawerOpen = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = OnAccentLight,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(46.dp),
                        ) {
                            Icon(Icons.Filled.Place, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (selectedPin != null) "Adjust Pin" else "Drop Pin")
                        }
                    }
                }
            } else {
                // Next Card / Finish Issue button + Rendered PNG Share Postcard button
                val outOfFuel = isSurvivalMode && remainingFuelKm <= 0.0
                val isLast = currentIndex >= deck.lastIndex || outOfFuel
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val curResult = currentResult
                            val caption = Scoring.buildSingleCardShareText(
                                cardCity = card.city,
                                cardCountry = card.country,
                                score = curResult?.score ?: 1000,
                                distanceKm = curResult?.distanceKm ?: 0.0,
                                useMiles = useMiles,
                            )
                            scope.launch {
                                PostcardShareRenderer.shareRenderedPostcard(
                                    context = context,
                                    card = card,
                                    mode = mode,
                                    score = curResult?.score,
                                    distanceKm = curResult?.distanceKm,
                                    useMiles = useMiles,
                                    captionText = caption,
                                    subject = "WishYouWere Postcard from ${card.city}, ${card.country}",
                                )
                            }
                        },
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share postcard image", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                    }

                    Button(
                        onClick = {
                            if (isLast) {
                                onFinishDeck(results)
                            } else {
                                com.xx.wishyouwere.game.AudioEffects.playCardFlipSfx()
                                currentIndex = (currentIndex + 1).coerceAtMost(deck.lastIndex)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (outOfFuel) StampTerracotta else ForestGreen,
                            contentColor = OnAccentLight,
                        ),
                    ) {
                        Text(
                            text = when {
                                outOfFuel -> "Out of Fuel · Summary"
                                isLast -> "View Summary"
                                else -> "Next Postcard"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
            }
        }

        // Slide-up interactive map sheet (compact portrait mode only)
        val sheetHeight by animateDpAsState(
            targetValue = if (!isSplitLayout && isDrawerOpen && !isStamped) totalHeight * 0.72f else 0.dp,
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            label = "map_sheet_height",
        )

        if (sheetHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x55000000))
                    .clickable { isDrawerOpen = false },
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(sheetHeight),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = colors.surface,
                shadowElevation = 14.dp,
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Sheet handle & header
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .width(44.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.outline)
                            .align(Alignment.CenterHorizontally),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "Pin the Location",
                                style = MaterialTheme.typography.headlineSmall,
                                color = colors.onSurface,
                            )
                            Text(
                                text = selectedPin?.let { GeoMath.formatLatLon(it.lat, it.lon) }
                                    ?: "Pinch to zoom · Tap anywhere to drop a pin",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { isDrawerOpen = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close map", tint = colors.onSurface)
                        }
                    }

                    // Spacious interactive map fills available drawer height
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    ) {
                        WorldMapCanvas(
                            modifier = Modifier.fillMaxSize(),
                            interactive = true,
                            guessPin = selectedPin,
                            hintRadarCenter = activeRadarCenter,
                            hintRadarRadiusKm = ProgressiveHintHelper.RADAR_RADIUS_KM,
                            onDropPin = { pin -> selectedPin = pin },
                        )
                    }

                    // Confirm button bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { confirmStamp() },
                            enabled = selectedPin != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = OnAccentLight,
                                disabledContainerColor = colors.surfaceVariant,
                                disabledContentColor = colors.onSurfaceVariant,
                            ),
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (selectedPin != null) "Confirm Stamp" else "Tap the map first",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}
