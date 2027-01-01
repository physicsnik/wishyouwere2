package com.xx.wishyouwere.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xx.wishyouwere.data.Achievement
import com.xx.wishyouwere.data.AlbumRecord
import com.xx.wishyouwere.data.GameStorage
import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardMode
import com.xx.wishyouwere.data.PostcardRepository
import com.xx.wishyouwere.data.SeasonalCollection
import com.xx.wishyouwere.game.LatLon
import com.xx.wishyouwere.data.WikimediaPhotoMeta
import com.xx.wishyouwere.data.WikimediaPhotoRepository
import com.xx.wishyouwere.game.GeoMath
import com.xx.wishyouwere.game.PostcardShareRenderer
import com.xx.wishyouwere.game.Scoring
import com.xx.wishyouwere.ui.components.CancellationStamp
import com.xx.wishyouwere.ui.components.ColoredMapPin
import com.xx.wishyouwere.ui.components.MapArc
import com.xx.wishyouwere.ui.components.PostcardModeToggle
import com.xx.wishyouwere.ui.components.PostcardThumb
import com.xx.wishyouwere.ui.components.PostcardVisual
import com.xx.wishyouwere.ui.components.WorldMapCanvas
import com.xx.wishyouwere.ui.components.footprintPinColor
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.OnAccentLight
import com.xx.wishyouwere.ui.theme.StampTerracotta

private enum class AlbumTab(val label: String, val icon: String) {
    PASSPORT("Passport", "🛂"),
    POSTCARDS("Postcards", "📮"),
    STARRED("Bucket List", "⭐"),
}

private enum class AlbumSort(val label: String) {
    STAMPED_FIRST("Stamped"),
    HIGHEST_SCORE("Best Score"),
    CLOSEST_PIN("Closest"),
    UNSTAMPED_FIRST("Unstamped"),
}

data class CountryMasterySummary(
    val country: String,
    val iso2: String,
    val stampedCount: Int,
    val totalCount: Int,
    val avgScore: Int,
) {
    val isComplete: Boolean get() = totalCount > 0 && stampedCount >= totalCount
}

fun continentMasteryTier(pct: Float): Pair<String, String> = when {
    pct >= 1.0f -> "💎" to "Master"
    pct >= 0.70f -> "🥇" to "Gold"
    pct >= 0.40f -> "🥈" to "Silver"
    pct >= 0.15f -> "🥉" to "Bronze"
    pct > 0f -> "🧭" to "Explorer"
    else -> "🗺️" to "Uncharted"
}

fun computeCountryMastery(
    allCards: List<PostcardEntry>,
    records: Map<String, AlbumRecord>,
): List<CountryMasterySummary> = allCards
    .groupBy { it.country }
    .mapNotNull { (country, group) ->
        val stampedScores = group.mapNotNull { records[it.id]?.bestScore }
        if (stampedScores.isEmpty()) return@mapNotNull null
        CountryMasterySummary(
            country = country,
            iso2 = group.first().iso2,
            stampedCount = stampedScores.size,
            totalCount = group.size,
            avgScore = stampedScores.average().toInt(),
        )
    }
    .sortedWith(
        compareByDescending<CountryMasterySummary> { it.isComplete }
            .thenByDescending { it.stampedCount.toFloat() / it.totalCount.coerceAtLeast(1) }
            .thenByDescending { it.stampedCount }
            .thenBy { it.country },
    )

