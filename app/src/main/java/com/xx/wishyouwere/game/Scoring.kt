package com.xx.wishyouwere.game

import com.xx.wishyouwere.data.CardGuessResult
import com.xx.wishyouwere.data.PostcardMode
import java.util.Locale
import kotlin.math.exp
import kotlin.math.roundToInt

object Scoring {
    const val MAX_CARD_SCORE = 1000
    const val MAX_EXPERT_CARD_SCORE = 1200
    const val MAX_ISSUE_SCORE = 5000
    const val EXPERT_BONUS_MULTIPLIER = 1.2

    fun scoreFromDistanceKm(distanceKm: Double, isExpertMode: Boolean = false): Int {
        val base = if (distanceKm <= 25.0) {
            MAX_CARD_SCORE
        } else {
            val raw = MAX_CARD_SCORE * exp(-(distanceKm - 25.0) / 1450.0)
            raw.roundToInt().coerceIn(0, MAX_CARD_SCORE)
        }
        return if (isExpertMode) {
            (base * EXPERT_BONUS_MULTIPLIER).roundToInt().coerceIn(0, MAX_EXPERT_CARD_SCORE)
        } else {
            base
        }
    }

    fun ratingEmoji(score: Int): String = when {
        score >= 900 -> "🟩"
        score >= 700 -> "🟨"
        score >= 400 -> "🟧"
        else -> "⬜"
    }

    fun stampLabel(score: Int): String = when {
        score >= 960 -> "Dead-On Postmark"
        score >= 850 -> "First-Class Accuracy"
        score >= 650 -> "Same Horizon"
        score >= 400 -> "Rough Region"
        score >= 200 -> "Distant Shores"
        else -> "Lost in Transit"
    }

    fun formatDistance(distanceKm: Double, useMiles: Boolean): String {
        return if (useMiles) {
            val miles = distanceKm * 0.621371
            if (miles < 10.0) {
                String.format(Locale.US, "%.1f mi", miles)
            } else {
                String.format(Locale.US, "%,d mi", miles.roundToInt())
            }
        } else {
            if (distanceKm < 10.0) {
                String.format(Locale.US, "%.1f km", distanceKm)
            } else {
                String.format(Locale.US, "%,d km", distanceKm.roundToInt())
            }
        }
    }

    fun buildShareText(
        issueNumber: Int?,
        mode: PostcardMode,
        results: List<CardGuessResult>,
        useMiles: Boolean,
        deckTitle: String? = null,
        totalCards: Int = results.size.coerceAtLeast(1),
        isExpertMode: Boolean = false,
    ): String {
        val total = results.sumOf { it.score }
        val maxPerCard = if (isExpertMode) MAX_EXPERT_CARD_SCORE else MAX_CARD_SCORE
        val maxPossible = totalCards.coerceAtLeast(results.size).coerceAtLeast(1) * maxPerCard
        val squares = if (results.isEmpty()) "⬜" else results.joinToString("") { ratingEmoji(it.score) }
        val avgDist = if (results.isNotEmpty()) results.map { it.distanceKm }.average() else 0.0
        val modeTag = if (mode == PostcardMode.CARTOON) "Cartoons" else "Wikimedia Photos"
        val header = when {
            issueNumber != null -> "WishYouWere #$issueNumber · $modeTag"
            !deckTitle.isNullOrBlank() -> "WishYouWere · $deckTitle ($modeTag)"
            else -> "WishYouWere Practice · $modeTag"
        }
        return buildString {
            appendLine(header)
            appendLine("$squares  $total / $maxPossible")
            appendLine("Avg error: ${formatDistance(avgDist, useMiles)}")
            appendLine("Stamped on WishYouWere")
            append("Play on Google Play: $PLAY_STORE_URL")
        }
    }

    const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.xx.wishyouwere"

