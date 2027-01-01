package com.xx.wishyouwere.data

import android.content.Context
import com.xx.wishyouwere.ui.theme.AppThemeStyle
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class PassportRank(
    val title: String,
    val iconEmoji: String,
    val minPoints: Int,
    val maxPoints: Int,
)

class GameStorage(context: Context) {
    private val prefs = context.getSharedPreferences("wish_you_were_prefs_v2", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun getSelectedMode(): PostcardMode =
        PostcardMode.fromKey(prefs.getString("selected_mode", PostcardMode.CARTOON.key))

    fun setSelectedMode(mode: PostcardMode) {
        prefs.edit().putString("selected_mode", mode.key).apply()
    }

    fun getPopularityFilter(): PopularityFilter =
        PopularityFilter.fromKey(prefs.getString("popularity_filter", PopularityFilter.BALANCED.key))

    fun setPopularityFilter(filter: PopularityFilter) {
        prefs.edit().putString("popularity_filter", filter.key).apply()
    }

    fun getUseMiles(): Boolean = prefs.getBoolean("use_miles", false)

    fun setUseMiles(useMiles: Boolean) {
        prefs.edit().putBoolean("use_miles", useMiles).apply()
    }

    fun getSoundEnabled(): Boolean = prefs.getBoolean("sound_enabled", true)

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("sound_enabled", enabled).apply()
    }

    fun getDailyReminderEnabled(): Boolean = prefs.getBoolean("daily_reminder_enabled", false)

