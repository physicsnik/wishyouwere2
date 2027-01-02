package com.xx.wishyouwere.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

private enum class HomeHubTab(val label: String) {
    PRACTICE("Practice"),
    CHALLENGES("Challenges"),
    FRIENDS("Friends"),
}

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
    onPlayPractice: (String?) -> Unit,
    onPlayWeakestCards: () -> Unit = {},
    onPlayUnstampedExplorer: () -> Unit = {},
    onPlayThemedDeck: (ThemedDeckPack) -> Unit = {},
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
    val regions = remember {
        listOf(
            "All",
            "Europe",
            "Asia",
            "Americas",
            "North America",
            "South America",
            "Africa",
            "Oceania",
        )
    }

    val context = LocalContext.current
    var selectedRegion by rememberSaveable { mutableStateOf("All") }
    var selectedHubTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedHubTab = HomeHubTab.entries[selectedHubTabIndex.coerceIn(0, HomeHubTab.entries.lastIndex)]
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
        val isVeryNarrow = this.maxWidth < 340.dp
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
                .padding(horizontal = horizontalPad, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 1. Sleek Single-Row Masthead (wraps utility pills only on very narrow screens)
            val brandSection: @Composable (Modifier) -> Unit = { mod ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = mod,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent,
                        modifier = Modifier.size(if (isWide) 32.dp else 28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(if (isWide) 18.dp else 16.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "WISH YOU WERE",
                        style = if (isWide) {
                            MaterialTheme.typography.titleMedium
                        } else {
                            MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, lineHeight = 16.sp)
                        },
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val now = System.currentTimeMillis()
                                titleClickCount = if (now - lastTitleClickTime > 2500L) 1 else titleClickCount + 1
                                lastTitleClickTime = now
                                if (titleClickCount >= 5) {
                                    titleClickCount = 0
                                    onToggleAds()
                                }
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    )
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
                        description = "Switch theme (${currentThemeStyle.label})",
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
                        description = if (dailyReminderEnabled) "Disable daily reminder" else "Enable daily reminder",
                        tintColor = if (dailyReminderEnabled) colors.secondary else colors.onSurfaceVariant,
                        onClick = { handleReminderTap() },
                    )
                    TopActionPill(
                        label = "❓",
                        contentTag = "walkthrough_pill",
                        description = "How to play",
                        tintColor = colors.onSurface,
                        onClick = onOpenWalkthrough,
                    )
                    TopActionPill(
                        label = if (soundEnabled) "🔊" else "🔇",
                        contentTag = "sound_toggle_pill",
                        description = if (soundEnabled) "Mute sound effects" else "Enable sound effects",
                        tintColor = if (soundEnabled) colors.secondary else colors.primary,
                        onClick = onToggleSound,
                    )
                    TopActionPill(
                        label = if (useMiles) "MI" else "KM",
                        contentTag = "units_toggle_pill",
                        description = if (useMiles) "Switch distance to kilometers" else "Switch distance to miles",
                        tintColor = colors.onSurface,
                        onClick = onToggleUnits,
                    )
                }
            }

            if (isVeryNarrow) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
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
                    Spacer(modifier = Modifier.width(6.dp))
                    utilityPills(Modifier, Arrangement.spacedBy(3.dp))
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 2. Slim Combined Passport & Cloud Sync Bar
            val totalPts = modeState.album.values.sumOf { it.bestScore } + bonusTriviaPoints
            val rank = remember(totalPts) { GameStorage(context).getPassportRank(totalPts) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenAlbum() }
                        .testTag("passport_bar"),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF38283A),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.85f)),
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${rank.iconEmoji} ${rank.title} · $totalPts pts",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$albumCount/$totalCardsInCatalog ➔",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showCloudDialog = true }
                        .semantics {
                            contentDescription = if (signedInDisplayName != null) {
                                "Cloud sync signed in as $signedInDisplayName"
                            } else {
                                "Sign in with Google for cloud backup"
                            }
                        }
                        .testTag("cloud_sync_bar"),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(
                        1.dp,
                        if (signedInDisplayName != null) colors.secondary.copy(alpha = 0.7f) else colors.outline,
                    ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (signedInDisplayName != null) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = if (signedInDisplayName != null) colors.secondary else colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Mode Switcher: Cartoons | Real Photos
            PostcardModeToggle(
                selectedMode = selectedMode,
                onSelectMode = onSelectMode,
            )

            Spacer(modifier = Modifier.height(12.dp))

            val modeHubContent: @Composable () -> Unit = {
                HomeModeHub(
                    selectedTab = selectedHubTab,
                    onSelectTab = { selectedHubTabIndex = it.ordinal },
                    regions = regions,
                    selectedRegion = selectedRegion,
                    popularityFilter = popularityFilter,
                    stampedCount = albumCount,
                    weakestCount = weakestCount,
                    unstampedCount = unstampedCount,
                    survivalBestCards = survivalBestCards,
                    survivalBestScore = survivalBestScore,
                    savedSurvivalSession = savedSurvivalSession,
                    useMiles = useMiles,
                    weeklyTourneyNumber = weeklyTourneyNumber,
                    weeklyBestScore = weeklyBestScore,
                    journeyBestScores = journeyBestScores,
                    customPostcardsCount = customPostcardsCount,
                    onSelectRegion = { selectedRegion = it },
                    onSelectPopularityFilter = onSelectPopularityFilter,
                    onPlayPractice = onPlayPractice,
                    onPlayWeakestCards = onPlayWeakestCards,
                    onPlayUnstampedExplorer = onPlayUnstampedExplorer,
                    onPlayThemedDeck = onPlayThemedDeck,
                    onPlaySurvival = onPlaySurvival,
                    onResumeSurvival = onResumeSurvival,
                    onPlayWeeklyTournament = onPlayWeeklyTournament,
                    onOpenWeeklyLeaderboard = onOpenWeeklyLeaderboard,
                    onPlaySpeedRun = onPlaySpeedRun,
                    onPlayJourney = onPlayJourney,
                    onPlayOnlineRoom = onPlayOnlineRoom,
                    onJoinOnlineRoom = onJoinOnlineRoom,
                    onPlayPassAndPlay = onPlayPassAndPlay,
                    onStartFriendDuel = onStartFriendDuel,
                    onOpenChallengeDialog = { showChallengeDialog = true },
                    onOpenCustomCreator = onOpenCustomCreator,
                )
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(modifier = Modifier.weight(0.95f)) {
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
                    }
                    Box(modifier = Modifier.weight(1.15f)) {
                        modeHubContent()
                    }
                }
            } else {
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

                Spacer(modifier = Modifier.height(12.dp))

                modeHubContent()
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quiet minimal footer actions
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        val rateUri = Uri.parse("https://play.google.com/store/apps/details?id=com.xx.wishyouwere")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, rateUri)) }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Rate", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
                Text("·", color = colors.outline)
                TextButton(
                    onClick = {
                        val emailUri = Uri.parse("mailto:physicsnik@gmail.com?subject=WishYouWere%20Feedback")
                        runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, emailUri)) }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Email, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Feedback", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        if (showChallengeDialog) {
            AlertDialog(
                onDismissRequest = { showChallengeDialog = false },
                containerColor = colors.surface,
                title = { Text("Enter Challenge Code", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface) },
                text = {
                    Column {
                        Text(
                            text = "Enter a challenge seed from a friend to play their exact 5-card deck:",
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
private fun TopActionPill(
    label: String,
    contentTag: String,
    description: String,
    tintColor: Color,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 28.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .testTag(contentTag),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = colors.surface,
            border = BorderStroke(0.9.dp, colors.outline),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 12.sp),
                color = tintColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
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
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.2.dp, colors.outline),
        shadowElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = textAccent.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = "ISSUE #${issue.issueNumber} · ${selectedMode.shortLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = textAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${modeState.streakCount}d · ❄️$streakFreezes",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = issue.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = issue.date,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 5-stamp slim progress bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(bg),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = when {
                    dailyDone -> "Completed · ${dailyProgress?.totalScore ?: 0} / ${Scoring.MAX_ISSUE_SCORE} pts"
                    dailyCount > 0 -> "$dailyCount of ${issue.cardIds.size} postcards stamped today"
                    else -> "${issue.cardIds.size} postcards · Pin each on the map"
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (dailyDone) FontWeight.SemiBold else FontWeight.Normal,
                color = if (dailyDone) colors.secondary else colors.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = if (dailyDone) onViewDailySummary else onPlayDaily,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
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

            Spacer(modifier = Modifier.height(2.dp))

            // Lightweight inline secondary actions (no heavy extra bordered boxes)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onOpenLeaderboard,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("daily_leaderboard_button"),
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Leaderboard", color = colors.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(colors.outline.copy(alpha = 0.6f)),
                )

                TextButton(
                    onClick = onOpenArchive,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("daily_archive_button"),
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = textAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Archive", color = colors.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun HomeModeHub(
    selectedTab: HomeHubTab,
    onSelectTab: (HomeHubTab) -> Unit,
    regions: List<String>,
    selectedRegion: String,
    popularityFilter: PopularityFilter,
    stampedCount: Int,
    weakestCount: Int,
    unstampedCount: Int,
    survivalBestCards: Int,
    survivalBestScore: Int,
    savedSurvivalSession: com.xx.wishyouwere.game.SavedSurvivalSession?,
    useMiles: Boolean,
    weeklyTourneyNumber: Int,
    weeklyBestScore: Int,
    journeyBestScores: Map<String, Int>,
    customPostcardsCount: Int,
    onSelectRegion: (String) -> Unit,
    onSelectPopularityFilter: (PopularityFilter) -> Unit,
    onPlayPractice: (String?) -> Unit,
    onPlayWeakestCards: () -> Unit,
    onPlayUnstampedExplorer: () -> Unit,
    onPlayThemedDeck: (ThemedDeckPack) -> Unit,
    onPlaySurvival: () -> Unit,
    onResumeSurvival: () -> Unit,
    onPlayWeeklyTournament: () -> Unit,
    onOpenWeeklyLeaderboard: () -> Unit,
    onPlaySpeedRun: () -> Unit,
    onPlayJourney: (JourneyExpedition) -> Unit,
    onPlayOnlineRoom: () -> Unit,
    onJoinOnlineRoom: () -> Unit,
    onPlayPassAndPlay: () -> Unit,
    onStartFriendDuel: () -> Unit,
    onOpenChallengeDialog: () -> Unit,
    onOpenCustomCreator: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            // Clean 3-tab segmented switcher
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                shape = RoundedCornerShape(14.dp),
                color = colors.background,
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.7f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HomeHubTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) colors.surface else Color.Transparent)
                                .clickable { onSelectTab(tab) }
                                .testTag("home_tab_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) colors.onSurface else colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "home_hub_tab",
            ) { tab ->
                when (tab) {
                    HomeHubTab.PRACTICE -> PracticeTabContent(
                        regions = regions,
                        selectedRegion = selectedRegion,
                        popularityFilter = popularityFilter,
                        stampedCount = stampedCount,
                        weakestCount = weakestCount,
                        unstampedCount = unstampedCount,
                        onSelectRegion = onSelectRegion,
                        onSelectPopularityFilter = onSelectPopularityFilter,
                        onPlayPractice = onPlayPractice,
                        onPlayWeakestCards = onPlayWeakestCards,
                        onPlayUnstampedExplorer = onPlayUnstampedExplorer,
                        onPlayThemedDeck = onPlayThemedDeck,
                    )

                    HomeHubTab.CHALLENGES -> ChallengesTabContent(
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
                        onPlaySpeedRun = onPlaySpeedRun,
                        onPlayJourney = onPlayJourney,
                    )

                    HomeHubTab.FRIENDS -> FriendsTabContent(
                        customPostcardsCount = customPostcardsCount,
                        onPlayOnlineRoom = onPlayOnlineRoom,
                        onJoinOnlineRoom = onJoinOnlineRoom,
                        onPlayPassAndPlay = onPlayPassAndPlay,
                        onStartFriendDuel = onStartFriendDuel,
                        onOpenChallengeDialog = onOpenChallengeDialog,
                        onOpenCustomCreator = onOpenCustomCreator,
                    )
                }
            }
        }
    }
}

