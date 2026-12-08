package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiPanelState
import com.example.game.CloudMatchSaveState
import com.example.game.MatchOutcome
import com.example.ui.components.formatClock
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OpponentCrimson
import com.example.ui.theme.PlayerCyan
import com.example.ui.theme.TelemetryBorder
import com.example.ui.theme.TelemetryCard
import com.example.ui.theme.VictoryEmerald
import com.example.ui.theme.WarRoomSlate
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.TextButton

@Composable
fun PostMatchOverlay(
    outcome: MatchOutcome,
    postMatchAiState: AiPanelState,
    cloudSaveState: CloudMatchSaveState,
    onRetryCloudSave: () -> Unit,
    onRequestAiAnalysis: () -> Unit,
    onRematch: () -> Unit,
    onBackToMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (outcome.winnerIsPlayer) VictoryEmerald else OpponentCrimson

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ArenaObsidian.copy(alpha = 0.78f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .testTag("post_match_modal"),
            color = WarRoomSlate,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, accent),
            shadowElevation = 18.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = "Championship outcome",
                    tint = if (outcome.winnerIsPlayer) ChampionshipGold else OpponentCrimson,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (outcome.winnerIsPlayer) "CHAMPION CROWNED!" else "DOWN FOR THE 3-COUNT",
                    style = MaterialTheme.typography.headlineLarge,
                    color = accent,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${outcome.winnerName} DEF. ${outcome.loserName} • ${outcome.winMethod.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(10.dp))

                CloudSyncBanner(
                    cloudSaveState = cloudSaveState,
                    onRetry = onRetryCloudSave,
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Mission Control Match Telemetry Summary
                Surface(
                    color = TelemetryCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TelemetryBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TelemetryStatRow("MATCH TIME", formatClock(outcome.telemetry.elapsedSeconds))
                        TelemetryStatRow("STRIKES LANDED", "${outcome.telemetry.playerStrikesLanded}")
                        TelemetryStatRow("GRAPPLES / FINISHERS", "${outcome.telemetry.playerGrapplesLanded}")
                        TelemetryStatRow("MAX COMBO", "${outcome.telemetry.playerMaxCombo}X")
                        TelemetryStatRow("DAMAGE DEALT", "${outcome.telemetry.playerDamageDealt} HP")
                        TelemetryStatRow("NEAR FALLS", "${outcome.telemetry.nearFalls}")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Gemini Post-Match Ringside Analyst Card
                Surface(
                    color = TelemetryCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PlayerCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = PlayerCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "GEMINI RINGSIDE BREAKDOWN",
                                style = MaterialTheme.typography.labelSmall,
                                color = PlayerCyan,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))

                        when (postMatchAiState) {
                            AiPanelState.Idle -> {
                                OutlinedButton(
                                    onClick = onRequestAiAnalysis,
                                    border = BorderStroke(1.dp, PlayerCyan),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("post_match_ai_button"),
                                ) {
                                    Text(
                                        text = "ANALYZE MATCH TELEMETRY",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PlayerCyan,
                                    )
                                }
                            }
                            AiPanelState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = PlayerCyan,
                                        strokeWidth = 2.dp,
                                    )
                                    Text(
                                        text = "Compiling ringside report...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PlayerCyan,
                                    )
                                }
                            }
                            is AiPanelState.Streaming -> {
                                Text(
                                    text = postMatchAiState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkPrimary,
                                )
                            }
                            is AiPanelState.Success -> {
                                Text(
                                    text = postMatchAiState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkPrimary,
                                )
                            }
                            is AiPanelState.Error -> {
                                Text(
                                    text = postMatchAiState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DangerRed,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = onRequestAiAnalysis,
                                    border = BorderStroke(1.dp, PlayerCyan),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "RETRY ANALYSIS",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PlayerCyan,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onBackToMenu,
                        border = BorderStroke(1.dp, TelemetryBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("post_match_menu_button"),
                    ) {
                        Icon(Icons.Default.Home, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.menu_cta),
                            style = MaterialTheme.typography.labelLarge,
                            color = InkPrimary,
                        )
                    }

                    Button(
                        onClick = onRematch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChampionshipGold,
                            contentColor = ArenaObsidian,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("post_match_rematch_button"),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.rematch_cta),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryStatRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = PlayerCyan,
        )
    }
}

@Composable
private fun CloudSyncBanner(
    cloudSaveState: CloudMatchSaveState,
    onRetry: () -> Unit,
) {
    when (cloudSaveState) {
        CloudMatchSaveState.Idle -> Unit
        CloudMatchSaveState.Saving -> {
            Surface(
                color = PlayerCyan.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, PlayerCyan.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = PlayerCyan,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Saving match to SQLite & Firebase...",
                        style = MaterialTheme.typography.labelSmall,
                        color = PlayerCyan,
                    )
                }
            }
        }
        is CloudMatchSaveState.Saved -> {
            Surface(
                color = VictoryEmerald.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, VictoryEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = VictoryEmerald,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SAVED TO SQLITE & FIREBASE CLOUD",
                        style = MaterialTheme.typography.labelSmall,
                        color = VictoryEmerald,
                    )
                }
            }
        }
        is CloudMatchSaveState.Error -> {
            Surface(
                color = DangerRed.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = DangerRed,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Saved to SQL • Cloud sync pending",
                            style = MaterialTheme.typography.labelSmall,
                            color = DangerRed,
                        )
                    }
                    TextButton(onClick = onRetry) {
                        Text(
                            text = "RETRY",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampionshipGold,
                        )
                    }
                }
            }
        }
    }
}
