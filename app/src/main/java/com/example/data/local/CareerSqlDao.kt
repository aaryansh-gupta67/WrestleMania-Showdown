package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CareerSqlDao {

    @Query("SELECT * FROM sql_career_profiles WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<SqlCareerProfileEntity?>

    @Query("SELECT * FROM sql_career_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfileOnce(userId: String): SqlCareerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: SqlCareerProfileEntity)

    @Query("SELECT * FROM sql_match_records WHERE userId = :userId ORDER BY createdAtMillis DESC LIMIT :limit")
    fun observeRecentMatches(userId: String, limit: Int = 25): Flow<List<SqlMatchRecordEntity>>

    @Query(
        "SELECT * FROM sql_match_records " +
            "WHERE userId = :userId AND playerWon = :wonOnly " +
            "ORDER BY createdAtMillis DESC LIMIT :limit"
    )
    fun observeFilteredMatches(
        userId: String,
        wonOnly: Boolean,
        limit: Int = 25,
    ): Flow<List<SqlMatchRecordEntity>>

    @Query("SELECT COUNT(*) FROM sql_match_records WHERE userId = :userId")
    fun observeTotalMatchCount(userId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM sql_match_records WHERE userId = :userId AND syncedToFirebase = 0")
    fun observePendingSyncCount(userId: String): Flow<Int>

    @Query("SELECT * FROM sql_match_records WHERE userId = :userId AND syncedToFirebase = 0 ORDER BY createdAtMillis ASC")
    suspend fun getPendingSyncMatches(userId: String): List<SqlMatchRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatch(match: SqlMatchRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatches(matches: List<SqlMatchRecordEntity>)

    @Query("UPDATE sql_match_records SET syncedToFirebase = 1 WHERE id = :matchId")
    suspend fun markMatchSynced(matchId: String)

    @Query("UPDATE sql_match_records SET aiBreakdown = :breakdown, updatedAtMillis = :updatedAtMillis WHERE id = :matchId")
    suspend fun updateAiBreakdown(matchId: String, breakdown: String, updatedAtMillis: Long)
}
