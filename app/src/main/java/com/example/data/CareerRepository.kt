package com.example.data

import android.content.Context
import com.example.R
import com.example.data.local.CareerSqlDao
import com.example.data.local.ShowdownSqlDatabase
import com.example.data.local.SqlCareerProfileEntity
import com.example.data.local.SqlMatchRecordEntity
import com.example.data.local.toSqlEntity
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

private val VALID_SUPERSTAR_IDS = setOf("apex", "spectre", "kane", "viper")
private val VALID_DIFFICULTIES = setOf("ROOKIE", "CONTENDER", "LEGEND")
private val VALID_WIN_METHODS = setOf("3-COUNT PINFALL", "KNOCKOUT")

enum class MatchHistoryFilter(val label: String) {
    ALL("ALL"),
    WINS("WINS"),
    LOSSES("LOSSES"),
}

data class DualDbSyncStats(
    val totalSqlMatches: Int = 0,
    val pendingFirebaseCount: Int = 0,
)

class CareerRepository(
    private val db: FirebaseFirestore,
    private val sqlDao: CareerSqlDao,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        sqlDao = ShowdownSqlDatabase.getInstance(context.applicationContext).careerSqlDao(),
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

    private fun generateValidDocId(): String {
        return UUID.randomUUID().toString().replace("-", "").take(20)
    }

    /**
     * Observes local SQLite profile while keeping it synchronized with Firestore snapshots.
     */
    fun observeProfile(userId: String): Flow<UserCareerProfile?> {
        if (userId.isBlank()) return flow { emit(null) }
        return sqlDao.observeProfile(userId).map { it?.toDomain() }
    }

    /**
     * Queries local Room SQLite match records with SQL WHERE / ORDER BY filtering.
     */
    fun observeRecentMatches(
        userId: String,
        filter: MatchHistoryFilter = MatchHistoryFilter.ALL,
        limit: Int = 25,
    ): Flow<List<MatchRecord>> {
        if (userId.isBlank()) return flow { emit(emptyList()) }
        val sourceFlow = when (filter) {
            MatchHistoryFilter.ALL -> sqlDao.observeRecentMatches(userId, limit)
            MatchHistoryFilter.WINS -> sqlDao.observeFilteredMatches(userId, wonOnly = true, limit = limit)
            MatchHistoryFilter.LOSSES -> sqlDao.observeFilteredMatches(userId, wonOnly = false, limit = limit)
        }
        return sourceFlow.map { entities -> entities.map { it.toDomain() } }
    }

    fun observeDualDbStats(userId: String): Flow<DualDbSyncStats> {
        if (userId.isBlank()) return flow { emit(DualDbSyncStats()) }
        return combine(
            sqlDao.observeTotalMatchCount(userId),
            sqlDao.observePendingSyncCount(userId),
        ) { total, pending ->
            DualDbSyncStats(
                totalSqlMatches = total,
                pendingFirebaseCount = pending,
            )
        }
    }

    /**
     * Streams remote Firestore profile changes into local SQLite storage.
     */
    fun streamCloudProfileToSql(userId: String): Flow<Unit> = flow {
        if (userId.isBlank()) return@flow
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        val cloudProfile = snapshot.toObject(
                            UserCareerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                        if (cloudProfile != null) {
                            val local = sqlDao.getProfileOnce(userId)
                            if (local == null || cloudProfile.matchesPlayed >= local.matchesPlayed) {
                                sqlDao.upsertProfile(
                                    cloudProfile.toSqlEntity(
                                        fallbackUserId = userId,
                                        syncedToFirebase = true,
                                    )
                                )
                            }
                        }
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

    /**
     * Streams remote Firestore matches into local SQLite storage.
     */
    fun streamCloudMatchesToSql(userId: String, limit: Long = 25L): Flow<Unit> = flow {
        if (userId.isBlank()) return@flow
        val path = "users/$userId/matches"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("matches")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
                .snapshots()
                .map { snapshot ->
                    val cloudMatches = snapshot.toObjects(
                        MatchRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                    if (cloudMatches.isNotEmpty()) {
                        val entities = cloudMatches.mapNotNull { record ->
                            if (record.id.isBlank()) null
                            else record.toSqlEntity(userId = userId, syncedToFirebase = true)
                        }
                        if (entities.isNotEmpty()) {
                            sqlDao.upsertMatches(entities)
                        }
                    }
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
        userId: String,
        displayName: String,
        favoriteSuperstarId: String,
    ): Result<Unit> {
        val safeName = sanitizeName(displayName, "Contender")
        val safeStar = sanitizeSuperstarId(favoriteSuperstarId)

        // Ensure immediate local SQLite row exists
        if (userId.isNotBlank() && sqlDao.getProfileOnce(userId) == null) {
            sqlDao.upsertProfile(
                SqlCareerProfileEntity(
                    userId = userId,
                    displayName = safeName,
                    favoriteSuperstarId = safeStar,
                    matchesPlayed = 0,
                    wins = 0,
                    losses = 0,
                    pinfallWins = 0,
                    knockoutWins = 0,
                    bestCombo = 0,
                    totalDamageDealt = 0,
                    currentWinStreak = 0,
                    bestWinStreak = 0,
                    syncedToFirebase = false,
                )
            )
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("users").document(uid)
            docPath = profileRef.path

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
        userId: String,
        superstarId: String,
        displayName: String,
    ): Result<Unit> {
        val safeStar = sanitizeSuperstarId(superstarId)
        val safeName = sanitizeName(displayName, "Contender")
        val now = System.currentTimeMillis()

        // Update local SQLite immediately
        if (userId.isNotBlank()) {
            val existing = sqlDao.getProfileOnce(userId)
            val updatedLocal = existing?.copy(
                favoriteSuperstarId = safeStar,
                syncedToFirebase = false,
                updatedAtMillis = now,
            ) ?: SqlCareerProfileEntity(
                userId = userId,
                displayName = safeName,
                favoriteSuperstarId = safeStar,
                matchesPlayed = 0,
                wins = 0,
                losses = 0,
                pinfallWins = 0,
                knockoutWins = 0,
                bestCombo = 0,
                totalDamageDealt = 0,
                currentWinStreak = 0,
                bestWinStreak = 0,
                syncedToFirebase = false,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            sqlDao.upsertProfile(updatedLocal)
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("users").document(uid)
            docPath = profileRef.path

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

            if (userId.isNotBlank()) {
                sqlDao.getProfileOnce(userId)?.let {
                    sqlDao.upsertProfile(it.copy(syncedToFirebase = true))
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Persists match telemetry to local Room SQLite first, then syncs to Firebase Firestore.
     */
    suspend fun recordCompletedMatch(
        userId: String,
        outcome: MatchOutcome,
        difficulty: Difficulty,
        displayName: String,
        favoriteSuperstarId: String,
    ): Result<String> {
        val matchId = generateValidDocId()
        val now = System.currentTimeMillis()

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

        // 1. Write immediately to local Room SQLite database
        if (userId.isNotBlank()) {
            val localMatch = SqlMatchRecordEntity(
                id = matchId,
                userId = userId,
                playerName = playerName,
                opponentName = opponentName,
                difficulty = diffValue,
                playerWon = won,
                winMethod = winMethodValue,
                durationSeconds = durationSec,
                playerDamageDealt = pDmg,
                aiDamageDealt = aiDmg,
                maxCombo = maxCombo,
                nearFalls = nearFalls,
                aiBreakdown = null,
                syncedToFirebase = false,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            sqlDao.upsertMatch(localMatch)

            val prev = sqlDao.getProfileOnce(userId)
            val nextStreak = if (won) ((prev?.currentWinStreak ?: 0) + 1).coerceIn(0, 1_000_000) else 0
            val updatedLocalProfile = SqlCareerProfileEntity(
                userId = userId,
                displayName = safeDisplayName,
                favoriteSuperstarId = safeStar,
                matchesPlayed = ((prev?.matchesPlayed ?: 0) + 1).coerceIn(0, 1_000_000),
                wins = ((prev?.wins ?: 0) + if (won) 1 else 0).coerceIn(0, 1_000_000),
                losses = ((prev?.losses ?: 0) + if (won) 0 else 1).coerceIn(0, 1_000_000),
                pinfallWins = ((prev?.pinfallWins ?: 0) + if (isPinfallWin) 1 else 0).coerceIn(0, 1_000_000),
                knockoutWins = ((prev?.knockoutWins ?: 0) + if (isKoWin) 1 else 0).coerceIn(0, 1_000_000),
                bestCombo = maxOf(prev?.bestCombo ?: 0, maxCombo).coerceIn(0, 10_000),
                totalDamageDealt = (((prev?.totalDamageDealt ?: 0).toLong() + pDmg.toLong()).coerceIn(0L, 100_000_000L)).toInt(),
                currentWinStreak = nextStreak,
                bestWinStreak = maxOf(prev?.bestWinStreak ?: 0, nextStreak).coerceIn(0, 1_000_000),
                syncedToFirebase = false,
                createdAtMillis = prev?.createdAtMillis ?: now,
                updatedAtMillis = now,
            )
            sqlDao.upsertProfile(updatedLocalProfile)
        }

        // 2. Sync to Firebase Firestore
        return syncPendingSqlToFirebase(
            userId = userId,
            displayName = safeDisplayName,
            favoriteSuperstarId = safeStar,
        ).map { matchId }
    }

    /**
     * Pushes any unsynced local SQLite match rows to Firebase Firestore atomically.
     */
    suspend fun syncPendingSqlToFirebase(
        userId: String,
        displayName: String,
        favoriteSuperstarId: String,
    ): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/matches"
        return try {
            val uid = requireUserId()
            val pending = sqlDao.getPendingSyncMatches(uid)
            if (pending.isEmpty()) return Result.success(0)

            val profileRef = db.collection("users").document(uid)
            val safeDisplayName = sanitizeName(displayName, "Contender")
            val safeStar = sanitizeSuperstarId(favoriteSuperstarId)

            var syncedCount = 0
            for (localMatch in pending) {
                val matchRef = profileRef.collection("matches").document(localMatch.id)
                docPath = matchRef.path
                val isPinfallWin = localMatch.playerWon && localMatch.winMethod == "3-COUNT PINFALL"
                val isKoWin = localMatch.playerWon && localMatch.winMethod == "KNOCKOUT"

                db.runTransaction { tx ->
                    val matchSnap = tx.get(matchRef)
                    if (matchSnap.exists()) return@runTransaction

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
                    val nextWins = (prevWins + if (localMatch.playerWon) 1 else 0).coerceIn(0, 1_000_000)
                    val nextLosses = (prevLosses + if (localMatch.playerWon) 0 else 1).coerceIn(0, 1_000_000)
                    val nextPinWins = (prevPinfallWins + if (isPinfallWin) 1 else 0).coerceIn(0, 1_000_000)
                    val nextKoWins = (prevKoWins + if (isKoWin) 1 else 0).coerceIn(0, 1_000_000)
                    val nextBestCombo = maxOf(prevBestCombo, localMatch.maxCombo).coerceIn(0, 10_000)
                    val nextTotalDmg = (prevTotalDmg.toLong() + localMatch.playerDamageDealt.toLong())
                        .coerceIn(0L, 100_000_000L).toInt()
                    val nextStreak = if (localMatch.playerWon) (prevStreak + 1).coerceIn(0, 1_000_000) else 0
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

                    val matchPayload = mutableMapOf<String, Any>(
                        "playerName" to localMatch.playerName,
                        "opponentName" to localMatch.opponentName,
                        "difficulty" to localMatch.difficulty,
                        "playerWon" to localMatch.playerWon,
                        "winMethod" to localMatch.winMethod,
                        "durationSeconds" to localMatch.durationSeconds,
                        "playerDamageDealt" to localMatch.playerDamageDealt,
                        "aiDamageDealt" to localMatch.aiDamageDealt,
                        "maxCombo" to localMatch.maxCombo,
                        "nearFalls" to localMatch.nearFalls,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    localMatch.aiBreakdown?.takeIf { it.isNotBlank() }?.let {
                        matchPayload["aiBreakdown"] = it.take(1500)
                    }

                    tx.set(matchRef, matchPayload)
                }.await()

                sqlDao.markMatchSynced(localMatch.id)
                syncedCount++
            }

            if (userId.isNotBlank()) {
                sqlDao.getProfileOnce(userId)?.let {
                    sqlDao.upsertProfile(it.copy(syncedToFirebase = true))
                }
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun attachAiBreakdown(matchId: String, breakdownText: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/matches/$matchId"
        val trimmed = breakdownText.trim().take(1500)
        if (trimmed.isEmpty()) return Result.success(Unit)

        // Update local SQLite immediately
        sqlDao.updateAiBreakdown(matchId, trimmed, System.currentTimeMillis())

        return try {
            val uid = requireUserId()
            require(matchId.isNotBlank()) { "Match ID must not be blank" }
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