    fun setDailyReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("daily_reminder_enabled", enabled).apply()
    }

    fun getStreakFreezes(): Int = prefs.getInt("streak_freezes", 1).coerceIn(0, MAX_STREAK_FREEZES)

    fun setStreakFreezes(count: Int) {
        prefs.edit().putInt("streak_freezes", count.coerceIn(0, MAX_STREAK_FREEZES)).apply()
    }

    fun getBonusTriviaPoints(): Int = prefs.getInt("bonus_trivia_points", 0).coerceAtLeast(0)

    fun setBonusTriviaPoints(points: Int) {
        prefs.edit().putInt("bonus_trivia_points", points.coerceAtLeast(0)).apply()
    }

    fun getAnsweredTriviaCardIds(): Set<String> =
        HashSet(prefs.getStringSet("answered_trivia_card_ids", emptySet()) ?: emptySet())

    fun recordBonusTriviaCorrect(cardId: String, points: Int = BONUS_TRIVIA_REWARD): Int {
        val answered = getAnsweredTriviaCardIds().toMutableSet()
        val newlyAwarded = answered.add(cardId)
        val total = if (newlyAwarded) getBonusTriviaPoints() + points else getBonusTriviaPoints()
        prefs.edit()
            .putInt("bonus_trivia_points", total)
            .putStringSet("answered_trivia_card_ids", HashSet(answered))
            .apply()
        return total
    }

    fun addBonusPassportPoints(points: Int): Int {
        val total = (getBonusTriviaPoints() + points.coerceAtLeast(0)).coerceAtLeast(0)
        prefs.edit().putInt("bonus_trivia_points", total).apply()
        return total
    }

    fun getExactPinCount(): Int = prefs.getInt("exact_pin_count", 0).coerceAtLeast(0)

    fun recordExactPinBonus(points: Int = com.xx.wishyouwere.game.Scoring.PERFECT_PIN_PASSPORT_BONUS): Int {
        val nextCount = getExactPinCount() + 1
        val total = (getBonusTriviaPoints() + points.coerceAtLeast(0)).coerceAtLeast(0)
        prefs.edit()
            .putInt("exact_pin_count", nextCount)
            .putInt("bonus_trivia_points", total)
            .apply()
        return total
    }

    fun recordHotStreakBonus(points: Int = com.xx.wishyouwere.game.Scoring.HOT_STREAK_PASSPORT_BONUS): Int {
        return addBonusPassportPoints(points)
    }

    fun getFavoriteCardIds(): Set<String> {
        return HashSet(prefs.getStringSet("favorite_card_ids", emptySet()) ?: emptySet())
    }

    fun setFavoriteCardIds(ids: Set<String>) {
        prefs.edit().putStringSet("favorite_card_ids", HashSet(ids)).apply()
    }

    fun toggleFavoriteCard(cardId: String): Set<String> {
        val current = getFavoriteCardIds().toMutableSet()
        if (current.contains(cardId)) {
            current.remove(cardId)
        } else {
            current.add(cardId)
        }
        val newSet = HashSet(current)
        prefs.edit().putStringSet("favorite_card_ids", newSet).apply()
        return newSet
    }

    fun isFirstRunDone(): Boolean = prefs.getBoolean("first_run_done", false)

    fun setFirstRunDone(done: Boolean = true) {
        prefs.edit().putBoolean("first_run_done", done).apply()
    }

    fun getAdsEnabled(): Boolean = prefs.getBoolean("ads_enabled", true)

    fun setAdsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("ads_enabled", enabled).apply()
    }

    fun getThemeStyle(): AppThemeStyle =
        AppThemeStyle.fromKey(prefs.getString("app_theme_style", AppThemeStyle.PARCHMENT.key))

    fun setThemeStyle(style: AppThemeStyle) {
        prefs.edit().putString("app_theme_style", style.key).apply()
    }

    fun getTravelerName(): String = prefs.getString("traveler_name", "Global Explorer") ?: "Global Explorer"

    fun setTravelerName(name: String) {
        prefs.edit().putString("traveler_name", name.trim().ifBlank { "Global Explorer" }.take(40)).apply()
    }

    fun getPassportNumber(): String {
        var num = prefs.getString("passport_number", null)
        if (num == null) {
            val randomDigits = (1000..9999).random()
            num = "WYW-8492-$randomDigits"
            prefs.edit().putString("passport_number", num).apply()
        }
        return num
    }

    fun setPassportNumber(passportNumber: String) {
        if (passportNumber.isNotBlank()) {
            prefs.edit().putString("passport_number", passportNumber.trim().take(32)).apply()
        }
    }

    fun getInstallationSeed(): Long {
        if (prefs.contains("installation_daily_seed")) {
            return prefs.getLong("installation_daily_seed", 0L)
        }
        val seed = java.security.SecureRandom().nextLong()
        prefs.edit().putLong("installation_daily_seed", seed).apply()
        return seed
    }

    fun getPassportRank(cumulativeScore: Int): PassportRank {
        return when {
            cumulativeScore >= 40000 -> PassportRank("Master Navigator", "🧭", 40000, 100000)
            cumulativeScore >= 20000 -> PassportRank("Cartographer", "🗺️", 20000, 40000)
            cumulativeScore >= 10000 -> PassportRank("Globetrotter", "✈️", 10000, 20000)
            cumulativeScore >= 5000 -> PassportRank("Wayfinder", "📍", 5000, 10000)
            cumulativeScore >= 2000 -> PassportRank("Wanderer", "🎒", 2000, 5000)
            else -> PassportRank("Novice Explorer", "🌱", 0, 2000)
        }
    }

    fun loadModeState(mode: PostcardMode): PersistedModeState {
        val raw = prefs.getString("mode_state_${mode.key}", null) ?: return PersistedModeState()
        return runCatching {
            json.decodeFromString(PersistedModeState.serializer(), raw)
        }.getOrDefault(PersistedModeState())
    }

    fun saveModeState(mode: PostcardMode, state: PersistedModeState) {
        val encoded = json.encodeToString(PersistedModeState.serializer(), state)
        prefs.edit().putString("mode_state_${mode.key}", encoded).apply()
    }

    fun getDailyProgress(mode: PostcardMode, dateIso: String): DailyIssueProgress? {
        return loadModeState(mode).dailyHistory[dateIso]
    }

    fun saveDailyProgress(
        mode: PostcardMode,
        dateIso: String,
        issueNumber: Int,
        results: List<CardGuessResult>,
        completed: Boolean,
        isArchiveReplay: Boolean = false,
    ): PersistedModeState {
        val current = loadModeState(mode)
        val updatedAlbum = current.album.toMutableMap()
        results.forEach { res ->
            val prev = updatedAlbum[res.cardId]
            if (prev == null || res.score >= prev.bestScore || res.distanceKm < prev.bestDistanceKm) {
                updatedAlbum[res.cardId] = AlbumRecord(
                    cardId = res.cardId,
                    modeKey = mode.key,
                    bestScore = maxOf(res.score, prev?.bestScore ?: 0),
                    bestDistanceKm = if (prev == null) res.distanceKm else minOf(res.distanceKm, prev.bestDistanceKm),
                    lastPlayedDate = dateIso,
                )
            }
        }

        val updatedHistory = current.dailyHistory.toMutableMap()
        updatedHistory[dateIso] = DailyIssueProgress(
            dateIso = dateIso,
            modeKey = mode.key,
            issueNumber = issueNumber,
            results = results,
            completed = completed,
        )

        val streakOutcome = resolveStreakUpdate(
            currentStreak = current.streakCount,
            lastCompletedDate = current.lastCompletedDate,
            dateIso = dateIso,
            completed = completed,
            isArchiveReplay = isArchiveReplay,
            availableFreezes = getStreakFreezes(),
        )
        if (streakOutcome.nextFreezes != getStreakFreezes()) {
            setStreakFreezes(streakOutcome.nextFreezes)
        }

        val next = PersistedModeState(
            streakCount = streakOutcome.nextStreak,
            lastCompletedDate = streakOutcome.nextLastCompletedDate,
            album = updatedAlbum,
            dailyHistory = updatedHistory,
        )
        saveModeState(mode, next)
        return next
    }

    fun recordPracticeStamp(mode: PostcardMode, result: CardGuessResult, dateIso: String): PersistedModeState {
        val current = loadModeState(mode)
        val updatedAlbum = current.album.toMutableMap()
        val prev = updatedAlbum[result.cardId]
        updatedAlbum[result.cardId] = AlbumRecord(
            cardId = result.cardId,
            modeKey = mode.key,
            bestScore = maxOf(result.score, prev?.bestScore ?: 0),
            bestDistanceKm = if (prev == null) result.distanceKm else minOf(result.distanceKm, prev.bestDistanceKm),
            lastPlayedDate = dateIso,
        )
        val next = current.copy(album = updatedAlbum)
        saveModeState(mode, next)
        return next
    }

    fun mergeCloudRecords(
        mode: PostcardMode,
        cloudRecords: List<AlbumRecord>,
        cloudStreak: Int,
        cloudLastDate: String?,
    ): PersistedModeState {
        val current = loadModeState(mode)
        val mergedAlbum = current.album.toMutableMap()
        cloudRecords.forEach { incoming ->
            val prev = mergedAlbum[incoming.cardId]
            mergedAlbum[incoming.cardId] = if (prev == null) {
                incoming
            } else {
                AlbumRecord(
                    cardId = incoming.cardId,
                    modeKey = mode.key,
                    bestScore = maxOf(prev.bestScore, incoming.bestScore),
                    bestDistanceKm = minOf(prev.bestDistanceKm, incoming.bestDistanceKm),
                    lastPlayedDate = maxOf(prev.lastPlayedDate, incoming.lastPlayedDate),
                )
            }
        }
        val mergedStreak = maxOf(current.streakCount, cloudStreak)
        val mergedLastDate = listOfNotNull(current.lastCompletedDate, cloudLastDate).maxOrNull()
        val next = current.copy(
            streakCount = mergedStreak,
            lastCompletedDate = mergedLastDate,
            album = mergedAlbum,
        )
        saveModeState(mode, next)
        return next
    }

    fun computeAchievements(mode: PostcardMode, allCards: List<PostcardEntry>): List<Achievement> {
        val state = loadModeState(mode)
        val album = state.album
        val totalUnlocked = album.size
        val bestScore = album.values.maxOfOrNull { it.bestScore } ?: 0

        val cardMap = allCards.associateBy { it.id }
        val unlockedContinents = album.keys.mapNotNull { cardMap[it]?.continent }.toSet()

        return listOf(
            Achievement(
                id = "first_stamp",
                title = "First Stamp",
                description = "Collect your very first postcard",
                iconEmoji = "📬",
                isUnlocked = totalUnlocked >= 1,
            ),
            Achievement(
                id = "bullseye",
                title = "Bullseye",
                description = "Score 960+ points on a single card",
                iconEmoji = "🎯",
                isUnlocked = bestScore >= 960,
            ),
            Achievement(
                id = "continent_explorer",
                title = "Continent Explorer",
                description = "Collect postcards from 3 different continents",
                iconEmoji = "🌍",
                isUnlocked = unlockedContinents.size >= 3,
            ),
            Achievement(
                id = "globe_master",
                title = "Globe Master",
                description = "Unlock 20 total postcards in your album",
                iconEmoji = "🏆",
                isUnlocked = totalUnlocked >= 20,
            ),
            Achievement(
                id = "streak_3",
                title = "Regular Collector",
                description = "Maintain a 3-day daily streak",
                iconEmoji = "🔥",
                isUnlocked = state.streakCount >= 3,
            ),
            Achievement(
                id = "trivia_scholar",
                title = "Postcard Scholar",
                description = "Earn 300+ Bonus Trivia Passport Points",
                iconEmoji = "🧠",
                isUnlocked = getBonusTriviaPoints() >= 300,
            ),
            Achievement(
                id = "exact_pin_legend",
                title = "Pinpoint Legend",
                description = "Land a perfect 1000/1000 exact pin",
                iconEmoji = "💎",
                isUnlocked = getExactPinCount() >= 1 || bestScore >= com.xx.wishyouwere.game.Scoring.MAX_CARD_SCORE,
            ),
            Achievement(
                id = "survival_40_champion",
                title = "40-Card Survival Champion",
                description = "Conquer all 40 postcards in Survival mode",
                iconEmoji = "👑",
                isUnlocked = getSurvivalCompletions() >= 1 ||
                    getSurvivalBestCards() >= com.xx.wishyouwere.game.SurvivalRules.SURVIVAL_DECK_SIZE,
            ),
        )
    }

    // --- Endless Survival Records ---
    fun getSurvivalBestCards(): Int = prefs.getInt("survival_best_cards", 0).coerceAtLeast(0)
    fun getSurvivalBestScore(): Int = prefs.getInt("survival_best_score", 0).coerceAtLeast(0)
    fun getSurvivalCompletions(): Int = prefs.getInt("survival_completions", 0).coerceAtLeast(0)

    fun recordSurvivalRun(cardsStamped: Int, totalScore: Int): Boolean {
        val prevCards = getSurvivalBestCards()
        val prevScore = getSurvivalBestScore()
        val isNewRecord = cardsStamped > prevCards || (cardsStamped == prevCards && totalScore > prevScore)
        if (isNewRecord) {
            prefs.edit()
                .putInt("survival_best_cards", maxOf(prevCards, cardsStamped))
                .putInt("survival_best_score", maxOf(prevScore, totalScore))
                .apply()
        }
        return isNewRecord
    }

    fun recordSurvivalCompletion(): Pair<Int, Int> {
        val nextCompletions = getSurvivalCompletions() + 1
        val nextBonusPoints = getBonusTriviaPoints() + com.xx.wishyouwere.game.SurvivalRules.SURVIVAL_COMPLETE_BONUS_POINTS
        val nextFreezes = (getStreakFreezes() + com.xx.wishyouwere.game.SurvivalRules.SURVIVAL_COMPLETE_FREEZE_REWARD)
            .coerceIn(0, MAX_STREAK_FREEZES)
        prefs.edit()
            .putInt("survival_completions", nextCompletions)
            .putInt("bonus_trivia_points", nextBonusPoints)
            .putInt("streak_freezes", nextFreezes)
            .apply()
        return nextBonusPoints to nextFreezes
    }

    fun loadSavedSurvivalSession(mode: PostcardMode): com.xx.wishyouwere.game.SavedSurvivalSession? {
        val raw = prefs.getString("saved_survival_session_${mode.key}", null) ?: return null
        return runCatching {
            json.decodeFromString(com.xx.wishyouwere.game.SavedSurvivalSession.serializer(), raw)
        }.getOrNull()?.takeIf { it.deckIds.isNotEmpty() && it.remainingFuelKm > 0.0 && it.results.size < it.deckIds.size }
    }

    fun saveSurvivalSession(mode: PostcardMode, session: com.xx.wishyouwere.game.SavedSurvivalSession) {
        val encoded = json.encodeToString(com.xx.wishyouwere.game.SavedSurvivalSession.serializer(), session)
        prefs.edit().putString("saved_survival_session_${mode.key}", encoded).apply()
    }

    fun clearSurvivalSession(mode: PostcardMode) {
        prefs.edit().remove("saved_survival_session_${mode.key}").apply()
    }

    // --- Weekly Global Tournament ---
    fun getWeeklyBestScore(weekKey: String, mode: PostcardMode): Int =
        prefs.getInt("weekly_best_${weekKey}_${mode.key}", 0).coerceAtLeast(0)

    fun recordWeeklyScore(weekKey: String, mode: PostcardMode, score: Int): Int {
        val best = maxOf(getWeeklyBestScore(weekKey, mode), score)
        prefs.edit().putInt("weekly_best_${weekKey}_${mode.key}", best).apply()
        return best
    }

    // --- Milestone & In-App Review Prompt Tracking ---
    fun getShownMilestoneIds(): Set<String> =
        HashSet(prefs.getStringSet("shown_milestone_ids", emptySet()) ?: emptySet())

    fun markMilestoneShown(id: String) {
        val next = getShownMilestoneIds().toMutableSet().apply { add(id) }
        prefs.edit().putStringSet("shown_milestone_ids", HashSet(next)).apply()
    }

    /**
     * Checks whether the player just crossed a feel-good milestone worth celebrating
     * (and optionally inviting them to rate on Google Play).
     */
    fun checkPendingMilestone(mode: PostcardMode): Pair<String, String>? {
        val shown = getShownMilestoneIds()
        val state = loadModeState(mode)
        val candidates = listOf(
            "first_bullseye" to (state.album.values.any { it.bestScore >= 960 } to "Dead-On Postmark! You nailed a destination within 25 km."),
            "streak_3" to ((state.streakCount >= 3) to "3-Day Explorer Streak! You're on a roll across the atlas."),
            "stamps_10" to ((state.album.size >= 10) to "10 Postcards Stamped! Your Passport is filling fast."),
            "stamps_25" to ((state.album.size >= 25) to "25 Destinations Collected! True Cartographer status."),
        )
        for ((id, pair) in candidates) {
            if (pair.first && !shown.contains(id)) {
                return id to pair.second
            }
        }
        return null
    }

    // --- Rich Passport Insights: Last 14 Daily Scores / Avg Accuracy ---
    fun recentDailyAccuracyPoints(mode: PostcardMode, limit: Int = 14): List<Pair<String, Int>> {
        val history = loadModeState(mode).dailyHistory
        return history.values
            .filter { it.results.isNotEmpty() }
            .sortedBy { it.dateIso }
            .takeLast(limit)
            .map { day ->
                val avgPct = (day.results.map { it.score }.average() / 10.0).toInt().coerceIn(0, 100)
                day.dateIso.takeLast(5) to avgPct
            }
    }

    // --- Custom Postcards ("Send Your Own WishYouWere") ---
    fun loadCustomPostcards(): List<com.xx.wishyouwere.game.CustomPostcardItem> {
        val raw = prefs.getString("custom_postcards_json", null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(
                kotlinx.serialization.builtins.ListSerializer(com.xx.wishyouwere.game.CustomPostcardItem.serializer()),
                raw,
            )
        }.getOrDefault(emptyList())
    }

    fun saveCustomPostcard(item: com.xx.wishyouwere.game.CustomPostcardItem): List<com.xx.wishyouwere.game.CustomPostcardItem> {
        val next = (listOf(item) + loadCustomPostcards().filterNot { it.id == item.id }).take(30)
        val encoded = json.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(com.xx.wishyouwere.game.CustomPostcardItem.serializer()),
            next,
        )
        prefs.edit().putString("custom_postcards_json", encoded).apply()
        return next
    }

    fun deleteCustomPostcard(id: String): List<com.xx.wishyouwere.game.CustomPostcardItem> {
        val next = loadCustomPostcards().filterNot { it.id == id }
        val encoded = json.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(com.xx.wishyouwere.game.CustomPostcardItem.serializer()),
            next,
        )
        prefs.edit().putString("custom_postcards_json", encoded).apply()
        return next
    }

    // --- Journey Expedition Campaign Tracking ---
    fun loadJourneyBestScores(): Map<String, Int> {
        val raw = prefs.getString("journey_best_scores_json", null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString(
                kotlinx.serialization.builtins.MapSerializer(
                    String.serializer(),
                    Int.serializer(),
                ),
                raw,
            )
        }.getOrDefault(emptyMap())
    }

    fun recordJourneyCompletion(expeditionId: String, totalScore: Int): Map<String, Int> {
        val current = loadJourneyBestScores().toMutableMap()
        val prev = current[expeditionId] ?: 0
        current[expeditionId] = maxOf(prev, totalScore.coerceAtLeast(1))
        val encoded = json.encodeToString(
            kotlinx.serialization.builtins.MapSerializer(
                String.serializer(),
                Int.serializer(),
            ),
            current,
        )
        prefs.edit().putString("journey_best_scores_json", encoded).apply()
        return current
    }

    // --- Weekly Explorer Missions ---
    fun loadExplorerMissionState(weekKey: String): com.xx.wishyouwere.game.ExplorerMissionState {
        val raw = prefs.getString("explorer_missions_$weekKey", null)
            ?: return com.xx.wishyouwere.game.ExplorerMissionState(weekKey = weekKey)
        return runCatching {
            json.decodeFromString(com.xx.wishyouwere.game.ExplorerMissionState.serializer(), raw)
        }.getOrDefault(com.xx.wishyouwere.game.ExplorerMissionState(weekKey = weekKey))
    }

    fun saveExplorerMissionState(state: com.xx.wishyouwere.game.ExplorerMissionState) {
        val encoded = json.encodeToString(com.xx.wishyouwere.game.ExplorerMissionState.serializer(), state)
        prefs.edit().putString("explorer_missions_${state.weekKey}", encoded).apply()
    }

    fun claimExplorerMission(
        weekKey: String,
        mission: com.xx.wishyouwere.game.ExplorerMissionType,
    ): Triple<com.xx.wishyouwere.game.ExplorerMissionState, Int, Int> {
        val current = loadExplorerMissionState(weekKey)
        val prog = current.progressById[mission.id] ?: 0
        if (prog < mission.target || current.claimedIds.contains(mission.id)) {
            return Triple(current, getBonusTriviaPoints(), getStreakFreezes())
        }
        val updatedState = current.copy(claimedIds = current.claimedIds + mission.id)
        saveExplorerMissionState(updatedState)
        val nextPts = getBonusTriviaPoints() + mission.rewardPoints
        val nextFreezes = (getStreakFreezes() + mission.rewardFreezes).coerceAtMost(MAX_STREAK_FREEZES)
        prefs.edit()
            .putInt("bonus_trivia_points", nextPts)
            .putInt("streak_freezes", nextFreezes)
            .apply()
        return Triple(updatedState, nextPts, nextFreezes)
    }

    data class StreakUpdateResult(
        val nextStreak: Int,
        val nextLastCompletedDate: String?,
        val nextFreezes: Int,
    )

    companion object {
        const val MAX_STREAK_FREEZES = 5
        const val BONUS_TRIVIA_REWARD = 100

        /**
         * Pure streak transition logic. Archive replays never modify today's streak,
         * lastCompletedDate, or streak freeze balance.
         */
        fun resolveStreakUpdate(
            currentStreak: Int,
            lastCompletedDate: String?,
            dateIso: String,
            completed: Boolean,
            isArchiveReplay: Boolean,
            availableFreezes: Int,
        ): StreakUpdateResult {
            if (!completed || isArchiveReplay || lastCompletedDate == dateIso) {
                return StreakUpdateResult(currentStreak, lastCompletedDate, availableFreezes)
            }
            var freezes = availableFreezes.coerceIn(0, MAX_STREAK_FREEZES)
            val today = runCatching { LocalDate.parse(dateIso) }.getOrNull()
            val prevDate = lastCompletedDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val gapDays = if (today != null && prevDate != null) ChronoUnit.DAYS.between(prevDate, today) else -1L
            val nextStreak = when {
                gapDays == 1L -> currentStreak + 1
                gapDays == 2L && currentStreak > 0 && freezes > 0 -> {
                    freezes -= 1
                    currentStreak + 1
                }
                else -> 1
            }
            if (nextStreak > 0 && nextStreak % 5 == 0 && freezes < MAX_STREAK_FREEZES) {
                freezes += 1
            }
            return StreakUpdateResult(
                nextStreak = nextStreak,
                nextLastCompletedDate = dateIso,
                nextFreezes = freezes,
            )
        }
    }
}
