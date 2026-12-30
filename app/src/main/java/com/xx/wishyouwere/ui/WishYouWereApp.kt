package com.xx.wishyouwere.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.xx.wishyouwere.auth.CloudSignInGateCard
import com.xx.wishyouwere.auth.attemptAutoSignIn
import com.xx.wishyouwere.auth.signOutFromGoogle
import com.xx.wishyouwere.data.CardGuessResult
import com.xx.wishyouwere.data.CloudSyncRepository
import com.xx.wishyouwere.data.DailyLeaderboardRepository
import com.xx.wishyouwere.data.GameStorage
import com.xx.wishyouwere.data.OnlineRoom
import com.xx.wishyouwere.data.OnlineRoomRepository
import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardMode
import com.xx.wishyouwere.data.PostcardRepository
import com.xx.wishyouwere.data.RoomStatus
import com.xx.wishyouwere.data.WikimediaPhotoRepository
import com.xx.wishyouwere.notifications.DailyReminderScheduler
import com.xx.wishyouwere.ui.components.AdMobBanner
import com.xx.wishyouwere.ui.theme.WishYouWereTheme
import com.xx.wishyouwere.widget.WishYouWereWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private sealed class Screen {
    data object Home : Screen()
    data class Play(
        val deck: List<PostcardEntry>,
        val startIndex: Int,
        val initialResults: List<CardGuessResult>,
        val isDaily: Boolean,
        val issueNumber: Int?,
        val dateIso: String,
        val title: String? = null,
        val isSpeedRun: Boolean = false,
        val isExpertMode: Boolean = false,
        val onlineRoomCode: String? = null,
        val passAndPlayState: PassAndPlayState? = null,
    ) : Screen()
    data class Summary(
        val deck: List<PostcardEntry>,
        val results: List<CardGuessResult>,
        val issueNumber: Int?,
        val deckTitle: String? = null,
        val isExpertMode: Boolean = false,
    ) : Screen()
    data object Album : Screen()
    data object Onboarding : Screen()
    data object DailyLeaderboard : Screen()
    data object PassAndPlaySetup : Screen()
    data class PassAndPlayHandoff(
        val players: List<String>,
        val playerIndex: Int,
        val scores: List<PlayerScore>,
        val deck: List<PostcardEntry>,
    ) : Screen()
    data class PassAndPlaySummary(
        val scores: List<PlayerScore>,
    ) : Screen()
    data object OnlineCreate : Screen()
    data object OnlineJoin : Screen()
    data class OnlineLobby(val roomCode: String) : Screen()
    data class OnlineSummary(val roomCode: String) : Screen()
}

data class PassAndPlayState(
    val players: List<String>,
    val playerIndex: Int,
    val scores: List<PlayerScore>,
)

