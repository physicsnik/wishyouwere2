package com.xx.wishyouwere.game

import com.xx.wishyouwere.data.PostcardEntry
import kotlin.math.abs
import kotlin.random.Random

data class BonusTriviaQuestion(
    val cardId: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val rewardPoints: Int = 100,
)

/**
 * Deterministically builds a factually accurate, non-spoiler 4-choice geography trivia question
 * from verified postcard coordinates, great-circle distances, bearings, and catalog metadata.
 * Never asks for the card's region or country (already visible on the revealed postcard header).
 */
object BonusTriviaEngine {

    fun generateForCard(card: PostcardEntry, allCards: List<PostcardEntry>): BonusTriviaQuestion {
        val rng = Random(card.id.hashCode().toLong() xor 0x2F6E2B1L)
        val startVariant = abs(card.id.hashCode()) % 5
        val order = (0 until 5).map { (startVariant + it) % 5 }

        for (variant in order) {
            val candidate = when (variant) {
                0 -> buildNearestDestinationQuestion(card, allCards, rng)
                1 -> buildSameLatitudeTwinQuestion(card, allCards, rng)
                2 -> buildCompassDirectionQuestion(card, allCards, rng)
                3 -> buildFarthestDestinationQuestion(card, allCards, rng)
                4 -> buildSameContinentQuestion(card, allCards, rng)
                else -> null
            }
            if (candidate != null) return candidate
        }

        return buildLatitudeZoneQuestion(card, rng)
    }

    /**
     * Question Type 1: Nearest Neighboring Destination (exact great-circle distance).
     */
    private fun buildNearestDestinationQuestion(
        card: PostcardEntry,
        allCards: List<PostcardEntry>,
        rng: Random,
    ): BonusTriviaQuestion? {
        val peers = allCards
            .asSequence()
            .filter {
                it.id != card.id &&
                    !it.city.equals(card.city, ignoreCase = true)
            }
            .map { other -> other to GeoMath.haversineKm(card.lat, card.lon, other.lat, other.lon) }
            .filter { (_, d) -> d >= 60.0 }
            .sortedBy { it.second }
            .toList()

        if (peers.size < 4) return null
        val (nearest, nearDist) = peers.first()
        val minDistractorDist = maxOf(nearDist * 2.5, nearDist + 1800.0)
        val distractors = peers
            .asSequence()
            .filter { (c, d) -> d >= minDistractorDist && !c.city.equals(nearest.city, ignoreCase = true) }
            .map { (c, _) -> formatDestination(c) }
            .distinct()
            .shuffled(rng)
            .take(3)
            .toList()

        if (distractors.size < 3) return null
        return buildQuestion(
            cardId = card.id,
            prompt = "Which of these world destinations lies closest to ${card.city}?",
            correct = formatDestination(nearest),
            distractors = distractors,
            rng = rng,
        )
    }

    /**
     * Question Type 2: Same-Latitude Twin across the globe (distinct country, >2,500 km away).
     */
    private fun buildSameLatitudeTwinQuestion(
        card: PostcardEntry,
        allCards: List<PostcardEntry>,
        rng: Random,
    ): BonusTriviaQuestion? {
        val twins = allCards
            .asSequence()
            .filter {
                it.id != card.id &&
                    !it.country.equals(card.country, ignoreCase = true) &&
                    !it.city.equals(card.city, ignoreCase = true) &&
                    abs(it.lat - card.lat) <= 3.5 &&
                    GeoMath.haversineKm(card.lat, card.lon, it.lat, it.lon) >= 2200.0
            }
            .sortedBy { abs(it.lat - card.lat) }
            .take(6)
            .toList()

        if (twins.isEmpty()) return null
        val twin = twins[rng.nextInt(twins.size)]
        val twinLabel = formatDestination(twin)

        val distractors = allCards
            .asSequence()
            .filter {
                it.id != card.id &&
                    it.id != twin.id &&
                    !it.city.equals(card.city, ignoreCase = true) &&
                    !it.city.equals(twin.city, ignoreCase = true) &&
                    abs(it.lat - card.lat) >= 22.0
            }
            .map { formatDestination(it) }
            .distinct()
            .filterNot { it == twinLabel }
            .shuffled(rng)
            .take(3)
            .toList()

        if (distractors.size < 3) return null
        return buildQuestion(
            cardId = card.id,
            prompt = "Which distant destination sits nearest to the same latitude line as ${card.city}?",
            correct = twinLabel,
            distractors = distractors,
            rng = rng,
        )
    }

    /**
     * Question Type 3: Great-circle compass bearing from this destination to an iconic anchor city.
     */
    private fun buildCompassDirectionQuestion(
        card: PostcardEntry,
        allCards: List<PostcardEntry>,
        rng: Random,
    ): BonusTriviaQuestion? {
        val anchors = allCards
            .asSequence()
            .filter {
                it.id != card.id &&
                    !it.country.equals(card.country, ignoreCase = true) &&
                    !it.city.equals(card.city, ignoreCase = true) &&
                    abs(it.lat) < 62.0 && abs(card.lat) < 62.0
            }
            .mapNotNull { other ->
                val dist = GeoMath.haversineKm(card.lat, card.lon, other.lat, other.lon)
                if (dist !in 1200.0..8500.0) return@mapNotNull null
                val bearing = GeoMath.initialBearingDeg(card.lat, card.lon, other.lat, other.lon)
                val cleanCardinal = clearCardinalOrIntercardinal(bearing) ?: return@mapNotNull null
                Triple(other, dist, cleanCardinal)
            }
            .sortedBy { it.first.difficulty }
            .take(12)
            .toList()

        if (anchors.isEmpty()) return null
        val (target, _, directionGroup) = anchors[rng.nextInt(anchors.size)]
        val (correctLabel, groupPool) = directionGroup
        val distractors = groupPool.filterNot { it == correctLabel }

        return buildQuestion(
            cardId = card.id,
            prompt = "Flying directly from ${card.city} toward ${target.city}, ${target.country}, which direction do you head?",
            correct = correctLabel,
            distractors = distractors,
            rng = rng,
        )
    }

