package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.game.FighterAction
import com.example.game.FighterState
import com.example.game.GearStyle
import com.example.game.RingWorldState
import com.example.game.WrestlingEngine
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.OpponentCrimson
import com.example.ui.theme.OverdriveAmber
import com.example.ui.theme.PlayerCyan
import com.example.ui.theme.RingApronDark
import com.example.ui.theme.RingMatBase
import com.example.ui.theme.RingMatCenter
import com.example.ui.theme.VictoryEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RingCanvas(
    world: RingWorldState,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("wrestling_ring_canvas")
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Deterministic micro-shake from cameraShake
        val shakeMag = world.cameraShake
        val shakeX = if (shakeMag > 0.2f) sin(world.telemetry.elapsedSeconds * 95f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.2f) cos(world.telemetry.elapsedSeconds * 115f) * shakeMag * 0.7f else 0f

        // Compute responsive ring projection rect
        val padX = w * 0.06f
        val padTop = h * 0.14f
        val padBottom = h * 0.08f
        val ringLeft = padX + shakeX
        val ringRight = w - padX + shakeX
        val ringTop = padTop + shakeY
        val ringBottom = h - padBottom + shakeY
        val ringWidth = (ringRight - ringLeft).coerceAtLeast(100f)
        val ringHeight = (ringBottom - ringTop).coerceAtLeast(100f)

        fun toScreenX(worldX: Float): Float =
            ringLeft + (worldX / WrestlingEngine.RING_WIDTH) * ringWidth

        fun toScreenY(worldY: Float): Float =
            ringTop + (worldY / WrestlingEngine.RING_HEIGHT) * ringHeight

        val unitScale = (ringWidth / WrestlingEngine.RING_WIDTH).coerceAtLeast(0.35f)

        // 1. Stadium Background & Spotlights
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF04060A), ArenaObsidian, Color(0xFF0B1018))
            )
        )
        drawSpotlightBeams(w, h, world.telemetry.elapsedSeconds)

        // 2. Ring Apron & Mat
        drawRingMat(
            ringLeft = ringLeft,
            ringTop = ringTop,
            ringWidth = ringWidth,
            ringHeight = ringHeight,
            unitScale = unitScale,
        )

        // 3. Back & Side Ropes (Top edge ropes behind wrestlers)
        drawTopAndSideRopes(
            ringLeft = ringLeft,
            ringTop = ringTop,
            ringRight = ringRight,
            ringBottom = ringBottom,
            unitScale = unitScale,
            flexTop = world.ropeFlexTop,
            flexLeft = world.ropeFlexLeft,
            flexRight = world.ropeFlexRight,
        )

        // 4. Impact Shockwaves on Mat
        for (impact in world.impacts) {
            val progress = (impact.ageSeconds / impact.durationSeconds).coerceIn(0f, 1f)
            val ix = toScreenX(impact.x)
            val iy = toScreenY(impact.y) - impact.z * unitScale
            val radius = impact.maxRadius * unitScale * (0.25f + progress * 0.85f)
            val alpha = (1f - progress).coerceIn(0f, 1f)
            drawCircle(
                color = impact.color.copy(alpha = alpha * 0.7f),
                radius = radius,
                center = Offset(ix, iy),
                style = Stroke(width = (5f * (1f - progress) + 1.5f) * unitScale),
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.35f),
                radius = radius * 0.6f,
                center = Offset(ix, iy),
                style = Stroke(width = 2f * unitScale),
            )
        }

        // 5. Depth-sorted Wrestlers
        val fightersSorted = if (world.player.y <= world.opponent.y) {
            listOf(world.player, world.opponent)
        } else {
            listOf(world.opponent, world.player)
        }

        for (fighter in fightersSorted) {
            val sx = toScreenX(fighter.x)
            val sy = toScreenY(fighter.y)
            drawWrestler(
                fighter = fighter,
                screenX = sx,
                screenY = sy,
                scale = unitScale,
                elapsed = world.telemetry.elapsedSeconds,
                pinCount = world.pin.currentCount,
            )
        }

        // 6. Pin Target Ring Indicator if player can pin right now
        if (world.canPlayerPinNow) {
            val ox = toScreenX(world.opponent.x)
            val oy = toScreenY(world.opponent.y)
            val pulse = 0.75f + 0.25f * sin(world.telemetry.elapsedSeconds * 10f)
            drawCircle(
                color = VictoryEmerald.copy(alpha = 0.65f * pulse),
                radius = 64f * unitScale * pulse,
                center = Offset(ox, oy),
                style = Stroke(width = 3.5f * unitScale),
            )
        }

        // 7. Front Ropes (Bottom edge ropes in front of wrestlers) & Turnbuckle Posts
        drawBottomRopesAndPosts(
            ringLeft = ringLeft,
            ringTop = ringTop,
            ringRight = ringRight,
            ringBottom = ringBottom,
            unitScale = unitScale,
            flexBottom = world.ropeFlexBottom,
        )

        // 8. Floating Damage & Action Callouts
        for (callout in world.callouts) {
            val progress = (callout.ageSeconds / callout.durationSeconds).coerceIn(0f, 1f)
            val alpha = (1f - progress * progress).coerceIn(0f, 1f)
            val cx = toScreenX(callout.x)
            val cy = toScreenY(callout.y) - callout.z * unitScale
            val style = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (15f * callout.scale * unitScale.coerceIn(0.85f, 1.3f)).sp,
                color = callout.color.copy(alpha = alpha),
            )
            val measured = textMeasurer.measure(callout.text, style = style)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(cx - measured.size.width / 2f, cy - measured.size.height / 2f),
            )
        }
    }
}