@Composable
fun WishYouWereApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { PostcardRepository(context) }
    val wikiRepo = remember { WikimediaPhotoRepository(context) }
    val storage = remember { GameStorage(context) }
    val onlineRoomRepo = remember { OnlineRoomRepository(context, repo) }
    val leaderboardRepo = remember { DailyLeaderboardRepository(context) }
    val cloudSyncRepo = remember { CloudSyncRepository(context) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val today = remember { LocalDate.now() }
    val todayIso = remember { today.toString() }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope,
        )
    }

    var selectedMode by remember { mutableStateOf(storage.getSelectedMode()) }
    var useMiles by remember { mutableStateOf(storage.getUseMiles()) }
    var soundEnabled by remember { mutableStateOf(storage.getSoundEnabled()) }
    var dailyReminderEnabled by remember { mutableStateOf(storage.getDailyReminderEnabled()) }
    var adsEnabled by remember { mutableStateOf(storage.getAdsEnabled()) }
    var currentThemeStyle by remember { mutableStateOf(storage.getThemeStyle()) }
    var favoriteCardIds by remember { mutableStateOf(storage.getFavoriteCardIds()) }
    var answeredTriviaIds by remember { mutableStateOf(storage.getAnsweredTriviaCardIds()) }
    var bonusTriviaPoints by remember { mutableIntStateOf(storage.getBonusTriviaPoints()) }
    var streakFreezes by remember { mutableIntStateOf(storage.getStreakFreezes()) }
    var modeState by remember(selectedMode) { mutableStateOf(storage.loadModeState(selectedMode)) }
    var isCloudSyncBusy by remember { mutableStateOf(false) }
    var onlineBusy by remember { mutableStateOf(false) }
    var onlineError by remember { mutableStateOf<String?>(null) }

    // Auto-launch Onboarding walkthrough on first install
    var screen by remember {
        mutableStateOf<Screen>(
            if (storage.isFirstRunDone()) Screen.Home else Screen.Onboarding,
        )
    }

    LaunchedEffect(soundEnabled) {
        com.xx.wishyouwere.game.AudioEffects.isSoundEnabled = soundEnabled
    }

    val dailyPair = remember(selectedMode, today) { repo.dailyIssue(selectedMode, today) }
    val dailyIssue = dailyPair.first
    val dailyDeck = dailyPair.second
    val dailyProgress = modeState.dailyHistory[todayIso]

    fun reloadLocalState() {
        useMiles = storage.getUseMiles()
        soundEnabled = storage.getSoundEnabled()
        currentThemeStyle = storage.getThemeStyle()
        favoriteCardIds = storage.getFavoriteCardIds()
        answeredTriviaIds = storage.getAnsweredTriviaCardIds()
        bonusTriviaPoints = storage.getBonusTriviaPoints()
        streakFreezes = storage.getStreakFreezes()
        modeState = storage.loadModeState(selectedMode)
        WishYouWereWidgetProvider.refreshAll(context)
    }

    fun switchMode(next: PostcardMode) {
        selectedMode = next
        storage.setSelectedMode(next)
        modeState = storage.loadModeState(next)
    }

    fun postDailyToLeaderboardIfSignedIn(results: List<CardGuessResult>, issueNum: Int, dateStr: String) {
        if (currentUser == null || results.isEmpty()) return
        val total = results.sumOf { it.score }
        val avgDist = results.map { it.distanceKm }.average()
        val name = storage.getTravelerName().ifBlank { currentUser?.displayName ?: "Global Explorer" }
        scope.launch {
            leaderboardRepo.submitDailyScore(
                dateIso = dateStr,
                mode = selectedMode,
                issueNumber = issueNum,
                displayName = name,
                totalScore = total,
                avgDistanceKm = avgDist,
            )
        }
    }

    var speedRunTimeLeft by remember { mutableIntStateOf(60) }
    LaunchedEffect(screen) {
        val cur = screen
        if (cur is Screen.Play && cur.isSpeedRun) {
            speedRunTimeLeft = 60
            while (speedRunTimeLeft > 0) {
                delay(1000L)
                speedRunTimeLeft--
            }
        }
    }

    if (screen != Screen.Home) {
        BackHandler {
            onlineError = null
            screen = Screen.Home
        }
    }

    WishYouWereTheme(themeStyle = currentThemeStyle) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(currentThemeStyle.bgColor)
                .systemBarsPadding(),
        ) {
            if (adsEnabled) {
                AdMobBanner()
            }

            Box(modifier = Modifier.weight(1f)) {
                when (val s = screen) {
                    is Screen.Home -> HomeScreen(
                        selectedMode = selectedMode,
                        issue = dailyIssue,
                        totalCardsInCatalog = repo.allCards(selectedMode).size,
                        modeState = modeState,
                        dailyProgress = dailyProgress,
                        useMiles = useMiles,
                        soundEnabled = soundEnabled,
                        dailyReminderEnabled = dailyReminderEnabled,
                        streakFreezes = streakFreezes,
                        bonusTriviaPoints = bonusTriviaPoints,
                        signedInDisplayName = currentUser?.displayName ?: currentUser?.email,
                        isCloudSyncBusy = isCloudSyncBusy,
                        currentThemeStyle = currentThemeStyle,
                        onSelectMode = { switchMode(it) },
                        onToggleUnits = {
                            useMiles = !useMiles
                            storage.setUseMiles(useMiles)
                        },
                        onToggleSound = {
                            soundEnabled = !soundEnabled
                            storage.setSoundEnabled(soundEnabled)
                        },
                        onToggleDailyReminder = { enabled ->
                            dailyReminderEnabled = enabled
                            storage.setDailyReminderEnabled(enabled)
                            if (enabled) {
                                DailyReminderScheduler.scheduleDailyReminder(context)
                            } else {
                                DailyReminderScheduler.cancelDailyReminder(context)
                            }
                        },
                        onSelectThemeStyle = { style ->
                            currentThemeStyle = style
                            storage.setThemeStyle(style)
                        },
                        onToggleAds = {
                            adsEnabled = !adsEnabled
                            storage.setAdsEnabled(adsEnabled)
                            val msg = if (adsEnabled) "AdMob Banner Ads ON 🔊" else "AdMob Banner Ads OFF 🔇"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        onOpenWalkthrough = { screen = Screen.Onboarding },
                        onPlayDaily = {
                            val existing = dailyProgress?.results ?: emptyList()
                            val firstUnanswered = dailyDeck.indexOfFirst { c -> existing.none { it.cardId == c.id } }
                                .coerceAtLeast(0)
                            screen = Screen.Play(
                                deck = dailyDeck,
                                startIndex = firstUnanswered,
                                initialResults = existing,
                                isDaily = true,
                                issueNumber = dailyIssue.issueNumber,
                                dateIso = todayIso,
                            )
                        },
                        onViewDailySummary = {
                            if (dailyProgress != null) {
                                screen = Screen.Summary(
                                    deck = dailyDeck,
                                    results = dailyProgress.results,
                                    issueNumber = dailyIssue.issueNumber,
                                )
                            }
                        },
                        onOpenLeaderboard = { screen = Screen.DailyLeaderboard },
                        onPlayPractice = { region ->
                            val allCards = repo.allCards(selectedMode)
                            val filtered = if (region.isNullOrBlank()) allCards else allCards.filter { it.continent.equals(region, ignoreCase = true) }
                            val practiceDeck = if (filtered.isNotEmpty()) filtered.shuffled().take(5) else repo.randomPracticeDeck(selectedMode, count = 5)
                            screen = Screen.Play(
                                deck = practiceDeck,
                                startIndex = 0,
                                initialResults = emptyList(),
                                isDaily = false,
                                issueNumber = null,
                                dateIso = todayIso,
                                title = if (region.isNullOrBlank()) "Practice" else "$region Practice",
                            )
                        },
                        onPlayThemedDeck = { pack ->
                            val deck = repo.themedDeck(selectedMode, pack, count = 5)
                            screen = Screen.Play(
                                deck = deck,
                                startIndex = 0,
                                initialResults = emptyList(),
                                isDaily = false,
                                issueNumber = null,
                                dateIso = todayIso,
                                title = "${pack.emoji} ${pack.title}",
                                isExpertMode = pack.isExpert,
                            )
                        },
                        onPlayChallenge = { code ->
                            val deck = repo.deckFromSeed(selectedMode, code, count = 5)
                            screen = Screen.Play(
                                deck = deck,
                                startIndex = 0,
                                initialResults = emptyList(),
                                isDaily = false,
                                issueNumber = null,
                                dateIso = todayIso,
                                title = "Challenge $code",
                            )
                        },
                        onPlayPassAndPlay = { screen = Screen.PassAndPlaySetup },
                        onPlaySpeedRun = {
                            val deck = repo.randomPracticeDeck(selectedMode, count = 10)
                            screen = Screen.Play(
                                deck = deck,
                                startIndex = 0,
                                initialResults = emptyList(),
                                isDaily = false,
                                issueNumber = null,
                                dateIso = todayIso,
                                title = "Speed Run ⚡",
                                isSpeedRun = true,
                            )
                        },
                        onPlayOnlineRoom = {
                            onlineError = null
                            screen = Screen.OnlineCreate
                        },
                        onJoinOnlineRoom = {
                            onlineError = null
                            screen = Screen.OnlineJoin
                        },
                        onOpenAlbum = { screen = Screen.Album },
                        onCloudBackup = {
                            if (currentUser == null || isCloudSyncBusy) return@HomeScreen
                            isCloudSyncBusy = true
                            scope.launch {
                                val res = cloudSyncRepo.backupToCloud(storage)
                                isCloudSyncBusy = false
                                res.onSuccess { count ->
                                    Toast.makeText(context, "Backed up $count stamps to Cloud ☁️", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.localizedMessage ?: "Cloud backup failed", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onCloudRestore = {
                            if (currentUser == null || isCloudSyncBusy) return@HomeScreen
                            isCloudSyncBusy = true
                            scope.launch {
                                val res = cloudSyncRepo.restoreFromCloud(storage)
                                isCloudSyncBusy = false
                                res.onSuccess { count ->
                                    reloadLocalState()
                                    Toast.makeText(context, "Restored $count stamps from Cloud ☁️", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.localizedMessage ?: "Cloud restore failed", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onSignOut = {
                            signOutFromGoogle(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = {
                                    Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                                },
                            )
                        },
                    )

                    is Screen.Play -> {
                        val pState = s.passAndPlayState
                        val roomCode = s.onlineRoomCode
                        var onlineRoomResults by remember(roomCode, s.deck) { mutableStateOf<List<CardGuessResult>>(emptyList()) }
                        PlayScreen(
                            deck = s.deck,
                            startIndex = s.startIndex,
                            initialResults = s.initialResults,
                            mode = selectedMode,
                            isDaily = s.isDaily,
                            issueNumber = s.issueNumber,
                            useMiles = useMiles,
                            wikiRepo = wikiRepo,
                            allCards = repo.allCards(selectedMode),
                            headerTitle = if (pState != null) "${pState.players[pState.playerIndex]}'s Turn" else s.title,
                            speedRunSeconds = if (s.isSpeedRun) speedRunTimeLeft else null,
                            isExpertMode = s.isExpertMode,
                            favorites = favoriteCardIds,
                            answeredTriviaIds = answeredTriviaIds,
                            onToggleFavorite = { id -> favoriteCardIds = HashSet(storage.toggleFavoriteCard(id)) },
                            onBonusTriviaCorrect = { cardId, pts ->
                                bonusTriviaPoints = storage.recordBonusTriviaCorrect(cardId, pts)
                                answeredTriviaIds = storage.getAnsweredTriviaCardIds()
                                Toast.makeText(context, "+$pts Passport Bonus Points! 🧠", Toast.LENGTH_SHORT).show()
                            },
                            onBack = { screen = Screen.Home },
                            onSwitchToCartoon = {
                                switchMode(PostcardMode.CARTOON)
                                val cartoonById = repo.allCards(PostcardMode.CARTOON).associateBy { it.id }
                                val remappedDeck = s.deck.mapNotNull { cartoonById[it.id] }
                                screen = s.copy(deck = if (remappedDeck.isNotEmpty()) remappedDeck else repo.allCards(PostcardMode.CARTOON).take(5))
                            },
                            onCardStamped = { result, allDone ->
                                if (roomCode != null) {
                                    val nextOnline = onlineRoomResults.filterNot { it.cardId == result.cardId } + result
                                    onlineRoomResults = nextOnline
                                    scope.launch {
                                        onlineRoomRepo.submitPlayerProgress(roomCode, nextOnline, finished = allDone)
                                    }
                                }
                                if (s.isDaily && s.issueNumber != null) {
                                    val existing = modeState.dailyHistory[s.dateIso]?.results ?: s.initialResults
                                    val updated = existing.filterNot { it.cardId == result.cardId } + result
                                    modeState = storage.saveDailyProgress(
                                        mode = selectedMode,
                                        dateIso = s.dateIso,
                                        issueNumber = s.issueNumber,
                                        results = updated,
                                        completed = allDone,
                                    )
                                    streakFreezes = storage.getStreakFreezes()
                                    WishYouWereWidgetProvider.refreshAll(context)
                                    if (allDone) {
                                        postDailyToLeaderboardIfSignedIn(updated, s.issueNumber, s.dateIso)
                                    }
                                } else {
                                    modeState = storage.recordPracticeStamp(selectedMode, result, s.dateIso)
                                }
                            },
                            onFinishDeck = { finalResults ->
                                if (roomCode != null) {
                                    scope.launch {
                                        onlineRoomRepo.submitPlayerProgress(roomCode, finalResults, finished = true)
                                    }
                                    screen = Screen.OnlineSummary(roomCode)
                                } else if (pState != null) {
                                    val playerScore = PlayerScore(
                                        playerName = pState.players[pState.playerIndex],
                                        totalScore = finalResults.sumOf { it.score },
                                        results = finalResults,
                                    )
                                    val updatedScores = pState.scores + playerScore
                                    val nextIndex = pState.playerIndex + 1
                                    if (nextIndex < pState.players.size) {
                                        screen = Screen.PassAndPlayHandoff(
                                            players = pState.players,
                                            playerIndex = nextIndex,
                                            scores = updatedScores,
                                            deck = s.deck,
                                        )
                                    } else {
                                        screen = Screen.PassAndPlaySummary(scores = updatedScores)
                                    }
                                } else {
                                    if (s.isDaily && s.issueNumber != null) {
                                        postDailyToLeaderboardIfSignedIn(finalResults, s.issueNumber, s.dateIso)
                                    }
                                    screen = Screen.Summary(
                                        deck = s.deck,
                                        results = finalResults,
                                        issueNumber = s.issueNumber,
                                        deckTitle = s.title,
                                        isExpertMode = s.isExpertMode,
                                    )
                                }
                            },
                        )
                    }

                    is Screen.Summary -> DailySummaryScreen(
                        issueNumber = s.issueNumber,
                        mode = selectedMode,
                        deck = s.deck,
                        results = s.results,
                        useMiles = useMiles,
                        deckTitle = s.deckTitle,
                        isExpertMode = s.isExpertMode,
                        onOpenLeaderboard = if (s.issueNumber != null) {
                            { screen = Screen.DailyLeaderboard }
                        } else {
                            null
                        },
                        onDone = { screen = Screen.Home },
                    )

                    is Screen.Onboarding -> OnboardingWalkthroughScreen(
                        onComplete = {
                            storage.setFirstRunDone(true)
                            screen = Screen.Home
                        },
                    )

                    is Screen.DailyLeaderboard -> {
                        val user = currentUser
                        if (user == null) {
                            CloudFeatureAuthScreen(
                                title = "Sign in for Daily Leaderboard",
                                subtitle = "Sign in with Google to see how your Daily Issue accuracy ranks against explorers worldwide.",
                                onBack = { screen = Screen.Home },
                                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                            )
                        } else {
                            key(user.uid) {
                                val canPost = dailyProgress?.completed == true && dailyProgress.results.isNotEmpty()
                                DailyLeaderboardScreen(
                                    dateIso = todayIso,
                                    issueNumber = dailyIssue.issueNumber,
                                    selectedMode = selectedMode,
                                    currentUid = user.uid,
                                    useMiles = useMiles,
                                    canPostMyScore = canPost,
                                    leaderboardRepo = leaderboardRepo,
                                    onSelectMode = { switchMode(it) },
                                    onPostMyScore = {
                                        val resList = dailyProgress?.results ?: return@DailyLeaderboardScreen
                                        postDailyToLeaderboardIfSignedIn(resList, dailyIssue.issueNumber, todayIso)
                                        Toast.makeText(context, "Posting today's score...", Toast.LENGTH_SHORT).show()
                                    },
                                    onBack = { screen = Screen.Home },
                                )
                            }
                        }
                    }

                    is Screen.Album -> AlbumScreen(
                        selectedMode = selectedMode,
                        cards = repo.allCards(selectedMode),
                        records = modeState.album,
                        useMiles = useMiles,
                        wikiRepo = wikiRepo,
                        achievements = storage.computeAchievements(selectedMode, repo.allCards(selectedMode)),
                        favorites = favoriteCardIds,
                        onToggleFavorite = { id -> favoriteCardIds = storage.toggleFavoriteCard(id) },
                        onSelectMode = { switchMode(it) },
                        onPlayPractice = { region ->
                            val allCards = repo.allCards(selectedMode)
                            val filtered = if (region.isNullOrBlank()) allCards else allCards.filter { it.continent.equals(region, ignoreCase = true) }
                            val practiceDeck = if (filtered.isNotEmpty()) filtered.shuffled().take(5) else repo.randomPracticeDeck(selectedMode, count = 5)
                            screen = Screen.Play(
                                deck = practiceDeck,
                                startIndex = 0,
                                initialResults = emptyList(),
                                isDaily = false,
                                issueNumber = null,
                                dateIso = todayIso,
                                title = if (region.isNullOrBlank()) "Practice" else "$region Practice",
                            )
                        },
                        onBack = { screen = Screen.Home },
                    )

                    is Screen.PassAndPlaySetup -> PassAndPlaySetupScreen(
                        onStartGame = { players ->
                            val sharedDeck = repo.randomPracticeDeck(selectedMode, count = 5)
                            screen = Screen.PassAndPlayHandoff(
                                players = players,
                                playerIndex = 0,
                                scores = emptyList(),
                                deck = sharedDeck,
                            )
                        },
                        onBack = { screen = Screen.Home },
                    )

                    is Screen.PassAndPlayHandoff -> PassAndPlayHandoffScreen(
                        playerName = s.players[s.playerIndex],
                        playerIndex = s.playerIndex,
                        totalPlayers = s.players.size,
                        onReady = {
                            screen = Screen.Play(
                                deck = s.deck,
                                startIndex = 0,
                                initialResults = emptyList(),
                                isDaily = false,
                                issueNumber = null,
                                dateIso = todayIso,
                                passAndPlayState = PassAndPlayState(
                                    players = s.players,
                                    playerIndex = s.playerIndex,
                                    scores = s.scores,
                                ),
                            )
                        },
                    )

                    is Screen.PassAndPlaySummary -> PassAndPlaySummaryScreen(
                        scores = s.scores,
                        useMiles = useMiles,
                        onPlayAgain = { screen = Screen.PassAndPlaySetup },
                        onHome = { screen = Screen.Home },
                    )

                    is Screen.OnlineCreate -> {
                        val user = currentUser
                        if (user == null) {
                            CloudFeatureAuthScreen(
                                title = "Sign in for Live Online Rooms",
                                subtitle = "Sign in with Google to host or join live multiplayer postcard rooms with friends.",
                                onBack = { screen = Screen.Home },
                                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                            )
                        } else {
                            key(user.uid) {
                                CreateRoomScreen(
                                    selectedMode = selectedMode,
                                    defaultName = storage.getTravelerName().ifBlank { user.displayName ?: "Host" },
                                    isBusy = onlineBusy,
                                    errorMsg = onlineError,
                                    onSelectMode = { switchMode(it) },
                                    onCreateRoom = { hostName ->
                                        onlineBusy = true
                                        onlineError = null
                                        scope.launch {
                                            val res = onlineRoomRepo.createRoom(hostName, selectedMode)
                                            onlineBusy = false
                                            res.onSuccess { room ->
                                                screen = Screen.OnlineLobby(room.roomCode)
                                            }.onFailure { err ->
                                                onlineError = err.localizedMessage ?: "Could not create room."
                                            }
                                        }
                                    },
                                    onSwitchToJoin = {
                                        onlineError = null
                                        screen = Screen.OnlineJoin
                                    },
                                    onBack = {
                                        onlineError = null
                                        screen = Screen.Home
                                    },
                                )
                            }
                        }
                    }

                    is Screen.OnlineJoin -> {
                        val user = currentUser
                        if (user == null) {
                            CloudFeatureAuthScreen(
                                title = "Sign in to Join a Room",
                                subtitle = "Sign in with Google to join your friend's live PIN room and race in real time.",
                                onBack = { screen = Screen.Home },
                                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                            )
                        } else {
                            key(user.uid) {
                                JoinRoomScreen(
                                    defaultName = storage.getTravelerName().ifBlank { user.displayName ?: "Explorer" },
                                    isBusy = onlineBusy,
                                    errorMsg = onlineError,
                                    onJoinRoom = { pin, name ->
                                        onlineBusy = true
                                        onlineError = null
                                        scope.launch {
                                            val res = onlineRoomRepo.joinRoom(pin, name)
                                            onlineBusy = false
                                            res.onSuccess { room ->
                                                screen = Screen.OnlineLobby(room.roomCode)
                                            }.onFailure { err ->
                                                onlineError = err.localizedMessage ?: "Could not join room."
                                            }
                                        }
                                    },
                                    onSwitchToCreate = {
                                        onlineError = null
                                        screen = Screen.OnlineCreate
                                    },
                                    onBack = {
                                        onlineError = null
                                        screen = Screen.Home
                                    },
                                )
                            }
                        }
                    }

                    is Screen.OnlineLobby -> {
                        val user = currentUser
                        if (user == null) {
                            CloudFeatureAuthScreen(
                                title = "Sign in to View Lobby",
                                subtitle = "Sign in with Google to connect to live room ${s.roomCode}.",
                                onBack = { screen = Screen.Home },
                                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                            )
                        } else {
                            key(user.uid, s.roomCode) {
                                var roomState by remember { mutableStateOf<OnlineRoom?>(null) }
                                var lobbyError by remember { mutableStateOf<String?>(null) }

                                LaunchedEffect(s.roomCode, user.uid) {
                                    onlineRoomRepo.observeRoom(s.roomCode).collect { res ->
                                        res.onSuccess { room ->
                                            roomState = room
                                            lobbyError = if (room == null) "Room ${s.roomCode} no longer exists." else null
                                        }.onFailure { err ->
                                            lobbyError = err.localizedMessage ?: "Connection lost."
                                        }
                                    }
                                }

                                LaunchedEffect(roomState?.status) {
                                    val room = roomState
                                    if (room != null && room.status == RoomStatus.PLAYING) {
                                        val roomMode = PostcardMode.fromKey(room.modeKey)
                                        if (roomMode != selectedMode) {
                                            switchMode(roomMode)
                                        }
                                        val deck = repo.deckFromSeed(roomMode, room.seedCode, count = 5)
                                        screen = Screen.Play(
                                            deck = deck,
                                            startIndex = 0,
                                            initialResults = emptyList(),
                                            isDaily = false,
                                            issueNumber = null,
                                            dateIso = todayIso,
                                            title = "Online Room ${room.roomCode}",
                                            onlineRoomCode = room.roomCode,
                                        )
                                    }
                                }

                                val activeRoom = roomState
                                if (activeRoom != null) {
                                    RoomLobbyScreen(
                                        room = activeRoom,
                                        myPlayerId = user.uid,
                                        isBusy = onlineBusy,
                                        errorMsg = lobbyError ?: onlineError,
                                        onToggleReady = {
                                            onlineBusy = true
                                            scope.launch {
                                                val res = onlineRoomRepo.toggleReady(activeRoom.roomCode, activeRoom)
                                                onlineBusy = false
                                                res.onFailure { onlineError = it.localizedMessage }
                                            }
                                        },
                                        onStartGame = {
                                            onlineBusy = true
                                            scope.launch {
                                                val res = onlineRoomRepo.startGame(activeRoom.roomCode)
                                                onlineBusy = false
                                                res.onFailure { onlineError = it.localizedMessage }
                                            }
                                        },
                                        onBack = { screen = Screen.Home },
                                    )
                                } else {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        if (lobbyError != null) {
                                            Text(lobbyError!!, color = MaterialTheme.colorScheme.error)
                                        } else {
                                            CircularProgressIndicator()
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is Screen.OnlineSummary -> {
                        val user = currentUser
                        if (user == null) {
                            CloudFeatureAuthScreen(
                                title = "Sign in to View Scoreboard",
                                subtitle = "Sign in with Google to view live results for room ${s.roomCode}.",
                                onBack = { screen = Screen.Home },
                                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                            )
                        } else {
                            key(user.uid, s.roomCode) {
                                var roomState by remember { mutableStateOf<OnlineRoom?>(null) }
                                var summaryError by remember { mutableStateOf<String?>(null) }

                                LaunchedEffect(s.roomCode, user.uid) {
                                    onlineRoomRepo.observeRoom(s.roomCode).collect { res ->
                                        res.onSuccess { roomState = it }
                                            .onFailure { summaryError = it.localizedMessage }
                                    }
                                }

                                val activeRoom = roomState
                                if (activeRoom != null) {
                                    OnlineRoomSummaryScreen(
                                        room = activeRoom,
                                        myPlayerId = user.uid,
                                        useMiles = useMiles,
                                        onDone = { screen = Screen.Home },
                                    )
                                } else {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        if (summaryError != null) {
                                            Text(summaryError!!, color = MaterialTheme.colorScheme.error)
                                        } else {
                                            CircularProgressIndicator()
                                        }
                                    }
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
private fun CloudFeatureAuthScreen(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.onBackground)
            }
            Text("Cloud Account", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
        }
        Spacer(modifier = Modifier.height(28.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CloudSignInGateCard(
                title = title,
                subtitle = subtitle,
                onAuthSuccess = onAuthSuccess,
            )
        }
    }
}
