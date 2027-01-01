package com.xx.wishyouwere.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.data.CardGuessResult
import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardMode
import com.xx.wishyouwere.data.WikimediaPhotoMeta
import com.xx.wishyouwere.game.AudioEffects
import com.xx.wishyouwere.game.BonusTriviaEngine
import com.xx.wishyouwere.game.GeoMath
import com.xx.wishyouwere.game.LatLon
import com.xx.wishyouwere.game.Scoring
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.StampTerracotta

/**
 * Shared revealed postcard back content used in both Compact Portrait and Landscape/Tablet Split View
 * so players always get full feature parity: CompassDial, Favorite Star, Exact Pin & Hot-Streak badges,
 * Postcard Secret Bonus geographic trivia, and Wikimedia license attribution.
 */
@Composable
fun RevealedPostcardBackContent(
    card: PostcardEntry,
    result: CardGuessResult,
    mode: PostcardMode,
    useMiles: Boolean,
    maxCardScore: Int,
    isExpertMode: Boolean,
    showMiniArcMap: Boolean,
    hotStreakCount: Int,
    allCards: List<PostcardEntry>,
    fallbackDeck: List<PostcardEntry>,
    isFavorite: Boolean,
    alreadyRewardedTrivia: Boolean,
    currentPhotoMeta: WikimediaPhotoMeta?,
    onToggleFavorite: (String) -> Unit,
    onBonusTriviaCorrect: (String, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isExactPin = Scoring.isExactPin(result.score, isExpertMode)

    // Smooth score roll-up + flight arc drawing + exact-pin golden pulse on reveal
    val scoreAnim = remember(card.id, result.score) { Animatable(0f) }
    val arcAnim = remember(card.id, result.guessLat, result.guessLon) { Animatable(0f) }
    val exactPulseAnim = remember(card.id, isExactPin) { Animatable(0f) }

    LaunchedEffect(card.id, result.score) {
        launch {
            scoreAnim.snapTo(0f)
            scoreAnim.animateTo(
                targetValue = result.score.toFloat(),
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            )
        }
        launch {
            arcAnim.snapTo(0f)
            arcAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 780, easing = FastOutSlowInEasing),
            )
        }
        if (isExactPin) {
            launch {
                exactPulseAnim.snapTo(0.02f)
                exactPulseAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 920, easing = FastOutSlowInEasing),
                )
            }
        }
    }
    val displayedScore = scoreAnim.value.roundToInt()

    Column(
        modifier = modifier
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
                IconButton(onClick = { onToggleFavorite(card.id) }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Star postcard",
                        tint = if (isFavorite) AmberGold else colors.onSurfaceVariant,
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
                            text = "$displayedScore",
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

        val bearingDeg = remember(result.guessLat, result.guessLon, card.lat, card.lon) {
            GeoMath.initialBearingDeg(result.guessLat, result.guessLon, card.lat, card.lon)
        }
        val compassDir = remember(bearingDeg) { GeoMath.compassDirection(bearingDeg) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = Scoring.stampLabel(result.score),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (result.score >= 700) colors.secondary else colors.primary,
                )
                Text(
                    text = "Off by ${Scoring.formatDistance(result.distanceKm, useMiles)} · Head $compassDir",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$displayedScore / $maxCardScore pts",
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
            progress = { (scoreAnim.value / maxCardScore.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = when {
                result.score >= 850 -> colors.secondary
                result.score >= 550 -> AmberGold
                else -> colors.primary
            },
            trackColor = colors.surfaceVariant,
        )

        if (Scoring.isExactPin(result.score, isExpertMode)) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exact_pin_bonus_badge"),
                shape = RoundedCornerShape(10.dp),
                color = AmberGold.copy(alpha = 0.2f),
                border = BorderStroke(1.2.dp, AmberGold),
            ) {
                Text(
                    text = "🎯 EXACT ${result.score}/$maxCardScore PIN · +${Scoring.PERFECT_PIN_PASSPORT_BONUS} PASSPORT BONUS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        if (hotStreakCount >= Scoring.HOT_STREAK_MIN_COUNT) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hot_streak_bonus_badge"),
                shape = RoundedCornerShape(10.dp),
                color = StampTerracotta.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StampTerracotta.copy(alpha = 0.65f)),
            ) {
                Text(
                    text = "🔥 FIRST-CLASS STREAK ×$hotStreakCount · +${Scoring.HOT_STREAK_PASSPORT_BONUS} PASSPORT BONUS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        if (showMiniArcMap) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(GeoMath.MAP_ASPECT_RATIO),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.outline),
            ) {
                WorldMapCanvas(
                    interactive = false,
                    useMiles = useMiles,
                    guessPin = LatLon(result.guessLat, result.guessLon),
                    targetPin = LatLon(card.lat, card.lon),
                    arcProgress = arcAnim.value,
                    exactPinPulseProgress = if (isExactPin) exactPulseAnim.value else 0f,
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
        } else {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Coordinates: ${GeoMath.formatLatLon(card.lat, card.lon)}",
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
            BonusTriviaEngine.generateForCard(card, if (allCards.size >= 4) allCards else fallbackDeck)
        }
        var selectedTriviaIdx by remember(card.id) { mutableStateOf<Int?>(null) }

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("postcard_secret_bonus_card"),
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
                        text = if (alreadyRewardedTrivia) "Claimed ✓" else "+${trivia.rewardPoints} Passport pts",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (alreadyRewardedTrivia) colors.secondary else colors.primary,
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
                                    if (idx == trivia.correctIndex && !alreadyRewardedTrivia) {
                                        AudioEffects.playAchievementSfx()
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
        val meta = currentPhotoMeta
        if (mode == PostcardMode.WIKIMEDIA && meta != null) {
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
