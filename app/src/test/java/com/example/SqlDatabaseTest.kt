package com.example

import com.example.data.MatchRecord
import com.example.data.UserCareerProfile
import com.example.data.local.SqlCareerProfileEntity
import com.example.data.local.SqlMatchRecordEntity
import com.example.data.local.toSqlEntity
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class SqlDatabaseTest {

    @Test
    fun `sql profile entity maps cleanly to and from domain career profile`() {
        val now = Date(1_700_000_000_000L)
        val cloudProfile = UserCareerProfile(
            id = "uid_123",
            userId = "uid_123",
            displayName = "ApexChamp",
            favoriteSuperstarId = "spectre",
            matchesPlayed = 10,
            wins = 7,
            losses = 3,
            pinfallWins = 6,
            knockoutWins = 1,
            bestCombo = 8,
            totalDamageDealt = 1240,
            currentWinStreak = 3,
            bestWinStreak = 4,
            createdAt = Timestamp(now),
            updatedAt = Timestamp(now),
        )

        val sqlEntity: SqlCareerProfileEntity = cloudProfile.toSqlEntity(
            fallbackUserId = "uid_123",
            syncedToFirebase = true,
        )
        assertTrue(sqlEntity.syncedToFirebase)
        assertEquals("spectre", sqlEntity.favoriteSuperstarId)

        val roundTrip = sqlEntity.toDomain()
        assertEquals(10, roundTrip.matchesPlayed)
        assertEquals(70, roundTrip.winRatePercent)
        assertEquals("ApexChamp", roundTrip.displayName)
    }

    @Test
    fun `sql match record preserves pending firebase sync flag and ai breakdown`() {
        val match = MatchRecord(
            id = "match_abc123",
            playerName = "TITAN VANCE",
            opponentName = "IRONCLAD KANE",
            difficulty = "LEGEND",
            playerWon = true,
            winMethod = "3-COUNT PINFALL",
            durationSeconds = 54,
            playerDamageDealt = 148,
            aiDamageDealt = 82,
            maxCombo = 6,
            nearFalls = 2,
            aiBreakdown = "Dominant grapple sequence.",
        )

        val localRow: SqlMatchRecordEntity = match.toSqlEntity(
            userId = "uid_123",
            syncedToFirebase = false,
        )
        assertFalse(localRow.syncedToFirebase)
        assertEquals("uid_123", localRow.userId)
        assertEquals("Dominant grapple sequence.", localRow.aiBreakdown)

        val restored = localRow.toDomain()
        assertEquals("TITAN VANCE", restored.playerName)
        assertEquals(148, restored.playerDamageDealt)
        assertEquals(2, restored.nearFalls)
    }
}
