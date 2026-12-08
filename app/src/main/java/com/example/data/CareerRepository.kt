package com.example.data

import android.content.Context
import com.example.R
import com.example.game.Difficulty
import com.example.game.MatchOutcome
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val VALID_SUPERSTAR_IDS = setOf("apex", "spectre", "kane", "viper")
private val VALID_DIFFICULTIES = setOf("ROOKIE", "CONTENDER", "LEGEND")
private val VALID_WIN_METHODS = setOf("3-COUNT PINFALL", "KNOCKOUT")

class CareerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth,
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Google Sign-In is required to access Firestore.")
    }

    private fun sanitizeName(raw: String, fallback: String): String {
        val cleaned = raw.trim().take(40)
        return cleaned.ifEmpty { fallback }
    }

    private fun sanitizeSuperstarId(raw: String): String {
        return if (raw in VALID_SUPERSTAR_IDS) raw else "apex"
    }

    fun observeProfile(userId: String): Flow<UserCareerProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            UserCareerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    fun observeRecentMatches(userId: String, limit: Long = 15L): Flow<List<MatchRecord>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/matches"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("matches")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MatchRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw (firestoreError ?: error)
                }
        )
    }

    suspend fun ensureProfileExists(
        displayName: String,
        favoriteSuperstarId: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("users").document(uid)
            docPath = profileRef.path
            val safeName = sanitizeName(displayName, "Contender")
            val safeStar = sanitizeSuperstarId(favoriteSuperstarId)

            db.runTransaction { tx ->
                val snap = tx.get(profileRef)
                if (!snap.exists()) {
                    val payload = mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "favoriteSuperstarId" to safeStar,
                        "matchesPlayed" to 0,
                        "wins" to 0,
                        "losses" to 0,
                        "pinfallWins" to 0,
                        "knockoutWins" to 0,
                        "bestCombo" to 0,
                        "totalDamageDealt" to 0,
                        "currentWinStreak" to 0,
                        "bestWinStreak" to 0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    tx.set(profileRef, payload)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFavoriteSuperstar(
        superstarId: String,
        displayName: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("users").document(uid)
            docPath = profileRef.path
            val safeStar = sanitizeSuperstarId(superstarId)
            val safeName = sanitizeName(displayName, "Contender")

            db.runTransaction { tx ->
                val snap = tx.get(profileRef)
                if (!snap.exists()) {
                    tx.set(
                        profileRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to safeName,
                            "favoriteSuperstarId" to safeStar,
                            "matchesPlayed" to 0,
                            "wins" to 0,
                            "losses" to 0,
                            "pinfallWins" to 0,
                            "knockoutWins" to 0,
                            "bestCombo" to 0,
                            "totalDamageDealt" to 0,
                            "currentWinStreak" to 0,
                            "bestWinStreak" to 0,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    tx.update(
                        profileRef,
                        mapOf(
                            "favoriteSuperstarId" to safeStar,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordCompletedMatch(
        outcome: MatchOutcome,
        difficulty: Difficulty,
        displayName: String,
        favoriteSuperstarId: String,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/matches"
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("users").document(uid)
            val matchRef = profileRef.collection("matches").document()
            docPath = matchRef.path

            val safeDisplayName = sanitizeName(displayName, "Contender")
            val safeStar = sanitizeSuperstarId(favoriteSuperstarId)

            val playerName = sanitizeName(
                if (outcome.winnerIsPlayer) outcome.winnerName else outcome.loserName,
                "APEX TITAN",
            )
            val opponentName = sanitizeName(
                if (outcome.winnerIsPlayer) outcome.loserName else outcome.winnerName,
                "CPU RIVAL",
            )
            val diffValue = if (difficulty.name in VALID_DIFFICULTIES) difficulty.name else "CONTENDER"
            val winMethodValue = if (outcome.winMethod.label in VALID_WIN_METHODS) {
                outcome.winMethod.label
            } else {
                "3-COUNT PINFALL"
            }

            val durationSec = outcome.telemetry.elapsedSeconds.toInt().coerceIn(0, 86400)
            val pDmg = outcome.telemetry.playerDamageDealt.coerceIn(0, 100000)
            val aiDmg = outcome.telemetry.aiDamageDealt.coerceIn(0, 100000)
            val maxCombo = outcome.telemetry.playerMaxCombo.coerceIn(0, 10000)
            val nearFalls = outcome.telemetry.nearFalls.coerceIn(0, 1000)
            val won = outcome.winnerIsPlayer
            val isPinfallWin = won && winMethodValue == "3-COUNT PINFALL"
            val isKoWin = won && winMethodValue == "KNOCKOUT"

            db.runTransaction { tx ->
                val snap = tx.get(profileRef)
                val existingData = snap.data

                val prevPlayed = (existingData?.get("matchesPlayed") as? Number)?.toInt() ?: 0
                val prevWins = (existingData?.get("wins") as? Number)?.toInt() ?: 0
                val prevLosses = (existingData?.get("losses") as? Number)?.toInt() ?: 0
                val prevPinfallWins = (existingData?.get("pinfallWins") as? Number)?.toInt() ?: 0
                val prevKoWins = (existingData?.get("knockoutWins") as? Number)?.toInt() ?: 0
                val prevBestCombo = (existingData?.get("bestCombo") as? Number)?.toInt() ?: 0
                val prevTotalDmg = (existingData?.get("totalDamageDealt") as? Number)?.toInt() ?: 0
                val prevStreak = (existingData?.get("currentWinStreak") as? Number)?.toInt() ?: 0
                val prevBestStreak = (existingData?.get("bestWinStreak") as? Number)?.toInt() ?: 0

                val nextPlayed = (prevPlayed + 1).coerceIn(0, 1_000_000)
                val nextWins = (prevWins + if (won) 1 else 0).coerceIn(0, 1_000_000)
                val nextLosses = (prevLosses + if (won) 0 else 1).coerceIn(0, 1_000_000)
                val nextPinWins = (prevPinfallWins + if (isPinfallWin) 1 else 0).coerceIn(0, 1_000_000)
                val nextKoWins = (prevKoWins + if (isKoWin) 1 else 0).coerceIn(0, 1_000_000)
                val nextBestCombo = maxOf(prevBestCombo, maxCombo).coerceIn(0, 10_000)
                val nextTotalDmg = (prevTotalDmg.toLong() + pDmg.toLong()).coerceIn(0L, 100_000_000L).toInt()
                val nextStreak = if (won) (prevStreak + 1).coerceIn(0, 1_000_000) else 0
                val nextBestStreak = maxOf(prevBestStreak, nextStreak).coerceIn(0, 1_000_000)

                if (!snap.exists()) {
                    tx.set(
                        profileRef,
                        mapOf(
                            "userId" to uid,
                            "displayName" to safeDisplayName,
                            "favoriteSuperstarId" to safeStar,
                            "matchesPlayed" to nextPlayed,
                            "wins" to nextWins,
                            "losses" to nextLosses,
                            "pinfallWins" to nextPinWins,
                            "knockoutWins" to nextKoWins,
                            "bestCombo" to nextBestCombo,
                            "totalDamageDealt" to nextTotalDmg,
                            "currentWinStreak" to nextStreak,
                            "bestWinStreak" to nextBestStreak,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                } else {
                    tx.update(
                        profileRef,
                        mapOf(
                            "favoriteSuperstarId" to safeStar,
                            "matchesPlayed" to nextPlayed,
                            "wins" to nextWins,
                            "losses" to nextLosses,
                            "pinfallWins" to nextPinWins,
                            "knockoutWins" to nextKoWins,
                            "bestCombo" to nextBestCombo,
                            "totalDamageDealt" to nextTotalDmg,
                            "currentWinStreak" to nextStreak,
                            "bestWinStreak" to nextBestStreak,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }

                val matchPayload: Map<String, Any> = mapOf(
                    "playerName" to playerName,
                    "opponentName" to opponentName,
                    "difficulty" to diffValue,
                    "playerWon" to won,
                    "winMethod" to winMethodValue,
                    "durationSeconds" to durationSec,
                    "playerDamageDealt" to pDmg,
                    "aiDamageDealt" to aiDmg,
                    "maxCombo" to maxCombo,
                    "nearFalls" to nearFalls,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )

                tx.set(matchRef, matchPayload)
            }.await()

            Result.success(matchRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun attachAiBreakdown(matchId: String, breakdownText: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/matches/$matchId"
        return try {
            val uid = requireUserId()
            require(matchId.isNotBlank()) { "Match ID must not be blank" }
            val trimmed = breakdownText.trim().take(1500)
            if (trimmed.isEmpty()) return Result.success(Unit)

            val matchRef = db.collection("users").document(uid)
                .collection("matches").document(matchId)
            docPath = matchRef.path
            matchRef.update(
                mapOf(
                    "aiBreakdown" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
