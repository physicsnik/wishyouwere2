package com.xx.wishyouwere.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.xx.wishyouwere.auth.GoogleSignInButton
import com.xx.wishyouwere.data.DailyIssueProgress
import com.xx.wishyouwere.data.GameStorage
import com.xx.wishyouwere.data.PersistedModeState
import com.xx.wishyouwere.data.PopularityFilter
import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardMode
import com.xx.wishyouwere.data.PostcardRepository
import com.xx.wishyouwere.data.ScheduledIssue
import com.xx.wishyouwere.data.SeasonalCollection
import com.xx.wishyouwere.data.ThemedDeckPack
import com.xx.wishyouwere.game.JourneyExpedition
import com.xx.wishyouwere.game.Scoring
import com.xx.wishyouwere.ui.components.DailyArchiveCalendarDialog
import com.xx.wishyouwere.ui.components.PostcardModeToggle
import com.xx.wishyouwere.ui.theme.AmberGold
import com.xx.wishyouwere.ui.theme.AppThemeStyle
import com.xx.wishyouwere.ui.theme.ForestGreen
import com.xx.wishyouwere.ui.theme.OnAccentLight
import com.xx.wishyouwere.ui.theme.StampTerracotta
import java.time.LocalDate

@Composable
fun HomeScreen(
    selectedMode: PostcardMode,
    issue: ScheduledIssue,
    totalCardsInCatalog: Int,
    allCards: List<PostcardEntry> = emptyList(),
    epochDate: LocalDate = LocalDate.of(2026, 12, 25),
    today: LocalDate = LocalDate.now(),
    modeState: PersistedModeState,
    dailyProgress: DailyIssueProgress?,
    useMiles: Boolean,
    popularityFilter: PopularityFilter = PopularityFilter.BALANCED,
    soundEnabled: Boolean = true,
    dailyReminderEnabled: Boolean = false,
    streakFreezes: Int = 1,
    bonusTriviaPoints: Int = 0,
    survivalBestCards: Int = 0,
    survivalBestScore: Int = 0,
    savedSurvivalSession: com.xx.wishyouwere.game.SavedSurvivalSession? = null,
    weeklyTourneyNumber: Int = 1,
    weeklyBestScore: Int = 0,
    customPostcardsCount: Int = 0,
    explorerMissions: List<com.xx.wishyouwere.game.ExplorerMissionStatus> = emptyList(),
    journeyBestScores: Map<String, Int> = emptyMap(),
    signedInDisplayName: String? = null,
    isCloudSyncBusy: Boolean = false,
    currentThemeStyle: AppThemeStyle = AppThemeStyle.PARCHMENT,
    onSelectMode: (PostcardMode) -> Unit,
    onSelectPopularityFilter: (PopularityFilter) -> Unit = {},
    onToggleUnits: () -> Unit,
    onToggleSound: () -> Unit = {},
    onToggleDailyReminder: (Boolean) -> Unit = {},
    onToggleAds: () -> Unit = {},
    onOpenWalkthrough: () -> Unit = {},
    onSelectThemeStyle: (AppThemeStyle) -> Unit = {},
    onPlayDaily: () -> Unit,
    onViewDailySummary: () -> Unit,
    onPlayArchiveDate: (LocalDate) -> Unit = {},
    onOpenLeaderboard: () -> Unit = {},
    onClaimExplorerMission: (com.xx.wishyouwere.game.ExplorerMissionType) -> Unit = {},
    onPlayPractice: (String?) -> Unit,
    onPlayWeakestCards: () -> Unit = {},
    onPlayUnstampedExplorer: () -> Unit = {},
    onPlayThemedDeck: (ThemedDeckPack) -> Unit = {},
    onPlaySeasonalCollection: (SeasonalCollection) -> Unit = {},
    onPlayJourney: (JourneyExpedition) -> Unit = {},
    onPlaySurvival: () -> Unit = {},
    onResumeSurvival: () -> Unit = {},
    onPlayWeeklyTournament: () -> Unit = {},
    onOpenWeeklyLeaderboard: () -> Unit = {},
    onOpenCustomCreator: () -> Unit = {},
    onStartFriendDuel: () -> Unit = {},
    onPlayChallenge: (String) -> Unit,
    onPlayPassAndPlay: () -> Unit,
    onPlaySpeedRun: () -> Unit,
    onPlayOnlineRoom: () -> Unit,
    onJoinOnlineRoom: () -> Unit = {},
    onOpenAlbum: () -> Unit,
    onCloudBackup: () -> Unit = {},
    onCloudRestore: () -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val accent = if (selectedMode == PostcardMode.CARTOON) StampTerracotta else ForestGreen
    val textAccent = if (selectedMode == PostcardMode.CARTOON) colors.primary else colors.secondary
    val dailyDone = dailyProgress?.completed == true
    val dailyCount = dailyProgress?.results?.size ?: 0
    val albumCount = modeState.album.size
    val weakestCount = remember(modeState.album) { PostcardRepository.weakestCardsCount(modeState.album) }
    val unstampedCount = remember(allCards, modeState.album) { PostcardRepository.unstampedCardsCount(allCards, modeState.album) }
    val regions = listOf(
        "All",
        "Europe",
        "Asia",
        "Americas",
        "North America",
        "South America",
        "Africa",
        "Oceania",
    )

    val context = LocalContext.current
    var selectedRegion by rememberSaveable { mutableStateOf("All") }
    var showChallengeDialog by rememberSaveable { mutableStateOf(false) }
    var showCloudDialog by rememberSaveable { mutableStateOf(false) }
    var showArchiveDialog by rememberSaveable { mutableStateOf(false) }
    var challengeInput by rememberSaveable { mutableStateOf("") }
    var titleClickCount by remember { mutableIntStateOf(0) }
    var lastTitleClickTime by remember { mutableLongStateOf(0L) }
    var activeThemeToast by remember { mutableStateOf<Toast?>(null) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onToggleDailyReminder(true)
            Toast.makeText(context, "Daily reminder set for 9:00 AM 🔔", Toast.LENGTH_SHORT).show()
        } else {
            onToggleDailyReminder(false)
            Toast.makeText(context, "Notification permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleReminderTap() {
        if (dailyReminderEnabled) {
            onToggleDailyReminder(false)
            Toast.makeText(context, "Daily reminder turned off 🔕", Toast.LENGTH_SHORT).show()
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasPerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) {
                    onToggleDailyReminder(true)
                    Toast.makeText(context, "Daily reminder set for 9:00 AM 🔔", Toast.LENGTH_SHORT).show()
                } else {
                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                onToggleDailyReminder(true)
                Toast.makeText(context, "Daily reminder set for 9:00 AM 🔔", Toast.LENGTH_SHORT).show()
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val isWide = this.maxWidth >= 680.dp
        val isNarrow = this.maxWidth < 430.dp
        val horizontalPad = when {
            isWide -> 32.dp
            this.maxWidth < 360.dp -> 12.dp
            else -> 16.dp
        }

        Column(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPad, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Bar — 2-row editorial masthead on narrow phones so the brand title never gets crushed
            val brandSection: @Composable (Modifier) -> Unit = { mod ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = mod,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val now = System.currentTimeMillis()
                                if (now - lastTitleClickTime > 2500L) {
                                    titleClickCount = 1
                                } else {
                                    titleClickCount++
                                }
                                lastTitleClickTime = now

                                if (titleClickCount >= 5) {
                                    titleClickCount = 0
                                    onToggleAds()
                                }
                            }
                            .padding(vertical = 2.dp, horizontal = 2.dp),
                    ) {
                        Text(
                            text = "WISH YOU WERE",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Daily Postcard Atlas",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val utilityPills: @Composable (Modifier, Arrangement.Horizontal) -> Unit = { mod, arr ->
                Row(
                    modifier = mod,
                    horizontalArrangement = arr,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TopActionPill(
                        label = currentThemeStyle.iconEmoji,
                        contentTag = "theme_toggle_pill",
                        tintColor = colors.onSurface,
                        onClick = {
                            val styles = AppThemeStyle.entries
                            val nextStyle = styles[(styles.indexOf(currentThemeStyle) + 1) % styles.size]
                            onSelectThemeStyle(nextStyle)
                            activeThemeToast?.cancel()
                            activeThemeToast = Toast.makeText(
                                context,
                                "${nextStyle.iconEmoji} ${nextStyle.label}",
                                Toast.LENGTH_SHORT,
                            ).also { it.show() }
                        },
                    )
                    TopActionPill(
                        label = if (dailyReminderEnabled) "🔔" else "🔕",
                        contentTag = "reminder_toggle_pill",
                        tintColor = if (dailyReminderEnabled) colors.secondary else colors.onSurfaceVariant,
                        onClick = { handleReminderTap() },
                    )
                    TopActionPill(
                        label = "❓",
                        contentTag = "walkthrough_pill",
                        tintColor = colors.onSurface,
                        onClick = onOpenWalkthrough,
                    )
                    TopActionPill(
                        label = if (soundEnabled) "🔊" else "🔇",
                        contentTag = "sound_toggle_pill",
                        tintColor = if (soundEnabled) colors.secondary else colors.primary,
                        onClick = onToggleSound,
                    )
                    TopActionPill(
                        label = if (useMiles) "MI" else "KM",
                        contentTag = "units_toggle_pill",
                        tintColor = colors.onSurface,
                        onClick = onToggleUnits,
                    )
                }
            }

            if (isNarrow) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    brandSection(Modifier.fillMaxWidth())
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f)),
                    ) {
                        utilityPills(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            Arrangement.SpaceEvenly,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    brandSection(Modifier.weight(1f))
                    utilityPills(Modifier, Arrangement.spacedBy(2.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Embossed Dark-Plum Passport Bar with Gold Crest
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenAlbum() }
                    .testTag("passport_bar"),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF38283A),
                border = BorderStroke(1.2.dp, AmberGold),
                shadowElevation = 4.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF231825),
                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.8f)),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("🧭", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            val totalPts = modeState.album.values.sumOf { it.bestScore } + bonusTriviaPoints
                            val rank = remember(totalPts) { GameStorage(context).getPassportRank(totalPts) }
                            Text(
                                text = "TRAVELER'S PASSPORT",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = AmberGold,
                                letterSpacing = 0.8.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${rank.iconEmoji} ${rank.title} · $totalPts pts · ❄️ $streakFreezes",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF2A1C2C),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = "$albumCount Stamps ➔",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Two-mode switcher: Cartoons | Real Photos
            PostcardModeToggle(
                selectedMode = selectedMode,
                onSelectMode = onSelectMode,
            )

            Spacer(modifier = Modifier.height(18.dp))

            if (isWide) {
                // Tablet / Landscape Adaptive 2-Column Layout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    // Left Column: Daily Hero Card + Expeditions & Challenges
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        DailyHeroCard(
                            issue = issue,
                            selectedMode = selectedMode,
                            modeState = modeState,
                            streakFreezes = streakFreezes,
                            dailyProgress = dailyProgress,
                            accent = accent,
                            textAccent = textAccent,
                            dailyDone = dailyDone,
                            dailyCount = dailyCount,
                            onPlayDaily = onPlayDaily,
                            onViewDailySummary = onViewDailySummary,
                            onOpenArchive = { showArchiveDialog = true },
                            onOpenLeaderboard = onOpenLeaderboard,
                        )

                        if (explorerMissions.isNotEmpty()) {
                            ExplorerMissionsSection(
                                missions = explorerMissions,
                                onClaimMission = onClaimExplorerMission,
                            )
                        }

                        ExpeditionsAndModesSection(
                            survivalBestCards = survivalBestCards,
                            survivalBestScore = survivalBestScore,
                            savedSurvivalSession = savedSurvivalSession,
                            useMiles = useMiles,
                            weeklyTourneyNumber = weeklyTourneyNumber,
                            weeklyBestScore = weeklyBestScore,
                            journeyBestScores = journeyBestScores,
                            onPlaySurvival = onPlaySurvival,
                            onResumeSurvival = onResumeSurvival,
                            onPlayWeeklyTournament = onPlayWeeklyTournament,
                            onOpenWeeklyLeaderboard = onOpenWeeklyLeaderboard,
                            onPlayJourney = onPlayJourney,
                        )

                        SeasonalCollectionsSection(
                            allCards = allCards,
                            album = modeState.album,
                            onPlaySeasonalCollection = onPlaySeasonalCollection,
                        )
                    }

                    // Right Column: Play Modes & Exploration Hub
                    Column(
                        modifier = Modifier.weight(1.1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        PracticeRegionSection(
                            regions = regions,
                            selectedRegion = selectedRegion,
                            popularityFilter = popularityFilter,
                            stampedCount = albumCount,
                            weakestCount = weakestCount,
                            unstampedCount = unstampedCount,
                            onSelectRegion = { selectedRegion = it },
                            onSelectPopularityFilter = onSelectPopularityFilter,
                            onPlayPractice = onPlayPractice,
                            onPlayWeakestCards = onPlayWeakestCards,
                            onPlayUnstampedExplorer = onPlayUnstampedExplorer,
                        )

                        ThemedDecksSection(
                            onPlayThemedDeck = onPlayThemedDeck,
                        )

                        CloudSyncStrip(
                            signedInDisplayName = signedInDisplayName,
                            onClick = { showCloudDialog = true },
                        )

                        SocialMultiplayerHub(
                            albumCount = albumCount,
                            totalCardsInCatalog = totalCardsInCatalog,
                            customPostcardsCount = customPostcardsCount,
                            onPlayPassAndPlay = onPlayPassAndPlay,
                            onStartFriendDuel = onStartFriendDuel,
                            onOpenCustomCreator = onOpenCustomCreator,
                            onOpenChallengeDialog = { showChallengeDialog = true },
                            onPlayOnlineRoom = onPlayOnlineRoom,
                            onJoinOnlineRoom = onJoinOnlineRoom,
                            onPlaySpeedRun = onPlaySpeedRun,
                            onOpenAlbum = onOpenAlbum,
                        )
                    }
                }
            } else {
                // Compact Mobile Portrait Layout
                DailyHeroCard(
                    issue = issue,
                    selectedMode = selectedMode,
                    modeState = modeState,
                    streakFreezes = streakFreezes,
                    dailyProgress = dailyProgress,
                    accent = accent,
                    textAccent = textAccent,
                    dailyDone = dailyDone,
                    dailyCount = dailyCount,
                    onPlayDaily = onPlayDaily,
                    onViewDailySummary = onViewDailySummary,
                    onOpenArchive = { showArchiveDialog = true },
                    onOpenLeaderboard = onOpenLeaderboard,
                )

                if (explorerMissions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    ExplorerMissionsSection(
                        missions = explorerMissions,
                        onClaimMission = onClaimExplorerMission,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                ExpeditionsAndModesSection(
                    survivalBestCards = survivalBestCards,
                    survivalBestScore = survivalBestScore,
                    savedSurvivalSession = savedSurvivalSession,
                    useMiles = useMiles,
                    weeklyTourneyNumber = weeklyTourneyNumber,
                    weeklyBestScore = weeklyBestScore,
                    journeyBestScores = journeyBestScores,
                    onPlaySurvival = onPlaySurvival,
                    onResumeSurvival = onResumeSurvival,
                    onPlayWeeklyTournament = onPlayWeeklyTournament,
                    onOpenWeeklyLeaderboard = onOpenWeeklyLeaderboard,
                    onPlayJourney = onPlayJourney,
                )

                Spacer(modifier = Modifier.height(14.dp))

                SeasonalCollectionsSection(
                    allCards = allCards,
                    album = modeState.album,
                    onPlaySeasonalCollection = onPlaySeasonalCollection,
                )

                Spacer(modifier = Modifier.height(14.dp))

                PracticeRegionSection(
                    regions = regions,
                    selectedRegion = selectedRegion,
                    popularityFilter = popularityFilter,
                    stampedCount = albumCount,
                    weakestCount = weakestCount,
                    unstampedCount = unstampedCount,
                    onSelectRegion = { selectedRegion = it },
                    onSelectPopularityFilter = onSelectPopularityFilter,
                    onPlayPractice = onPlayPractice,
                    onPlayWeakestCards = onPlayWeakestCards,
                    onPlayUnstampedExplorer = onPlayUnstampedExplorer,
                )

                Spacer(modifier = Modifier.height(14.dp))

                ThemedDecksSection(
                    onPlayThemedDeck = onPlayThemedDeck,
                )

                Spacer(modifier = Modifier.height(14.dp))

                CloudSyncStrip(
                    signedInDisplayName = signedInDisplayName,
                    onClick = { showCloudDialog = true },
                )

                Spacer(modifier = Modifier.height(14.dp))

                SocialMultiplayerHub(
                    albumCount = albumCount,
                    totalCardsInCatalog = totalCardsInCatalog,
                    customPostcardsCount = customPostcardsCount,
                    onPlayPassAndPlay = onPlayPassAndPlay,
                    onStartFriendDuel = onStartFriendDuel,
                    onOpenCustomCreator = onOpenCustomCreator,
                    onOpenChallengeDialog = { showChallengeDialog = true },
                    onPlayOnlineRoom = onPlayOnlineRoom,
                    onJoinOnlineRoom = onJoinOnlineRoom,
                    onPlaySpeedRun = onPlaySpeedRun,
                    onOpenAlbum = onOpenAlbum,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(color = colors.outline.copy(alpha = 0.8f))
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = if (selectedMode == PostcardMode.CARTOON) {
                    "Cartoon mode runs 100% offline with 500 bundled vintage poster illustrations and a Natural Earth atlas."
                } else {
                    "Real Photos mode fetches Creative Commons & Public Domain landmark images from Wikimedia Commons."
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (showChallengeDialog) {
            AlertDialog(
                onDismissRequest = { showChallengeDialog = false },
                containerColor = colors.surface,
                title = { Text("Enter Challenge Code", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface) },
                text = {
                    Column {
                        Text(
                            text = "Enter a 6-character challenge seed from a friend to play their exact 5-card deck:",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = challengeInput,
                            onValueChange = { challengeInput = it.uppercase().take(12) },
                            singleLine = true,
                            placeholder = { Text("e.g. WW-8492") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (challengeInput.isNotBlank()) {
                                val code = challengeInput.trim()
                                showChallengeDialog = false
                                challengeInput = ""
                                onPlayChallenge(code)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestGreen,
                            contentColor = OnAccentLight,
                        ),
                    ) {
                        Text("Play Deck")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showChallengeDialog = false }) {
                        Text("Cancel", color = colors.onSurfaceVariant)
                    }
                },
            )
        }

        if (showCloudDialog) {
            var authError by remember { mutableStateOf<String?>(null) }
            AlertDialog(
                onDismissRequest = { showCloudDialog = false },
                containerColor = colors.surface,
                title = {
                    Text(
                        text = if (signedInDisplayName != null) "Cloud Backup & Account" else "Sign in with Google",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (signedInDisplayName != null) {
                            Text(
                                text = "Signed in as $signedInDisplayName. Back up your Passport stamps, streaks, and Streak Freezes (❄️ $streakFreezes available) to Firebase Cloud.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            Button(
                                onClick = onCloudBackup,
                                enabled = !isCloudSyncBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("cloud_backup_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ForestGreen,
                                    contentColor = OnAccentLight,
                                ),
                            ) {
                                if (isCloudSyncBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = OnAccentLight, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Backup Passport to Cloud")
                                }
                            }
                            OutlinedButton(
                                onClick = onCloudRestore,
                                enabled = !isCloudSyncBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("cloud_restore_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.outline),
                            ) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Restore from Cloud", color = colors.onSurface)
                            }
                            TextButton(
                                onClick = {
                                    onSignOut()
                                    showCloudDialog = false
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            ) {
                                Text("Sign Out", color = colors.error)
                            }
                        } else {
                            Text(
                                text = "Sign in with Google to back up your Passport across devices, join Live Online Rooms, and compete on the Daily Issue Leaderboard.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            authError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.error,
                                )
                            }
                            GoogleSignInButton(
                                onAuthSuccess = {
                                    authError = null
                                    showCloudDialog = false
                                    Toast.makeText(context, "Signed in with Google!", Toast.LENGTH_SHORT).show()
                                },
                                onAuthError = { authError = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showCloudDialog = false }) {
                        Text("Close")
                    }
                },
            )
        }

        if (showArchiveDialog) {
            val completedDates = remember(modeState.dailyHistory) {
                modeState.dailyHistory.filterValues { it.completed }.keys
            }
            val inProgressDates = remember(modeState.dailyHistory) {
                modeState.dailyHistory.filterValues { !it.completed && it.results.isNotEmpty() }.keys
            }
            DailyArchiveCalendarDialog(
                epochDate = epochDate,
                today = today,
                completedDates = completedDates,
                inProgressDates = inProgressDates,
                onSelectDate = { picked ->
                    showArchiveDialog = false
                    onPlayArchiveDate(picked)
                },
                onDismiss = { showArchiveDialog = false },
            )
        }
    }
}

@Composable
private fun CloudSyncStrip(
    signedInDisplayName: String?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("cloud_sync_bar"),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(
            1.dp,
            if (signedInDisplayName != null) colors.secondary.copy(alpha = 0.6f) else colors.outline,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (signedInDisplayName != null) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                    contentDescription = null,
                    tint = if (signedInDisplayName != null) colors.secondary else colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (signedInDisplayName != null) {
                        "Cloud Sync · $signedInDisplayName"
                    } else {
                        "Sign in with Google for Cloud Backup & Online Play"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (signedInDisplayName != null) "Sync ➔" else "Sign In",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.secondary,
            )
        }
    }
}

@Composable
private fun TopActionPill(
    label: String,
    contentTag: String,
    tintColor: Color,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(contentTag),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tintColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun DailyHeroCard(
    issue: ScheduledIssue,
    selectedMode: PostcardMode,
    modeState: PersistedModeState,
    streakFreezes: Int,
    dailyProgress: DailyIssueProgress?,
    accent: Color,
    textAccent: Color,
    dailyDone: Boolean,
    dailyCount: Int,
    onPlayDaily: () -> Unit,
    onViewDailySummary: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenLeaderboard: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.2.dp, colors.outline),
        shadowElevation = 3.dp,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = textAccent.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = "ISSUE #${issue.issueNumber} · ${selectedMode.shortLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = textAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${modeState.streakCount}d · ❄️$streakFreezes",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = issue.title,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = issue.date,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 5-stamp progress row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (i in 0 until issue.cardIds.size) {
                    val res = dailyProgress?.results?.getOrNull(i)
                    val bg = when {
                        res == null -> colors.surfaceVariant
                        res.score >= 850 -> colors.secondary
                        res.score >= 550 -> AmberGold
                        else -> colors.primary
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(bg),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (dailyDone) {
                Text(
                    text = "Completed · ${dailyProgress?.totalScore ?: 0} / ${Scoring.MAX_ISSUE_SCORE} pts",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.secondary,
                )
            } else if (dailyCount > 0) {
                Text(
                    text = "$dailyCount of ${issue.cardIds.size} postcards stamped today",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "${issue.cardIds.size} postcards · Pin each on the world map",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = if (dailyDone) onViewDailySummary else onPlayDaily,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("play_daily_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = OnAccentLight,
                ),
            ) {
                Icon(
                    imageVector = if (dailyDone) Icons.Filled.MarkEmailRead else Icons.Filled.Explore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        dailyDone -> "View Today's Summary"
                        dailyCount > 0 -> "Continue Daily Issue"
                        else -> "Play Daily Issue"
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenLeaderboard,
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("daily_leaderboard_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Leaderboard",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                OutlinedButton(
                    onClick = onOpenArchive,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("daily_archive_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = textAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Archive",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExplorerMissionsSection(
    missions: List<com.xx.wishyouwere.game.ExplorerMissionStatus>,
    onClaimMission: (com.xx.wishyouwere.game.ExplorerMissionType) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val completedCount = missions.count { it.isComplete }
    val claimableCount = missions.count { it.canClaim }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("explorer_missions_card"),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(
            width = if (claimableCount > 0) 1.5.dp else 1.dp,
            color = if (claimableCount > 0) AmberGold else colors.outline,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Explorer Missions",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (claimableCount > 0) AmberGold.copy(alpha = 0.2f) else colors.background,
                    border = BorderStroke(1.dp, if (claimableCount > 0) AmberGold else colors.outline),
                ) {
                    Text(
                        text = if (claimableCount > 0) "🎁 $claimableCount Ready!" else "Weekly · $completedCount/${missions.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (claimableCount > 0) AmberGold else colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                missions.forEach { status ->
                    val m = status.mission
                    val pct = (status.progress.toFloat() / m.target.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                    val rewardText = buildString {
                        append("+${m.rewardPoints} pts")
                        if (m.rewardFreezes > 0) append(" · +${m.rewardFreezes} ❄️")
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            status.canClaim -> AmberGold.copy(alpha = 0.12f)
                            status.claimed -> ForestGreen.copy(alpha = 0.08f)
                            else -> colors.background
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                status.canClaim -> AmberGold
                                status.claimed -> ForestGreen.copy(alpha = 0.45f)
                                else -> colors.outline.copy(alpha = 0.75f)
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(m.emoji, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = m.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "$rewardText · ${status.progress}/${m.target}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { pct },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = if (status.isComplete) ForestGreen else StampTerracotta,
                                    trackColor = colors.surfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            when {
                                status.canClaim -> {
                                    Button(
                                        onClick = { onClaimMission(m) },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("claim_mission_${m.id}"),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ForestGreen,
                                            contentColor = OnAccentLight,
                                        ),
                                    ) {
                                        Text(
                                            text = "Claim",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                status.claimed -> {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = ForestGreen.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, ForestGreen),
                                    ) {
                                        Text(
                                            text = "Claimed ✓",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ForestGreen,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                else -> {
                                    Text(
                                        text = "${(pct * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurfaceVariant,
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

@Composable
private fun PracticeRegionSection(
    regions: List<String>,
    selectedRegion: String,
    popularityFilter: PopularityFilter,
    stampedCount: Int,
    weakestCount: Int,
    unstampedCount: Int,
    onSelectRegion: (String) -> Unit,
    onSelectPopularityFilter: (PopularityFilter) -> Unit,
    onPlayPractice: (String?) -> Unit,
    onPlayWeakestCards: () -> Unit,
    onPlayUnstampedExplorer: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Practice & Drills",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$selectedRegion · ${popularityFilter.shortLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(regions, key = { it }) { reg ->
                    val selected = selectedRegion == reg
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSelectRegion(reg) }
                            .testTag("region_chip_${reg.lowercase().replace(" ", "_")}"),
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) StampTerracotta else colors.background,
                        border = BorderStroke(1.dp, if (selected) StampTerracotta else colors.outline),
                    ) {
                        Text(
                            text = reg,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) OnAccentLight else colors.onSurface,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 14.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Popularity Mix Toggle (Classic Hits | Balanced | Hidden Gems)
            Text(
                text = "DESTINATION MIX",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PopularityFilter.entries.forEach { filter ->
                    val selected = popularityFilter == filter
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectPopularityFilter(filter) }
                            .testTag("popularity_filter_${filter.key}"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) ForestGreen.copy(alpha = 0.16f) else colors.background,
                        border = BorderStroke(1.dp, if (selected) ForestGreen else colors.outline),
                    ) {
                        Text(
                            text = "${filter.emoji} ${filter.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) colors.secondary else colors.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onPlayPractice(if (selectedRegion == "All") null else selectedRegion) },
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .testTag("start_practice_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.Explore, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Practice Round",
                        color = colors.onSurface,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (stampedCount > 0) {
                    OutlinedButton(
                        onClick = onPlayWeakestCards,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("review_misses_button"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        border = BorderStroke(1.dp, StampTerracotta.copy(alpha = 0.75f)),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = StampTerracotta.copy(alpha = 0.08f)),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (weakestCount > 0) "Misses ($weakestCount)" else "Weakest Drill",
                            color = colors.primary,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onPlayUnstampedExplorer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("play_unstamped_explorer_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                border = BorderStroke(1.dp, ForestGreen.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = ForestGreen.copy(alpha = 0.08f)),
            ) {
                Icon(Icons.Filled.Public, contentDescription = null, tint = ForestGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (unstampedCount > 0) "Unstamped Explorer · $unstampedCount new left" else "Unstamped Explorer · All cards stamped!",
                    color = colors.secondary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SeasonalCollectionsSection(
    allCards: List<PostcardEntry>,
    album: Map<String, com.xx.wishyouwere.data.AlbumRecord>,
    onPlaySeasonalCollection: (SeasonalCollection) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Seasonal Stamp Collections",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Passport Seals",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGold,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(SeasonalCollection.entries, key = { it.id }) { collection ->
                    val (stamped, target) = remember(allCards, album, collection) {
                        PostcardRepository.seasonalProgress(allCards, album, collection)
                    }
                    val unlocked = stamped >= target
                    val pct = (stamped.toFloat() / target.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

                    Surface(
                        modifier = Modifier
                            .width(178.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlaySeasonalCollection(collection) }
                            .testTag("seasonal_collection_${collection.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (unlocked) AmberGold.copy(alpha = 0.12f) else colors.background,
                        border = BorderStroke(1.dp, if (unlocked) AmberGold else colors.outline),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(collection.emoji, style = MaterialTheme.typography.headlineSmall)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (unlocked) ForestGreen else colors.surface,
                                    border = BorderStroke(0.8.dp, if (unlocked) ForestGreen else colors.outline),
                                ) {
                                    Text(
                                        text = if (unlocked) "SEALED ✓" else "$stamped/$target",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (unlocked) OnAccentLight else colors.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = collection.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = collection.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = if (unlocked) ForestGreen else AmberGold,
                                trackColor = colors.surfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpeditionsAndModesSection(
    survivalBestCards: Int,
    survivalBestScore: Int,
    savedSurvivalSession: com.xx.wishyouwere.game.SavedSurvivalSession?,
    useMiles: Boolean,
    weeklyTourneyNumber: Int,
    weeklyBestScore: Int,
    journeyBestScores: Map<String, Int>,
    onPlaySurvival: () -> Unit,
    onResumeSurvival: () -> Unit,
    onPlayWeeklyTournament: () -> Unit,
    onOpenWeeklyLeaderboard: () -> Unit,
    onPlayJourney: (JourneyExpedition) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Expeditions & Challenges",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "New Modes",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondary,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2-Tile Featured Strip: Endless Survival & Weekly Tournament
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onPlaySurvival)
                        .testTag("play_survival_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = StampTerracotta.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, StampTerracotta.copy(alpha = 0.65f)),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.LocalGasStation,
                                contentDescription = null,
                                tint = StampTerracotta,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Survival",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                                maxLines = 1,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "15,000 km fuel tank",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (survivalBestCards > 0) "Best: $survivalBestCards cards · $survivalBestScore" else "Tap to take off",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onPlayWeeklyTournament)
                        .testTag("play_weekly_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = ForestGreen.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, ForestGreen.copy(alpha = 0.65f)),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Weekly #$weeklyTourneyNumber",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "6-card global seed",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (weeklyBestScore > 0) "Best: $weeklyBestScore / 6000" else "Global board open",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (savedSurvivalSession != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onResumeSurvival,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(48.dp)
                        .testTag("resume_survival_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = OnAccentLight,
                    ),
                ) {
                    Icon(Icons.Filled.LocalGasStation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Resume Survival · ${savedSurvivalSession.results.size}/${savedSurvivalSession.deckIds.size} · ${Scoring.formatDistance(savedSurvivalSession.remainingFuelKm, useMiles)} left",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onOpenWeeklyLeaderboard,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(48.dp)
                    .testTag("weekly_leaderboard_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                border = BorderStroke(1.dp, colors.outline),
            ) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Weekly Tournament Leaderboard",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val conqueredCount = JourneyExpedition.entries.count { (journeyBestScores[it.id] ?: 0) > 0 }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.FlightTakeoff,
                        contentDescription = null,
                        tint = colors.secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Around the World (7 Stamps)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "$conqueredCount/${JourneyExpedition.entries.size} conquered",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (conqueredCount > 0) ForestGreen else colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(JourneyExpedition.entries, key = { it.id }) { expedition ->
                    val bestScore = journeyBestScores[expedition.id] ?: 0
                    val conquered = bestScore > 0
                    Surface(
                        modifier = Modifier
                            .width(172.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlayJourney(expedition) }
                            .testTag("journey_${expedition.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (conquered) ForestGreen.copy(alpha = 0.09f) else colors.background,
                        border = BorderStroke(1.dp, if (conquered) ForestGreen else colors.outline),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(expedition.emoji, style = MaterialTheme.typography.headlineSmall)
                                if (conquered) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = ForestGreen,
                                    ) {
                                        Text(
                                            text = "✓ $bestScore",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = OnAccentLight,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = expedition.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = expedition.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemedDecksSection(
    onPlayThemedDeck: (ThemedDeckPack) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Themed & Expert Decks",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "5 cards",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.secondary,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(ThemedDeckPack.entries, key = { it.id }) { pack ->
                    val borderColor = if (pack.isExpert) StampTerracotta else colors.outline
                    Surface(
                        modifier = Modifier
                            .width(156.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPlayThemedDeck(pack) }
                            .testTag("themed_deck_${pack.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (pack.isExpert) StampTerracotta.copy(alpha = 0.12f) else colors.background,
                        border = BorderStroke(1.dp, borderColor),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(pack.emoji, style = MaterialTheme.typography.headlineSmall)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = pack.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (pack.isExpert) colors.primary else colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = pack.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SocialMultiplayerHub(
    albumCount: Int,
    totalCardsInCatalog: Int,
    customPostcardsCount: Int,
    onPlayPassAndPlay: () -> Unit,
    onStartFriendDuel: () -> Unit,
    onOpenCustomCreator: () -> Unit,
    onOpenChallengeDialog: () -> Unit,
    onPlayOnlineRoom: () -> Unit,
    onJoinOnlineRoom: () -> Unit,
    onPlaySpeedRun: () -> Unit,
    onOpenAlbum: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Social, Creator & Arcade", style = MaterialTheme.typography.titleMedium, color = colors.onSurface, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val compactPad = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                OutlinedButton(
                    onClick = onPlayOnlineRoom,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("host_online_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = compactPad,
                    border = BorderStroke(1.dp, colors.secondary),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.Wifi, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Host Room", color = colors.secondary, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onJoinOnlineRoom,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("join_online_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = compactPad,
                    border = BorderStroke(1.dp, colors.secondary),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.VpnKey, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Join PIN", color = colors.secondary, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val compactPad = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                OutlinedButton(
                    onClick = onPlayPassAndPlay,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pass_and_play_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = compactPad,
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.Group, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pass & Play", color = colors.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onPlaySpeedRun,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("speed_run_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = compactPad,
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Speed Run ⚡", color = colors.primary, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val compactPad = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                OutlinedButton(
                    onClick = onStartFriendDuel,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("friend_duel_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = compactPad,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Friend Duel", color = colors.primary, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onOpenChallengeDialog,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("enter_seed_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = compactPad,
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.VpnKey, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Enter Seed", color = colors.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onOpenCustomCreator,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("custom_postcard_creator_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                border = BorderStroke(1.dp, colors.secondary.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
            ) {
                Icon(Icons.Filled.Create, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (customPostcardsCount > 0) "Send Your Own Postcard ($customPostcardsCount saved)" else "Send Your Own Postcard",
                    color = colors.secondary,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onOpenAlbum,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_album_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                border = BorderStroke(1.dp, colors.outline),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
            ) {
                Icon(Icons.Filled.CollectionsBookmark, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Postcard Album ($albumCount / $totalCardsInCatalog)",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val context = LocalContext.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val compactPad = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                OutlinedButton(
                    onClick = {
                        val rateUri = Uri.parse("https://play.google.com/store/apps/details?id=com.xx.wishyouwere")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, rateUri)) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = compactPad,
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Rate App ⭐", color = colors.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        val emailUri = Uri.parse("mailto:physicsnik@gmail.com?subject=WishYouWere%20Feedback")
                        runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, emailUri)) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = compactPad,
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.surface),
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Feedback ✉️", color = colors.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
