package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CloudUiState
import com.example.data.DualDbSyncStats
import com.example.data.MatchHistoryFilter
import com.example.data.MatchRecord
import com.example.data.UserCareerProfile
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OpponentCrimson
import com.example.ui.theme.OverdriveAmber
import com.example.ui.theme.PlayerCyan
import com.example.ui.theme.TelemetryBorder
import com.example.ui.theme.TelemetryCard
import com.example.ui.theme.VictoryEmerald
import com.example.ui.theme.WarRoomSlate

@Composable
fun CareerLedgerCard(
    profileState: CloudUiState<UserCareerProfile?>,
    matchesState: CloudUiState<List<MatchRecord>>,
    dualDbStats: DualDbSyncStats,
    matchFilter: MatchHistoryFilter,
    onSelectMatchFilter: (MatchHistoryFilter) -> Unit,
    onSyncPendingNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAllMatches by remember { mutableStateOf(false) }
    val hasPending = dualDbStats.pendingFirebaseCount > 0

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("career_ledger_card"),
        color = TelemetryCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Career Record",
                        tint = ChampionshipGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.career_ledger_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = ChampionshipGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    onClick = { if (hasPending) onSyncPendingNow() },
                    enabled = hasPending,
                    color = (if (hasPending) OverdriveAmber else VictoryEmerald).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        1.dp,
                        (if (hasPending) OverdriveAmber else VictoryEmerald).copy(alpha = 0.45f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (hasPending) Icons.Default.CloudUpload else Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = if (hasPending) OverdriveAmber else VictoryEmerald,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (hasPending) {
                                "SQL (${dualDbStats.pendingFirebaseCount} SYNC)"
                            } else {
                                "SQL + FIREBASE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasPending) OverdriveAmber else VictoryEmerald,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (profileState) {
                CloudUiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = ChampionshipGold,
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Querying SQLite & Firebase...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                        )
                    }
                }
                is CloudUiState.Error -> {
                    ErrorNoticeRow(message = profileState.message)
                }
                is CloudUiState.Success -> {
                    val profile = profileState.data
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CareerMetricTile(
                                label = "MATCHES",
                                value = "${profile?.matchesPlayed ?: 0}",
                                accent = InkPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            CareerMetricTile(
                                label = "W - L",
                                value = "${profile?.wins ?: 0} - ${profile?.losses ?: 0}",
                                accent = VictoryEmerald,
                                modifier = Modifier.weight(1f),
                            )
                            CareerMetricTile(
                                label = "WIN %",
                                value = "${profile?.winRatePercent ?: 0}%",
                                accent = PlayerCyan,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CareerMetricTile(
                                label = "STREAK",
                                value = "${profile?.currentWinStreak ?: 0} (Max ${profile?.bestWinStreak ?: 0})",
                                accent = ChampionshipGold,
                                modifier = Modifier.weight(1f),
                            )
                            CareerMetricTile(
                                label = "BEST COMBO",
                                value = "${profile?.bestCombo ?: 0}x",
                                accent = PlayerCyan,
                                modifier = Modifier.weight(1f),
                            )
                            CareerMetricTile(
                                label = "PIN / KO",
                                value = "${profile?.pinfallWins ?: 0} / ${profile?.knockoutWins ?: 0}",
                                accent = ChampionshipGold,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = null,
                        tint = PlayerCyan,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SQL MATCH LEDGER (${dualDbStats.totalSqlMatches})",
                        style = MaterialTheme.typography.labelSmall,
                        color = PlayerCyan,
                    )
                }

                if (matchesState is CloudUiState.Success && matchesState.data.size > 3) {
                    TextButton(
                        onClick = { showAllMatches = !showAllMatches },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = if (showAllMatches) "SHOW TOP 3" else "VIEW ALL (${matchesState.data.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampionshipGold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // SQL Filter Tabs (ALL / WINS / LOSSES)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MatchHistoryFilter.entries.forEach { option ->
                    val selected = option == matchFilter
                    Surface(
                        onClick = { onSelectMatchFilter(option) },
                        color = if (selected) PlayerCyan.copy(alpha = 0.18f) else ArenaObsidian.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) PlayerCyan else TelemetryBorder,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sql_filter_${option.name.lowercase()}"),
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) PlayerCyan else InkSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (matchesState) {
                CloudUiState.Loading -> {
                    Text(
                        text = "Loading match history...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                }
                is CloudUiState.Error -> {
                    ErrorNoticeRow(message = matchesState.message)
                }
                is CloudUiState.Success -> {
                    val matches = matchesState.data
                    if (matches.isEmpty()) {
                        Surface(
                            color = WarRoomSlate.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, TelemetryBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (matchFilter == MatchHistoryFilter.ALL) {
                                    "No bouts recorded yet. Enter the ring to log your first victory!"
                                } else {
                                    "No ${matchFilter.label.lowercase()} bouts found in local SQL ledger."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    } else {
                        val visibleMatches = if (showAllMatches) matches else matches.take(3)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            visibleMatches.forEach { match ->
                                MatchHistoryRow(match = match)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CareerMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ArenaObsidian.copy(alpha = 0.85f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, TelemetryBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MatchHistoryRow(match: MatchRecord) {
    val resultAccent = if (match.playerWon) VictoryEmerald else OpponentCrimson
    Surface(
        color = WarRoomSlate,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, resultAccent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        color = resultAccent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = if (match.playerWon) "WIN" else "LOSS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = resultAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = "${match.playerName} vs ${match.opponentName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = formatClock(match.durationSeconds.toFloat()),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampionshipGold,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${match.winMethod} • ${match.difficulty} • ${match.playerDamageDealt} DMG • ${match.maxCombo}x Combo",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
            )

            if (!match.aiBreakdown.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Scout Report: ${match.aiBreakdown}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlayerCyan,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ErrorNoticeRow(message: String) {
    Surface(
        color = DangerRed.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Sync warning",
                tint = DangerRed,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = DangerRed,
            )
        }
    }
}
