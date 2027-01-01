package com.xx.wishyouwere.game

import com.xx.wishyouwere.data.PostcardEntry
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Curated multi-stop Journey expeditions ("Around the World in 7 Stamps").
 */
enum class JourneyExpedition(
    val id: String,
    val title: String,
    val emoji: String,
    val subtitle: String,
    val seedCountries: List<String>,
) {
    SILK_ROAD(
        id = "silk_road",
        title = "Silk Road Express",
        emoji = "🐪",
        subtitle = "7 stops · Europe to East Asia",
        seedCountries = listOf("Italy", "Turkey", "Georgia", "Uzbekistan", "India", "China", "Japan"),
    ),
    MEDITERRANEAN(
        id = "mediterranean",
        title = "Mediterranean Odyssey",
        emoji = "⛵",
        subtitle = "7 stops · Sunlit coastal ring",
        seedCountries = listOf("Spain", "France", "Italy", "Croatia", "Greece", "Egypt", "Morocco"),
    ),
    PACIFIC_RING(
        id = "pacific_ring",
        title = "Pacific Ring of Fire",
        emoji = "🌋",
        subtitle = "7 stops · Peaks & islands",
        seedCountries = listOf("Japan", "Philippines", "Indonesia", "New Zealand", "Chile", "Mexico", "United States"),
    ),
    AMERICAS_TRAIL(
        id = "americas_trail",
        title = "Andes to Rockies",
        emoji = "🦅",
        subtitle = "7 stops · South to North",
        seedCountries = listOf("Argentina", "Chile", "Peru", "Colombia", "Costa Rica", "Mexico", "Canada"),
    ),
    NORDIC_FRONTIER(
        id = "nordic_frontier",
        title = "Nordic Frontier",
        emoji = "❄️",
        subtitle = "7 stops · Fjords & northern lights",
        seedCountries = listOf("Iceland", "Norway", "Sweden", "Finland", "Denmark", "United Kingdom", "Canada"),
    ),
    GREAT_RIVERS(
        id = "great_rivers",
        title = "Great Rivers",
        emoji = "🌊",
        subtitle = "7 stops · Nile to Amazon",
        seedCountries = listOf("Egypt", "France", "Germany", "Austria", "India", "China", "Brazil"),
    ),
    AFRICAN_SAFARI(
        id = "african_safari",
        title = "African Horizon",
        emoji = "🦁",
        subtitle = "7 stops · Atlas to Cape",
        seedCountries = listOf("Morocco", "Egypt", "Kenya", "Tanzania", "South Africa", "Namibia", "Madagascar"),
    ),
    ISLAND_HOPPING(
        id = "island_hopping",
        title = "Island Hopping",
        emoji = "🏝️",
        subtitle = "7 stops · Across the seas",
        seedCountries = listOf("Greece", "Iceland", "Japan", "Indonesia", "Australia", "New Zealand", "Cuba"),
    ),
}

object SurvivalRules {
    const val INITIAL_FUEL_KM = 15_000.0
    const val BULLSEYE_BONUS_FUEL_KM = 1_000.0
    const val BULLSEYE_THRESHOLD_KM = 25.0
    const val SURVIVAL_DECK_SIZE = 40
    const val SURVIVAL_COMPLETE_BONUS_POINTS = 1000
    const val SURVIVAL_COMPLETE_FREEZE_REWARD = 2
    val CHECKPOINT_CARDS = setOf(10, 20, 30)
    const val CHECKPOINT_BONUS_FUEL_KM = 1_000.0

    fun checkpointBonusFuelKm(stampedCount: Int): Double =
        if (stampedCount in CHECKPOINT_CARDS) CHECKPOINT_BONUS_FUEL_KM else 0.0

    fun isSurvivalCleared(stampedCount: Int, deckSize: Int): Boolean =
        deckSize >= SURVIVAL_DECK_SIZE && stampedCount >= SURVIVAL_DECK_SIZE
}

object WeeklyTournament {
    const val CARDS_PER_TOURNAMENT = 6

    fun currentWeekKey(date: LocalDate = LocalDate.now()): String {
        val wf = WeekFields.ISO
        val week = date.get(wf.weekOfWeekBasedYear())
        val year = date.get(wf.weekBasedYear())
        return "${year}W${week.toString().padStart(2, '0')}"
    }

    fun boardKey(date: LocalDate = LocalDate.now(), modeKey: String): String {
        return "week_${currentWeekKey(date)}_$modeKey".take(40)
    }

    fun tournamentNumber(date: LocalDate = LocalDate.now()): Int {
        val wf = WeekFields.ISO
        val week = date.get(wf.weekOfWeekBasedYear())
        val year = date.get(wf.weekBasedYear())
        return ((year - 2026).coerceAtLeast(0) * 52 + week).coerceAtLeast(1)
    }

    fun buildSharedDeck(cards: List<PostcardEntry>, date: LocalDate = LocalDate.now()): List<PostcardEntry> {
        val pool = cards.sortedBy { it.id }
        if (pool.isEmpty()) return emptyList()
        val seed = "WYW_WEEKLY_${currentWeekKey(date)}".hashCode().toLong()
        return com.xx.wishyouwere.data.PostcardRepository.weightedShuffle(pool, Random(seed))
            .take(CARDS_PER_TOURNAMENT.coerceAtMost(pool.size))
    }
}

object ProgressiveHintHelper {
    const val CONTINENT_HINT_COST = 75
    const val RADAR_HINT_COST = 125
    const val RADAR_RADIUS_KM = 1500.0

    fun hemisphereAndContinent(card: PostcardEntry): String {
        val ns = if (card.lat >= 0) "Northern" else "Southern"
        val ew = if (card.lon >= 0) "Eastern" else "Western"
        return "${card.continent} · $ns & $ew Hemisphere"
    }

    /**
     * Returns a deterministic radar center offset by 350–850 km from the real target so the
     * target always sits inside the 1,500 km radar circle without giving away its exact center.
     */
    fun offsetRadarCenter(card: PostcardEntry): LatLon {
        val rng = Random(card.id.hashCode().toLong() xor 0x5A5A5A5AL)
        val distDeg = rng.nextDouble(3.0, 7.2)
        val angleRad = rng.nextDouble(0.0, Math.PI * 2.0)
        val lat = (card.lat + sin(angleRad) * distDeg).coerceIn(-75.0, 75.0)
        val lonRaw = card.lon + cos(angleRad) * (distDeg / cos(Math.toRadians(card.lat.coerceIn(-65.0, 65.0))))
        val lon = ((lonRaw + 540.0) % 360.0) - 180.0
        return LatLon(lat, lon)
    }
}

@Serializable
data class CustomPostcardItem(
    val id: String,
    val title: String,
    val clue: String,
    val lat: Double,
    val lon: Double,
    val photoUri: String? = null,
    val createdDate: String,
)

@Serializable
data class SavedSurvivalSession(
    val modeKey: String,
    val deckIds: List<String>,
    val currentIndex: Int,
    val results: List<com.xx.wishyouwere.data.CardGuessResult>,
    val remainingFuelKm: Double,
    val title: String,
    val savedDateIso: String,
)
