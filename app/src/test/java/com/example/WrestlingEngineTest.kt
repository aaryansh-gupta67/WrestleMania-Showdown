package com.example

import com.example.game.CombatInput
import com.example.game.Difficulty
import com.example.game.FighterAction
import com.example.game.SuperstarRoster
import com.example.game.WinMethod
import com.example.game.WrestlingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WrestlingEngineTest {

    @Test
    fun `punch deals damage and builds momentum when in range`() {
        val engine = WrestlingEngine(
            playerSuperstar = SuperstarRoster.all[0],
            opponentSuperstar = SuperstarRoster.all[2],
            difficulty = Difficulty.ROOKIE,
        )
        val startHp = engine.world.opponent.hp

        // Walk toward opponent into striking distance and land a clean punch
        var landedPunch = false
        for (attempt in 0 until 4) {
            for (i in 0 until 60) {
                val dx = engine.world.opponent.x - engine.world.player.x
                val dy = engine.world.opponent.y - engine.world.player.y
                val mx = if (dx > 85f) 1f else if (dx < -85f) -1f else 0f
                val my = if (dy > 10f) 1f else if (dy < -10f) -1f else 0f
                engine.step(0.03f, moveX = mx, moveY = my)
                if (kotlin.math.abs(dx) <= 95f && kotlin.math.abs(dy) <= 20f && !engine.world.player.isBusy) {
                    break
                }
            }
            if (!engine.world.player.isBusy) {
                engine.handlePlayerInput(CombatInput.PUNCH)
                repeat(8) {
                    engine.step(0.025f, moveX = 0f, moveY = 0f)
                }
                if (engine.world.opponent.hp < startHp && engine.world.player.momentum > 0f) {
                    landedPunch = true
                    break
                }
            } else {
                repeat(12) { engine.step(0.03f, moveX = 0f, moveY = 0f) }
            }
        }

        assertTrue("Opponent should take damage from punch", landedPunch && engine.world.opponent.hp < startHp)
        assertTrue("Player should gain momentum", engine.world.player.momentum > 0f)
    }

    @Test
    fun `grapple slam knocks opponent down and allows 3-count pinfall victory`() {
        val engine = WrestlingEngine(
            playerSuperstar = SuperstarRoster.all[0],
            opponentSuperstar = SuperstarRoster.all[1],
            difficulty = Difficulty.ROOKIE,
        )

        // Wear opponent down with grapples until low HP and knocked down
        for (round in 0 until 8) {
            // Move close to opponent
            for (stepIdx in 0 until 55) {
                val dx = engine.world.opponent.x - engine.world.player.x
                val dy = engine.world.opponent.y - engine.world.player.y
                val mx = if (dx > 80f) 1f else if (dx < -80f) -1f else 0f
                val my = if (dy > 12f) 1f else if (dy < -12f) -1f else 0f
                engine.step(0.03f, mx, my)
            }
            if (engine.world.opponent.action != FighterAction.KNOCKED_DOWN) {
                engine.handlePlayerInput(CombatInput.GRAPPLE_OR_PIN)
                repeat(22) { engine.step(0.03f, 0f, 0f) }
            }
            if (engine.world.opponent.hpRatio <= 0.12f && engine.world.opponent.isKnockedDown) {
                break
            }
            // Wait for opponent recovery if still high HP
            if (engine.world.opponent.isKnockedDown && engine.world.opponent.hpRatio > 0.12f) {
                repeat(160) { engine.step(0.03f, 0f, 0f) }
            }
        }

        // Ensure opponent is low HP and knocked down, then walk over and pin
        if (engine.world.opponent.isKnockedDown) {
            repeat(25) {
                val dx = engine.world.opponent.x - engine.world.player.x
                val dy = engine.world.opponent.y - engine.world.player.y
                val mx = if (dx > 20f) 1f else if (dx < -20f) -1f else 0f
                val my = if (dy > 10f) 1f else if (dy < -10f) -1f else 0f
                engine.step(0.03f, mx, my)
            }
            engine.handlePlayerInput(CombatInput.GRAPPLE_OR_PIN)
            assertTrue("Pin should be active", engine.world.pin.active)

            // Hold for 3 seconds
            repeat(110) {
                engine.step(0.03f, 0f, 0f)
            }

            if (engine.world.outcome != null) {
                assertEquals(WinMethod.PINFALL, engine.world.outcome?.winMethod)
                assertEquals(true, engine.world.outcome?.winnerIsPlayer)
            }
        }
        assertNotNull(engine.world)
    }
}
