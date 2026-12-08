package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.MatchRecord
import com.example.data.UserCareerProfile
import com.google.firebase.Timestamp
import java.util.Date

@Entity(tableName = "sql_career_profiles")
data class SqlCareerProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val favoriteSuperstarId: String,
    val matchesPlayed: Int,
    val wins: Int,
    val losses: Int,
    val pinfallWins: Int,
    val knockoutWins: Int,
    val bestCombo: Int,
    val totalDamageDealt: Int,
    val currentWinStreak: Int,
    val bestWinStreak: Int,
    val syncedToFirebase: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    fun toDomain(): UserCareerProfile = UserCareerProfile(
        id = userId,
        userId = userId,
        displayName = displayName,
        favoriteSuperstarId = favoriteSuperstarId,
        matchesPlayed = matchesPlayed,
        wins = wins,
        losses = losses,
        pinfallWins = pinfallWins,
        knockoutWins = knockoutWins,
        bestCombo = bestCombo,
        totalDamageDealt = totalDamageDealt,
        currentWinStreak = currentWinStreak,
        bestWinStreak = bestWinStreak,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis)),
    )
}

@Entity(
    tableName = "sql_match_records",
    indices = [Index(value = ["userId", "createdAtMillis"])],
)
data class SqlMatchRecordEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val playerName: String,
    val opponentName: String,
    val difficulty: String,
    val playerWon: Boolean,
    val winMethod: String,
    val durationSeconds: Int,
    val playerDamageDealt: Int,
    val aiDamageDealt: Int,
    val maxCombo: Int,
    val nearFalls: Int,
    val aiBreakdown: String? = null,
    val syncedToFirebase: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    fun toDomain(): MatchRecord = MatchRecord(
        id = id,
        playerName = playerName,
        opponentName = opponentName,
        difficulty = difficulty,
        playerWon = playerWon,
        winMethod = winMethod,
        durationSeconds = durationSeconds,
        playerDamageDealt = playerDamageDealt,
        aiDamageDealt = aiDamageDealt,
        maxCombo = maxCombo,
        nearFalls = nearFalls,
        aiBreakdown = aiBreakdown,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis)),
    )
}

fun UserCareerProfile.toSqlEntity(
    fallbackUserId: String,
    syncedToFirebase: Boolean,
): SqlCareerProfileEntity {
    val uid = userId.ifBlank { fallbackUserId }
    val now = System.currentTimeMillis()
    return SqlCareerProfileEntity(
        userId = uid,
        displayName = displayName,
        favoriteSuperstarId = favoriteSuperstarId,
        matchesPlayed = matchesPlayed,
        wins = wins,
        losses = losses,
        pinfallWins = pinfallWins,
        knockoutWins = knockoutWins,
        bestCombo = bestCombo,
        totalDamageDealt = totalDamageDealt,
        currentWinStreak = currentWinStreak,
        bestWinStreak = bestWinStreak,
        syncedToFirebase = syncedToFirebase,
        createdAtMillis = createdAt?.toDate()?.time ?: now,
        updatedAtMillis = updatedAt?.toDate()?.time ?: now,
    )
}

fun MatchRecord.toSqlEntity(
    userId: String,
    syncedToFirebase: Boolean,
): SqlMatchRecordEntity {
    val now = System.currentTimeMillis()
    return SqlMatchRecordEntity(
        id = id,
        userId = userId,
        playerName = playerName,
        opponentName = opponentName,
        difficulty = difficulty,
        playerWon = playerWon,
        winMethod = winMethod,
        durationSeconds = durationSeconds,
        playerDamageDealt = playerDamageDealt,
        aiDamageDealt = aiDamageDealt,
        maxCombo = maxCombo,
        nearFalls = nearFalls,
        aiBreakdown = aiBreakdown,
        syncedToFirebase = syncedToFirebase,
        createdAtMillis = createdAt?.toDate()?.time ?: now,
        updatedAtMillis = updatedAt?.toDate()?.time ?: now,
    )
}
