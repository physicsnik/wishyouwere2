package com.xx.wishyouwere.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xx.wishyouwere.data.CardGuessResult
import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardMode
import com.xx.wishyouwere.game.GeoMath
import com.xx.wishyouwere.game.LatLon
import com.xx.wishyouwere.game.Scoring
import com.xx.wishyouwere.ui.components.MapArc
import com.xx.wishyouwere.ui.components.WorldMapCanvas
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
    onOpenLeaderboard: (() -> Unit)? = null,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val accent = if (mode == PostcardMode.CARTOON) StampTerracotta else ForestGreen
    val textAccent = if (mode == PostcardMode.CARTOON) colors.primary else colors.secondary
    val totalScore = results.sumOf { it.score }
    val maxPerCard = if (isExpertMode) Scoring.MAX_EXPERT_CARD_SCORE else Scoring.MAX_CARD_SCORE
    val totalPossible = deck.size.coerceAtLeast(results.size).coerceAtLeast(1) * maxPerCard
    val byId = deck.associateBy { it.id }

    val arcs = results.mapNotNull { res ->
        val card = byId[res.cardId] ?: return@mapNotNull null
        MapArc(
            from = LatLon(res.guessLat, res.guessLon),
            to = LatLon(card.lat, card.lon),
            color = accent,
        )
    }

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
            text = "$totalScore / $totalPossible",
            style = MaterialTheme.typography.displaySmall,
            color = colors.onBackground,
        )
        Text(
            text = if (results.isEmpty()) "⏱️ Time Expired" else results.joinToString(" ") { Scoring.ratingEmoji(it.score) },
            style = MaterialTheme.typography.headlineSmall,
        )
        if (results.size < deck.size) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${results.size} of ${deck.size} postcards stamped",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Full-world summary arc map
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(GeoMath.MAP_ASPECT_RATIO),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, colors.outline),
            shadowElevation = 2.dp,
        ) {
            WorldMapCanvas(
                interactive = false,
                extraArcs = arcs,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            results.forEachIndexed { idx, res ->
                val card = byId[res.cardId]
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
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
                    totalCards = deck.size,
                    isExpertMode = isExpertMode,
                )
                Scoring.shareToSocialApps(
                    context = context,
                    shareText = text,
                    title = "Share Result via WhatsApp, WeChat, Messages...",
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
                Text("🏆 View Daily Leaderboard", color = colors.secondary, style = MaterialTheme.typography.labelLarge)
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
}
