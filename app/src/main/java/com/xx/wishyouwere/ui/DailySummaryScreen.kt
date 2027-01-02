package com.xx.wishyouwere.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.data.CardGuessResult
import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardMode
import com.xx.wishyouwere.game.GeoMath
import com.xx.wishyouwere.game.LatLon
import com.xx.wishyouwere.game.Scoring
import com.xx.wishyouwere.ui.components.CelebrationOverlay
import com.xx.wishyouwere.ui.components.MapArc
import com.xx.wishyouwere.ui.components.WorldMapCanvas
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.OnAccentLight
import com.xx.wishyouwere.ui.theme.StampTerracotta

@Composable
fun DailySummaryScreen(
    issueNumber: Int?,
    mode: PostcardMode,
    deck: List<PostcardEntry>,
    results: List<CardGuessResult>,
    useMiles: Boolean,
    deckTitle: String? = null,
    isExpertMode: Boolean = false,
    isJourneyMode: Boolean = false,
    isSurvivalMode: Boolean = false,
    isNewSurvivalRecord: Boolean = false,
    isSurvivalCleared: Boolean = false,
    survivalBonusPointsAwarded: Int = 0,
    survivalFreezesAwarded: Int = 0,
    challengeSeedCode: String? = null,
    milestoneBannerText: String? = null,
    leaderboardLabel: String = "🏆 View Daily Leaderboard",
    onOpenLeaderboard: (() -> Unit)? = null,
    onRematchMisses: ((List<PostcardEntry>) -> Unit)? = null,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val accent = if (mode == PostcardMode.CARTOON) StampTerracotta else ForestGreen
    val textAccent = if (mode == PostcardMode.CARTOON) colors.primary else colors.secondary
    val totalScore = results.sumOf { it.score }
    val maxPerCard = if (isExpertMode) Scoring.MAX_EXPERT_CARD_SCORE else Scoring.MAX_CARD_SCORE
    val totalPossible = if (isSurvivalMode) results.size.coerceAtLeast(1) * maxPerCard else deck.size.coerceAtLeast(results.size).coerceAtLeast(1) * maxPerCard
    val byId = remember(deck) { deck.associateBy { it.id } }
    val missedCards = remember(results, byId) {
        results.filter { it.score < 750 }.mapNotNull { byId[it.cardId] }.distinctBy { it.id }
    }

    var selectedRowIdx by remember { mutableStateOf<Int?>(null) }
    var focusTarget by remember { mutableStateOf<LatLon?>(null) }
    var focusRequestKey by remember { mutableIntStateOf(0) }

    var showSurvivalCelebration by remember(isSurvivalCleared) { mutableStateOf(isSurvivalCleared) }
    LaunchedEffect(isSurvivalCleared) {
        if (isSurvivalCleared) {
            com.xx.wishyouwere.game.AudioEffects.playSurvivalVictoryFanfareSfx()
        }
    }

    // For Journey Mode, plot the sequential expedition flight route between stops!
    val (arcs, resultIndexToArcIndex) = remember(isJourneyMode, deck, results, byId, accent) {
        if (isJourneyMode && deck.size >= 2) {
            val jArcs = deck.zipWithNext().map { (a, b) ->
                MapArc(
                    from = LatLon(a.lat, a.lon),
                    to = LatLon(b.lat, b.lon),
                    color = ForestGreen,
                )
            }
            val map = results.indices.associateWith { idx -> idx.coerceIn(0, (jArcs.size - 1).coerceAtLeast(0)) }
            jArcs to map
        } else {
            val list = mutableListOf<MapArc>()
            val map = mutableMapOf<Int, Int>()
            results.forEachIndexed { idx, res ->
                val card = byId[res.cardId] ?: return@forEachIndexed
                map[idx] = list.size
                list.add(
                    MapArc(
                        from = LatLon(res.guessLat, res.guessLon),
                        to = LatLon(card.lat, card.lon),
                        color = accent,
                    ),
                )
            }
            list to map
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = textAccent.copy(alpha = 0.16f),
        ) {
            val badgeText = when {
                isSurvivalMode -> "⛽ ENDLESS SURVIVAL · ${mode.shortLabel.uppercase()}"
                isJourneyMode -> "🗺️ ${deckTitle?.uppercase() ?: "JOURNEY"} · 7 STAMPS"
                issueNumber != null -> "ISSUE #$issueNumber · ${mode.shortLabel.uppercase()}"
                !deckTitle.isNullOrBlank() -> "${deckTitle.uppercase()} · ${mode.shortLabel.uppercase()}"
                else -> "PRACTICE · ${mode.shortLabel.uppercase()}"
            }
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = textAccent,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (isSurvivalMode) "${results.size} Stamps · $totalScore pts" else "$totalScore / $totalPossible",
            style = MaterialTheme.typography.displaySmall,
            color = colors.onBackground,
            textAlign = TextAlign.Center,
        )
        if (isSurvivalMode && isNewSurvivalRecord) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = AmberGold.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, AmberGold),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                Text(
                    text = "🏅 New Personal Survival Best!",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = AmberGold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (results.isEmpty()) "⏱️ Time Expired" else results.joinToString(" ") { Scoring.ratingEmoji(it.score) },
            style = MaterialTheme.typography.headlineSmall,
        )
        if (!isSurvivalMode && results.size < deck.size) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${results.size} of ${deck.size} postcards stamped",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }

        // Grand 40/40 Survival Gauntlet Victory Rewards Card
        if (isSurvivalCleared) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("survival_victory_rewards_card"),
                shape = RoundedCornerShape(18.dp),
                color = AmberGold.copy(alpha = 0.16f),
                border = BorderStroke(2.dp, AmberGold),
                shadowElevation = 4.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "🏆 40/40 SURVIVAL GAUNTLET CONQUERED!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Masterful navigation — you stamped every single destination without running out of fuel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (survivalBonusPointsAwarded > 0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.surface,
                                border = BorderStroke(1.2.dp, AmberGold),
                            ) {
                                Text(
                                    text = "⭐ +$survivalBonusPointsAwarded Passport Pts",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                        if (survivalFreezesAwarded > 0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colors.surface,
                                border = BorderStroke(1.2.dp, colors.secondary),
                            ) {
                                Text(
                                    text = "❄️ +$survivalFreezesAwarded Streak Freezes",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.secondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = colors.surface,
                            border = BorderStroke(1.2.dp, StampTerracotta),
                        ) {
                            Text(
                                text = "👑 Champion Seal Unlocked",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = StampTerracotta,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        // Gentle one-time Milestone Celebration + In-App Review CTA
        if (!milestoneBannerText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = AmberGold.copy(alpha = 0.14f),
                border = BorderStroke(1.2.dp, AmberGold),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "🎉 Milestone Unlocked!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = milestoneBannerText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            val rateUri = Uri.parse(Scoring.PLAY_STORE_URL)
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, rateUri)) }
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AmberGold),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Enjoying it? Rate on Google Play",
                            color = colors.onSurface,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Interactive world summary arc / journey route map (tap any card row below to zoom & highlight)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isJourneyMode) "EXPEDITION FLIGHT ROUTE · TAP STOP" else "FLIGHT LOG MAP · TAP ROW TO FOCUS",
                style = MaterialTheme.typography.labelSmall,
                color = if (isJourneyMode) colors.secondary else colors.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selectedRowIdx != null) {
                Surface(
                    onClick = {
                        selectedRowIdx = null
                        focusTarget = null
                        focusRequestKey++
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("summary_map_show_all_button"),
                    shape = RoundedCornerShape(999.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, AmberGold),
                ) {
                    Text(
                        text = "Show All",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, if (selectedRowIdx != null) AmberGold else colors.outline),
            shadowElevation = 2.dp,
        ) {
            WorldMapCanvas(
                interactive = true,
                fitWorldInitially = true,
                showAtlasLabels = true,
                useMiles = useMiles,
                extraArcs = arcs,
                highlightedArcIndex = selectedRowIdx?.let { resultIndexToArcIndex[it] },
                focusTarget = focusTarget,
                focusZoom = 3.6f,
                focusRequestKey = focusRequestKey,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            results.forEachIndexed { idx, res ->
                val card = byId[res.cardId]
                val isSelected = selectedRowIdx == idx
                Surface(
                    onClick = {
                        if (isSelected) {
                            selectedRowIdx = null
                            focusTarget = null
                        } else {
                            selectedRowIdx = idx
                            focusTarget = card?.let { LatLon(it.lat, it.lon) }
                        }
                        focusRequestKey++
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("summary_result_row_$idx"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) AmberGold.copy(alpha = 0.12f) else colors.surface,
                    border = BorderStroke(if (isSelected) 1.6.dp else 1.dp, if (isSelected) AmberGold else colors.outline),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${idx + 1}. ${card?.city ?: res.cardId}",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            )
                            Text(
                                text = "${card?.country ?: ""} · Off by ${Scoring.formatDistance(res.distanceKm, useMiles)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${res.score}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (res.score >= 700) colors.secondary else colors.primary,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(Scoring.ratingEmoji(res.score))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = {
                val text = Scoring.buildShareText(
                    issueNumber = issueNumber,
                    mode = mode,
                    results = results,
                    useMiles = useMiles,
                    deckTitle = deckTitle,
                    totalCards = if (isSurvivalMode) results.size else deck.size,
                    isExpertMode = isExpertMode,
                    isSurvivalCleared = isSurvivalCleared,
                )
                Scoring.shareToSocialApps(
                    context = context,
                    shareText = text,
                    title = "Share Result via Social Media, Email & More",
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = OnAccentLight,
            ),
        ) {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Share Score", style = MaterialTheme.typography.labelLarge)
        }

        if (missedCards.isNotEmpty() && onRematchMisses != null) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { onRematchMisses(missedCards) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("summary_rematch_misses_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                border = BorderStroke(1.2.dp, AmberGold),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = AmberGold.copy(alpha = 0.12f)),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Rematch Misses (${missedCards.size} ${if (missedCards.size == 1) "card" else "cards"})",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!challengeSeedCode.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    val inviteText = Scoring.buildChallengeInviteText(
                        seedCode = challengeSeedCode,
                        challengerScore = totalScore,
                        maxScore = totalPossible,
                    )
                    Scoring.shareToSocialApps(
                        context = context,
                        shareText = inviteText,
                        title = "Challenge a Friend (Deep Link + Code)",
                        subject = "WishYouWere Duel: Beat my $totalScore pts!",
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                border = BorderStroke(1.dp, colors.primary),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
            ) {
                Icon(Icons.Filled.VpnKey, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Challenge a Friend ($challengeSeedCode)",
                    color = colors.primary,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (onOpenLeaderboard != null) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenLeaderboard,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.secondary),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
            ) {
                Text(leaderboardLabel, color = colors.secondary, style = MaterialTheme.typography.labelLarge)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, colors.outline),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
        ) {
            Icon(Icons.Filled.Home, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Back to Home", color = colors.onSurface, style = MaterialTheme.typography.labelLarge)
        }
    }

    CelebrationOverlay(
        visible = showSurvivalCelebration,
        emoji = "🏆",
        title = "40/40 Survival Conquered!",
        subtitle = "You stamped every destination in the Survival Gauntlet",
        rewardPill = "+$survivalBonusPointsAwarded Passport Pts · +$survivalFreezesAwarded ❄️ Freezes",
        durationMs = 3400,
        particleCount = 84,
        onDismiss = { showSurvivalCelebration = false },
    )
    }
}
