package com.xx.wishyouwere.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.xx.wishyouwere.ui.theme.AppThemeStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(getWishYouWereFirestore(context))

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use Cloud Sync.")
    }

    suspend fun backupToCloud(storage: GameStorage): Result<Int> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            currentPath = userRef.path

            val cartoonState = storage.loadModeState(PostcardMode.CARTOON)
            val wikiState = storage.loadModeState(PostcardMode.WIKIMEDIA)
            val existingSnap = userRef.get().await()

            val commonFields = mutableMapOf<String, Any>(
                "travelerName" to storage.getTravelerName().take(40).ifBlank { "Global Explorer" },
                "passportNumber" to storage.getPassportNumber().take(32),
                "streakFreezes" to storage.getStreakFreezes().coerceIn(0, 10),
                "bonusTriviaPoints" to storage.getBonusTriviaPoints().coerceIn(0, 1_000_000),
                "favoriteCardIds" to storage.getFavoriteCardIds().take(400),
                "cartoonStreakCount" to cartoonState.streakCount.coerceIn(0, 10_000),
                "wikimediaStreakCount" to wikiState.streakCount.coerceIn(0, 10_000),
                "useMiles" to storage.getUseMiles(),
                "soundEnabled" to storage.getSoundEnabled(),
                "themeStyleKey" to storage.getThemeStyle().key.take(32),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            cartoonState.lastCompletedDate?.take(20)?.let { commonFields["cartoonLastCompletedDate"] = it }
            wikiState.lastCompletedDate?.take(20)?.let { commonFields["wikimediaLastCompletedDate"] = it }

            if (existingSnap.exists()) {
                userRef.update(commonFields).await()
            } else {
                commonFields["userId"] = uid
                commonFields["createdAt"] = FieldValue.serverTimestamp()
                userRef.set(commonFields).await()
            }

            // Upsert stamps in subcollection (preserve createdAt on existing docs)
            val stampsCol = userRef.collection("stamps")
            currentPath = stampsCol.path
            val existingStampsSnap = stampsCol.get().await()
            val existingIds = existingStampsSnap.documents.map { it.id }.toSet()

            val allRecords = buildList {
                cartoonState.album.values.forEach { add(PostcardMode.CARTOON.key to it) }
                wikiState.album.values.forEach { add(PostcardMode.WIKIMEDIA.key to it) }
            }

            // Write in batches of 400 to stay safely below Firestore's 500-op batch limit
            allRecords.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (modeKey, rec) ->
                    val safeCardId = rec.cardId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80)
                    val stampDocId = "${modeKey}_$safeCardId".take(128)
                    val ref = stampsCol.document(stampDocId)
                    if (existingIds.contains(stampDocId)) {
                        batch.update(
                            ref,
                            mapOf(
                                "bestScore" to rec.bestScore.coerceIn(0, 2000),
                                "bestDistanceKm" to rec.bestDistanceKm.coerceIn(0.0, 25_000.0),
                                "lastPlayedDate" to rec.lastPlayedDate.ifBlank { "2026-12-30" }.take(20),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    } else {
                        batch.set(
                            ref,
                            mapOf(
                                "userId" to uid,
                                "cardId" to rec.cardId.take(80),
                                "modeKey" to modeKey,
                                "bestScore" to rec.bestScore.coerceIn(0, 2000),
                                "bestDistanceKm" to rec.bestDistanceKm.coerceIn(0.0, 25_000.0),
                                "lastPlayedDate" to rec.lastPlayedDate.ifBlank { "2026-12-30" }.take(20),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                }
                batch.commit().await()
            }

            Result.success(allRecords.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun restoreFromCloud(storage: GameStorage): Result<Int> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            currentPath = userRef.path
            val profileSnap = userRef.get().await()
            if (!profileSnap.exists()) {
                return Result.success(0)
            }

            val data = profileSnap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: emptyMap()
            (data["travelerName"] as? String)?.takeIf { it.isNotBlank() }?.let { storage.setTravelerName(it) }
            (data["passportNumber"] as? String)?.takeIf { it.isNotBlank() }?.let { storage.setPassportNumber(it) }
            (data["streakFreezes"] as? Number)?.toInt()?.let {
                storage.setStreakFreezes(maxOf(storage.getStreakFreezes(), it))
            }
            (data["bonusTriviaPoints"] as? Number)?.toInt()?.let {
                storage.setBonusTriviaPoints(maxOf(storage.getBonusTriviaPoints(), it))
            }
            val cloudFavs = (data["favoriteCardIds"] as? List<*>)?.mapNotNull { it as? String }?.toSet() ?: emptySet()
            if (cloudFavs.isNotEmpty()) {
                storage.setFavoriteCardIds(storage.getFavoriteCardIds() + cloudFavs)
            }
            (data["useMiles"] as? Boolean)?.let { storage.setUseMiles(it) }
            (data["soundEnabled"] as? Boolean)?.let { storage.setSoundEnabled(it) }
            (data["themeStyleKey"] as? String)?.let { storage.setThemeStyle(AppThemeStyle.fromKey(it)) }

            val cartoonStreak = (data["cartoonStreakCount"] as? Number)?.toInt() ?: 0
            val cartoonLastDate = data["cartoonLastCompletedDate"] as? String
            val wikiStreak = (data["wikimediaStreakCount"] as? Number)?.toInt() ?: 0
            val wikiLastDate = data["wikimediaLastCompletedDate"] as? String

            val stampsCol = userRef.collection("stamps")
            currentPath = stampsCol.path
            val stampsSnap = stampsCol.get().await()
            val cartoonRecords = mutableListOf<AlbumRecord>()
            val wikiRecords = mutableListOf<AlbumRecord>()

            stampsSnap.documents.forEach { doc ->
                val sd = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@forEach
                val cardId = sd["cardId"] as? String ?: return@forEach
                val modeKey = sd["modeKey"] as? String ?: return@forEach
                val record = AlbumRecord(
                    cardId = cardId,
                    modeKey = modeKey,
                    bestScore = (sd["bestScore"] as? Number)?.toInt() ?: 0,
                    bestDistanceKm = (sd["bestDistanceKm"] as? Number)?.toDouble() ?: 0.0,
                    lastPlayedDate = (sd["lastPlayedDate"] as? String) ?: "2026-12-30",
                )
                if (modeKey == PostcardMode.WIKIMEDIA.key) {
                    wikiRecords.add(record)
                } else {
                    cartoonRecords.add(record)
                }
            }

            storage.mergeCloudRecords(PostcardMode.CARTOON, cartoonRecords, cartoonStreak, cartoonLastDate)
            storage.mergeCloudRecords(PostcardMode.WIKIMEDIA, wikiRecords, wikiStreak, wikiLastDate)

            Result.success(cartoonRecords.size + wikiRecords.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, currentPath)
            Result.failure(e)
        }
    }
}
