package com.example.game

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiPanelState
import com.example.ai.CoachChatEntry
import com.example.ai.RingsideAiService
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "WrestlingViewModel"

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
    val scoutState: AiPanelState = AiPanelState.Idle,
    val postMatchAiState: AiPanelState = AiPanelState.Idle,
    val coachMessages: List<CoachChatEntry> = emptyList(),
    val coachReplyState: AiPanelState = AiPanelState.Idle,
)

class WrestlingViewModel : ViewModel() {

    private val soundEngine = SoundFxEngine()
    private val aiService = RingsideAiService()
    private var engine: WrestlingEngine? = null

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var scoutJob: Job? = null
    private var postMatchAiJob: Job? = null
    private var coachJob: Job? = null

    private val coachSdkHistory = mutableListOf<Content>()
    private var nextCoachMsgId = 1L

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
            state.copy(
                selectedPlayer = superstar,
                selectedOpponent = adjustedOpponent,
                scoutState = AiPanelState.Idle,
            )
        }
    }

    fun selectOpponent(superstar: Superstar) {
        _uiState.update {
            it.copy(selectedOpponent = superstar, scoutState = AiPanelState.Idle)
        }
    }

    fun selectDifficulty(difficulty: Difficulty) {
        _uiState.update {
            it.copy(difficulty = difficulty, scoutState = AiPanelState.Idle)
        }
    }

    fun startMatch() {
        val current = _uiState.value
        postMatchAiJob?.cancel()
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
                postMatchAiState = AiPanelState.Idle,
            )
        }
    }

    fun returnToMenu() {
        pressedKeys.clear()
        stickMoveX = 0f
        stickMoveY = 0f
        postMatchAiJob?.cancel()
        _uiState.update {
            it.copy(
                screen = ScreenRoute.MENU,
                isPaused = false,
                world = null,
                postMatchAiState = AiPanelState.Idle,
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

    fun requestMatchupScout() {
        val snapshot = _uiState.value
        scoutJob?.cancel()
        scoutJob = viewModelScope.launch {
            _uiState.update { it.copy(scoutState = AiPanelState.Loading) }
            try {
                val fullText = aiService.streamMatchupScout(
                    player = snapshot.selectedPlayer,
                    opponent = snapshot.selectedOpponent,
                    difficulty = snapshot.difficulty,
                    onChunk = { partial ->
                        _uiState.update { it.copy(scoutState = AiPanelState.Streaming(partial)) }
                    },
                )
                if (fullText.isNotBlank()) {
                    _uiState.update { it.copy(scoutState = AiPanelState.Success(fullText)) }
                } else {
                    _uiState.update {
                        it.copy(scoutState = AiPanelState.Error("Gemini returned an empty scouting report."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Matchup scout timed out", e)
                _uiState.update {
                    it.copy(scoutState = AiPanelState.Error("Scouting request timed out. Please try again."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Matchup scout failed", e)
                _uiState.update {
                    it.copy(scoutState = AiPanelState.Error(e.localizedMessage ?: "Failed to generate scouting briefing."))
                }
            }
        }
    }

    fun requestPostMatchAnalysis() {
        val snapshot = _uiState.value
        val outcome = snapshot.world?.outcome ?: return
        postMatchAiJob?.cancel()
        postMatchAiJob = viewModelScope.launch {
            _uiState.update { it.copy(postMatchAiState = AiPanelState.Loading) }
            try {
                val fullText = aiService.streamPostMatchAnalysis(
                    outcome = outcome,
                    difficulty = snapshot.difficulty,
                    onChunk = { partial ->
                        _uiState.update { it.copy(postMatchAiState = AiPanelState.Streaming(partial)) }
                    },
                )
                if (fullText.isNotBlank()) {
                    _uiState.update { it.copy(postMatchAiState = AiPanelState.Success(fullText)) }
                } else {
                    _uiState.update {
                        it.copy(postMatchAiState = AiPanelState.Error("Gemini returned an empty match report."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Post-match AI analysis timed out", e)
                _uiState.update {
                    it.copy(postMatchAiState = AiPanelState.Error("Ringside analysis timed out. Please try again."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Post-match AI analysis failed", e)
                _uiState.update {
                    it.copy(postMatchAiState = AiPanelState.Error(e.localizedMessage ?: "Failed to generate match breakdown."))
                }
            }
        }
    }

    fun askCornerCoach(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty()) return
        val snapshot = _uiState.value

        coachJob?.cancel()
        coachJob = viewModelScope.launch {
            val userEntry = CoachChatEntry(id = nextCoachMsgId++, isUser = true, text = question)
            _uiState.update {
                it.copy(
                    coachMessages = it.coachMessages + userEntry,
                    coachReplyState = AiPanelState.Loading,
                )
            }
            try {
                val replyText = aiService.streamCoachChatReply(
                    history = coachSdkHistory.toList(),
                    userQuestion = question,
                    player = snapshot.selectedPlayer,
                    opponent = snapshot.selectedOpponent,
                    difficulty = snapshot.difficulty,
                    onChunk = { partial ->
                        _uiState.update { it.copy(coachReplyState = AiPanelState.Streaming(partial)) }
                    },
                )
                if (replyText.isNotBlank()) {
                    coachSdkHistory.add(content("user") { text(question) })
                    coachSdkHistory.add(content("model") { text(replyText) })
                    val aiEntry = CoachChatEntry(id = nextCoachMsgId++, isUser = false, text = replyText)
                    _uiState.update {
                        it.copy(
                            coachMessages = it.coachMessages + aiEntry,
                            coachReplyState = AiPanelState.Success(replyText),
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(coachReplyState = AiPanelState.Error("Corner Coach returned an empty response."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Corner Coach timed out", e)
                _uiState.update {
                    it.copy(coachReplyState = AiPanelState.Error("Corner Coach timed out. Please try again."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Corner Coach failed", e)
                _uiState.update {
                    it.copy(coachReplyState = AiPanelState.Error(e.localizedMessage ?: "Corner Coach request failed."))
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }
}
