package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiPanelState
import com.example.ai.CoachChatEntry
import com.example.ai.CoachProvider
import com.example.data.CloudUiState
import com.example.data.DualDbSyncStats
import com.example.data.MatchHistoryFilter
import com.example.data.MatchRecord
import com.example.data.UserCareerProfile
import com.example.game.Difficulty
import com.example.game.Superstar
import com.example.game.SuperstarRoster
import com.example.ui.components.CareerLedgerCard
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

@Composable
fun MenuScreen(
    userDisplayName: String,
    userEmail: String?,
    profileState: CloudUiState<UserCareerProfile?>,
    matchesState: CloudUiState<List<MatchRecord>>,
    dualDbStats: DualDbSyncStats,
    matchFilter: MatchHistoryFilter,
    selectedPlayer: Superstar,
    selectedOpponent: Superstar,
    difficulty: Difficulty,
    scoutState: AiPanelState,
    coachMessages: List<CoachChatEntry>,
    coachReplyState: AiPanelState,
    coachProvider: CoachProvider,
    onSelectMatchFilter: (MatchHistoryFilter) -> Unit,
    onSyncPendingNow: () -> Unit,
    onSelectPlayer: (Superstar) -> Unit,
    onSelectOpponent: (Superstar) -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onRequestScout: () -> Unit,
    onAskCoach: (String) -> Unit,
    onSelectCoachProvider: (CoachProvider) -> Unit,
    onStartMatch: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ArenaObsidian),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .padding(bottom = 24.dp),
        ) {
            // Cinematic Arena Hero Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_arena_hero_1796393988251),
                    contentDescription = "WrestleMania Showdown arena hero backdrop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    ArenaObsidian.copy(alpha = 0.25f),
                                    ArenaObsidian.copy(alpha = 0.72f),
                                    ArenaObsidian,
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_game_logo),
                        contentDescription = "WrestleMania Showdown official emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.5.dp, ChampionshipGold.copy(alpha = 0.85f), RoundedCornerShape(16.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(VictoryEmerald)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.mission_control_tag),
                                style = MaterialTheme.typography.labelSmall,
                                color = PlayerCyan,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "WRESTLEMANIA SHOWDOWN",
                            style = MaterialTheme.typography.displayMedium,
                            color = InkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "2D CANVAS ENGINE // TACTICAL MAIN EVENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampionshipGold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Signed-in Google Profile Strip + Sign Out
            AccountStatusStrip(
                displayName = userDisplayName,
                email = userEmail,
                onSignOut = onSignOut,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Main Event Matchup Banner
            MatchupPreviewBar(
                player = selectedPlayer,
                opponent = selectedOpponent,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // SQLite + Firebase Cloud Career Stats & Chronological Match Ledger
            CareerLedgerCard(
                profileState = profileState,
                matchesState = matchesState,
                dualDbStats = dualDbStats,
                matchFilter = matchFilter,
                onSelectMatchFilter = onSelectMatchFilter,
                onSyncPendingNow = onSyncPendingNow,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Gemini Tactical Scout & Corner Coach Card
            GeminiTacticalHubCard(
                scoutState = scoutState,
                coachMessages = coachMessages,
                coachReplyState = coachReplyState,
                coachProvider = coachProvider,
                onRequestScout = onRequestScout,
                onAskCoach = onAskCoach,
                onSelectCoachProvider = onSelectCoachProvider,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Player Roster Selection
            SectionLabel(
                title = stringResource(R.string.select_fighter),
                accent = PlayerCyan,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(SuperstarRoster.all, key = { "p_${it.id}" }) { star ->
                    SuperstarCard(
                        superstar = star,
                        selected = star.id == selectedPlayer.id,
                        selectionColor = PlayerCyan,
                        badgeText = if (star.id == selectedPlayer.id) "PLAYER 1" else star.styleTag,
                        onClick = { onSelectPlayer(star) },
                        modifier = Modifier.testTag("player_card_${star.id}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Opponent Roster Selection
            SectionLabel(
                title = stringResource(R.string.select_opponent),
                accent = OpponentCrimson,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(SuperstarRoster.all, key = { "o_${it.id}" }) { star ->
                    SuperstarCard(
                        superstar = star,
                        selected = star.id == selectedOpponent.id,
                        selectionColor = OpponentCrimson,
                        badgeText = if (star.id == selectedOpponent.id) "CPU RIVAL" else star.styleTag,
                        onClick = { onSelectOpponent(star) },
                        modifier = Modifier.testTag("opponent_card_${star.id}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // CPU AI Difficulty Selector
            SectionLabel(
                title = stringResource(R.string.difficulty_label),
                accent = ChampionshipGold,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Difficulty.entries.forEach { level ->
                    val isSelected = level == difficulty
                    Surface(
                        onClick = { onSelectDifficulty(level) },
                        color = if (isSelected) ChampionshipGold.copy(alpha = 0.2f) else TelemetryCard,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) ChampionshipGold else TelemetryBorder,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("difficulty_${level.name.lowercase()}"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp),
                        ) {
                            Text(
                                text = level.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) ChampionshipGold else InkSecondary,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Controls Briefing Card
            ControlsBriefingCard(modifier = Modifier.padding(horizontal = 16.dp))

            Spacer(modifier = Modifier.height(20.dp))

            // Primary Enter the Ring CTA
            Button(
                onClick = onStartMatch,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChampionshipGold,
                    contentColor = ArenaObsidian,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(56.dp)
                    .testTag("enter_ring_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.enter_ring_cta),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun GeminiTacticalHubCard(
    scoutState: AiPanelState,
    coachMessages: List<CoachChatEntry>,
    coachReplyState: AiPanelState,
    coachProvider: CoachProvider,
    onRequestScout: () -> Unit,
    onAskCoach: (String) -> Unit,
    onSelectCoachProvider: (CoachProvider) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCoachChat by remember { mutableStateOf(false) }
    var questionText by remember { mutableStateOf("") }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = TelemetryCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, PlayerCyan.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Gemini Tactical Intelligence",
                        tint = PlayerCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "RINGSIDE AI INTELLIGENCE",
                        style = MaterialTheme.typography.labelLarge,
                        color = PlayerCyan,
                    )
                }

                OutlinedButton(
                    onClick = { showCoachChat = !showCoachChat },
                    border = BorderStroke(1.dp, TelemetryBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("toggle_coach_chat_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = ChampionshipGold,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (showCoachChat) "HIDE COACH" else "CORNER COACH",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampionshipGold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "CORNER COACH PROVIDER",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onSelectCoachProvider(CoachProvider.GEMINI) },
                    border = BorderStroke(
                        if (coachProvider == CoachProvider.GEMINI) 2.dp else 1.dp,
                        if (coachProvider == CoachProvider.GEMINI) PlayerCyan else TelemetryBorder,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("GEMINI", color = PlayerCyan)
                }
                OutlinedButton(
                    onClick = { onSelectCoachProvider(CoachProvider.CHATGPT) },
                    border = BorderStroke(
                        if (coachProvider == CoachProvider.CHATGPT) 2.dp else 1.dp,
                        if (coachProvider == CoachProvider.CHATGPT) ChampionshipGold else TelemetryBorder,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("CHATGPT API", color = ChampionshipGold)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (scoutState) {
                AiPanelState.Idle -> {
                    Text(
                        text = "Tap AI Scout Briefing for a live matchup gameplan, promo callout, and pinfall timing window.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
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
                            text = "Analyzing fighter telemetry...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlayerCyan,
                        )
                    }
                }
                is AiPanelState.Streaming -> {
                    Text(
                        text = scoutState.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary,
                    )
                }
                is AiPanelState.Success -> {
                    Text(
                        text = scoutState.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary,
                    )
                }
                is AiPanelState.Error -> {
                    Text(
                        text = scoutState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DangerRed,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onRequestScout,
                enabled = scoutState !is AiPanelState.Loading,
                border = BorderStroke(1.dp, PlayerCyan),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("ai_scout_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = PlayerCyan,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (scoutState is AiPanelState.Success) "REFRESH AI SCOUT BRIEFING" else "GENERATE AI SCOUT BRIEFING",
                    style = MaterialTheme.typography.labelLarge,
                    color = PlayerCyan,
                )
            }

            if (showCoachChat) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(TelemetryBorder)
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "CORNER COACH Q&A",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampionshipGold,
                )
                Spacer(modifier = Modifier.height(6.dp))

                if (coachMessages.isEmpty() && coachReplyState !is AiPanelState.Loading && coachReplyState !is AiPanelState.Streaming) {
                    Text(
                        text = "Ask how to counter your rival, land 3-hit combos, or escape a 3-count pin.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        coachMessages.takeLast(4).forEach { msg ->
                            Surface(
                                color = if (msg.isUser) WarRoomSlate else ArenaObsidian.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (msg.isUser) TelemetryBorder else ChampionshipGold.copy(alpha = 0.45f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = (if (msg.isUser) "YOU: " else "COACH: ") + msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkPrimary,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }

                        when (coachReplyState) {
                            AiPanelState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        color = ChampionshipGold,
                                        strokeWidth = 2.dp,
                                    )
                                    Text(
                                        text = "Coach is formulating tactic...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ChampionshipGold,
                                    )
                                }
                            }
                            is AiPanelState.Streaming -> {
                                Surface(
                                    color = ArenaObsidian.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "COACH: ${coachReplyState.text}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkPrimary,
                                        modifier = Modifier.padding(8.dp),
                                    )
                                }
                            }
                            is AiPanelState.Error -> {
                                Text(
                                    text = coachReplyState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DangerRed,
                                )
                            }
                            else -> Unit
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = questionText,
                        onValueChange = { questionText = it },
                        placeholder = {
                            Text(
                                text = "Ask Corner Coach...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ChampionshipGold,
                            unfocusedBorderColor = TelemetryBorder,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach_input_field"),
                    )

                    IconButton(
                        onClick = {
                            if (questionText.isNotBlank() && coachReplyState !is AiPanelState.Loading) {
                                onAskCoach(questionText)
                                questionText = ""
                            }
                        },
                        enabled = questionText.isNotBlank() && coachReplyState !is AiPanelState.Loading,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ChampionshipGold)
                            .testTag("coach_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send question to Corner Coach",
                            tint = ArenaObsidian,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(
    title: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = InkPrimary,
        )
    }
}

@Composable
private fun MatchupPreviewBar(
    player: Superstar,
    opponent: Superstar,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = WarRoomSlate,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, TelemetryBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "YOU",
                    style = MaterialTheme.typography.labelSmall,
                    color = PlayerCyan,
                )
                Text(
                    text = player.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = player.finisherName,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                color = ChampionshipGold.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, ChampionshipGold),
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Text(
                    text = "VS",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ChampionshipGold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = "CPU AI",
                    style = MaterialTheme.typography.labelSmall,
                    color = OpponentCrimson,
                )
                Text(
                    text = opponent.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = opponent.finisherName,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SuperstarCard(
    superstar: Superstar,
    selected: Boolean,
    selectionColor: Color,
    badgeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = if (selected) TelemetryCard else WarRoomSlate,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) selectionColor else TelemetryBorder,
        ),
        modifier = modifier
            .width(196.dp)
            .minimumInteractiveComponentSize(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = selectionColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = selectionColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(superstar.primaryColor)
                        .border(1.dp, superstar.secondaryColor, CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = superstar.name,
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = superstar.moniker,
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(10.dp))

            StatRow("PWR", superstar.powerStat, superstar.primaryColor)
            Spacer(modifier = Modifier.height(4.dp))
            StatRow("SPD", superstar.speedStat, superstar.secondaryColor)
            Spacer(modifier = Modifier.height(4.dp))
            StatRow("TEC", superstar.techStat, VictoryEmerald)

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = null,
                    tint = ChampionshipGold,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = superstar.finisherName,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampionshipGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    value: Int,
    color: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            modifier = Modifier.width(28.dp),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ArenaObsidian),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(color)
            )
        }
        Text(
            text = "$value",
            style = MaterialTheme.typography.labelSmall,
            color = InkPrimary,
        )
    }
}

@Composable
private fun ControlsBriefingCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = TelemetryCard.copy(alpha = 0.78f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, TelemetryBorder),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.SportsMma,
                    contentDescription = null,
                    tint = PlayerCyan,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.controls_guide_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KeyHintChip("WASD / STICK", "Move", Modifier.weight(1f))
                KeyHintChip("J / PUNCH", "3-Hit Combo", Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KeyHintChip("K / KICK", "Knockback", Modifier.weight(1f))
                KeyHintChip("L / GRAPPLE", "Slam or Pin", Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = ChampionshipGold,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Wear down opponent, stand over them when knocked down, and press PIN [L] to hold for the 3-count!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
            }
        }
    }
}

@Composable
private fun KeyHintChip(
    keyText: String,
    actionText: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = ArenaObsidian.copy(alpha = 0.8f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, TelemetryBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = keyText,
                style = MaterialTheme.typography.labelSmall,
                color = PlayerCyan,
            )
            Text(
                text = actionText,
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary,
            )
        }
    }
}

@Composable
private fun AccountStatusStrip(
    displayName: String,
    email: String?,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = TelemetryCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TelemetryBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "Signed in account",
                    tint = PlayerCyan,
                    modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!email.isNullOrBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                border = BorderStroke(1.dp, TelemetryBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("sign_out_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = InkSecondary,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.sign_out_cta),
                    style = MaterialTheme.typography.labelSmall,
                    color = InkPrimary,
                )
            }
        }
    }
}
