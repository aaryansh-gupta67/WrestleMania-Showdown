package com.example.game

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiPanelState
import com.example.ai.CoachChatEntry
import com.example.ai.CoachProvider
import com.example.ai.OpenAiCoachService
import com.example.ai.RingsideAiService
import com.example.data.CareerRepository
import com.example.data.CloudUiState
import com.example.data.DualDbSyncStats
import com.example.data.MatchHistoryFilter
import com.example.data.MatchRecord
import com.example.data.UserCareerProfile
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "WrestlingViewModel"

sealed interface CloudMatchSaveState {
    data object Idle : CloudMatchSaveState
    data object Saving : CloudMatchSaveState
    data class Saved(val matchId: String) : CloudMatchSaveState
    data class Error(val message: String) : CloudMatchSaveState
}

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
    val coachProvider: CoachProvider = CoachProvider.GEMINI,
    val cloudMatchSaveState: CloudMatchSaveState = CloudMatchSaveState.Idle,
)

@OptIn(ExperimentalCoroutinesApi::class)
class WrestlingViewModel(
    private val currentUserId: String,
    private val displayName: String,
    private val careerRepository: CareerRepository,
) : ViewModel() {

    private val soundEngine = SoundFxEngine()
    private val aiService = RingsideAiService()
    private val openAiCoachService = OpenAiCoachService()
    private var engine: WrestlingEngine? = null

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _matchFilter = MutableStateFlow(MatchHistoryFilter.ALL)
    val matchFilter: StateFlow<MatchHistoryFilter> = _matchFilter.asStateFlow()

    private var scoutJob: Job? = null
    private var postMatchAiJob: Job? = null
    private var coachJob: Job? = null
    private var saveMatchJob: Job? = null

    private var matchRecordedForCurrentBout = false
    private var pendingBreakdownForSavedMatch: String? = null
    private var userChangedPlayer = false
    private var restoredFavoriteOnce = false

    val dualDbStats: StateFlow<DualDbSyncStats> =
        careerRepository.observeDualDbStats(currentUserId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DualDbSyncStats(),
            )

    val careerProfileState: StateFlow<CloudUiState<UserCareerProfile?>> =
        careerRepository.observeProfile(currentUserId)
            .onEach { profile ->
                if (!userChangedPlayer && !restoredFavoriteOnce && profile != null) {
                    restoredFavoriteOnce = true
                    val savedStar = SuperstarRoster.all.firstOrNull { it.id == profile.favoriteSuperstarId }
                    if (savedStar != null) {
                        applyPlayerSelection(savedStar)
                    }
                }
            }
            .map<UserCareerProfile?, CloudUiState<UserCareerProfile?>> { CloudUiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(CloudUiState.Error(error.localizedMessage ?: "Failed to read local career SQL table."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading,
            )

    val recentMatchesState: StateFlow<CloudUiState<List<MatchRecord>>> =
        _matchFilter
            .flatMapLatest { filter ->
                careerRepository.observeRecentMatches(currentUserId, filter = filter)
            }
            .map<List<MatchRecord>, CloudUiState<List<MatchRecord>>> { CloudUiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(CloudUiState.Error(error.localizedMessage ?: "Failed to query SQL match ledger."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading,
            )

    private val coachSdkHistory = mutableListOf<Content>()
    private var nextCoachMsgId = 1L

    @Volatile
    private var stickMoveX: Float = 0f

    @Volatile
    private var stickMoveY: Float = 0f

    private val pressedKeys = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            careerRepository.ensureProfileExists(
                userId = currentUserId,
                displayName = displayName,
                favoriteSuperstarId = _uiState.value.selectedPlayer.id,
            )
            careerRepository.syncPendingSqlToFirebase(
                userId = currentUserId,
                displayName = displayName,
                favoriteSuperstarId = _uiState.value.selectedPlayer.id,
            )
        }
        viewModelScope.launch {
            careerRepository.streamCloudProfileToSql(currentUserId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Cloud profile stream error", e)
                }
                .collect()
        }
        viewModelScope.launch {
            careerRepository.streamCloudMatchesToSql(currentUserId)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Cloud matches stream error", e)
                }
                .collect()
        }
    }

    fun selectMatchFilter(filter: MatchHistoryFilter) {
        _matchFilter.value = filter
    }

    fun syncPendingRecordsNow() {
        val starId = _uiState.value.selectedPlayer.id
        viewModelScope.launch {
            careerRepository.syncPendingSqlToFirebase(
                userId = currentUserId,
                displayName = displayName,
                favoriteSuperstarId = starId,
            )
        }
    }

    private fun applyPlayerSelection(superstar: Superstar) {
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

    fun selectPlayer(superstar: Superstar) {
        userChangedPlayer = true
        applyPlayerSelection(superstar)
        viewModelScope.launch {
            careerRepository.updateFavoriteSuperstar(
                userId = currentUserId,
                superstarId = superstar.id,
                displayName = displayName,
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

    fun selectCoachProvider(provider: CoachProvider) {
        if (_uiState.value.coachProvider == provider) return
        coachSdkHistory.clear()
        _uiState.update {
            it.copy(
                coachProvider = provider,
                coachMessages = emptyList(),
                coachReplyState = AiPanelState.Idle,
            )
        }
    }

    fun startMatch() {
        val current = _uiState.value
        postMatchAiJob?.cancel()
        saveMatchJob?.cancel()
        matchRecordedForCurrentBout = false
        pendingBreakdownForSavedMatch = null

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
                cloudMatchSaveState = CloudMatchSaveState.Idle,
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
                cloudMatchSaveState = CloudMatchSaveState.Idle,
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
        val updatedWorld = activeEngine.world
        _uiState.update { it.copy(world = updatedWorld) }
        checkAndRecordMatchOutcome(updatedWorld.outcome)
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
        val updatedWorld = activeEngine.world
        _uiState.update { it.copy(world = updatedWorld) }
        checkAndRecordMatchOutcome(updatedWorld.outcome)
    }

    private fun checkAndRecordMatchOutcome(outcome: MatchOutcome?) {
        if (outcome != null && !matchRecordedForCurrentBout) {
            matchRecordedForCurrentBout = true
            persistOutcomeToCloud(outcome, _uiState.value.difficulty)
        }
    }

    fun retryCloudMatchSave() {
        val outcome = _uiState.value.world?.outcome ?: return
        if (_uiState.value.cloudMatchSaveState is CloudMatchSaveState.Saving) return
        persistOutcomeToCloud(outcome, _uiState.value.difficulty)
    }

    private fun persistOutcomeToCloud(outcome: MatchOutcome, difficulty: Difficulty) {
        val starId = _uiState.value.selectedPlayer.id
        saveMatchJob?.cancel()
        saveMatchJob = viewModelScope.launch {
            _uiState.update { it.copy(cloudMatchSaveState = CloudMatchSaveState.Saving) }
            val result = careerRepository.recordCompletedMatch(
                userId = currentUserId,
                outcome = outcome,
                difficulty = difficulty,
                displayName = displayName,
                favoriteSuperstarId = starId,
            )
            result.fold(
                onSuccess = { matchId ->
                    _uiState.update { it.copy(cloudMatchSaveState = CloudMatchSaveState.Saved(matchId)) }
                    val pendingBreakdown = pendingBreakdownForSavedMatch
                    if (!pendingBreakdown.isNullOrBlank()) {
                        pendingBreakdownForSavedMatch = null
                        careerRepository.attachAiBreakdown(matchId, pendingBreakdown)
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            cloudMatchSaveState = CloudMatchSaveState.Error(
                                error.localizedMessage ?: "Failed to sync match telemetry."
                            )
                        )
                    }
                },
            )
        }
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
                    when (val saveState = _uiState.value.cloudMatchSaveState) {
                        is CloudMatchSaveState.Saved -> {
                            careerRepository.attachAiBreakdown(saveState.matchId, fullText)
                        }
                        CloudMatchSaveState.Saving -> {
                            pendingBreakdownForSavedMatch = fullText
                        }
                        else -> Unit
                    }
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
                val replyText = when (snapshot.coachProvider) {
                    CoachProvider.GEMINI -> aiService.streamCoachChatReply(
                        history = coachSdkHistory.toList(),
                        userQuestion = question,
                        player = snapshot.selectedPlayer,
                        opponent = snapshot.selectedOpponent,
                        difficulty = snapshot.difficulty,
                        onChunk = { partial ->
                            _uiState.update { it.copy(coachReplyState = AiPanelState.Streaming(partial)) }
                        },
                    )
                    CoachProvider.CHATGPT -> openAiCoachService.reply(
                        userQuestion = question,
                        playerName = snapshot.selectedPlayer.name,
                        opponentName = snapshot.selectedOpponent.name,
                        difficulty = snapshot.difficulty.label,
                        history = snapshot.coachMessages,
                    )
                }
                if (replyText.isNotBlank()) {
                    if (snapshot.coachProvider == CoachProvider.GEMINI) {
                        coachSdkHistory.add(content("user") { text(question) })
                        coachSdkHistory.add(content("model") { text(replyText) })
                    }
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
