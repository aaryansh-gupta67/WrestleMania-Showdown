package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserCareerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Contender",
    val favoriteSuperstarId: String = "apex",
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val pinfallWins: Int = 0,
    val knockoutWins: Int = 0,
    val bestCombo: Int = 0,
    val totalDamageDealt: Int = 0,
    val currentWinStreak: Int = 0,
    val bestWinStreak: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val winRatePercent: Int
        get() = if (matchesPlayed > 0) ((wins * 100f) / matchesPlayed).toInt() else 0
}

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val playerName: String = "",
    val opponentName: String = "",
    val difficulty: String = "CONTENDER",
    val playerWon: Boolean = false,
    val winMethod: String = "3-COUNT PINFALL",
    val durationSeconds: Int = 0,
    val playerDamageDealt: Int = 0,
    val aiDamageDealt: Int = 0,
    val maxCombo: Int = 0,
    val nearFalls: Int = 0,
    val aiBreakdown: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}
