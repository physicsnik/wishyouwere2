package com.xx.wishyouwere.data

import kotlinx.serialization.Serializable

enum class PostcardMode(
    val key: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String,
) {
    CARTOON(
        key = "cartoon",
        label = "Cartoon Postcards",
        shortLabel = "Cartoons",
        subtitle = "100% offline vintage poster art",
    ),
    WIKIMEDIA(
        key = "wikimedia",
        label = "Real Photos",
        shortLabel = "Real Photos",
        subtitle = "Live photography from Wikimedia Commons",
    );

    companion object {
        fun fromKey(key: String?): PostcardMode =
            entries.firstOrNull { it.key == key } ?: CARTOON
    }
}

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val iconEmoji: String,
    val isUnlocked: Boolean,
)

@Serializable
data class WikimediaQuerySpec(
    val searchQuery: String,
    val geoRadiusMeters: Int = 3000,
    val excludeKeywords: List<String> = emptyList(),
)

@Serializable
data class PostcardEntry(
    val id: String,
    val mode: String = "cartoon",
    val city: String,
    val region: String = "",
    val country: String,
    val iso2: String,
    val lat: Double,
    val lon: Double,
    val continent: String,
    val difficulty: Int = 1,
    val year: Int = 2026,
    val dateLabel: String = "",
    val themes: List<String> = emptyList(),
    val hint: String = "",
    val fact: String = "",
    val assetPath: String? = null,
    val thumbPath: String? = null,
    val bundledAssetPath: String? = null,
    val bundledThumbPath: String? = null,
    val wikimediaQuery: WikimediaQuerySpec? = null,
    val attribution: String = "",
    val license: String = "",
)

@Serializable
data class PostcardCatalog(
    val schemaVersion: Int = 2,
    val mode: String = "cartoon",
    val cards: List<PostcardEntry> = emptyList(),
)

@Serializable
data class ScheduledIssue(
    val issueNumber: Int,
    val date: String,
    val title: String,
    val cardIds: List<String>,
)

@Serializable
data class DailySchedule(
    val schemaVersion: Int = 2,
    val epochDate: String,
    val cardsPerIssue: Int = 5,
    val issues: List<ScheduledIssue> = emptyList(),
)

@Serializable
data class WikimediaPhotoMeta(
    val cardId: String,
    val fileTitle: String,
    val artist: String,
    val license: String,
    val sourcePageUrl: String,
    val imageUrl: String,
    val width: Int,
    val height: Int,
    val candidateIndex: Int,
    val totalCandidates: Int,
    val isBundledAsset: Boolean = false,
)

@Serializable
data class CardGuessResult(
    val cardId: String,
    val guessLat: Double,
    val guessLon: Double,
    val distanceKm: Double,
    val score: Int,
    val modeKey: String,
)

@Serializable
data class DailyIssueProgress(
    val dateIso: String,
    val modeKey: String,
    val issueNumber: Int,
    val results: List<CardGuessResult> = emptyList(),
    val completed: Boolean = false,
) {
    val totalScore: Int get() = results.sumOf { it.score }
}

@Serializable
data class AlbumRecord(
    val cardId: String,
    val modeKey: String,
    val bestScore: Int,
    val bestDistanceKm: Double,
    val lastPlayedDate: String,
)

@Serializable
data class PersistedModeState(
    val streakCount: Int = 0,
    val lastCompletedDate: String? = null,
    val album: Map<String, AlbumRecord> = emptyMap(),
    val dailyHistory: Map<String, DailyIssueProgress> = emptyMap(),
)
