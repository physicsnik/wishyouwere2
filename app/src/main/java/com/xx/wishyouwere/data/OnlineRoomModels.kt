package com.xx.wishyouwere.data

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Serializable
enum class RoomStatus {
    LOBBY,
    PLAYING,
    FINISHED;

    companion object {
        fun fromRaw(raw: String?): RoomStatus =
            entries.firstOrNull { it.name == raw } ?: LOBBY
    }
}

val ONLINE_ROOM_REACTIONS = listOf("🎯", "🧭", "😅", "🔥", "✈️", "👏")

@Keep
data class PlayerRoomProgress(
    val playerId: String = "",
    val playerName: String = "Explorer",
    val hostRole: Boolean = false,
    val ready: Boolean = false,
    val finished: Boolean = false,
    val cardsCompleted: Int = 0,
    val totalScore: Int = 0,
    val avgDistanceKm: Double = 0.0,
    val reaction: String = "",
)

@Keep
data class OnlineRoom(
    val roomCode: String = "",
    val hostId: String = "",
    val modeKey: String = PostcardMode.CARTOON.key,
    val seedCode: String = "",
    val status: RoomStatus = RoomStatus.LOBBY,
    val memberUids: List<String> = emptyList(),
    val players: List<PlayerRoomProgress> = emptyList(),
)