@Composable
fun AlbumScreen(
    selectedMode: PostcardMode,
    cards: List<PostcardEntry>,
    records: Map<String, AlbumRecord>,
    useMiles: Boolean,
    wikiRepo: WikimediaPhotoRepository,
    achievements: List<Achievement> = emptyList(),
    favorites: Set<String> = emptySet(),
    onToggleFavorite: (String) -> Unit = {},
    onSelectMode: (PostcardMode) -> Unit,
    onPlayPractice: ((String?) -> Unit)? = null,
    onPlayWeakestCards: (() -> Unit)? = null,
    onPlaySeasonalCollection: ((SeasonalCollection) -> Unit)? = null,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val storage = remember { GameStorage(context) }

    var inspectedCard by remember { mutableStateOf<PostcardEntry?>(null) }
    var activeTab by remember { mutableStateOf(AlbumTab.PASSPORT) }
    var selectedContinent by remember { mutableStateOf("All") }
    var atlasRegionFilter by remember { mutableStateOf("All") }
    var selectedAtlasCard by remember { mutableStateOf<PostcardEntry?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(AlbumSort.STAMPED_FIRST) }

    var travelerName by remember { mutableStateOf(storage.getTravelerName()) }
    var showNameEditDialog by remember { mutableStateOf(false) }
    var draftNameInput by remember { mutableStateOf(travelerName) }

    val passportNumber = remember { storage.getPassportNumber() }
    val bonusTriviaPoints = remember(records) { storage.getBonusTriviaPoints() }
    val streakFreezes = remember(records) { storage.getStreakFreezes() }
    val totalScore = remember(records, bonusTriviaPoints) { records.values.sumOf { it.bestScore } + bonusTriviaPoints }
    val rank = remember(totalScore) { storage.getPassportRank(totalScore) }
    val accuracyTrend = remember(records, selectedMode) { storage.recentDailyAccuracyPoints(selectedMode, limit = 14) }

    val stampedCards = remember(cards, records) {
        cards.filter { records.containsKey(it.id) }
    }

    val continentAvgs = remember(stampedCards, records) {
        stampedCards
            .groupBy { it.continent }
            .mapNotNull { (cont, list) ->
                val scores = list.mapNotNull { records[it.id]?.bestScore }
                if (scores.isEmpty()) null else cont to scores.average().toInt()
            }
            .sortedByDescending { it.second }
    }

    val countriesCount = remember(stampedCards) {
        stampedCards.map { it.country }.toSet().size
    }

    val countryMastery = remember(cards, records) {
        computeCountryMastery(cards, records)
    }

    val avgAccuracy = remember(records) {
        if (records.isEmpty()) 0 else (records.values.sumOf { it.bestScore } / records.size) / 10
    }

    val avgErrorKm = remember(records) {
        if (records.isEmpty()) 0.0 else records.values.sumOf { it.bestDistanceKm } / records.size
    }

    val displayedCards = remember(cards, activeTab, selectedContinent, searchQuery, sortMode, favorites, records) {
        val base = when (activeTab) {
            AlbumTab.STARRED -> cards.filter { favorites.contains(it.id) }
            else -> cards
        }
        val regionFiltered = base.filter { PostcardRepository.matchesRegion(it.continent, selectedContinent) }
        val q = searchQuery.trim()
        val searched = if (q.isEmpty()) {
            regionFiltered
        } else {
            regionFiltered.filter {
                it.city.contains(q, ignoreCase = true) ||
                    it.country.contains(q, ignoreCase = true) ||
                    it.region.contains(q, ignoreCase = true) ||
                    it.continent.contains(q, ignoreCase = true)
            }
        }
        when (sortMode) {
            AlbumSort.STAMPED_FIRST -> searched.sortedWith(compareByDescending { records.containsKey(it.id) })
            AlbumSort.HIGHEST_SCORE -> searched.sortedWith(compareByDescending { records[it.id]?.bestScore ?: -1 })
            AlbumSort.CLOSEST_PIN -> searched.sortedWith(compareBy { records[it.id]?.bestDistanceKm ?: Double.MAX_VALUE })
            AlbumSort.UNSTAMPED_FIRST -> searched.sortedWith(compareBy { records.containsKey(it.id) })
        }
    }

    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        // Header — keep PostcardModeToggle on its own full-width row so title never crushes on narrow phones
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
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
                        text = "Passport & Journal",
                        style = MaterialTheme.typography.titleLarge ?: MaterialTheme.typography.headlineSmall,
                        color = colors.onBackground,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${records.size} of ${cards.size} stamped · ${rank.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            PostcardModeToggle(
                selectedMode = selectedMode,
                onSelectMode = onSelectMode,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }

        // 3-Tab Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AlbumTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { activeTab = tab },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) StampTerracotta else colors.surface,
                    border = BorderStroke(1.dp, if (selected) StampTerracotta else colors.outline),
                ) {
                    Text(
                        text = "${tab.icon} ${tab.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) OnAccentLight else colors.onSurface,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (activeTab == AlbumTab.PASSPORT) {
            // PASSPORT TAB VIEW
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 1. Embossed Identity Cover Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF38283A),
                    border = BorderStroke(1.5.dp, AmberGold),
                    shadowElevation = 6.dp,
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("🧭", style = MaterialTheme.typography.headlineMedium)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("TRAVELER'S PASSPORT", style = MaterialTheme.typography.labelSmall, color = AmberGold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                                    Text(passportNumber, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                                }
                            }

                            IconButton(
                                onClick = {
                                    draftNameInput = travelerName
                                    showNameEditDialog = true
                                },
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit name", tint = AmberGold, modifier = Modifier.size(18.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = AmberGold.copy(alpha = 0.3f))
                        Spacer(modifier = Modifier.height(12.dp))

                        // Traveler Name & Rank
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("PASSPORT HOLDER", style = MaterialTheme.typography.labelSmall, color = AmberGold.copy(alpha = 0.7f))
                                Text(
                                    text = travelerName,
                                    style = MaterialTheme.typography.titleLarge ?: MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${rank.iconEmoji} ${rank.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmberGold,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "$totalScore pts · ❄️ $streakFreezes Freeze",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        val rankProgress = ((totalScore - rank.minPoints).toFloat() / (rank.maxPoints - rank.minPoints).toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { rankProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = AmberGold,
                            trackColor = Color(0xFF231825),
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // 4-Stat Ledger Grid (2x2 on narrow phones, 1x4 on wider screens)
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            if (this.maxWidth < 340.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        StatBox("📮 Stamped", "${records.size}", Modifier.weight(1f))
                                        StatBox("🌍 Countries", "$countriesCount", Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        StatBox("🎯 Accuracy", "$avgAccuracy%", Modifier.weight(1f))
                                        StatBox("🧠 Trivia", "+$bonusTriviaPoints", Modifier.weight(1f))
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatBox("📮 Stamped", "${records.size}", Modifier.weight(1f))
                                    StatBox("🌍 Countries", "$countriesCount", Modifier.weight(1f))
                                    StatBox("🎯 Accuracy", "$avgAccuracy%", Modifier.weight(1f))
                                    StatBox("🧠 Trivia", "+$bonusTriviaPoints", Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // 2. Interactive Stamped World Footprint Map (color-coded by best score + continent filter + pin preview)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "INTERACTIVE PASSPORT ATLAS",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                        Text(
                            text = if (stampedCards.isNotEmpty()) "Tap pin · Pinch zoom" else "Stamp cards to fill",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondary,
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val atlasRegions = remember { listOf("All", "Europe", "Asia", "Americas", "Africa", "Oceania") }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(atlasRegions) { region ->
                            val isSelected = atlasRegionFilter == region
                            val regionCount = remember(stampedCards, region) {
                                stampedCards.count { PostcardRepository.matchesRegion(it.continent, region) }
                            }
                            Surface(
                                onClick = {
                                    atlasRegionFilter = region
                                    if (selectedAtlasCard != null &&
                                        !PostcardRepository.matchesRegion(selectedAtlasCard!!.continent, region)
                                    ) {
                                        selectedAtlasCard = null
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("atlas_filter_${region.lowercase()}"),
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSelected) colors.primary else colors.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) colors.primary else colors.outline,
                                ),
                            ) {
                                Text(
                                    text = "$region ($regionCount)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) colors.onPrimary else colors.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val filteredAtlasCards = remember(stampedCards, atlasRegionFilter) {
                        stampedCards.filter { PostcardRepository.matchesRegion(it.continent, atlasRegionFilter) }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(GeoMath.MAP_ASPECT_RATIO),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        shadowElevation = 3.dp,
                    ) {
                        val coloredPins = remember(filteredAtlasCards, records) {
                            filteredAtlasCards.map { card ->
                                val score = records[card.id]?.bestScore ?: 0
                                ColoredMapPin(
                                    id = card.id,
                                    latLon = LatLon(card.lat, card.lon),
                                    color = footprintPinColor(score),
                                )
                            }
                        }
                        WorldMapCanvas(
                            interactive = true,
                            fitWorldInitially = true,
                            coloredStampedPins = coloredPins,
                            onStampedPinTap = { tappedId ->
                                selectedAtlasCard = cards.firstOrNull { it.id == tappedId }
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val filteredRecords = remember(filteredAtlasCards, records) {
                            filteredAtlasCards.mapNotNull { records[it.id] }
                        }
                        val bullseyes = remember(filteredRecords) { filteredRecords.count { it.bestScore >= 900 } }
                        val closeOnes = remember(filteredRecords) { filteredRecords.count { it.bestScore in 650..899 } }
                        val farOnes = remember(filteredRecords) { filteredRecords.count { it.bestScore < 650 } }
                        FootprintLegendChip(ForestGreen, "900+ ($bullseyes)")
                        FootprintLegendChip(AmberGold, "650+ ($closeOnes)")
                        FootprintLegendChip(StampTerracotta, "<650 ($farOnes)")
                    }

                    // Selected Atlas Pin Quick-Preview Card
                    selectedAtlasCard?.let { picked ->
                        val pickedRec = records[picked.id]
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("atlas_pin_preview_card"),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface,
                            border = BorderStroke(1.2.dp, AmberGold),
                            shadowElevation = 2.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${picked.city}, ${picked.country}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (pickedRec != null) {
                                            "Best ${pickedRec.bestScore} pts · ${Scoring.formatDistance(pickedRec.bestDistanceKm, useMiles)} · ${picked.continent}"
                                        } else {
                                            picked.continent
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Button(
                                    onClick = { inspectedCard = picked },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("atlas_preview_open_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary,
                                    ),
                                ) {
                                    Text(
                                        text = "Open",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                IconButton(
                                    onClick = { selectedAtlasCard = null },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Dismiss pin preview",
                                        tint = colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // 2b. Rich Passport Insights (Best/Toughest Continent & 14-Day Accuracy Trend)
                if (continentAvgs.isNotEmpty() || accuracyTrend.size >= 2) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "PASSPORT INSIGHTS",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            )
                            if (continentAvgs.isNotEmpty()) {
                                val best = continentAvgs.first()
                                val toughest = continentAvgs.last()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = ForestGreen.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, ForestGreen.copy(alpha = 0.4f)),
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text("BEST REGION", style = MaterialTheme.typography.labelSmall, color = ForestGreen, fontWeight = FontWeight.Bold)
                                            Text(best.first, style = MaterialTheme.typography.titleSmall, color = colors.onSurface, fontWeight = FontWeight.Bold, maxLines = 1)
                                            Text("Avg ${best.second} / 1000", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = StampTerracotta.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, StampTerracotta.copy(alpha = 0.4f)),
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text("TOUGHEST", style = MaterialTheme.typography.labelSmall, color = StampTerracotta, fontWeight = FontWeight.Bold)
                                            Text(toughest.first, style = MaterialTheme.typography.titleSmall, color = colors.onSurface, fontWeight = FontWeight.Bold, maxLines = 1)
                                            Text("Avg ${toughest.second} / 1000", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            if (accuracyTrend.size >= 2) {
                                Text(
                                    text = "Recent Daily Accuracy Trend (${accuracyTrend.size} days)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(68.dp),
                                ) {
                                    val w = size.width
                                    val h = size.height
                                    val stepX = w / (accuracyTrend.size - 1).coerceAtLeast(1)
                                    val path = Path()
                                    accuracyTrend.forEachIndexed { idx, (_, pct) ->
                                        val x = idx * stepX
                                        val y = h - (pct / 100f) * (h - 12f) - 6f
                                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        drawCircle(StampTerracotta, radius = 4.5f, center = Offset(x, y))
                                    }
                                    drawPath(
                                        path = path,
                                        color = ForestGreen,
                                        style = Stroke(width = 3.5f, cap = StrokeCap.Round),
                                    )
                                }
                            }
                            if (records.isNotEmpty() && onPlayWeakestCards != null) {
                                val weakCount = remember(records) { PostcardRepository.weakestCardsCount(records) }
                                OutlinedButton(
                                    onClick = onPlayWeakestCards,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("album_review_misses_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    border = BorderStroke(1.dp, StampTerracotta.copy(alpha = 0.7f)),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = StampTerracotta.copy(alpha = 0.08f)),
                                ) {
                                    Text(
                                        text = if (weakCount > 0) "🎯 Drill Weakest Cards ($weakCount misses)" else "🎯 Replay Lowest-Scoring Cards",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Continental Regions Mastery Grid (with Mastery Tier Seals & Avg Accuracy)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("CONTINENTAL MASTERY", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                        Text("Tap region to browse", style = MaterialTheme.typography.labelSmall, color = colors.secondary)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val continents = listOf("Europe", "Asia", "Americas", "Africa", "Oceania")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        continents.forEach { cont ->
                            val contCards = cards.filter { PostcardRepository.matchesRegion(it.continent, cont) }
                            val contStamped = contCards.filter { records.containsKey(it.id) }
                            val contCountries = contStamped.map { it.country }.toSet().size
                            val contTotalCountries = contCards.map { it.country }.toSet().size
                            val pct = if (contCards.isEmpty()) 0f else contStamped.size.toFloat() / contCards.size.toFloat()
                            val contAvgScore = remember(contStamped, records) {
                                val scores = contStamped.mapNotNull { records[it.id]?.bestScore }
                                if (scores.isEmpty()) null else scores.average().toInt()
                            }
                            val (tierEmoji, tierLabel) = continentMasteryTier(pct)

                            Surface(
                                onClick = {
                                    selectedContinent = cont
                                    searchQuery = ""
                                    activeTab = AlbumTab.POSTCARDS
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("continent_mastery_${cont.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (pct >= 0.70f) AmberGold else colors.outline,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(cont, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, fontWeight = FontWeight.Bold)
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (pct >= 0.40f) AmberGold.copy(alpha = 0.2f) else colors.surfaceVariant,
                                            ) {
                                                Text(
                                                    text = "$tierEmoji $tierLabel",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (pct >= 0.40f) colors.onSurface else colors.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = buildString {
                                                append("${contStamped.size}/${contCards.size} (${(pct * 100).toInt()}%)")
                                                append(" · $contCountries/$contTotalCountries nations")
                                                if (contAvgScore != null) append(" · Avg $contAvgScore")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.secondary,
                                            maxLines = 2,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        LinearProgressIndicator(
                                            progress = { pct },
                                            modifier = Modifier
                                                .fillMaxWidth(0.92f)
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(999.dp)),
                                            color = if (pct >= 0.70f) AmberGold else colors.secondary,
                                            trackColor = colors.surfaceVariant,
                                        )
                                    }

                                    if (onPlayPractice != null) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        OutlinedButton(
                                            onClick = { onPlayPractice(cont) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            border = BorderStroke(1.dp, colors.secondary),
                                            colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                                        ) {
                                            Icon(Icons.Filled.Explore, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Practice", style = MaterialTheme.typography.labelSmall, color = colors.secondary, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3b. Country Mastery Seals Strip
                if (countryMastery.isNotEmpty()) {
                    val completedCountriesCount = remember(countryMastery) { countryMastery.count { it.isComplete } }
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "COUNTRY MASTERY SEALS",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            )
                            Text(
                                text = "$completedCountriesCount sealed · ${countryMastery.size} visited",
                                style = MaterialTheme.typography.labelSmall,
                                color = ForestGreen,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(countryMastery.take(18), key = { it.country }) { summary ->
                                Surface(
                                    onClick = {
                                        selectedContinent = "All"
                                        searchQuery = summary.country
                                        activeTab = AlbumTab.POSTCARDS
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 56.dp)
                                        .testTag("country_seal_${summary.iso2.lowercase()}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (summary.isComplete) ForestGreen.copy(alpha = 0.14f) else colors.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (summary.isComplete) ForestGreen else colors.outline,
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = if (summary.isComplete) "🏅 ${summary.country}" else summary.country,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (summary.isComplete) ForestGreen else colors.onSurface,
                                                maxLines = 1,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = if (summary.isComplete) {
                                                "${summary.stampedCount}/${summary.totalCount} SEALED · Avg ${summary.avgScore}"
                                            } else {
                                                "${summary.stampedCount}/${summary.totalCount} · Avg ${summary.avgScore}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Visa Postmark Seals Grid
                if (stampedCards.isNotEmpty()) {
                    Column {
                        Text("RECENT VISA POSTMARKS", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            stampedCards.take(4).forEach { c ->
                                val rec = records[c.id]
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { inspectedCard = c }
                                        .background(colors.surface)
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    CancellationStamp(
                                        city = c.city,
                                        score = rec?.bestScore ?: 1000,
                                        size = 68.dp,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(c.city, style = MaterialTheme.typography.labelSmall, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // 4b. Seasonal Stamp Collection Seals
                Column {
                    Text(
                        text = "SEASONAL PASSPORT SEALS",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SeasonalCollection.entries.forEach { collection ->
                            val (stamped, target) = remember(cards, records, collection) {
                                PostcardRepository.seasonalProgress(cards, records, collection)
                            }
                            val unlocked = stamped >= target
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = onPlaySeasonalCollection != null) {
                                        onPlaySeasonalCollection?.invoke(collection)
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = if (unlocked) AmberGold.copy(alpha = 0.12f) else colors.surface,
                                border = BorderStroke(1.dp, if (unlocked) AmberGold else colors.outline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = collection.emoji,
                                        style = MaterialTheme.typography.headlineMedium,
                                        modifier = Modifier.padding(end = 12.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = collection.badgeTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${collection.title} · $stamped / $target stamps",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (unlocked) "SEALED ✓" else "PLAY",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (unlocked) ForestGreen else colors.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Traveler Honors (Achievements)
                Column {
                    Text("TRAVELER HONORS", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        achievements.forEach { ach ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = if (ach.isUnlocked) colors.surface else colors.surface.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, if (ach.isUnlocked) colors.primary else colors.outline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = ach.iconEmoji,
                                        style = MaterialTheme.typography.headlineMedium,
                                        modifier = Modifier.padding(end = 14.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ach.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (ach.isUnlocked) colors.onSurface else colors.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = ach.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = if (ach.isUnlocked) "UNLOCKED" else "LOCKED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ach.isUnlocked) colors.secondary else colors.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        } else {
            // POSTCARDS OR STARRED TAB VIEW
            Column(modifier = Modifier.fillMaxSize()) {
                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search city, country, or region...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Scrollable Continent Filter Chips (with North & South America split!)
                val continents = listOf("All", "Europe", "Asia", "Americas", "North America", "South America", "Africa", "Oceania")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(continents) { reg ->
                        val selected = selectedContinent == reg
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedContinent = reg },
                            color = if (selected) StampTerracotta else colors.surface,
                            border = BorderStroke(1.dp, if (selected) StampTerracotta else colors.outline),
                        ) {
                            Text(
                                text = reg,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) OnAccentLight else colors.onSurface,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Sort Chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(AlbumSort.entries) { sMode ->
                        val selected = sortMode == sMode
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { sortMode = sMode },
                            color = if (selected) ForestGreen.copy(alpha = 0.16f) else colors.surface,
                            border = BorderStroke(1.dp, if (selected) ForestGreen else colors.outline),
                        ) {
                            Text(
                                text = "Sort: ${sMode.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) ForestGreen else colors.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 10.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (activeTab == AlbumTab.STARRED && displayedCards.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outline),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.StarBorder,
                                    contentDescription = null,
                                    tint = AmberGold,
                                    modifier = Modifier.size(40.dp),
                                )
                                Text(
                                    text = "No Starred Postcards Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                )
                                Text(
                                    text = "Tap the star icon on any revealed or collected postcard to bookmark your favorite destinations here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(displayedCards, key = { "${selectedMode.key}_${it.id}" }) { card ->
                        val rec = records[card.id]
                        val collected = rec != null
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = collected) { inspectedCard = card },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outline),
                            shadowElevation = if (collected) 2.dp else 0.dp,
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 5f)
                                        .clip(RoundedCornerShape(8.dp)),
                                ) {
                                    if (collected) {
                                        PostcardThumb(
                                            card = card,
                                            mode = selectedMode,
                                            wikiRepo = wikiRepo,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(colors.surfaceVariant),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Icon(
                                                    imageVector = Icons.Filled.Lock,
                                                    contentDescription = "Locked postcard",
                                                    tint = colors.onSurfaceVariant.copy(alpha = 0.65f),
                                                    modifier = Modifier.size(22.dp),
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "Unstamped",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                if (collected) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = card.city,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        val isFav = favorites.contains(card.id)
                                        IconButton(
                                            onClick = { onToggleFavorite(card.id) },
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                contentDescription = "Star card",
                                                tint = if (isFav) AmberGold else colors.onSurfaceVariant.copy(alpha = 0.5f),
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${rec.bestScore} pts · ${Scoring.formatDistance(rec.bestDistanceKm, useMiles)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.secondary,
                                        maxLines = 1,
                                    )
                                } else {
                                    Text(
                                        text = "Mystery Card",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onSurfaceVariant,
                                    )
                                    Text(
                                        text = card.continent,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    // Traveler Name Edit Dialog
    if (showNameEditDialog) {
        AlertDialog(
            onDismissRequest = { showNameEditDialog = false },
            containerColor = colors.surface,
            title = { Text("Edit Traveler Name", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface) },
            text = {
                OutlinedTextField(
                    value = draftNameInput,
                    onValueChange = { draftNameInput = it.take(24) },
                    singleLine = true,
                    label = { Text("Traveler Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newName = draftNameInput.trim().ifBlank { "Global Explorer" }
                        travelerName = newName
                        storage.setTravelerName(newName)
                        showNameEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestGreen,
                        contentColor = OnAccentLight,
                    ),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameEditDialog = false }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            },
        )
    }

    val openCard = inspectedCard
    if (openCard != null) {
        AlbumDetailDialog(
            card = openCard,
            mode = selectedMode,
            record = records[openCard.id],
            useMiles = useMiles,
            wikiRepo = wikiRepo,
            isFavorite = favorites.contains(openCard.id),
            onToggleFavorite = { onToggleFavorite(openCard.id) },
            onDismiss = { inspectedCard = null },
        )
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF2B1D2C),
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = AmberGold, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun AlbumDetailDialog(
    card: PostcardEntry,
    mode: PostcardMode,
    record: AlbumRecord?,
    useMiles: Boolean,
    wikiRepo: WikimediaPhotoRepository,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var cachedMeta by remember(card.id, mode) { mutableStateOf<WikimediaPhotoMeta?>(null) }

    LaunchedEffect(card.id, mode) {
        if (mode == PostcardMode.WIKIMEDIA) {
            cachedMeta = wikiRepo.loadCachedMeta(card.id)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.2.dp, colors.outline),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(card.city, style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
                        Text(card.country, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    val shareSubject = "WishYouWere Postcard: ${card.city}, ${card.country}"
                    val shareText = remember(card.id, record, useMiles) {
                        Scoring.buildAlbumCardShareText(
                            cardCity = card.city,
                            cardCountry = card.country,
                            cardFact = card.fact,
                            bestScore = record?.bestScore,
                            bestDistanceKm = record?.bestDistanceKm,
                            useMiles = useMiles,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                Scoring.shareToSocialApps(
                                    context = context,
                                    shareText = shareText,
                                    title = "Share Postcard via Social Media, Email & More",
                                    subject = shareSubject,
                                )
                            },
                            modifier = Modifier.testTag("album_card_share_icon_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share postcard",
                                tint = colors.primary,
                            )
                        }
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (isFavorite) "Starred" else "Star postcard",
                                tint = if (isFavorite) AmberGold else colors.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = colors.onSurface)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 5f)
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    PostcardVisual(
                        card = card,
                        mode = mode,
                        wikiRepo = wikiRepo,
                        showModeBadge = true,
                        allowPhotoCycle = false,
                        onMetaLoaded = { if (it != null) cachedMeta = it },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                if (record != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Best: ${record.bestScore} / 1000",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primary,
                        )
                        Text(
                            text = Scoring.formatDistance(record.bestDistanceKm, useMiles),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.secondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = GeoMath.formatLatLon(card.lat, card.lon),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = card.fact,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface,
                )

                Spacer(modifier = Modifier.height(10.dp))
                val wikiSearchTerm = card.city.ifBlank { card.country }.replace(" ", "_")
                val wikiUrl = "https://en.wikipedia.org/wiki/${Uri.encode(wikiSearchTerm)}"
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(wikiUrl)),
                                )
                            }
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Explore ${card.city} on Wikipedia",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.secondary,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open Wikipedia",
                        tint = colors.secondary,
                        modifier = Modifier.size(13.dp),
                    )
                }

                val meta = cachedMeta
                if (mode == PostcardMode.WIKIMEDIA && meta != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Photo: ${meta.artist} · ${meta.license}",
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

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = colors.outline.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(12.dp))

                val shareSubject = "WishYouWere Postcard: ${card.city}, ${card.country}"
                val shareBody = remember(card.id, record, useMiles) {
                    Scoring.buildAlbumCardShareText(
                        cardCity = card.city,
                        cardCountry = card.country,
                        cardFact = card.fact,
                        bestScore = record?.bestScore,
                        bestDistanceKm = record?.bestDistanceKm,
                        useMiles = useMiles,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                PostcardShareRenderer.shareRenderedPostcard(
                                    context = context,
                                    card = card,
                                    mode = mode,
                                    score = record?.bestScore,
                                    distanceKm = record?.bestDistanceKm,
                                    useMiles = useMiles,
                                    captionText = shareBody,
                                    subject = shareSubject,
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("album_share_social_button"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StampTerracotta,
                            contentColor = OnAccentLight,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Share Card",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            Scoring.shareViaEmail(
                                context = context,
                                subject = shareSubject,
                                body = shareBody,
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("album_share_email_button"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        border = BorderStroke(1.2.dp, ForestGreen),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.surface,
                            contentColor = ForestGreen,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Email,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Email",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FootprintLegendChip(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