    /**
     * Question Type 4: Farthest Destination (clearly separated great-circle distance).
     */
    private fun buildFarthestDestinationQuestion(
        card: PostcardEntry,
        allCards: List<PostcardEntry>,
        rng: Random,
    ): BonusTriviaQuestion? {
        val peers = allCards
            .asSequence()
            .filter { it.id != card.id && !it.city.equals(card.city, ignoreCase = true) }
            .map { other -> other to GeoMath.haversineKm(card.lat, card.lon, other.lat, other.lon) }
            .toList()

        val farCandidates = peers
            .filter { (_, d) -> d >= 9500.0 }
            .sortedByDescending { it.second }
            .take(12)
        if (farCandidates.isEmpty()) return null

        val (farthest, farDist) = farCandidates[rng.nextInt(farCandidates.size)]
        val farthestLabel = formatDestination(farthest)
        val maxNearDist = minOf(farDist - 4000.0, 5000.0)

        val distractors = peers
            .asSequence()
            .filter { (c, d) -> d in 300.0..maxNearDist && !c.city.equals(farthest.city, ignoreCase = true) }
            .map { (c, _) -> formatDestination(c) }
            .distinct()
            .filterNot { it == farthestLabel }
            .shuffled(rng)
            .take(3)
            .toList()

        if (distractors.size < 3) return null
        return buildQuestion(
            cardId = card.id,
            prompt = "Which of these destinations is farthest away from ${card.city}?",
            correct = farthestLabel,
            distractors = distractors,
            rng = rng,
        )
    }

    /**
     * Question Type 5: Continental neighbor country (continent is not displayed on the card).
     */
    private fun buildSameContinentQuestion(
        card: PostcardEntry,
        allCards: List<PostcardEntry>,
        rng: Random,
    ): BonusTriviaQuestion? {
        val sameContinentCountries = allCards
            .asSequence()
            .filter {
                it.continent.equals(card.continent, ignoreCase = true) &&
                    !it.country.equals(card.country, ignoreCase = true)
            }
            .map { it.country }
            .distinct()
            .shuffled(rng)
            .toList()

        if (sameContinentCountries.isEmpty()) return null
        val distractors = allCards
            .asSequence()
            .filter {
                !it.continent.equals(card.continent, ignoreCase = true) &&
                    !it.country.equals(card.country, ignoreCase = true)
            }
            .map { it.country }
            .distinct()
            .shuffled(rng)
            .take(3)
            .toList()

        if (distractors.size < 3) return null
        return buildQuestion(
            cardId = card.id,
            prompt = "Which country lies on the same continent as ${card.city}?",
            correct = sameContinentCountries.first(),
            distractors = distractors,
            rng = rng,
        )
    }

    /**
     * Fallback when catalog slice is very small: exact geographic latitude belt.
     */
    private fun buildLatitudeZoneQuestion(card: PostcardEntry, rng: Random): BonusTriviaQuestion {
        val absLat = abs(card.lat)
        val zones = listOf(
            "Tropics (0°–23.4°)",
            "Subtropics (23.4°–35°)",
            "Temperate Mid-Latitudes (35°–55°)",
            "High Latitudes (above 55°)",
        )
        val correct = when {
            absLat <= 23.44 -> zones[0]
            absLat <= 35.0 -> zones[1]
            absLat <= 55.0 -> zones[2]
            else -> zones[3]
        }
        return buildQuestion(
            cardId = card.id,
            prompt = "Which geographic latitude zone does ${card.city} belong to?",
            correct = correct,
            distractors = zones.filterNot { it == correct },
            rng = rng,
        )
    }

    private fun clearCardinalOrIntercardinal(bearingDeg: Double): Pair<String, List<String>>? {
        val b = ((bearingDeg % 360.0) + 360.0) % 360.0
        val cardinals = listOf("North", "East", "South", "West")
        val intercardinals = listOf("Northeast", "Southeast", "Southwest", "Northwest")
        return when {
            b <= 20.0 || b >= 340.0 -> "North" to cardinals
            b in 70.0..110.0 -> "East" to cardinals
            b in 160.0..200.0 -> "South" to cardinals
            b in 250.0..290.0 -> "West" to cardinals
            b in 28.0..62.0 -> "Northeast" to intercardinals
            b in 118.0..152.0 -> "Southeast" to intercardinals
            b in 208.0..242.0 -> "Southwest" to intercardinals
            b in 298.0..332.0 -> "Northwest" to intercardinals
            else -> null
        }
    }

    private fun formatDestination(card: PostcardEntry): String =
        if (card.country.isNotBlank()) "${card.city}, ${card.country}" else card.city

    private fun buildQuestion(
        cardId: String,
        prompt: String,
        correct: String,
        distractors: List<String>,
        rng: Random,
    ): BonusTriviaQuestion {
        val shuffled = (distractors.take(3) + correct).shuffled(rng)
        val correctIdx = shuffled.indexOf(correct).coerceAtLeast(0)
        return BonusTriviaQuestion(
            cardId = cardId,
            prompt = prompt,
            options = shuffled,
            correctIndex = correctIdx,
        )
    }
}
