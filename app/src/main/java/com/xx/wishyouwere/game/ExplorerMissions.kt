package com.xx.wishyouwere.game

import com.xx.wishyouwere.data.PostcardEntry
import com.xx.wishyouwere.data.PostcardRepository
import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.random.Random

enum class ExplorerMissionType(
    val id: String,
    val emoji: String,
    val title: String,
    val target: Int,
    val rewardPoints: Int,
    val rewardFreezes: Int = 0,
    val regionFilter: String? = null,
) {
    STAMP_8(
        id = "stamp_8",
        emoji = "📮",
        title = "Stamp 8 postcards anywhere",
        target = 8,
        rewardPoints = 150,
    ),
    HIGH_ACCURACY_5(
        id = "high_accuracy_5",
        emoji = "🎯",
        title = "Score 850+ on 5 postcards",
        target = 5,
        rewardPoints = 200,
    ),
    EXACT_PINS_2(
        id = "exact_pins_2",
        emoji = "💎",
        title = "Land 2 Exact 1000/1000 Pins",
        target = 2,
        rewardPoints = 250,
        rewardFreezes = 1,
    ),
    HOT_STREAK_1(
        id = "hot_streak_1",
        emoji = "🔥",
        title = "Hit a 3× First-Class Streak",
        target = 1,
        rewardPoints = 200,
        rewardFreezes = 1,
    ),
    VISIT_EUROPE_3(
        id = "visit_europe_3",
        emoji = "🏛️",
        title = "Stamp 3 cards in Europe",
        target = 3,
        rewardPoints = 150,
        regionFilter = "Europe",
    ),
    VISIT_ASIA_3(
        id = "visit_asia_3",
        emoji = "🏯",
        title = "Stamp 3 cards in Asia",
        target = 3,
        rewardPoints = 150,
        regionFilter = "Asia",
    ),
    VISIT_AMERICAS_3(
        id = "visit_americas_3",
        emoji = "🗽",
        title = "Stamp 3 cards in the Americas",
        target = 3,
        rewardPoints = 150,
        regionFilter = "Americas",
    ),
    VISIT_AFRICA_OCEANIA_2(
        id = "visit_africa_oceania_2",
        emoji = "🌍",
        title = "Stamp 2 cards in Africa or Oceania",
        target = 2,
        rewardPoints = 175,
        regionFilter = "AfricaOceania",
    ),
}

@Serializable
data class ExplorerMissionState(
    val weekKey: String,
    val progressById: Map<String, Int> = emptyMap(),
    val claimedIds: Set<String> = emptySet(),
)

data class ExplorerMissionStatus(
    val mission: ExplorerMissionType,
    val progress: Int,
    val claimed: Boolean,
) {
    val isComplete: Boolean get() = progress >= mission.target
    val canClaim: Boolean get() = isComplete && !claimed
}

/**
 * Generates 3 balanced weekly rotating Explorer Missions (1 regional, 1 accuracy/volume, 1 prestige goal)
 * and evaluates live progress updates cleanly as cards are stamped.
 */
object ExplorerMissionsEngine {
    private val regionalPool = listOf(
        ExplorerMissionType.VISIT_EUROPE_3,
        ExplorerMissionType.VISIT_ASIA_3,
        ExplorerMissionType.VISIT_AMERICAS_3,
        ExplorerMissionType.VISIT_AFRICA_OCEANIA_2,
    )
    private val volumePool = listOf(
        ExplorerMissionType.STAMP_8,
        ExplorerMissionType.HIGH_ACCURACY_5,
    )
    private val prestigePool = listOf(
        ExplorerMissionType.EXACT_PINS_2,
        ExplorerMissionType.HOT_STREAK_1,
    )

    fun weeklyMissions(date: LocalDate = LocalDate.now()): List<ExplorerMissionType> =
        weeklyMissionsForKey(WeeklyTournament.currentWeekKey(date))

    fun weeklyMissionsForKey(weekKey: String): List<ExplorerMissionType> {
        val rng = Random("WYW_MISSIONS_$weekKey".hashCode().toLong())
        val m1 = regionalPool[rng.nextInt(regionalPool.size)]
        val m2 = volumePool[rng.nextInt(volumePool.size)]
        val m3 = prestigePool[rng.nextInt(prestigePool.size)]
        return listOf(m1, m2, m3)
    }

    fun evaluate(state: ExplorerMissionState): List<ExplorerMissionStatus> {
        return weeklyMissionsForKey(state.weekKey).map { m ->
            ExplorerMissionStatus(
                mission = m,
                progress = (state.progressById[m.id] ?: 0).coerceAtMost(m.target),
                claimed = state.claimedIds.contains(m.id),
            )
        }
    }

    fun applyStampedCard(
        state: ExplorerMissionState,
        card: PostcardEntry,
        score: Int,
        isExpertMode: Boolean,
    ): ExplorerMissionState {
        val active = weeklyMissionsForKey(state.weekKey)
        val next = state.progressById.toMutableMap()
        val isExact = Scoring.isExactPin(score, isExpertMode)
        for (m in active) {
            val delta = when (m) {
                ExplorerMissionType.STAMP_8 -> 1
                ExplorerMissionType.HIGH_ACCURACY_5 -> if (score >= 850) 1 else 0
                ExplorerMissionType.EXACT_PINS_2 -> if (isExact) 1 else 0
                ExplorerMissionType.HOT_STREAK_1 -> 0
                ExplorerMissionType.VISIT_EUROPE_3 -> if (PostcardRepository.matchesRegion(card.continent, "Europe")) 1 else 0
                ExplorerMissionType.VISIT_ASIA_3 -> if (PostcardRepository.matchesRegion(card.continent, "Asia")) 1 else 0
                ExplorerMissionType.VISIT_AMERICAS_3 -> if (PostcardRepository.matchesRegion(card.continent, "Americas")) 1 else 0
                ExplorerMissionType.VISIT_AFRICA_OCEANIA_2 ->
                    if (PostcardRepository.matchesRegion(card.continent, "Africa") ||
                        PostcardRepository.matchesRegion(card.continent, "Oceania")
                    ) 1 else 0
            }
            if (delta > 0) {
                val cur = next[m.id] ?: 0
                next[m.id] = (cur + delta).coerceAtMost(m.target)
            }
        }
        return state.copy(progressById = next)
    }

    fun applyHotStreak(state: ExplorerMissionState): ExplorerMissionState {
        val active = weeklyMissionsForKey(state.weekKey)
        if (ExplorerMissionType.HOT_STREAK_1 !in active) return state
        val next = state.progressById.toMutableMap()
        next[ExplorerMissionType.HOT_STREAK_1.id] = ExplorerMissionType.HOT_STREAK_1.target
        return state.copy(progressById = next)
    }
}