    fun buildSingleCardShareText(
        cardCity: String,
        cardCountry: String,
        score: Int,
        distanceKm: Double,
        useMiles: Boolean,
    ): String {
        val emoji = ratingEmoji(score)
        val stamp = stampLabel(score)
        val distStr = formatDistance(distanceKm, useMiles)
        return buildString {
            appendLine("💌 WishYouWere Postcard from $cardCity, $cardCountry!")
            appendLine("$emoji $score / 1000 pts ($stamp)")
            appendLine("Distance error: $distStr")
            appendLine("Can you beat my guess? Stamped on WishYouWere 🌍")
            append("Get WishYouWere on Google Play: $PLAY_STORE_URL")
        }
    }

    fun buildAlbumCardShareText(
        cardCity: String,
        cardCountry: String,
        cardFact: String,
        bestScore: Int?,
        bestDistanceKm: Double?,
        useMiles: Boolean,
    ): String {
        return buildString {
            appendLine("💌 WishYouWere Postcard: $cardCity, $cardCountry")
            if (bestScore != null && bestDistanceKm != null) {
                val emoji = ratingEmoji(bestScore)
                val stamp = stampLabel(bestScore)
                val distStr = formatDistance(bestDistanceKm, useMiles)
                appendLine("$emoji Best Stamp: $bestScore / 1000 pts ($stamp · $distStr away)")
            }
            if (cardFact.isNotBlank()) {
                appendLine("✨ $cardFact")
            }
            appendLine()
            append("Explore & collect world postcards on Google Play: $PLAY_STORE_URL")
        }
    }

    fun sharePostcardIntent(
        cardCity: String,
        cardCountry: String,
        score: Int,
        distanceKm: Double,
        useMiles: Boolean,
    ): android.content.Intent {
        val shareText = buildSingleCardShareText(cardCity, cardCountry, score, distanceKm, useMiles)
        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            putExtra(android.content.Intent.EXTRA_SUBJECT, "WishYouWere Postcard from $cardCity, $cardCountry")
            putExtra(android.content.Intent.EXTRA_TEXT, shareText)
            type = "text/plain"
        }
        return android.content.Intent.createChooser(sendIntent, "Share Postcard via Social Media, Email & More")
    }

    fun shareToSocialApps(
        context: android.content.Context,
        shareText: String,
        title: String = "Share via Social Media, Email & More",
        subject: String? = null,
    ) {
        val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            if (!subject.isNullOrBlank()) {
                putExtra(android.content.Intent.EXTRA_SUBJECT, subject)
            }
            putExtra(android.content.Intent.EXTRA_TEXT, shareText)
            type = "text/plain"
        }
        val chooser = android.content.Intent.createChooser(sendIntent, title)
        runCatching { context.startActivity(chooser) }
    }

    fun shareViaEmail(
        context: android.content.Context,
        subject: String,
        body: String,
    ) {
        val mailtoUri = android.net.Uri.parse(
            "mailto:?subject=${android.net.Uri.encode(subject)}&body=${android.net.Uri.encode(body)}",
        )
        val emailIntent = android.content.Intent(android.content.Intent.ACTION_SENDTO, mailtoUri).apply {
            putExtra(android.content.Intent.EXTRA_SUBJECT, subject)
            putExtra(android.content.Intent.EXTRA_TEXT, body)
        }
        val started = runCatching {
            if (emailIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(android.content.Intent.createChooser(emailIntent, "Send Postcard via Email"))
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (!started) {
            shareToSocialApps(
                context = context,
                shareText = body,
                title = "Share Postcard via Email or Social Media",
                subject = subject,
            )
        }
    }

    fun buildChallengeInviteText(
        seedCode: String,
        challengerScore: Int? = null,
        maxScore: Int = MAX_ISSUE_SCORE,
    ): String {
        val code = seedCode.trim().uppercase()
        val deepLink = DeepLinkRouter.challengeUrl(code)
        return buildString {
            appendLine("🌍 I challenge you to a WishYouWere Postcard Duel!")
            if (challengerScore != null) {
                appendLine("My score to beat: $challengerScore / $maxScore pts")
            }
            appendLine("Challenge Code: $code")
            appendLine("Open in app: $deepLink")
            append("Get WishYouWere on Google Play: $PLAY_STORE_URL")
        }
    }
}