private fun DrawScope.drawSpotlightBeams(w: Float, h: Float, elapsed: Float) {
    val sway = sin(elapsed * 0.9f) * w * 0.08f
    val leftBeam = Path().apply {
        moveTo(w * 0.14f, 0f)
        lineTo(w * 0.36f + sway, h * 0.85f)
        lineTo(w * 0.54f + sway, h * 0.85f)
        lineTo(w * 0.24f, 0f)
        close()
    }
    drawPath(
        path = leftBeam,
        brush = Brush.verticalGradient(
            colors = listOf(PlayerCyan.copy(alpha = 0.09f), Color.Transparent)
        )
    )
    val rightBeam = Path().apply {
        moveTo(w * 0.86f, 0f)
        lineTo(w * 0.64f - sway, h * 0.85f)
        lineTo(w * 0.46f - sway, h * 0.85f)
        lineTo(w * 0.76f, 0f)
        close()
    }
    drawPath(
        path = rightBeam,
        brush = Brush.verticalGradient(
            colors = listOf(OpponentCrimson.copy(alpha = 0.09f), Color.Transparent)
        )
    )
}

private fun DrawScope.drawRingMat(
    ringLeft: Float,
    ringTop: Float,
    ringWidth: Float,
    ringHeight: Float,
    unitScale: Float,
) {
    val apronHeight = 28f * unitScale
    // Outer Apron Skirt
    drawRoundRect(
        color = RingApronDark,
        topLeft = Offset(ringLeft - 8f * unitScale, ringTop + 8f * unitScale),
        size = Size(ringWidth + 16f * unitScale, ringHeight + apronHeight),
        cornerRadius = CornerRadius(10f * unitScale, 10f * unitScale),
    )
    // Apron neon trim
    drawLine(
        color = PlayerCyan.copy(alpha = 0.45f),
        start = Offset(ringLeft, ringTop + ringHeight + apronHeight * 0.45f),
        end = Offset(ringLeft + ringWidth * 0.5f, ringTop + ringHeight + apronHeight * 0.45f),
        strokeWidth = 3f * unitScale,
    )
    drawLine(
        color = OpponentCrimson.copy(alpha = 0.45f),
        start = Offset(ringLeft + ringWidth * 0.5f, ringTop + ringHeight + apronHeight * 0.45f),
        end = Offset(ringLeft + ringWidth, ringTop + ringHeight + apronHeight * 0.45f),
        strokeWidth = 3f * unitScale,
    )

    // Canvas Mat Surface
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(RingMatCenter, RingMatBase, Color(0xFF111724)),
            center = Offset(ringLeft + ringWidth * 0.5f, ringTop + ringHeight * 0.5f),
            radius = ringWidth * 0.65f,
        ),
        topLeft = Offset(ringLeft, ringTop),
        size = Size(ringWidth, ringHeight),
        cornerRadius = CornerRadius(8f * unitScale, 8f * unitScale),
    )

    // Tactical Mission Control Grid Lines on Mat
    val gridColor = Color(0xFF2B3952).copy(alpha = 0.45f)
    for (i in 1..7) {
        val gx = ringLeft + ringWidth * (i / 8f)
        drawLine(gridColor, Offset(gx, ringTop), Offset(gx, ringTop + ringHeight), strokeWidth = 1f)
    }
    for (j in 1..4) {
        val gy = ringTop + ringHeight * (j / 5f)
        drawLine(gridColor, Offset(ringLeft, gy), Offset(ringLeft + ringWidth, gy), strokeWidth = 1f)
    }

    // Mat Border
    drawRoundRect(
        color = Color(0xFF394B68),
        topLeft = Offset(ringLeft, ringTop),
        size = Size(ringWidth, ringHeight),
        cornerRadius = CornerRadius(8f * unitScale, 8f * unitScale),
        style = Stroke(width = 2.5f * unitScale),
    )

    // Center Championship Octagon Crest
    val cx = ringLeft + ringWidth * 0.5f
    val cy = ringTop + ringHeight * 0.54f
    val r = minOf(ringWidth, ringHeight) * 0.24f
    val oct = Path().apply {
        for (k in 0 until 8) {
            val angle = (k * 45.0 + 22.5) * PI / 180.0
            val px = cx + (r * cos(angle)).toFloat()
            val py = cy + (r * 0.66f * sin(angle)).toFloat()
            if (k == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    drawPath(
        path = oct,
        color = ChampionshipGold.copy(alpha = 0.10f),
    )
    drawPath(
        path = oct,
        color = ChampionshipGold.copy(alpha = 0.38f),
        style = Stroke(width = 2.5f * unitScale),
    )
    drawCircle(
        color = PlayerCyan.copy(alpha = 0.22f),
        radius = r * 0.45f,
        center = Offset(cx, cy),
        style = Stroke(width = 1.8f * unitScale),
    )
}

private fun DrawScope.drawTopAndSideRopes(
    ringLeft: Float,
    ringTop: Float,
    ringRight: Float,
    ringBottom: Float,
    unitScale: Float,
    flexTop: Float,
    flexLeft: Float,
    flexRight: Float,
) {
    val ropeColors = listOf(OpponentCrimson, Color(0xFFE2E8F0), PlayerCyan)
    val postHeight = 52f * unitScale
    val midX = (ringLeft + ringRight) * 0.5f
    val midY = (ringTop + ringBottom) * 0.5f

    // Top 3 ropes
    ropeColors.forEachIndexed { idx, color ->
        val tierOffset = (idx + 1) * (postHeight / 3.4f)
        val y = ringTop - tierOffset
        val bend = flexTop * 14f * unitScale
        val p = Path().apply {
            moveTo(ringLeft, y)
            quadraticTo(midX, y - bend, ringRight, y)
        }
        drawPath(p, color = color.copy(alpha = 0.9f), style = Stroke(width = 3.2f * unitScale, cap = StrokeCap.Round))
    }

    // Left & Right side ropes
    ropeColors.forEachIndexed { idx, color ->
        val tierOffset = (idx + 1) * (postHeight / 3.4f)
        val bendL = flexLeft * 18f * unitScale
        val bendR = flexRight * 18f * unitScale

        val leftPath = Path().apply {
            moveTo(ringLeft, ringTop - tierOffset)
            quadraticTo(ringLeft - bendL, midY - tierOffset, ringLeft, ringBottom - tierOffset)
        }
        drawPath(leftPath, color = color.copy(alpha = 0.85f), style = Stroke(width = 3f * unitScale, cap = StrokeCap.Round))

        val rightPath = Path().apply {
            moveTo(ringRight, ringTop - tierOffset)
            quadraticTo(ringRight + bendR, midY - tierOffset, ringRight, ringBottom - tierOffset)
        }
        drawPath(rightPath, color = color.copy(alpha = 0.85f), style = Stroke(width = 3f * unitScale, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawBottomRopesAndPosts(
    ringLeft: Float,
    ringTop: Float,
    ringRight: Float,
    ringBottom: Float,
    unitScale: Float,
    flexBottom: Float,
) {
    val ropeColors = listOf(OpponentCrimson, Color(0xFFE2E8F0), PlayerCyan)
    val postHeight = 52f * unitScale
    val midX = (ringLeft + ringRight) * 0.5f

    ropeColors.forEachIndexed { idx, color ->
        val tierOffset = (idx + 1) * (postHeight / 3.4f)
        val y = ringBottom - tierOffset
        val bend = flexBottom * 14f * unitScale
        val p = Path().apply {
            moveTo(ringLeft, y)
            quadraticTo(midX, y + bend, ringRight, y)
        }
        drawPath(p, color = color.copy(alpha = 0.92f), style = Stroke(width = 3.5f * unitScale, cap = StrokeCap.Round))
    }

    // 4 Corner Steel Posts + Turnbuckle Pads
    val corners = listOf(
        Offset(ringLeft, ringTop) to PlayerCyan,
        Offset(ringRight, ringTop) to OpponentCrimson,
        Offset(ringLeft, ringBottom) to PlayerCyan,
        Offset(ringRight, ringBottom) to OpponentCrimson,
    )
    for ((corner, padColor) in corners) {
        drawLine(
            color = Color(0xFF94A3B8),
            start = corner,
            end = Offset(corner.x, corner.y - postHeight),
            strokeWidth = 6.5f * unitScale,
            cap = StrokeCap.Round,
        )
        drawRoundRect(
            color = padColor,
            topLeft = Offset(corner.x - 7f * unitScale, corner.y - postHeight * 0.85f),
            size = Size(14f * unitScale, postHeight * 0.6f),
            cornerRadius = CornerRadius(4f * unitScale, 4f * unitScale),
        )
    }
}

private fun DrawScope.drawWrestler(
    fighter: FighterState,
    screenX: Float,
    screenY: Float,
    scale: Float,
    elapsed: Float,
    pinCount: Int,
) {
    val s = scale * 1.12f
    val dir = if (fighter.facingRight) 1f else -1f
    val isFlashing = fighter.hitFlashTimer > 0f

    val primary = if (isFlashing) Color.White else fighter.superstar.primaryColor
    val secondary = if (isFlashing) Color.White else fighter.superstar.secondaryColor
    val skin = if (isFlashing) Color.White else fighter.superstar.skinTone

    // Ground shadow anchored at (screenX, screenY)
    val shadowScale = (1f - (fighter.z / 320f)).coerceIn(0.45f, 1f)
    drawOval(
        color = Color.Black.copy(alpha = 0.48f * shadowScale),
        topLeft = Offset(screenX - 32f * s * shadowScale, screenY - 9f * s * shadowScale),
        size = Size(64f * s * shadowScale, 18f * s * shadowScale),
    )

    // Finisher Overdrive Golden Aura
    if (fighter.isFinisherReady && fighter.action != FighterAction.KNOCKED_DOWN && fighter.action != FighterAction.PINNED) {
        val pulse = 0.7f + 0.3f * sin(elapsed * 11f)
        drawOval(
            color = ChampionshipGold.copy(alpha = 0.35f * pulse),
            topLeft = Offset(screenX - 42f * s, screenY - 14f * s),
            size = Size(84f * s, 26f * s),
            style = Stroke(width = 3.5f * s),
        )
    }

    // Player / CPU alignment indicator ring under feet
    drawOval(
        color = (if (fighter.isPlayer) PlayerCyan else OpponentCrimson).copy(alpha = 0.55f),
        topLeft = Offset(screenX - 28f * s, screenY - 8f * s),
        size = Size(56f * s, 16f * s),
        style = Stroke(width = 2f * s),
    )

    val drawY = screenY - fighter.z * scale

    // Knocked down or Pinned flat pose
    if (fighter.action == FighterAction.KNOCKED_DOWN ||
        fighter.action == FighterAction.PINNED ||
        fighter.action == FighterAction.DEFEATED
    ) {
        drawDownedWrestler(
            cx = screenX,
            cy = drawY - 8f * s,
            s = s,
            dir = dir,
            primary = primary,
            secondary = secondary,
            skin = skin,
            gearStyle = fighter.superstar.gearStyle,
            elapsed = elapsed,
            showStars = fighter.action == FighterAction.KNOCKED_DOWN,
        )
        return
    }

    val bob = when (fighter.action) {
        FighterAction.IDLE -> sin(elapsed * 4.5f) * 2.2f * s
        FighterAction.MOVE -> kotlin.math.abs(sin(fighter.walkPhase)) * -4.5f * s
        FighterAction.VICTORY -> kotlin.math.abs(sin(elapsed * 7f)) * -8f * s
        else -> 0f
    }

    val bodyRotation = when (fighter.action) {
        FighterAction.PINNING -> dir * 56f
        FighterAction.HIT_STUN -> -dir * 16f
        FighterAction.FINISHER -> {
            val progress = (fighter.actionTimer / fighter.actionDuration.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
            dir * (progress * 360f)
        }
        else -> 0f
    }

    val pivot = Offset(screenX, drawY - 34f * s + bob)
    rotate(degrees = bodyRotation, pivot = pivot) {
        val stride = if (fighter.action == FighterAction.MOVE) sin(fighter.walkPhase) * 12f * s else 0f

        // Legs
        val leftHip = Offset(screenX - 10f * s, drawY - 32f * s + bob)
        val rightHip = Offset(screenX + 10f * s, drawY - 32f * s + bob)

        val leftFoot = Offset(screenX - 13f * s - stride, drawY - 3f * s)
        val rightFoot = if (fighter.action == FighterAction.KICK) {
            Offset(screenX + dir * 48f * s, drawY - 46f * s + bob)
        } else {
            Offset(screenX + 13f * s + stride, drawY - 3f * s)
        }

        // Thighs & Boots
        drawLine(skin, leftHip, leftFoot, strokeWidth = 11f * s, cap = StrokeCap.Round)
        drawLine(primary, leftFoot.copy(y = leftFoot.y - 10f * s), leftFoot, strokeWidth = 12f * s, cap = StrokeCap.Round)

        drawLine(skin, rightHip, rightFoot, strokeWidth = 11f * s, cap = StrokeCap.Round)
        drawLine(primary, rightFoot.copy(y = rightFoot.y - 10f * s), rightFoot, strokeWidth = 12f * s, cap = StrokeCap.Round)

        // Kick trail arc
        if (fighter.action == FighterAction.KICK) {
            drawArc(
                color = secondary.copy(alpha = 0.65f),
                startAngle = if (fighter.facingRight) -45f else 135f,
                sweepAngle = 75f,
                useCenter = false,
                topLeft = Offset(screenX - 30f * s, drawY - 68f * s),
                size = Size(85f * s, 56f * s),
                style = Stroke(width = 4.5f * s, cap = StrokeCap.Round),
            )
        }

        // Wrestling Trunks / Belt
        drawRoundRect(
            color = primary,
            topLeft = Offset(screenX - 17f * s, drawY - 42f * s + bob),
            size = Size(34f * s, 16f * s),
            cornerRadius = CornerRadius(4f * s, 4f * s),
        )
        drawLine(
            color = secondary,
            start = Offset(screenX - 17f * s, drawY - 40f * s + bob),
            end = Offset(screenX + 17f * s, drawY - 40f * s + bob),
            strokeWidth = 3.5f * s,
        )

        // Muscular Torso
        val torsoPath = Path().apply {
            moveTo(screenX - 21f * s, drawY - 72f * s + bob)
            lineTo(screenX + 21f * s, drawY - 72f * s + bob)
            lineTo(screenX + 15f * s, drawY - 42f * s + bob)
            lineTo(screenX - 15f * s, drawY - 42f * s + bob)
            close()
        }
        drawPath(torsoPath, color = skin)

        // Singlet / Armor Strap detail
        if (fighter.superstar.gearStyle == GearStyle.POWER_ARMOR || fighter.superstar.gearStyle == GearStyle.VIPER_CREST) {
            drawLine(
                color = primary,
                start = Offset(screenX - 15f * s, drawY - 72f * s + bob),
                end = Offset(screenX + 14f * s, drawY - 43f * s + bob),
                strokeWidth = 8f * s,
            )
        }

        // Back Arm
        val backShoulder = Offset(screenX - dir * 18f * s, drawY - 67f * s + bob)
        val backHand = when (fighter.action) {
            FighterAction.VICTORY -> Offset(screenX - dir * 28f * s, drawY - 102f * s + bob)
            FighterAction.GRAPPLE_SLAM -> Offset(screenX + dir * 24f * s, drawY - 78f * s + bob)
            else -> Offset(screenX - dir * 22f * s, drawY - 46f * s + bob)
        }
        drawLine(skin, backShoulder, backHand, strokeWidth = 9.5f * s, cap = StrokeCap.Round)
        drawCircle(secondary, radius = 5.5f * s, center = backHand)

        // Head & Gear
        val headCenter = Offset(screenX + dir * 2f * s, drawY - 84f * s + bob)
        drawCircle(skin, radius = 13f * s, center = headCenter)
        when (fighter.superstar.gearStyle) {
            GearStyle.CYBER_MASK -> {
                drawCircle(primary, radius = 13.5f * s, center = headCenter)
                drawLine(
                    color = secondary,
                    start = Offset(headCenter.x - 4f * s, headCenter.y - 2f * s),
                    end = Offset(headCenter.x + dir * 10f * s, headCenter.y - 2f * s),
                    strokeWidth = 4f * s,
                    cap = StrokeCap.Round,
                )
            }
            GearStyle.BRAWLER_MOHAWK -> {
                drawLine(
                    color = secondary,
                    start = Offset(headCenter.x - 2f * s, headCenter.y - 12f * s),
                    end = Offset(headCenter.x + 2f * s, headCenter.y - 22f * s),
                    strokeWidth = 6f * s,
                    cap = StrokeCap.Round,
                )
            }
            GearStyle.POWER_ARMOR -> {
                drawArc(
                    color = secondary,
                    startAngle = 190f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = Offset(headCenter.x - 13f * s, headCenter.y - 15f * s),
                    size = Size(26f * s, 16f * s),
                    style = Stroke(width = 4f * s),
                )
            }
            GearStyle.VIPER_CREST -> {
                drawLine(
                    color = primary,
                    start = Offset(headCenter.x - 10f * s, headCenter.y - 10f * s),
                    end = Offset(headCenter.x + 10f * s, headCenter.y - 10f * s),
                    strokeWidth = 4f * s,
                )
            }
        }

        // Front Arm (Punch / Grapple / Guard)
        val frontShoulder = Offset(screenX + dir * 17f * s, drawY - 67f * s + bob)
        val frontHand = when (fighter.action) {
            FighterAction.PUNCH -> {
                val punchY = if (fighter.comboStep == 2) drawY - 88f * s else drawY - 66f * s
                Offset(screenX + dir * 48f * s, punchY + bob)
            }
            FighterAction.GRAPPLE_SLAM -> Offset(screenX + dir * 34f * s, drawY - 76f * s + bob)
            FighterAction.VICTORY -> Offset(screenX + dir * 28f * s, drawY - 104f * s + bob)
            else -> Offset(screenX + dir * 26f * s, drawY - 52f * s + bob)
        }
        drawLine(skin, frontShoulder, frontHand, strokeWidth = 10f * s, cap = StrokeCap.Round)
        drawCircle(primary, radius = 6.5f * s, center = frontHand)

        if (fighter.action == FighterAction.PUNCH) {
            drawLine(
                color = secondary.copy(alpha = 0.7f),
                start = frontShoulder,
                end = frontHand,
                strokeWidth = 3.5f * s,
                cap = StrokeCap.Round,
            )
        }
    }

    // Referee hand slap indicator beside pinning wrestler
    if (fighter.action == FighterAction.PINNING && pinCount > 0) {
        val slapOffset = sin(elapsed * 18f) * 8f * s
        drawCircle(
            color = ChampionshipGold.copy(alpha = 0.85f),
            radius = 9f * s,
            center = Offset(screenX - dir * 32f * s, screenY - 14f * s + slapOffset),
        )
    }
}

private fun DrawScope.drawDownedWrestler(
    cx: Float,
    cy: Float,
    s: Float,
    dir: Float,
    primary: Color,
    secondary: Color,
    skin: Color,
    gearStyle: GearStyle,
    elapsed: Float,
    showStars: Boolean,
) {
    // Horizontal body lying on mat
    drawLine(skin, Offset(cx - 34f * s, cy), Offset(cx + 20f * s, cy), strokeWidth = 16f * s, cap = StrokeCap.Round)
    drawRoundRect(
        color = primary,
        topLeft = Offset(cx - 10f * s, cy - 9f * s),
        size = Size(22f * s, 18f * s),
        cornerRadius = CornerRadius(4f * s, 4f * s),
    )
    // Boots
    drawLine(primary, Offset(cx + 22f * s, cy - 4f * s), Offset(cx + 38f * s, cy - 6f * s), strokeWidth = 10f * s, cap = StrokeCap.Round)
    drawLine(primary, Offset(cx + 22f * s, cy + 4f * s), Offset(cx + 38f * s, cy + 6f * s), strokeWidth = 10f * s, cap = StrokeCap.Round)

    // Head
    val headCenter = Offset(cx - 40f * s, cy - 2f * s)
    drawCircle(
        color = if (gearStyle == GearStyle.CYBER_MASK) primary else skin,
        radius = 12f * s,
        center = headCenter,
    )

    // Orbiting dizzy stars when knocked down
    if (showStars) {
        for (i in 0 until 3) {
            val angle = elapsed * 4.2f + i * (2f * PI.toFloat() / 3f)
            val sx = headCenter.x + cos(angle) * 18f * s
            val sy = headCenter.y - 16f * s + sin(angle) * 6f * s
            drawCircle(
                color = ChampionshipGold,
                radius = 3.4f * s,
                center = Offset(sx, sy),
            )
        }
    }
}