@Composable
private fun PracticeTabContent(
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
    onPlayThemedDeck: (ThemedDeckPack) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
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
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 13.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Three popularity mix pills (no extra heading text)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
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
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 9.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { onPlayPractice(if (selectedRegion == "All") null else selectedRegion) },
                modifier = Modifier
                    .weight(1.15f)
                    .height(48.dp)
                    .testTag("start_practice_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.onSurface,
                    contentColor = colors.surface,
                ),
            ) {
                Icon(Icons.Filled.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (selectedRegion == "All") "Practice" else selectedRegion,
                    style = MaterialTheme.typography.labelLarge,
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
                    border = BorderStroke(1.dp, StampTerracotta.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = StampTerracotta.copy(alpha = 0.08f)),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (weakestCount > 0) "Misses ($weakestCount)" else "Weakest",
                        color = colors.primary,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onPlayUnstampedExplorer,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("play_unstamped_explorer_button"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, ForestGreen.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = ForestGreen.copy(alpha = 0.08f)),
                ) {
                    Icon(Icons.Filled.Public, contentDescription = null, tint = ForestGreen, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Unstamped",
                        color = colors.secondary,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
            }
        }

        if (stampedCount > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onPlayUnstampedExplorer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(48.dp)
                    .testTag("play_unstamped_explorer_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                border = BorderStroke(1.dp, ForestGreen.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = ForestGreen.copy(alpha = 0.06f)),
            ) {
                Icon(Icons.Filled.Public, contentDescription = null, tint = ForestGreen, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (unstampedCount > 0) "Unstamped Explorer · $unstampedCount left" else "All cards stamped!",
                    color = colors.secondary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 14.dp),
            color = colors.outline.copy(alpha = 0.55f),
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Themed Decks",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
            Text(
                text = "5 cards",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ThemedDeckPack.entries, key = { it.id }) { pack ->
                val borderColor = if (pack.isExpert) StampTerracotta else colors.outline
                Surface(
                    modifier = Modifier
                        .width(142.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPlayThemedDeck(pack) }
                        .testTag("themed_deck_${pack.id}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (pack.isExpert) StampTerracotta.copy(alpha = 0.11f) else colors.background,
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(pack.emoji, style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = pack.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (pack.isExpert) colors.primary else colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = pack.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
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
private fun ChallengesTabContent(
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
    onPlaySpeedRun: () -> Unit,
    onPlayJourney: (JourneyExpedition) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        if (savedSurvivalSession != null) {
            Button(
                onClick = onResumeSurvival,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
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
                    text = "Resume Survival · ${Scoring.formatDistance(savedSurvivalSession.remainingFuelKm, useMiles)} left",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactModeTile(
                icon = Icons.Filled.LocalGasStation,
                iconTint = StampTerracotta,
                title = "Survival",
                subtitle = if (survivalBestCards > 0) "Best: $survivalBestCards · $survivalBestScore" else "15,000 km fuel",
                accentBg = StampTerracotta.copy(alpha = 0.10f),
                borderColor = StampTerracotta.copy(alpha = 0.55f),
                tag = "play_survival_button",
                onClick = onPlaySurvival,
                modifier = Modifier.weight(1f),
            )
            CompactModeTile(
                icon = Icons.Filled.EmojiEvents,
                iconTint = AmberGold,
                title = "Weekly #$weeklyTourneyNumber",
                subtitle = if (weeklyBestScore > 0) "Best: $weeklyBestScore/6000" else "6-card global",
                accentBg = ForestGreen.copy(alpha = 0.10f),
                borderColor = ForestGreen.copy(alpha = 0.55f),
                tag = "play_weekly_button",
                onClick = onPlayWeeklyTournament,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactModeTile(
                icon = Icons.Filled.Timer,
                iconTint = colors.primary,
                title = "Speed Run ⚡",
                subtitle = "60-second blitz",
                accentBg = colors.background,
                borderColor = colors.outline,
                tag = "speed_run_button",
                onClick = onPlaySpeedRun,
                modifier = Modifier.weight(1f),
            )
            CompactModeTile(
                icon = Icons.Filled.EmojiEvents,
                iconTint = colors.secondary,
                title = "Weekly Board",
                subtitle = "Global standings",
                accentBg = colors.background,
                borderColor = colors.outline,
                tag = "weekly_leaderboard_button",
                onClick = onOpenWeeklyLeaderboard,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 14.dp),
            color = colors.outline.copy(alpha = 0.55f),
        )
        Spacer(modifier = Modifier.height(10.dp))

        val conqueredCount = JourneyExpedition.entries.count { (journeyBestScores[it.id] ?: 0) > 0 }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.FlightTakeoff, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Around the World",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
            }
            Text(
                text = "$conqueredCount/${JourneyExpedition.entries.size}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (conqueredCount > 0) ForestGreen else colors.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(JourneyExpedition.entries, key = { it.id }) { expedition ->
                val bestScore = journeyBestScores[expedition.id] ?: 0
                val conquered = bestScore > 0
                Surface(
                    modifier = Modifier
                        .width(152.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onPlayJourney(expedition) }
                        .testTag("journey_${expedition.id}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (conquered) ForestGreen.copy(alpha = 0.09f) else colors.background,
                    border = BorderStroke(1.dp, if (conquered) ForestGreen else colors.outline),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(expedition.emoji, style = MaterialTheme.typography.titleLarge)
                            if (conquered) {
                                Text(
                                    text = "✓ $bestScore",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ForestGreen,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = expedition.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = expedition.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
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
private fun FriendsTabContent(
    customPostcardsCount: Int,
    onPlayOnlineRoom: () -> Unit,
    onJoinOnlineRoom: () -> Unit,
    onPlayPassAndPlay: () -> Unit,
    onStartFriendDuel: () -> Unit,
    onOpenChallengeDialog: () -> Unit,
    onOpenCustomCreator: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactModeTile(
                icon = Icons.Filled.Wifi,
                iconTint = colors.secondary,
                title = "Host Room",
                subtitle = "Live online match",
                accentBg = ForestGreen.copy(alpha = 0.08f),
                borderColor = colors.secondary.copy(alpha = 0.6f),
                tag = "host_online_button",
                onClick = onPlayOnlineRoom,
                modifier = Modifier.weight(1f),
            )
            CompactModeTile(
                icon = Icons.Filled.VpnKey,
                iconTint = colors.secondary,
                title = "Join PIN",
                subtitle = "Enter room code",
                accentBg = ForestGreen.copy(alpha = 0.08f),
                borderColor = colors.secondary.copy(alpha = 0.6f),
                tag = "join_online_button",
                onClick = onJoinOnlineRoom,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactModeTile(
                icon = Icons.Filled.Group,
                iconTint = colors.onSurface,
                title = "Pass & Play",
                subtitle = "Same device party",
                accentBg = colors.background,
                borderColor = colors.outline,
                tag = "pass_and_play_button",
                onClick = onPlayPassAndPlay,
                modifier = Modifier.weight(1f),
            )
            CompactModeTile(
                icon = Icons.Filled.Share,
                iconTint = colors.primary,
                title = "Friend Duel",
                subtitle = "Share 5-card seed",
                accentBg = StampTerracotta.copy(alpha = 0.08f),
                borderColor = colors.primary.copy(alpha = 0.55f),
                tag = "friend_duel_button",
                onClick = onStartFriendDuel,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onOpenChallengeDialog,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("enter_seed_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                border = BorderStroke(1.dp, colors.outline),
            ) {
                Icon(Icons.Filled.VpnKey, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Enter Seed", color = colors.onSurface, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
                onClick = onOpenCustomCreator,
                modifier = Modifier
                    .weight(1.25f)
                    .height(48.dp)
                    .testTag("custom_postcard_creator_button"),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                border = BorderStroke(1.dp, colors.secondary.copy(alpha = 0.65f)),
            ) {
                Icon(Icons.Filled.Create, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (customPostcardsCount > 0) "Create ($customPostcardsCount)" else "Send Postcard",
                    color = colors.secondary,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CompactModeTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    accentBg: Color,
    borderColor: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(13.dp),
        color = accentBg,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
