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
 * Deterministically builds a factually accurate 4-choice bonus geography trivia question
 * from verified postcard catalog metadata (region, hemisphere, latitude zone, or theme).
 */
object BonusTriviaEngine {
    fun generateForCard(card: PostcardEntry, allCards: List<PostcardEntry>): BonusTriviaQuestion {
        val rng = Random(card.id.hashCode())
        val variant = abs(card.id.hashCode()) % 3

        return when {
            variant == 0 && card.region.isNotBlank() && !card.region.equals(card.city, ignoreCase = true) -> {
                val distractors = allCards
                    .asSequence()
                    .filter { it.id != card.id && it.region.isNotBlank() && !it.region.equals(card.region, ignoreCase = true) && !it.region.equals(card.city, ignoreCase = true) }
                    .map { it.region }
                    .distinct()
                    .shuffled(rng)
                    .take(3)
                    .toList()
                if (distractors.size == 3) {
                    buildQuestion(
                        cardId = card.id,
                        prompt = "Which region or district is ${card.city} (${card.country}) famous for?",
                        correct = card.region,
                        distractors = distractors,
                        rng = rng,
                    )
                } else {
                    buildHemisphereQuestion(card, rng)
                }
            }

            variant == 1 -> {
                val sameContinentCountries = allCards
                    .asSequence()
                    .filter { it.continent.equals(card.continent, ignoreCase = true) && !it.country.equals(card.country, ignoreCase = true) }
                    .map { it.country }
                    .distinct()
                    .shuffled(rng)
                    .take(3)
                    .toList()
                if (sameContinentCountries.size == 3) {
                    buildQuestion(
                        cardId = card.id,
                        prompt = "Which country shares the same continent (${card.continent}) as ${card.city}?",
                        correct = sameContinentCountries.first(),
                        distractors = allCards
                            .asSequence()
                            .filter { !it.continent.equals(card.continent, ignoreCase = true) && !it.country.equals(card.country, ignoreCase = true) }
                            .map { it.country }
                            .distinct()
                            .shuffled(rng)
                            .take(3)
                            .toList(),
                        rng = rng,
                    )
                } else {
                    buildHemisphereQuestion(card, rng)
                }
            }

            else -> buildHemisphereQuestion(card, rng)
        }
    }

    private fun buildHemisphereQuestion(card: PostcardEntry, rng: Random): BonusTriviaQuestion {
        val ns = if (card.lat >= 0.0) "Northern" else "Southern"
        val ew = if (card.lon >= 0.0) "Eastern" else "Western"
        val correct = "$ns & $ew"
        val allQuadrants = listOf(
            "Northern & Eastern",
            "Northern & Western",
            "Southern & Eastern",
            "Southern & Western",
        )
        val distractors = allQuadrants.filterNot { it == correct }
        return buildQuestion(
            cardId = card.id,
            prompt = "Which hemispheres does ${card.city}, ${card.country} lie in?",
            correct = correct,
            distractors = distractors,
            rng = rng,
        )
    }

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
