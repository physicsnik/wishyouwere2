package com.xx.wishyouwere.data

import android.content.Context
import androidx.annotation.Keep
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

@Keep
data class LeaderboardEntry(
    val userId: String = "",
    val boardKey: String = "",
    val displayName: String = "Explorer",
    val modeKey: String = PostcardMode.CARTOON.key,
    val issueNumber: Int = 1,
    val dateIso: String = "",
    val totalScore: Int = 0,
    val avgDistanceKm: Double = 0.0,
)

class DailyLeaderboardRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(getWishYouWereFirestore(context))

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google to view or submit Daily Leaderboard scores.")
    }

    fun boardKey(dateIso: String, mode: PostcardMode): String {
        val safeDate = dateIso.replace(Regex("[^a-zA-Z0-9_\\-]"), "")
        return "${safeDate}_${mode.key}".take(40)
    }

    suspend fun submitBoardScore(
        customBoardKey: String,
        mode: PostcardMode,
        issueNumber: Int,
        dateIso: String,
        displayName: String,
        totalScore: Int,
        avgDistanceKm: Double,
    ): Result<Unit> {
        val safeKey = customBoardKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(40)
        var path = "daily_leaderboards/$safeKey/entries"
        return try {
            val uid = requireUserId()
            val entryRef = db.collection("daily_leaderboards")
                .document(safeKey)
                .collection("entries")
                .document(uid)
            path = entryRef.path

            val cleanName = displayName.trim().ifBlank { "Global Explorer" }.take(40)
            val clampedScore = totalScore.coerceIn(0, 6500)
            val clampedDist = avgDistanceKm.coerceIn(0.0, 25_000.0)
            val existing = entryRef.get().await()

            if (existing.exists()) {
                val prevScore = (existing.get("totalScore") as? Number)?.toInt() ?: 0
                if (clampedScore >= prevScore) {
                    entryRef.update(
                        mapOf(
                            "displayName" to cleanName,
                            "totalScore" to clampedScore,
                            "avgDistanceKm" to clampedDist,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            } else {
                entryRef.set(
                    mapOf(
                        "userId" to uid,
                        "boardKey" to safeKey,
                        "displayName" to cleanName,
                        "modeKey" to mode.key,
                        "issueNumber" to issueNumber.coerceIn(1, 100_000),
                        "dateIso" to dateIso.take(20),
                        "totalScore" to clampedScore,
                        "avgDistanceKm" to clampedDist,
                        "visibility" to "public",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun submitDailyScore(
        dateIso: String,
        mode: PostcardMode,
        issueNumber: Int,
        displayName: String,
        totalScore: Int,
        avgDistanceKm: Double,
    ): Result<Unit> {
        val key = boardKey(dateIso, mode)
        var path = "daily_leaderboards/$key/entries"
        return try {
            val uid = requireUserId()
            val entryRef = db.collection("daily_leaderboards")
                .document(key)
                .collection("entries")
                .document(uid)
            path = entryRef.path

            val cleanName = displayName.trim().ifBlank { "Global Explorer" }.take(40)
            val clampedScore = totalScore.coerceIn(0, 6500)
            val clampedDist = avgDistanceKm.coerceIn(0.0, 25_000.0)
            val existing = entryRef.get().await()

            if (existing.exists()) {
                val prevScore = (existing.get("totalScore") as? Number)?.toInt() ?: 0
                if (clampedScore >= prevScore) {
                    entryRef.update(
                        mapOf(
                            "displayName" to cleanName,
                            "totalScore" to clampedScore,
                            "avgDistanceKm" to clampedDist,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            } else {
                entryRef.set(
                    mapOf(
                        "userId" to uid,
                        "boardKey" to key,
                        "displayName" to cleanName,
                        "modeKey" to mode.key,
                        "issueNumber" to issueNumber.coerceIn(1, 100_000),
                        "dateIso" to dateIso.take(20),
                        "totalScore" to clampedScore,
                        "avgDistanceKm" to clampedDist,
                        "visibility" to "public",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeDailyLeaderboard(dateIso: String, mode: PostcardMode): Flow<Result<List<LeaderboardEntry>>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(Result.failure(IllegalStateException("Sign in with Google to view the Daily Leaderboard.")))
            return@flow
        }
        val key = boardKey(dateIso, mode)
        val path = "daily_leaderboards/$key/entries"
        emitAll(
            db.collection("daily_leaderboards")
                .document(key)
                .collection("entries")
                .whereEqualTo("visibility", "public")
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: return@mapNotNull null
                        LeaderboardEntry(
                            userId = (data["userId"] as? String) ?: doc.id,
                            boardKey = (data["boardKey"] as? String) ?: key,
                            displayName = (data["displayName"] as? String) ?: "Explorer",
                            modeKey = (data["modeKey"] as? String) ?: mode.key,
                            issueNumber = (data["issueNumber"] as? Number)?.toInt() ?: 1,
                            dateIso = (data["dateIso"] as? String) ?: dateIso,
                            totalScore = (data["totalScore"] as? Number)?.toInt() ?: 0,
                            avgDistanceKm = (data["avgDistanceKm"] as? Number)?.toDouble() ?: 0.0,
                        )
                    }.sortedWith(
                        compareByDescending<LeaderboardEntry> { it.totalScore }
                            .thenBy { it.avgDistanceKm },
                    ).take(25)
                    Result.success(list)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    emit(Result.failure(firestoreError ?: error))
                },
        )
    }

    fun observeBoardLeaderboard(customBoardKey: String, mode: PostcardMode): Flow<Result<List<LeaderboardEntry>>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(Result.failure(IllegalStateException("Sign in with Google to view the Leaderboard.")))
            return@flow
        }
        val safeKey = customBoardKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(40)
        val path = "daily_leaderboards/$safeKey/entries"
        emitAll(
            db.collection("daily_leaderboards")
                .document(safeKey)
                .collection("entries")
                .whereEqualTo("visibility", "public")
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc ->
                        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: return@mapNotNull null
                        LeaderboardEntry(
                            userId = (data["userId"] as? String) ?: doc.id,
                            boardKey = (data["boardKey"] as? String) ?: safeKey,
                            displayName = (data["displayName"] as? String) ?: "Explorer",
                            modeKey = (data["modeKey"] as? String) ?: mode.key,
                            issueNumber = (data["issueNumber"] as? Number)?.toInt() ?: 1,
                            dateIso = (data["dateIso"] as? String) ?: safeKey,
                            totalScore = (data["totalScore"] as? Number)?.toInt() ?: 0,
                            avgDistanceKm = (data["avgDistanceKm"] as? Number)?.toDouble() ?: 0.0,
                        )
                    }.sortedWith(
                        compareByDescending<LeaderboardEntry> { it.totalScore }
                            .thenBy { it.avgDistanceKm },
                    ).take(25)
                    Result.success(list)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    emit(Result.failure(firestoreError ?: error))
                },
        )
    }
}
