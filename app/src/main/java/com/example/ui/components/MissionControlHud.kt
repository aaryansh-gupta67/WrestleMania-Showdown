package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BannerTone
import com.example.game.FighterState
import com.example.game.PinState
import com.example.game.RingWorldState
import com.example.game.SlamBannerMessage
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
fun MissionControlHud(
    world: RingWorldState,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onTogglePause: () -> Unit,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = if (compactMode) 4.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (compactMode) 4.dp else 8.dp),
    ) {
        // Top Broadcast Telemetry Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(WarRoomSlate.copy(alpha = 0.92f))
                .border(1.dp, TelemetryBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(VictoryEmerald)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (compactMode) "RING TELEMETRY" else "MISSION CONTROL // RING TELEMETRY",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Match Clock + Combo
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (world.telemetry.playerCurrentCombo >= 2) {
                    Surface(
                        color = ChampionshipGold.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ChampionshipGold),
                    ) {
                        Text(
                            text = "${world.telemetry.playerCurrentCombo}X COMBO",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampionshipGold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = "Match clock",
                        tint = PlayerCyan,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formatClock(world.telemetry.elapsedSeconds),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                    )
                }

                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("mute_button"),
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute audio" else "Mute audio",
                        tint = InkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }

                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("pause_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = "Pause match",
                        tint = InkPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Dual Fighter Health & Momentum Telemetry Bars
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FighterTelemetryCard(
                fighter = world.player,
                accentColor = PlayerCyan,
                alignRight = false,
                compactMode = compactMode,
                modifier = Modifier.weight(1f),
            )
            FighterTelemetryCard(
                fighter = world.opponent,
                accentColor = OpponentCrimson,
                alignRight = true,
                compactMode = compactMode,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FighterTelemetryCard(
    fighter: FighterState,
    accentColor: Color,
    alignRight: Boolean,
    compactMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val animatedHp by animateFloatAsState(
        targetValue = fighter.hpRatio,
        animationSpec = tween(durationMillis = 120),
        label = "hp_bar",
    )
    val animatedMomentum by animateFloatAsState(
        targetValue = (fighter.momentum / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 150),
        label = "momentum_bar",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(TelemetryCard.copy(alpha = 0.90f))
            .border(
                width = 1.dp,
                color = if (fighter.isFinisherReady) ChampionshipGold else TelemetryBorder,
                shape = RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 8.dp, vertical = if (compactMode) 5.dp else 7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!alignRight) {
                Text(
                    text = fighter.superstar.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = if (compactMode) 12.sp else 14.sp,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${fighter.hp.toInt()}/${fighter.superstar.maxHp.toInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (fighter.isPinVulnerable) DangerRed else accentColor,
                )
            } else {
                Text(
                    text = "${fighter.hp.toInt()}/${fighter.superstar.maxHp.toInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (fighter.isPinVulnerable) DangerRed else accentColor,
                )
                Text(
                    text = fighter.superstar.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = if (compactMode) 12.sp else 14.sp,
                    color = InkPrimary,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Health Bar with Trailing Damage Catch-up
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compactMode) 9.dp else 11.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ArenaObsidian)
                .border(0.75.dp, TelemetryBorder, RoundedCornerShape(4.dp)),
        ) {
            val alignment = if (alignRight) Alignment.CenterEnd else Alignment.CenterStart
            Box(
                modifier = Modifier
                    .fillMaxWidth(fighter.trailingHpRatio)
                    .fillMaxHeight()
                    .align(alignment)
                    .background(Color.White.copy(alpha = 0.65f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedHp)
                    .fillMaxHeight()
                    .align(alignment)
                    .background(
                        Brush.horizontalGradient(
                            colors = if (fighter.isPinVulnerable) {
                                listOf(DangerRed, OverdriveAmber)
                            } else {
                                listOf(accentColor, accentColor.copy(alpha = 0.72f))
                            }
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Momentum Telemetry Meter
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = "Momentum",
                tint = if (fighter.isFinisherReady) ChampionshipGold else InkSecondary,
                modifier = Modifier.size(12.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(ArenaObsidian),
            ) {
                val alignment = if (alignRight) Alignment.CenterEnd else Alignment.CenterStart
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedMomentum)
                        .fillMaxHeight()
                        .align(alignment)
                        .background(
                            if (fighter.isFinisherReady) {
                                Brush.horizontalGradient(listOf(ChampionshipGold, OverdriveAmber))
                            } else {
                                Brush.horizontalGradient(listOf(accentColor.copy(alpha = 0.7f), ChampionshipGold))
                            }
                        )
                )
            }
            Text(
                text = if (fighter.isFinisherReady) "MAX" else "${fighter.momentum.toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = if (fighter.isFinisherReady) ChampionshipGold else InkSecondary,
            )
        }
    }
}

@Composable
fun SlamInBannerOverlay(
    banner: SlamBannerMessage?,
    modifier: Modifier = Modifier,
) {
    val scale = remember(banner?.id) { Animatable(2.15f) }
    val alpha = remember(banner?.id) { Animatable(0f) }

    LaunchedEffect(banner?.id) {
        if (banner != null) {
            alpha.snapTo(1f)
            scale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessHigh,
                ),
            )
        }
    }

    AnimatedVisibility(
        visible = banner != null,
        enter = fadeIn(tween(80)),
        exit = fadeOut(tween(180)),
        modifier = modifier,
    ) {
        if (banner != null) {
            val toneColor = when (banner.tone) {
                BannerTone.CYAN -> PlayerCyan
                BannerTone.CRIMSON -> OpponentCrimson
                BannerTone.GOLD -> ChampionshipGold
                BannerTone.EMERALD -> VictoryEmerald
            }
            val fadeTail = if (banner.ageSeconds > banner.durationSeconds - 0.25f) {
                ((banner.durationSeconds - banner.ageSeconds) / 0.25f).coerceIn(0f, 1f)
            } else {
                1f
            }

            Surface(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        this.alpha = alpha.value * fadeTail
                    }
                    .testTag("slam_in_banner"),
                color = ArenaObsidian.copy(alpha = 0.90f),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(2.dp, toneColor),
                shadowElevation = 12.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = banner.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = toneColor,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    if (banner.subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = banner.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PinCountHudOverlay(
    pin: PinState,
    onKickoutMash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!pin.active) return

    val progress = (pin.elapsed / pin.targetDuration).coerceIn(0f, 1f)
    val escapeRatio = (pin.escapeProgress / pin.kickoutDifficultyThreshold).coerceIn(0f, 1f)
    val accent = if (pin.pinnerIsPlayer) VictoryEmerald else OpponentCrimson

    Surface(
        modifier = modifier
            .testTag("pin_timer_hud")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (!pin.pinnerIsPlayer) onKickoutMash() },
            ),
        color = ArenaObsidian.copy(alpha = 0.92f),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(2.dp, accent),
        shadowElevation = 14.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(84.dp),
                    color = accent,
                    trackColor = TelemetryBorder,
                    strokeWidth = 7.dp,
                )
                Text(
                    text = if (pin.currentCount == 0) "PIN" else "${pin.currentCount}",
                    style = MaterialTheme.typography.displayMedium,
                    color = ChampionshipGold,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (pin.pinnerIsPlayer) {
                    stringResource(R.string.pin_hold_prompt)
                } else {
                    stringResource(R.string.kickout_prompt)
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (pin.pinnerIsPlayer) VictoryEmerald else ChampionshipGold,
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Escape Resistance Meter
            Box(
                modifier = Modifier
                    .width(170.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(WarRoomSlate)
                    .border(1.dp, TelemetryBorder, RoundedCornerShape(4.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(escapeRatio)
                        .fillMaxHeight()
                        .background(if (pin.pinnerIsPlayer) OpponentCrimson else VictoryEmerald)
                )
            }

            if (!pin.pinnerIsPlayer) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    onClick = onKickoutMash,
                    color = ChampionshipGold,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("kickout_mash_button"),
                ) {
                    Text(
                        text = "KICK OUT! [TAP]",
                        style = MaterialTheme.typography.labelLarge,
                        color = ArenaObsidian,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

fun formatClock(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val mins = total / 60
    val secs = total % 60
    return "%02d:%02d".format(mins, secs)
}
