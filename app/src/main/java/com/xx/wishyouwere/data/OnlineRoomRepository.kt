package com.xx.wishyouwere.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OnlineRoomRepository(
    private val repo: PostcardRepository,
    private val db: FirebaseFirestore,
) {
    constructor(context: Context, repo: PostcardRepository) : this(repo, getWishYouWereFirestore(context))

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google to use Online Rooms.")
    }

    private fun generateRoomCode(): String = (1000..9999).random().toString()

    suspend fun createRoom(hostName: String, mode: PostcardMode): Result<OnlineRoom> {
        var path = "rooms"
        return try {
            val uid = requireUserId()
            val cleanName = hostName.trim().ifBlank { "Host" }.take(32)
            val seed = repo.generateSeedCode()

            // Try up to 4 random PINs to avoid collisions with existing rooms
            var chosenCode = generateRoomCode()
            for (attempt in 0 until 4) {
                val candidate = generateRoomCode()
                val snap = db.collection("rooms").document(candidate).get().await()
                if (!snap.exists()) {
                    chosenCode = candidate
                    break
                }
            }

            val roomRef = db.collection("rooms").document(chosenCode)
            path = roomRef.path

            val hostEntry = mapOf(
                "playerName" to cleanName,
                "hostRole" to true,
                "ready" to true,
                "finished" to false,
                "cardsCompleted" to 0,
                "totalScore" to 0,
                "avgDistanceKm" to 0.0,
            )

            val payload = mapOf(
                "hostId" to uid,
                "modeKey" to mode.key,
                "seedCode" to seed,
                "status" to RoomStatus.LOBBY.name,
                "memberUids" to listOf(uid),
                "players" to mapOf(uid to hostEntry),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            roomRef.set(payload).await()

            Result.success(
                OnlineRoom(
                    roomCode = chosenCode,
                    hostId = uid,
                    modeKey = mode.key,
                    seedCode = seed,
                    status = RoomStatus.LOBBY,
                    memberUids = listOf(uid),
                    players = listOf(
                        PlayerRoomProgress(
                            playerId = uid,
                            playerName = cleanName,
                            hostRole = true,
                            ready = true,
                        ),
                    ),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(rawCode: String, playerName: String): Result<OnlineRoom> {
        val code = rawCode.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "")
        val path = "rooms/$code"
        return try {
            val uid = requireUserId()
            require(code.isNotBlank() && code.length <= 12) { "Enter a valid 4-digit room PIN." }
            val cleanName = playerName.trim().ifBlank { "Explorer" }.take(32)

            val roomRef = db.collection("rooms").document(code)
            val snap = roomRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Room $code was not found. Check the PIN and try again."))
            }

            val room = parseRoomSnapshot(snap)
                ?: return Result.failure(IllegalStateException("Room $code could not be loaded."))

            if (uid in room.memberUids) {
                return Result.success(room)
            }

            if (room.status != RoomStatus.LOBBY) {
                return Result.failure(IllegalStateException("Room $code has already started."))
            }

            if (room.memberUids.size >= 8) {
                return Result.failure(IllegalStateException("Room $code is full (max 8 players)."))
            }

            val newEntry = mapOf(
                "playerName" to cleanName,
                "hostRole" to false,
                "ready" to false,
                "finished" to false,
                "cardsCompleted" to 0,
                "totalScore" to 0,
                "avgDistanceKm" to 0.0,
            )

            roomRef.update(
                mapOf(
                    "memberUids" to (room.memberUids + uid),
                    "players.$uid" to newEntry,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()

            val updatedSnap = roomRef.get().await()
            val updatedRoom = parseRoomSnapshot(updatedSnap) ?: room
            Result.success(updatedRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRoom(roomCode: String): Flow<Result<OnlineRoom?>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(Result.failure(IllegalStateException("Sign in with Google to view live room updates.")))
            return@flow
        }
        val cleanCode = roomCode.trim()
        val path = "rooms/$cleanCode"
        emitAll(
            db.collection("rooms").document(cleanCode)
                .snapshots()
                .map { snap -> Result.success(if (snap.exists()) parseRoomSnapshot(snap) else null) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    emit(Result.failure(firestoreError ?: error))
                },
        )
    }

    suspend fun toggleReady(roomCode: String, currentRoom: OnlineRoom): Result<Unit> {
        val path = "rooms/${roomCode.trim()}"
        return try {
            val uid = requireUserId()
            val me = currentRoom.players.firstOrNull { it.playerId == uid }
                ?: return Result.failure(IllegalStateException("You are not in this room."))
            val updatedEntry = mapOf(
                "playerName" to me.playerName.take(32),
                "hostRole" to me.hostRole,
                "ready" to !me.ready,
                "finished" to me.finished,
                "cardsCompleted" to me.cardsCompleted.coerceIn(0, 10),
                "totalScore" to me.totalScore.coerceIn(0, 15_000),
                "avgDistanceKm" to me.avgDistanceKm.coerceIn(0.0, 25_000.0),
                "reaction" to me.reaction.take(8),
            )
            db.collection("rooms").document(roomCode.trim()).update(
                mapOf(
                    "players.$uid" to updatedEntry,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendReaction(roomCode: String, currentRoom: OnlineRoom, emoji: String): Result<Unit> {
        val cleanCode = roomCode.trim()
        val path = "rooms/$cleanCode"
        return try {
            val uid = requireUserId()
            if (currentRoom.status == RoomStatus.FINISHED) return Result.success(Unit)
            val me = currentRoom.players.firstOrNull { it.playerId == uid }
                ?: return Result.failure(IllegalStateException("You are not in this room."))
            val cleanEmoji = if (me.reaction == emoji) "" else emoji.take(8)
            val updatedEntry = mapOf(
                "playerName" to me.playerName.take(32),
                "hostRole" to me.hostRole,
                "ready" to me.ready,
                "finished" to me.finished,
                "cardsCompleted" to me.cardsCompleted.coerceIn(0, 10),
                "totalScore" to me.totalScore.coerceIn(0, 15_000),
                "avgDistanceKm" to me.avgDistanceKm.coerceIn(0.0, 25_000.0),
                "reaction" to cleanEmoji,
            )
            db.collection("rooms").document(cleanCode).update(
                mapOf(
                    "players.$uid" to updatedEntry,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startGame(roomCode: String): Result<Unit> {
        val path = "rooms/${roomCode.trim()}"
        return try {
            requireUserId()
            db.collection("rooms").document(roomCode.trim()).update(
                mapOf(
                    "status" to RoomStatus.PLAYING.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitPlayerProgress(
        roomCode: String,
        results: List<CardGuessResult>,
        finished: Boolean,
    ): Result<Unit> {
        val cleanCode = roomCode.trim()
        val path = "rooms/$cleanCode"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(cleanCode)
            val snap = roomRef.get().await()
            val room = parseRoomSnapshot(snap) ?: return Result.failure(IllegalStateException("Room not found."))
            if (room.status == RoomStatus.FINISHED) return Result.success(Unit)
            val me = room.players.firstOrNull { it.playerId == uid }
                ?: return Result.failure(IllegalStateException("You are not a member of this room."))

            val totalScore = results.sumOf { it.score }.coerceIn(0, 15_000)
            val avgDist = if (results.isNotEmpty()) {
                results.map { it.distanceKm }.average().coerceIn(0.0, 25_000.0)
            } else {
                0.0
            }

            val updatedEntry = mapOf(
                "playerName" to me.playerName.take(32),
                "hostRole" to me.hostRole,
                "ready" to true,
                "finished" to finished,
                "cardsCompleted" to results.size.coerceIn(0, 10),
                "totalScore" to totalScore,
                "avgDistanceKm" to avgDist,
                "reaction" to me.reaction.take(8),
            )

            roomRef.update(
                mapOf(
                    "players.$uid" to updatedEntry,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun parseRoomSnapshot(snap: DocumentSnapshot): OnlineRoom? {
        val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val hostId = data["hostId"] as? String ?: ""
        val modeKey = data["modeKey"] as? String ?: PostcardMode.CARTOON.key
        val seedCode = data["seedCode"] as? String ?: ""
        val status = RoomStatus.fromRaw(data["status"] as? String)
        val memberUids = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

        val playersRaw = data["players"] as? Map<*, *> ?: emptyMap<String, Any>()
        val players = playersRaw.entries.mapNotNull { (k, v) ->
            val pid = k as? String ?: return@mapNotNull null
            val pMap = v as? Map<*, *> ?: return@mapNotNull null
            PlayerRoomProgress(
                playerId = pid,
                playerName = (pMap["playerName"] as? String) ?: "Explorer",
                hostRole = (pMap["hostRole"] as? Boolean) ?: (pid == hostId),
                ready = (pMap["ready"] as? Boolean) ?: false,
                finished = (pMap["finished"] as? Boolean) ?: false,
                cardsCompleted = (pMap["cardsCompleted"] as? Number)?.toInt() ?: 0,
                totalScore = (pMap["totalScore"] as? Number)?.toInt() ?: 0,
                avgDistanceKm = (pMap["avgDistanceKm"] as? Number)?.toDouble() ?: 0.0,
                reaction = ((pMap["reaction"] as? String) ?: "").take(8),
            )
        }.sortedWith(compareByDescending<PlayerRoomProgress> { it.hostRole }.thenByDescending { it.totalScore })

        return OnlineRoom(
            roomCode = snap.id,
            hostId = hostId,
            modeKey = modeKey,
            seedCode = seedCode,
            status = status,
            memberUids = memberUids,
            players = players,
        )
    }
}
