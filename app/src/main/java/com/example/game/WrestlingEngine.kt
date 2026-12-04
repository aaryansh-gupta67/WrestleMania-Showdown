package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.OpponentCrimson
import com.example.ui.theme.OverdriveAmber
import com.example.ui.theme.PlayerCyan
import com.example.ui.theme.VictoryEmerald
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.random.Random

enum class CombatInput {
    PUNCH,
    KICK,
    GRAPPLE_OR_PIN,
    FINISHER,
    KICKOUT_MASH,
}

class WrestlingEngine(
    playerSuperstar: Superstar,
    opponentSuperstar: Superstar,
    private val difficulty: Difficulty,
    private val onSoundCue: (SoundCue) -> Unit = {},
    private val onHapticImpact: (heavy: Boolean) -> Unit = {},
) {
    companion object {
        const val RING_WIDTH = 1000f
        const val RING_HEIGHT = 540f
        const val MIN_X = 82f
        const val MAX_X = 918f
        const val MIN_Y = 105f
        const val MAX_Y = 468f

        const val PIN_RANGE = 135f
        const val PUNCH_RANGE_X = 128f
        const val KICK_RANGE_X = 152f
        const val GRAPPLE_RANGE_X = 132f
        const val HIT_DEPTH_Y = 72f
    }

    private var nextId = 1L
    private fun allocateId(): Long = nextId++

    private var aiThinkTimer = 0.25f
    private var aiDesiredAction: FighterAction? = null
    private var aiStrafeSign = 1f

    var world: RingWorldState = createInitialWorld(playerSuperstar, opponentSuperstar)
        private set

    private fun createInitialWorld(
        playerSuperstar: Superstar,
        opponentSuperstar: Superstar,
    ): RingWorldState {
        return RingWorldState(
            player = FighterState(
                isPlayer = true,
                superstar = playerSuperstar,
                x = 290f,
                y = 290f,
                facingRight = true,
                hp = playerSuperstar.maxHp,
                trailingHp = playerSuperstar.maxHp,
            ),
            opponent = FighterState(
                isPlayer = false,
                superstar = opponentSuperstar,
                x = 710f,
                y = 290f,
                facingRight = false,
                hp = opponentSuperstar.maxHp,
                trailingHp = opponentSuperstar.maxHp,
            ),
            activeBanner = SlamBannerMessage(
                id = allocateId(),
                title = "SHOWDOWN BEGINS!",
                subtitle = "${playerSuperstar.name} VS ${opponentSuperstar.name}",
                tone = BannerTone.GOLD,
                durationSeconds = 1.6f,
            ),
        )
    }

    fun triggerStartBell() {
        onSoundCue(SoundCue.BELL)
    }

    fun handlePlayerInput(input: CombatInput) {
        if (world.outcome != null) return

        // If player is pinned, any action or mash fuels kickout!
        if (world.pin.active && !world.pin.pinnerIsPlayer) {
            boostPlayerKickout(if (input == CombatInput.KICKOUT_MASH) 0.16f else 0.14f)
            return
        }

        val p = world.player
        val o = world.opponent

        when (input) {
            CombatInput.PUNCH -> {
                if (canStartAttack(p)) startAttack(isPlayer = true, FighterAction.PUNCH)
            }
            CombatInput.KICK -> {
                if (canStartAttack(p)) startAttack(isPlayer = true, FighterAction.KICK)
            }
            CombatInput.GRAPPLE_OR_PIN -> {
                if (o.isKnockedDown && !p.isBusy && distanceBetween(p, o) <= PIN_RANGE) {
                    initiatePin(pinnerIsPlayer = true)
                } else if (canStartAttack(p)) {
                    startAttack(isPlayer = true, FighterAction.GRAPPLE_SLAM)
                }
            }
            CombatInput.FINISHER -> {
                if (!p.isBusy && p.isFinisherReady && !world.pin.active) {
                    startAttack(isPlayer = true, FighterAction.FINISHER)
                }
            }
            CombatInput.KICKOUT_MASH -> Unit
        }
    }

    fun step(rawDt: Float, moveX: Float, moveY: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        if (dt <= 0f) return

        // Decay camera shake & visual overlays even after outcome
        var state = updateEffectsAndTimings(world, dt)

        if (state.outcome != null) {
            world = state
            return
        }

        // Hit-stop micro-freeze on heavy slams for punchy arcade feel
        if (state.hitStopTimer > 0f) {
            world = state.copy(hitStopTimer = (state.hitStopTimer - dt).coerceAtLeast(0f))
            return
        }

        state = state.copy(
            telemetry = state.telemetry.copy(
                elapsedSeconds = state.telemetry.elapsedSeconds + dt,
            ),
        )

        // Pin sequence overrides normal movement/combat
        if (state.pin.active) {
            world = stepPinSequence(state, dt)
            return
        }

        // Update player movement
        var player = stepFighterMovement(
            fighter = state.player,
            other = state.opponent,
            inputX = moveX,
            inputY = moveY,
            dt = dt,
        )

        // Update AI decision + movement
        val aiMove = computeAiMovement(state.opponent, player, dt)
        var opponent = stepFighterMovement(
            fighter = state.opponent,
            other = player,
            inputX = aiMove.first,
            inputY = aiMove.second,
            dt = dt,
        )

        state = state.copy(player = player, opponent = opponent)

        // Step fighter action timers and physics
        state = stepFighterPhysicsAndActions(state, dt)

        // Check AI triggers after movement
        state = processAiTrigger(state)

        // Update pin-ready indicator
        val canPin = !state.pin.active &&
            state.opponent.isKnockedDown &&
            !state.player.isBusy &&
            distanceBetween(state.player, state.opponent) <= PIN_RANGE

        world = state.copy(canPlayerPinNow = canPin)
    }

    private fun canStartAttack(fighter: FighterState): Boolean {
        return !fighter.isBusy && !world.pin.active
    }

    private fun startAttack(isPlayer: Boolean, action: FighterAction) {
        val attacker = if (isPlayer) world.player else world.opponent
        val defender = if (isPlayer) world.opponent else world.player
        val facingRight = if (defender.x >= attacker.x) true else false

        val duration = when (action) {
            FighterAction.PUNCH -> 0.24f
            FighterAction.KICK -> 0.34f
            FighterAction.GRAPPLE_SLAM -> 0.48f
            FighterAction.FINISHER -> 0.68f
            else -> 0.25f
        }

        val nextCombo = if (action == FighterAction.PUNCH && attacker.comboResetTimer > 0f) {
            (attacker.comboStep + 1) % 3
        } else {
            0
        }

        var updated = attacker.copy(
            facingRight = facingRight,
            action = action,
            actionTimer = 0f,
            actionDuration = duration,
            hasHitCurrentMove = false,
            comboStep = nextCombo,
            comboResetTimer = if (action == FighterAction.PUNCH) 0.7f else 0f,
        )

        if (action == FighterAction.FINISHER) {
            val dx = defender.x - attacker.x
            val dy = defender.y - attacker.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val lungeSpeed = min(dist * 2.4f, 520f)
            updated = updated.copy(
                momentum = 0f,
                vx = (dx / dist) * lungeSpeed,
                vy = (dy / dist) * lungeSpeed * 0.75f,
                vz = 280f,
            )
            val banner = SlamBannerMessage(
                id = allocateId(),
                title = attacker.superstar.finisherName,
                subtitle = "${attacker.superstar.name} UNLEASHES FINISHER!",
                tone = if (isPlayer) BannerTone.GOLD else BannerTone.CRIMSON,
                durationSeconds = 1.25f,
            )
            world = world.copy(activeBanner = banner, cameraShake = 14f)
            onSoundCue(SoundCue.FINISHER)
            onHapticImpact(true)
        } else if (action == FighterAction.PUNCH || action == FighterAction.KICK) {
            val dir = if (facingRight) 1f else -1f
            updated = updated.copy(vx = dir * if (action == FighterAction.KICK) 110f else 75f)
        }

        world = if (isPlayer) world.copy(player = updated) else world.copy(opponent = updated)
    }

    private fun stepFighterMovement(
        fighter: FighterState,
        other: FighterState,
        inputX: Float,
        inputY: Float,
        dt: Float,
    ): FighterState {
        if (fighter.isBusy) return fighter

        val mag = hypot(inputX, inputY)
        val normX = if (mag > 1f) inputX / mag else inputX
        val normY = if (mag > 1f) inputY / mag else inputY

        val isMoving = mag > 0.08f
        val speed = fighter.superstar.moveSpeed
        val nextX = (fighter.x + normX * speed * dt).coerceIn(MIN_X, MAX_X)
        val nextY = (fighter.y + normY * speed * 0.78f * dt).coerceIn(MIN_Y, MAX_Y)

        val facing = when {
            abs(normX) > 0.15f -> normX > 0f
            else -> other.x >= nextX
        }

        return fighter.copy(
            x = nextX,
            y = nextY,
            facingRight = facing,
            action = if (isMoving) FighterAction.MOVE else FighterAction.IDLE,
            walkPhase = if (isMoving) fighter.walkPhase + dt * 11f else fighter.walkPhase,
        )
    }

    private fun stepFighterPhysicsAndActions(state: RingWorldState, dt: Float): RingWorldState {
        var current = state
        current = updateSingleFighter(current, isPlayer = true, dt = dt)
        current = updateSingleFighter(current, isPlayer = false, dt = dt)
        current = resolveAttacks(current)
        return current
    }

    private fun updateSingleFighter(
        state: RingWorldState,
        isPlayer: Boolean,
        dt: Float,
    ): RingWorldState {
        var f = if (isPlayer) state.player else state.opponent
        var ropeL = state.ropeFlexLeft
        var ropeR = state.ropeFlexRight
        var ropeT = state.ropeFlexTop
        var ropeB = state.ropeFlexBottom

        // Trailing health bar catch-up
        val trailing = if (f.trailingHp > f.hp) {
            max(f.hp, f.trailingHp - 42f * dt)
        } else {
            f.hp
        }

        val hitFlash = (f.hitFlashTimer - dt).coerceAtLeast(0f)
        val comboReset = (f.comboResetTimer - dt).coerceAtLeast(0f)

        // Apply velocity and gravity
        var nx = f.x + f.vx * dt
        var ny = f.y + f.vy * dt
        var nz = f.z + f.vz * dt
        var nvx = f.vx * (1f - min(1f, dt * 6.5f))
        var nvy = f.vy * (1f - min(1f, dt * 6.5f))
        var nvz = if (nz > 0f || f.vz > 0f) f.vz - 980f * dt else 0f

        if (nz <= 0f) {
            nz = 0f
            if (f.vz < -220f) {
                // Mat bounce on heavy slam
                nvz = -f.vz * 0.22f
            } else {
                nvz = 0f
            }
        }

        // Rope bounce
        if (nx <= MIN_X) {
            nx = MIN_X
            if (abs(nvx) > 120f) {
                nvx = -nvx * 0.55f
                ropeL = (abs(nvx) / 260f).coerceIn(0.2f, 1f)
            } else {
                nvx = 0f
            }
        } else if (nx >= MAX_X) {
            nx = MAX_X
            if (abs(nvx) > 120f) {
                nvx = -nvx * 0.55f
                ropeR = (abs(nvx) / 260f).coerceIn(0.2f, 1f)
            } else {
                nvx = 0f
            }
        }

        if (ny <= MIN_Y) {
            ny = MIN_Y
            if (abs(nvy) > 90f) {
                nvy = -nvy * 0.5f
                ropeT = 0.6f
            } else {
                nvy = 0f
            }
        } else if (ny >= MAX_Y) {
            ny = MAX_Y
            if (abs(nvy) > 90f) {
                nvy = -nvy * 0.5f
                ropeB = 0.6f
            } else {
                nvy = 0f
            }
        }

        var nextAction = f.action
        var nextActionTimer = f.actionTimer + dt
        var nextKnockdownTimer = f.knockdownTimer
        var nextHp = f.hp

        when (f.action) {
            FighterAction.PUNCH,
            FighterAction.KICK,
            FighterAction.GRAPPLE_SLAM,
            FighterAction.FINISHER,
            FighterAction.HIT_STUN,
            FighterAction.KICKOUT_BURST -> {
                if (nextActionTimer >= f.actionDuration) {
                    nextAction = FighterAction.IDLE
                    nextActionTimer = 0f
                }
            }
            FighterAction.KNOCKED_DOWN -> {
                nextKnockdownTimer -= dt
                if (nextKnockdownTimer <= 0f) {
                    nextAction = FighterAction.IDLE
                    nextActionTimer = 0f
                    nextKnockdownTimer = 0f
                    // Second-wind recovery if knocked down at 0 HP and survived without being pinned
                    if (nextHp <= 0f) {
                        nextHp = (f.superstar.maxHp * 0.08f).coerceAtLeast(8f)
                    }
                }
            }
            else -> Unit
        }

        f = f.copy(
            x = nx,
            y = ny,
            z = nz,
            vx = nvx,
            vy = nvy,
            vz = nvz,
            hp = nextHp,
            trailingHp = trailing,
            hitFlashTimer = hitFlash,
            comboResetTimer = comboReset,
            action = nextAction,
            actionTimer = nextActionTimer,
            knockdownTimer = nextKnockdownTimer,
        )

        return if (isPlayer) {
            state.copy(
                player = f,
                ropeFlexLeft = ropeL,
                ropeFlexRight = ropeR,
                ropeFlexTop = ropeT,
                ropeFlexBottom = ropeB,
            )
        } else {
            state.copy(
                opponent = f,
                ropeFlexLeft = ropeL,
                ropeFlexRight = ropeR,
                ropeFlexTop = ropeT,
                ropeFlexBottom = ropeB,
            )
        }
    }

    private fun resolveAttacks(state: RingWorldState): RingWorldState {
        var current = state
        current = tryResolveSingleAttack(current, attackerIsPlayer = true)
        current = tryResolveSingleAttack(current, attackerIsPlayer = false)
        return current
    }

    private fun tryResolveSingleAttack(
        state: RingWorldState,
        attackerIsPlayer: Boolean,
    ): RingWorldState {
        val attacker = if (attackerIsPlayer) state.player else state.opponent
        val defender = if (attackerIsPlayer) state.opponent else state.player

        if (attacker.hasHitCurrentMove) return state

        val t = attacker.actionTimer
        val isHitWindow = when (attacker.action) {
            FighterAction.PUNCH -> t in 0.06f..0.16f
            FighterAction.KICK -> t in 0.10f..0.24f
            FighterAction.GRAPPLE_SLAM -> t in 0.24f..0.38f
            FighterAction.FINISHER -> t in 0.34f..0.52f
            else -> false
        }
        if (!isHitWindow) return state

        // Cannot strike someone already knocked down on the mat (must pin them!)
        if (defender.action == FighterAction.KNOCKED_DOWN ||
            defender.action == FighterAction.PINNED ||
            defender.action == FighterAction.PINNING
        ) {
            return state
        }

        val dx = defender.x - attacker.x
        val dy = abs(defender.y - attacker.y)
        val facingCorrectly = if (attacker.action == FighterAction.FINISHER) {
            true
        } else {
            (attacker.facingRight && dx >= -28f) || (!attacker.facingRight && dx <= 28f)
        }

        val rangeX = when (attacker.action) {
            FighterAction.PUNCH -> PUNCH_RANGE_X
            FighterAction.KICK -> KICK_RANGE_X
            FighterAction.GRAPPLE_SLAM -> GRAPPLE_RANGE_X
            FighterAction.FINISHER -> 185f
            else -> 0f
        }

        val dist = abs(dx)
        if (!facingCorrectly || dist > rangeX || dy > HIT_DEPTH_Y) return state

        // Calculate damage & momentum
        val difficultyMult = if (attackerIsPlayer) 1f else difficulty.damageScale
        val rawDamage = when (attacker.action) {
            FighterAction.PUNCH -> (7.5f + attacker.comboStep * 3f) * attacker.superstar.strikePower
            FighterAction.KICK -> 13.5f * attacker.superstar.strikePower
            FighterAction.GRAPPLE_SLAM -> 19.5f * attacker.superstar.grapplePower
            FighterAction.FINISHER -> 35f * ((attacker.superstar.strikePower + attacker.superstar.grapplePower) * 0.5f)
            else -> 0f
        } * difficultyMult

        val newDefenderHp = (defender.hp - rawDamage).coerceAtLeast(0f)
        val defenderHpRatio = newDefenderHp / defender.superstar.maxHp

        val momentumGain = when (attacker.action) {
            FighterAction.PUNCH -> 11f
            FighterAction.KICK -> 15f
            FighterAction.GRAPPLE_SLAM -> 22f
            else -> 0f
        }
        val wasFinisherReady = attacker.isFinisherReady
        val newMomentum = if (attacker.action == FighterAction.FINISHER) {
            0f
        } else {
            (attacker.momentum + momentumGain).coerceIn(0f, 100f)
        }

        val dir = if (defender.x >= attacker.x) 1f else -1f
        val triggersKnockdown = when (attacker.action) {
            FighterAction.FINISHER -> true
            FighterAction.GRAPPLE_SLAM -> true
            FighterAction.KICK -> defenderHpRatio <= 0.58f || newDefenderHp <= 0f
            FighterAction.PUNCH -> (attacker.comboStep == 2 && defenderHpRatio <= 0.65f) || newDefenderHp <= 0f
            else -> false
        }

        val knockdownDuration = when {
            newDefenderHp <= 0f -> 5.6f
            attacker.action == FighterAction.FINISHER -> 4.6f
            else -> (2.1f + (1f - defenderHpRatio) * 2.2f).coerceIn(2.1f, 4.4f)
        }

        val updatedDefender = defender.copy(
            hp = newDefenderHp,
            action = if (triggersKnockdown) FighterAction.KNOCKED_DOWN else FighterAction.HIT_STUN,
            actionTimer = 0f,
            actionDuration = if (triggersKnockdown) knockdownDuration else 0.22f,
            knockdownTimer = if (triggersKnockdown) knockdownDuration else 0f,
            hitFlashTimer = 0.16f,
            vx = dir * when (attacker.action) {
                FighterAction.PUNCH -> if (attacker.comboStep == 2) 270f else 150f
                FighterAction.KICK -> 340f
                FighterAction.GRAPPLE_SLAM -> 260f
                FighterAction.FINISHER -> 380f
                else -> 120f
            },
            vz = when (attacker.action) {
                FighterAction.GRAPPLE_SLAM -> 260f
                FighterAction.FINISHER -> 340f
                FighterAction.KICK -> if (triggersKnockdown) 190f else 80f
                else -> if (triggersKnockdown) 160f else 0f
            },
            momentum = (defender.momentum + 6f).coerceIn(0f, 100f),
        )

        val updatedAttacker = attacker.copy(
            hasHitCurrentMove = true,
            momentum = newMomentum,
        )

        // Visuals & audio feedback
        val isHeavy = attacker.action == FighterAction.GRAPPLE_SLAM ||
            attacker.action == FighterAction.FINISHER ||
            triggersKnockdown

        when (attacker.action) {
            FighterAction.PUNCH -> onSoundCue(SoundCue.PUNCH)
            FighterAction.KICK -> onSoundCue(SoundCue.KICK)
            FighterAction.GRAPPLE_SLAM -> onSoundCue(SoundCue.SLAM)
            FighterAction.FINISHER -> onSoundCue(SoundCue.SLAM)
            else -> Unit
        }
        onHapticImpact(isHeavy)

        val calloutColor = when {
            attacker.action == FighterAction.FINISHER -> ChampionshipGold
            attacker.action == FighterAction.GRAPPLE_SLAM -> OverdriveAmber
            attackerIsPlayer -> PlayerCyan
            else -> OpponentCrimson
        }
        val calloutText = when {
            attacker.action == FighterAction.FINISHER -> "FINISHER! -${rawDamage.toInt()}"
            attacker.action == FighterAction.GRAPPLE_SLAM -> "SLAM! -${rawDamage.toInt()}"
            attacker.comboStep == 2 -> "CRIT! -${rawDamage.toInt()}"
            else -> "-${rawDamage.toInt()}"
        }

        val newCallout = FloatingCallout(
            id = allocateId(),
            text = calloutText,
            x = defender.x,
            y = defender.y - 45f,
            z = defender.z + 55f,
            color = calloutColor,
            scale = if (isHeavy) 1.35f else 1.0f,
        )

        val newImpact = ImpactEffect(
            id = allocateId(),
            x = (attacker.x + defender.x) * 0.5f,
            y = defender.y,
            z = defender.z + 35f,
            color = calloutColor,
            maxRadius = if (attacker.action == FighterAction.FINISHER) 135f else if (isHeavy) 95f else 58f,
        )

        var newBanner = state.activeBanner
        if (!wasFinisherReady && newMomentum >= 100f && attackerIsPlayer) {
            newBanner = SlamBannerMessage(
                id = allocateId(),
                title = "FINISHER ARMED!",
                subtitle = "PRESS FINISHER FOR ${attacker.superstar.finisherName}",
                tone = BannerTone.GOLD,
                durationSeconds = 1.45f,
            )
        } else if (triggersKnockdown && defenderHpRatio <= 0.35f && attackerIsPlayer) {
            newBanner = SlamBannerMessage(
                id = allocateId(),
                title = "KNOCKDOWN! PIN NOW!",
                subtitle = "STAND OVER ${defender.superstar.name} & PRESS PIN [L]",
                tone = BannerTone.EMERALD,
                durationSeconds = 1.5f,
            )
        }

        val telemetry = if (attackerIsPlayer) {
            val nextCombo = state.telemetry.playerCurrentCombo + 1
            state.telemetry.copy(
                playerStrikesLanded = state.telemetry.playerStrikesLanded +
                    if (attacker.action == FighterAction.PUNCH || attacker.action == FighterAction.KICK) 1 else 0,
                playerGrapplesLanded = state.telemetry.playerGrapplesLanded +
                    if (attacker.action == FighterAction.GRAPPLE_SLAM || attacker.action == FighterAction.FINISHER) 1 else 0,
                playerCurrentCombo = nextCombo,
                playerMaxCombo = max(state.telemetry.playerMaxCombo, nextCombo),
                playerDamageDealt = state.telemetry.playerDamageDealt + rawDamage.toInt(),
            )
        } else {
            state.telemetry.copy(
                playerCurrentCombo = 0,
                aiDamageDealt = state.telemetry.aiDamageDealt + rawDamage.toInt(),
            )
        }

        return state.copy(
            player = if (attackerIsPlayer) updatedAttacker else updatedDefender,
            opponent = if (attackerIsPlayer) updatedDefender else updatedAttacker,
            callouts = (state.callouts + newCallout).takeLast(8),
            impacts = (state.impacts + newImpact).takeLast(8),
            activeBanner = newBanner,
            cameraShake = max(state.cameraShake, if (attacker.action == FighterAction.FINISHER) 20f else if (isHeavy) 10f else 4f),
            hitStopTimer = if (attacker.action == FighterAction.FINISHER) 0.08f else if (attacker.action == FighterAction.GRAPPLE_SLAM) 0.045f else 0f,
            telemetry = telemetry,
        )
    }

    private fun initiatePin(pinnerIsPlayer: Boolean) {
        val pinner = if (pinnerIsPlayer) world.player else world.opponent
        val pinned = if (pinnerIsPlayer) world.opponent else world.player

        // Higher HP makes kickout threshold easier to reach
        val hpRatio = pinned.hpRatio
        val threshold = when {
            hpRatio <= 0.05f -> 3.8f // Virtually impossible to kick out
            hpRatio <= 0.22f -> 1.55f
            hpRatio <= 0.38f -> 1.05f
            else -> 0.65f
        }

        val alignedPinner = pinner.copy(
            x = pinned.x + if (pinned.facingRight) -18f else 18f,
            y = pinned.y + 4f,
            z = 0f,
            vx = 0f,
            vy = 0f,
            vz = 0f,
            facingRight = pinned.x >= pinner.x,
            action = FighterAction.PINNING,
            actionTimer = 0f,
        )
        val updatedPinned = pinned.copy(
            vx = 0f,
            vy = 0f,
            vz = 0f,
            z = 0f,
            action = FighterAction.PINNED,
            actionTimer = 0f,
        )

        val banner = SlamBannerMessage(
            id = allocateId(),
            title = "PIN ATTEMPT!",
            subtitle = if (pinnerIsPlayer) "HOLD POSITION FOR 3-COUNT!" else "TAP RAPIDLY TO KICK OUT!",
            tone = if (pinnerIsPlayer) BannerTone.CYAN else BannerTone.CRIMSON,
            durationSeconds = 1.0f,
        )

        world = world.copy(
            player = if (pinnerIsPlayer) alignedPinner else updatedPinned,
            opponent = if (pinnerIsPlayer) updatedPinned else alignedPinner,
            pin = PinState(
                active = true,
                pinnerIsPlayer = pinnerIsPlayer,
                elapsed = 0f,
                targetDuration = 3.0f,
                currentCount = 0,
                escapeProgress = 0f,
                kickoutDifficultyThreshold = threshold,
            ),
            activeBanner = banner,
            canPlayerPinNow = false,
        )
    }

    private fun boostPlayerKickout(amount: Float) {
        val pin = world.pin
        if (!pin.active || pin.pinnerIsPlayer) return
        val hpFactor = (0.45f + world.player.hpRatio * 1.35f)
        val nextProgress = pin.escapeProgress + amount * hpFactor
        world = world.copy(pin = pin.copy(escapeProgress = nextProgress))
    }

    private fun stepPinSequence(state: RingWorldState, dt: Float): RingWorldState {
        val pin = state.pin
        val nextElapsed = pin.elapsed + dt

        // Determine count milestones: 1 at 0.85s, 2 at 1.80s, 3 at 2.85s
        val newCount = when {
            nextElapsed >= 2.85f -> 3
            nextElapsed >= 1.80f -> 2
            nextElapsed >= 0.85f -> 1
            else -> 0
        }

        var banner = state.activeBanner
        if (newCount > pin.currentCount) {
            if (newCount < 3) {
                onSoundCue(SoundCue.PIN_COUNT)
                onHapticImpact(false)
                banner = SlamBannerMessage(
                    id = allocateId(),
                    title = "$newCount!",
                    subtitle = if (newCount == 2) "SO CLOSE! ALMOST THREE!" else "REFEREE COUNTS ONE!",
                    tone = BannerTone.GOLD,
                    durationSeconds = 0.85f,
                )
            }
        }

        // AI kickout struggle when AI is pinned
        var nextEscape = pin.escapeProgress
        if (pin.pinnerIsPlayer) {
            val aiHp = state.opponent.hpRatio
            val autoRate = when {
                aiHp <= 0.06f -> 0.06f
                aiHp <= 0.22f -> 0.34f * difficulty.kickoutPower
                aiHp <= 0.36f -> 0.62f * difficulty.kickoutPower
                else -> 1.15f * difficulty.kickoutPower
            }
            nextEscape += autoRate * dt
        }

        // Check kickout before 3 count
        if (newCount < 3 && nextEscape >= pin.kickoutDifficultyThreshold) {
            return resolveKickout(state, pin, wasNearFall = newCount >= 2)
        }

        // Check 3-count victory!
        if (newCount >= 3) {
            val winnerIsPlayer = pin.pinnerIsPlayer
            val winner = if (winnerIsPlayer) state.player else state.opponent
            val loser = if (winnerIsPlayer) state.opponent else state.player

            onSoundCue(SoundCue.VICTORY)
            onHapticImpact(true)

            val updatedWinner = winner.copy(action = FighterAction.VICTORY)
            val updatedLoser = loser.copy(action = FighterAction.DEFEATED)

            return state.copy(
                player = if (winnerIsPlayer) updatedWinner else updatedLoser,
                opponent = if (winnerIsPlayer) updatedLoser else updatedWinner,
                pin = pin.copy(active = false, elapsed = nextElapsed, currentCount = 3),
                activeBanner = SlamBannerMessage(
                    id = allocateId(),
                    title = if (winnerIsPlayer) "3! NEW CHAMPION!" else "3! DEFEAT!",
                    subtitle = "${winner.superstar.name} WINS BY PINFALL",
                    tone = if (winnerIsPlayer) BannerTone.EMERALD else BannerTone.CRIMSON,
                    durationSeconds = 3.0f,
                ),
                cameraShake = 16f,
                outcome = MatchOutcome(
                    winnerIsPlayer = winnerIsPlayer,
                    winnerName = winner.superstar.name,
                    loserName = loser.superstar.name,
                    winMethod = WinMethod.PINFALL,
                    telemetry = state.telemetry,
                ),
            )
        }

        return state.copy(
            pin = pin.copy(
                elapsed = nextElapsed,
                currentCount = newCount,
                escapeProgress = nextEscape,
            ),
            activeBanner = banner,
        )
    }

    private fun resolveKickout(
        state: RingWorldState,
        pin: PinState,
        wasNearFall: Boolean,
    ): RingWorldState {
        onSoundCue(SoundCue.KICKOUT)
        onHapticImpact(true)

        val pinnerIsPlayer = pin.pinnerIsPlayer
        val pinner = if (pinnerIsPlayer) state.player else state.opponent
        val escaped = if (pinnerIsPlayer) state.opponent else state.player

        val pushDir = if (pinner.x >= escaped.x) 1f else -1f

        val nextPinner = pinner.copy(
            action = FighterAction.KICKOUT_BURST,
            actionTimer = 0f,
            actionDuration = 0.35f,
            vx = pushDir * 380f,
            vz = 140f,
        )
        val nextEscaped = escaped.copy(
            action = FighterAction.KICKOUT_BURST,
            actionTimer = 0f,
            actionDuration = 0.35f,
            momentum = (escaped.momentum + 16f).coerceIn(0f, 100f),
            hp = max(escaped.hp, escaped.superstar.maxHp * 0.08f),
        )

        val shockwave = ImpactEffect(
            id = allocateId(),
            x = escaped.x,
            y = escaped.y,
            z = 12f,
            color = VictoryEmerald,
            maxRadius = 140f,
        )

        return state.copy(
            player = if (pinnerIsPlayer) nextPinner else nextEscaped,
            opponent = if (pinnerIsPlayer) nextEscaped else nextPinner,
            pin = PinState(active = false),
            impacts = (state.impacts + shockwave).takeLast(8),
            cameraShake = 12f,
            telemetry = state.telemetry.copy(
                nearFalls = state.telemetry.nearFalls + if (wasNearFall) 1 else 0,
            ),
            activeBanner = SlamBannerMessage(
                id = allocateId(),
                title = if (wasNearFall) "2.9! KICK OUT!" else "KICK OUT!",
                subtitle = "${escaped.superstar.name} POWERS OUT OF THE PIN!",
                tone = if (pinnerIsPlayer) BannerTone.CRIMSON else BannerTone.EMERALD,
                durationSeconds = 1.3f,
            ),
        )
    }

    private fun computeAiMovement(
        ai: FighterState,
        player: FighterState,
        dt: Float,
    ): Pair<Float, Float> {
        if (ai.isBusy) return 0f to 0f

        aiThinkTimer -= dt
        val dx = player.x - ai.x
        val dy = player.y - ai.y
        val absDx = abs(dx)
        val absDy = abs(dy)

        // If player is knocked down and pin-vulnerable, sprint directly to pin!
        if (player.isKnockedDown && (player.hpRatio <= 0.38f || player.hp <= 0f)) {
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            if (dist <= PIN_RANGE * 0.78f) {
                aiDesiredAction = FighterAction.PINNING
                return 0f to 0f
            }
            return (dx / dist) to (dy / dist)
        }

        // If player is knocked down with plenty of HP, keep slight spacing
        if (player.isKnockedDown) {
            val idealX = player.x + (if (ai.x >= player.x) 160f else -160f)
            val sdx = idealX - ai.x
            val sdy = (player.y - ai.y)
            val dist = hypot(sdx, sdy).coerceAtLeast(1f)
            return if (dist > 30f) (sdx / dist * 0.7f) to (sdy / dist * 0.7f) else (0f to 0f)
        }

        if (aiThinkTimer <= 0f) {
            aiThinkTimer = difficulty.reactionInterval + Random.nextFloat() * 0.14f
            if (Random.nextFloat() < 0.28f) aiStrafeSign = -aiStrafeSign

            aiDesiredAction = when {
                ai.isFinisherReady && absDx < 190f && absDy < 65f -> FighterAction.FINISHER
                absDx <= 118f && absDy <= 52f && Random.nextFloat() < difficulty.aggression -> {
                    val roll = Random.nextFloat()
                    when {
                        roll < 0.45f -> FighterAction.PUNCH
                        roll < 0.78f -> FighterAction.KICK
                        else -> FighterAction.GRAPPLE_SLAM
                    }
                }
                else -> null
            }
        }

        // Stalk toward ideal strike pocket on left or right of player
        val pocketOffset = if (ai.x >= player.x) 92f else -92f
        val targetX = (player.x + pocketOffset).coerceIn(MIN_X, MAX_X)
        val targetY = (player.y + aiStrafeSign * 14f).coerceIn(MIN_Y, MAX_Y)

        val tx = targetX - ai.x
        val ty = targetY - ai.y
        val dist = hypot(tx, ty)
        return if (dist > 18f) {
            (tx / dist) to (ty / dist)
        } else {
            0f to 0f
        }
    }

    private fun processAiTrigger(state: RingWorldState): RingWorldState {
        val action = aiDesiredAction ?: return state
        aiDesiredAction = null
        if (state.opponent.isBusy || state.pin.active) return state

        if (action == FighterAction.PINNING) {
            if (state.player.isKnockedDown && distanceBetween(state.opponent, state.player) <= PIN_RANGE) {
                initiatePin(pinnerIsPlayer = false)
            }
            return world
        }

        startAttack(isPlayer = false, action = action)
        return world
    }

    private fun updateEffectsAndTimings(state: RingWorldState, dt: Float): RingWorldState {
        val nextBanner = state.activeBanner?.let { banner ->
            val nextAge = banner.ageSeconds + dt
            if (nextAge >= banner.durationSeconds) null else banner.copy(ageSeconds = nextAge)
        }

        val nextCallouts = state.callouts.mapNotNull { c ->
            val nextAge = c.ageSeconds + dt
            if (nextAge >= c.durationSeconds) null else c.copy(ageSeconds = nextAge, z = c.z + 36f * dt)
        }

        val nextImpacts = state.impacts.mapNotNull { imp ->
            val nextAge = imp.ageSeconds + dt
            if (nextAge >= imp.durationSeconds) null else imp.copy(ageSeconds = nextAge)
        }

        return state.copy(
            activeBanner = nextBanner,
            callouts = nextCallouts,
            impacts = nextImpacts,
            cameraShake = (state.cameraShake - dt * 42f).coerceAtLeast(0f),
            ropeFlexLeft = (state.ropeFlexLeft - dt * 3.5f).coerceAtLeast(0f),
            ropeFlexRight = (state.ropeFlexRight - dt * 3.5f).coerceAtLeast(0f),
            ropeFlexTop = (state.ropeFlexTop - dt * 3.5f).coerceAtLeast(0f),
            ropeFlexBottom = (state.ropeFlexBottom - dt * 3.5f).coerceAtLeast(0f),
        )
    }

    private fun distanceBetween(a: FighterState, b: FighterState): Float {
        return hypot(a.x - b.x, a.y - b.y)
    }
}
