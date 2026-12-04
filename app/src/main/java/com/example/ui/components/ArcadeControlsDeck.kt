package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FrontHand
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.CombatInput
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OverdriveAmber
import com.example.ui.theme.PlayerCyan
import com.example.ui.theme.TelemetryBorder
import com.example.ui.theme.TelemetryCard
import com.example.ui.theme.VictoryEmerald
import com.example.ui.theme.WarRoomSlate
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun ArcadeControlsDeck(
    canPinNow: Boolean,
    isFinisherReady: Boolean,
    isPinnedByCpu: Boolean,
    onMoveStick: (Float, Float) -> Unit,
    onAction: (CombatInput) -> Unit,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val stickDiameter = if (compactMode) 118.dp else 138.dp
    val buttonSize = if (compactMode) 64.dp else 72.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = if (compactMode) 4.dp else 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Virtual Analog Movement Stick with WASD tactical markings
        VirtualAnalogStick(
            diameter = stickDiameter,
            onMove = onMoveStick,
            modifier = Modifier.testTag("virtual_move_stick"),
        )

        // Right: Tactical Combat Cluster
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Finisher Overdrive Trigger (Always visible; arms in blazing Gold at 100% Momentum)
            FinisherTriggerButton(
                armed = isFinisherReady,
                onClick = { onAction(CombatInput.FINISHER) },
                modifier = Modifier.testTag("finisher_button"),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CombatPadButton(
                    label = stringResource(R.string.punch_label),
                    keyHint = "J",
                    icon = Icons.Default.SportsMma,
                    accent = PlayerCyan,
                    size = buttonSize,
                    onClick = {
                        onAction(if (isPinnedByCpu) CombatInput.KICKOUT_MASH else CombatInput.PUNCH)
                    },
                    modifier = Modifier.testTag("punch_button"),
                )

                CombatPadButton(
                    label = stringResource(R.string.kick_label),
                    keyHint = "K",
                    icon = Icons.Default.Bolt,
                    accent = OverdriveAmber,
                    size = buttonSize,
                    onClick = {
                        onAction(if (isPinnedByCpu) CombatInput.KICKOUT_MASH else CombatInput.KICK)
                    },
                    modifier = Modifier.testTag("kick_button"),
                )

                CombatPadButton(
                    label = if (canPinNow) stringResource(R.string.pin_label) else stringResource(R.string.grapple_label),
                    keyHint = "L",
                    icon = if (canPinNow) Icons.Default.Star else Icons.Default.FrontHand,
                    accent = if (canPinNow) VictoryEmerald else ChampionshipGold,
                    highlighted = canPinNow,
                    size = buttonSize,
                    onClick = {
                        onAction(if (isPinnedByCpu) CombatInput.KICKOUT_MASH else CombatInput.GRAPPLE_OR_PIN)
                    },
                    modifier = Modifier.testTag("grapple_pin_button"),
                )
            }
        }
    }
}

@Composable
fun VirtualAnalogStick(
    diameter: Dp,
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var radiusPx by remember { mutableStateOf(1f) }

    Box(
        modifier = modifier
            .size(diameter)
            .onSizeChanged { size ->
                radiusPx = (size.width / 2f).coerceAtLeast(1f)
            }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(TelemetryCard.copy(alpha = 0.92f), WarRoomSlate.copy(alpha = 0.85f))
                )
            )
            .border(1.5.dp, TelemetryBorder, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val maxDist = (radiusPx * 0.62f).coerceAtLeast(1f)

                    fun updateFromPos(pos: Offset) {
                        val center = Offset(radiusPx, radiusPx)
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxDist) {
                            Offset(delta.x / dist * maxDist, delta.y / dist * maxDist)
                        } else {
                            delta
                        }
                        knobOffset = clamped
                        onMove(clamped.x / maxDist, clamped.y / maxDist)
                    }

                    updateFromPos(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (change != null && change.pressed) {
                            updateFromPos(change.position)
                            change.consume()
                        } else {
                            break
                        }
                    } while (true)

                    knobOffset = Offset.Zero
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Directional WASD Telemetry Marks
        Text(
            text = "W",
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
        )
        Text(
            text = "S",
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
        )
        Text(
            text = "A",
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp),
        )
        Text(
            text = "D",
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp),
        )

        // Inner Tactile Thumb Knob
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(diameter * 0.44f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(PlayerCyan.copy(alpha = 0.42f), TelemetryCard)
                    )
                )
                .border(2.dp, PlayerCyan, CircleShape),
        )
    }
}

@Composable
private fun CombatPadButton(
    label: String,
    keyHint: String,
    icon: ImageVector,
    accent: Color,
    size: Dp,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) accent.copy(alpha = 0.28f) else TelemetryCard.copy(alpha = 0.94f),
        label = "pad_bg",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (highlighted) 2.5.dp else 1.5.dp, accent),
        shadowElevation = if (highlighted) 10.dp else 4.dp,
        modifier = modifier
            .size(width = size + 6.dp, height = size)
            .minimumInteractiveComponentSize(),
    ) {
        Box(modifier = Modifier.padding(6.dp)) {
            Surface(
                color = ArenaObsidian.copy(alpha = 0.85f),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Text(
                    text = keyHint,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = InkPrimary,
                )
            }
        }
    }
}

@Composable
private fun FinisherTriggerButton(
    armed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseTransition = rememberInfiniteTransition(label = "finisher_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (armed) 1.05f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(500),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )

    Surface(
        onClick = onClick,
        enabled = armed,
        shape = RoundedCornerShape(10.dp),
        color = if (armed) ChampionshipGold else WarRoomSlate.copy(alpha = 0.72f),
        border = BorderStroke(1.5.dp, if (armed) Color.White else TelemetryBorder),
        modifier = modifier
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .minimumInteractiveComponentSize(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = stringResource(R.string.finisher_label),
                tint = if (armed) ArenaObsidian else InkMuted,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (armed) "FINISHER READY [SPC]" else "MOMENTUM CHARGING",
                style = MaterialTheme.typography.labelSmall,
                color = if (armed) ArenaObsidian else InkSecondary,
            )
        }
    }
}
