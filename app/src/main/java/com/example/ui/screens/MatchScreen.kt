package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.CombatInput
import com.example.game.GameUiState
import com.example.ui.components.ArcadeControlsDeck
import com.example.ui.components.MissionControlHud
import com.example.ui.components.PinCountHudOverlay
import com.example.ui.components.RingCanvas
import com.example.ui.components.SlamInBannerOverlay
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.PlayerCyan
import com.example.ui.theme.TelemetryBorder
import com.example.ui.theme.WarRoomSlate

@Composable
fun MatchScreen(
    uiState: GameUiState,
    onTickFrame: (Float) -> Unit,
    onMoveStick: (Float, Float) -> Unit,
    onKeyDirection: (String, Boolean) -> Unit,
    onCombatAction: (CombatInput) -> Unit,
    onTogglePause: () -> Unit,
    onToggleMute: () -> Unit,
    onRequestPostMatchAi: () -> Unit,
    onRetryCloudSave: () -> Unit,
    onRematch: () -> Unit,
    onBackToMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val world = uiState.world ?: return
    val focusRequester = remember { FocusRequester() }
    val haptics = LocalHapticFeedback.current

    BackHandler {
        if (world.outcome != null) {
            onBackToMenu()
        } else {
            onTogglePause()
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = now
            onTickFrame(dt)
        }
    }

    LaunchedEffect(uiState.hapticPulseToken) {
        if (uiState.hapticPulseToken > 0L) {
            haptics.performHapticFeedback(
                if (uiState.lastHapticHeavy) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ArenaObsidian)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                val isDown = event.type == KeyEventType.KeyDown
                val isUp = event.type == KeyEventType.KeyUp
                if (!isDown && !isUp) return@onPreviewKeyEvent false

                when (event.key) {
                    Key.W, Key.DirectionUp -> {
                        onKeyDirection("W", isDown)
                        true
                    }
                    Key.S, Key.DirectionDown -> {
                        onKeyDirection("S", isDown)
                        true
                    }
                    Key.A, Key.DirectionLeft -> {
                        onKeyDirection("A", isDown)
                        true
                    }
                    Key.D, Key.DirectionRight -> {
                        onKeyDirection("D", isDown)
                        true
                    }
                    Key.J -> {
                        if (isDown) onCombatAction(CombatInput.PUNCH)
                        true
                    }
                    Key.K -> {
                        if (isDown) onCombatAction(CombatInput.KICK)
                        true
                    }
                    Key.L -> {
                        if (isDown) onCombatAction(CombatInput.GRAPPLE_OR_PIN)
                        true
                    }
                    Key.Spacebar, Key.Enter -> {
                        if (isDown) {
                            if (world.pin.active && !world.pin.pinnerIsPlayer) {
                                onCombatAction(CombatInput.KICKOUT_MASH)
                            } else {
                                onCombatAction(CombatInput.FINISHER)
                            }
                        }
                        true
                    }
                    Key.Escape, Key.P -> {
                        if (isDown) onTogglePause()
                        true
                    }
                    else -> false
                }
            },
    ) {
        val isLandscape = maxWidth > maxHeight

        if (isLandscape) {
            // Landscape / Wide Layout: Ring fills screen, HUD top, controls anchored bottom corners
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                RingCanvas(
                    world = world,
                    modifier = Modifier.fillMaxSize(),
                )

                MissionControlHud(
                    world = world,
                    isMuted = uiState.isMuted,
                    onToggleMute = onToggleMute,
                    onTogglePause = onTogglePause,
                    compactMode = true,
                    modifier = Modifier.align(Alignment.TopCenter),
                )

                SlamInBannerOverlay(
                    banner = world.activeBanner,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 104.dp),
                )

                PinCountHudOverlay(
                    pin = world.pin,
                    onKickoutMash = { onCombatAction(CombatInput.KICKOUT_MASH) },
                    modifier = Modifier.align(Alignment.Center),
                )

                ArcadeControlsDeck(
                    canPinNow = world.canPlayerPinNow,
                    isFinisherReady = world.player.isFinisherReady,
                    isPinnedByCpu = world.pin.active && !world.pin.pinnerIsPlayer,
                    onMoveStick = onMoveStick,
                    onAction = onCombatAction,
                    compactMode = true,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        } else {
            // Portrait Layout: Top Telemetry HUD, Center 2D Ring Canvas, Bottom Tactile Controller Deck
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                MissionControlHud(
                    world = world,
                    isMuted = uiState.isMuted,
                    onToggleMute = onToggleMute,
                    onTogglePause = onTogglePause,
                    compactMode = false,
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    RingCanvas(
                        world = world,
                        modifier = Modifier.fillMaxSize(),
                    )

                    SlamInBannerOverlay(
                        banner = world.activeBanner,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                    )

                    PinCountHudOverlay(
                        pin = world.pin,
                        onKickoutMash = { onCombatAction(CombatInput.KICKOUT_MASH) },
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                Surface(
                    color = WarRoomSlate.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, TelemetryBorder),
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ArcadeControlsDeck(
                        canPinNow = world.canPlayerPinNow,
                        isFinisherReady = world.player.isFinisherReady,
                        isPinnedByCpu = world.pin.active && !world.pin.pinnerIsPlayer,
                        onMoveStick = onMoveStick,
                        onAction = onCombatAction,
                        compactMode = false,
                    )
                }
            }
        }

        // Pause Modal
        if (uiState.isPaused && world.outcome == null) {
            PauseOverlay(
                onResume = onTogglePause,
                onRematch = onRematch,
                onBackToMenu = onBackToMenu,
            )
        }

        // Post-Match Telemetry & Rematch Modal
        world.outcome?.let { outcome ->
            PostMatchOverlay(
                outcome = outcome,
                postMatchAiState = uiState.postMatchAiState,
                cloudSaveState = uiState.cloudMatchSaveState,
                onRetryCloudSave = onRetryCloudSave,
                onRequestAiAnalysis = onRequestPostMatchAi,
                onRematch = onRematch,
                onBackToMenu = onBackToMenu,
            )
        }
    }
}

@Composable
private fun PauseOverlay(
    onResume: () -> Unit,
    onRematch: () -> Unit,
    onBackToMenu: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ArenaObsidian.copy(alpha = 0.78f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .testTag("pause_modal"),
            color = WarRoomSlate,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, PlayerCyan),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.pause_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = InkPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChampionshipGold,
                        contentColor = ArenaObsidian,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("resume_button"),
                ) {
                    Text(
                        text = stringResource(R.string.resume_cta),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = onRematch,
                    border = BorderStroke(1.dp, TelemetryBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.rematch_cta),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                    )
                }
                OutlinedButton(
                    onClick = onBackToMenu,
                    border = BorderStroke(1.dp, TelemetryBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.menu_cta),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                    )
                }
            }
        }
    }
}
