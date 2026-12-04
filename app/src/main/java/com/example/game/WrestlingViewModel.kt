package com.example.game

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GameUiState(
    val screen: ScreenRoute = ScreenRoute.MENU,
    val selectedPlayer: Superstar = SuperstarRoster.all[0],
    val selectedOpponent: Superstar = SuperstarRoster.all[2],
    val difficulty: Difficulty = Difficulty.CONTENDER,
    val isPaused: Boolean = false,
    val isMuted: Boolean = false,
    val world: RingWorldState? = null,
    val hapticPulseToken: Long = 0L,
    val lastHapticHeavy: Boolean = false,
)

class WrestlingViewModel : ViewModel() {

    private val soundEngine = SoundFxEngine()
    private var engine: WrestlingEngine? = null

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    @Volatile
    private var stickMoveX: Float = 0f

    @Volatile
    private var stickMoveY: Float = 0f

    private val pressedKeys = mutableSetOf<String>()

    fun selectPlayer(superstar: Superstar) {
        _uiState.update { state ->
            val adjustedOpponent = if (state.selectedOpponent.id == superstar.id) {
                SuperstarRoster.all.first { it.id != superstar.id }
            } else {
                state.selectedOpponent
            }
            state.copy(selectedPlayer = superstar, selectedOpponent = adjustedOpponent)
        }
    }

    fun selectOpponent(superstar: Superstar) {
        _uiState.update { it.copy(selectedOpponent = superstar) }
    }

    fun selectDifficulty(difficulty: Difficulty) {
        _uiState.update { it.copy(difficulty = difficulty) }
    }

    fun startMatch() {
        val current = _uiState.value
        val newEngine = WrestlingEngine(
            playerSuperstar = current.selectedPlayer,
            opponentSuperstar = current.selectedOpponent,
            difficulty = current.difficulty,
            onSoundCue = { cue -> soundEngine.play(cue) },
            onHapticImpact = { heavy ->
                _uiState.update { s ->
                    s.copy(
                        hapticPulseToken = s.hapticPulseToken + 1L,
                        lastHapticHeavy = heavy,
                    )
                }
            },
        )
        engine = newEngine
        stickMoveX = 0f
        stickMoveY = 0f
        pressedKeys.clear()
        newEngine.triggerStartBell()
        _uiState.update {
            it.copy(
                screen = ScreenRoute.MATCH,
                isPaused = false,
                world = newEngine.world,
            )
        }
    }

    fun returnToMenu() {
        pressedKeys.clear()
        stickMoveX = 0f
        stickMoveY = 0f
        _uiState.update {
            it.copy(
                screen = ScreenRoute.MENU,
                isPaused = false,
                world = null,
            )
        }
    }

    fun togglePause() {
        _uiState.update { state ->
            if (state.world?.outcome != null) state else state.copy(isPaused = !state.isPaused)
        }
    }

    fun toggleMute() {
        _uiState.update { state ->
            val nextMuted = !state.isMuted
            soundEngine.isMuted = nextMuted
            state.copy(isMuted = nextMuted)
        }
    }

    fun setVirtualStick(dx: Float, dy: Float) {
        stickMoveX = dx.coerceIn(-1f, 1f)
        stickMoveY = dy.coerceIn(-1f, 1f)
    }

    fun setKeyDirection(keyLabel: String, isDown: Boolean) {
        if (isDown) {
            pressedKeys.add(keyLabel)
        } else {
            pressedKeys.remove(keyLabel)
        }
    }

    fun onCombatAction(input: CombatInput) {
        val activeEngine = engine ?: return
        if (_uiState.value.isPaused) return
        activeEngine.handlePlayerInput(input)
        _uiState.update { it.copy(world = activeEngine.world) }
    }

    fun tickFrame(dt: Float) {
        val state = _uiState.value
        val activeEngine = engine ?: return
        if (state.screen != ScreenRoute.MATCH || state.isPaused) return

        var keyX = 0f
        var keyY = 0f
        if ("A" in pressedKeys || "LEFT" in pressedKeys) keyX -= 1f
        if ("D" in pressedKeys || "RIGHT" in pressedKeys) keyX += 1f
        if ("W" in pressedKeys || "UP" in pressedKeys) keyY -= 1f
        if ("S" in pressedKeys || "DOWN" in pressedKeys) keyY += 1f

        val moveX = if (keyX != 0f || keyY != 0f) keyX else stickMoveX
        val moveY = if (keyX != 0f || keyY != 0f) keyY else stickMoveY

        activeEngine.step(dt, moveX, moveY)
        _uiState.update { it.copy(world = activeEngine.world) }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }
}
