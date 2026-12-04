package com.example.ai

import android.util.Log
import com.example.game.Difficulty
import com.example.game.MatchOutcome
import com.example.game.Superstar
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "RingsideAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiPanelState {
    data object Idle : AiPanelState
    data object Loading : AiPanelState
    data class Streaming(val text: String) : AiPanelState
    data class Success(val text: String) : AiPanelState
    data class Error(val message: String) : AiPanelState
}

data class CoachChatEntry(
    val id: Long,
    val isUser: Boolean,
    val text: String,
)

class RingsideAiService {

    private val analystInstruction = content {
        text(
            "You are the Mission Control Ringside Analyst & Corner Coach for WrestleMania Showdown, " +
                "a 2D canvas wrestling game with Punch (J, 3-hit combo), Kick (K, knockback), " +
                "Grapple/Pin (L, slam when standing or 3-count pin over a knocked-down rival), " +
                "and 100% Momentum Finisher (Space). Keep responses punchy, tactical, high-energy, " +
                "and concise (under 140 words) with clear section headings."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = analystInstruction,
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency low.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun streamMatchupScout(
        player: Superstar,
        opponent: Superstar,
        difficulty: Difficulty,
        onChunk: (String) -> Unit,
    ): String {
        val prompt = """
            Generate a pre-match Mission Control Tactical Scout Briefing:
            - Player Superstar: ${player.name} (${player.styleTag}, PWR ${player.powerStat}, SPD ${player.speedStat}, TEC ${player.techStat}, Finisher: ${player.finisherName})
            - CPU Opponent: ${opponent.name} (${opponent.styleTag}, PWR ${opponent.powerStat}, SPD ${opponent.speedStat}, TEC ${opponent.techStat}, Finisher: ${opponent.finisherName})
            - AI Threat Level: ${difficulty.label}

            Include:
            1) PROMO CALLOUT: 1 hype broadcast sentence.
            2) GAMEPLAN: 2 concise combat tips tailored to these stats.
            3) PINFALL WINDOW: When to go for the 3-count pin against ${opponent.name}.
        """.trimIndent()

        return runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamPostMatchAnalysis(
        outcome: MatchOutcome,
        difficulty: Difficulty,
        onChunk: (String) -> Unit,
    ): String {
        val t = outcome.telemetry
        val resultLabel = if (outcome.winnerIsPlayer) "VICTORY" else "DEFEAT"
        val prompt = """
            Deliver a post-match Mission Control Ringside Breakdown:
            - Outcome: $resultLabel (${outcome.winnerName} defeated ${outcome.loserName} via ${outcome.winMethod.label})
            - AI Level: ${difficulty.label}
            - Match Clock: ${t.elapsedSeconds.toInt()}s
            - Player Strikes Landed: ${t.playerStrikesLanded}
            - Grapples/Finishers Landed: ${t.playerGrapplesLanded}
            - Max Combo: ${t.playerMaxCombo}x
            - Damage Dealt: ${t.playerDamageDealt} HP vs Damage Taken: ${t.aiDamageDealt} HP
            - Near Falls: ${t.nearFalls}

            Include:
            1) HEADLINE VERDICT: 1 sharp sports-broadcast summary sentence.
            2) TELEMETRY GRADE: Rate efficiency (S/A/B/C) and why in 1-2 sentences.
            3) REMATCH ADJUSTMENT: 1 specific tactical tip for the next bout.
        """.trimIndent()

        return runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamCoachChatReply(
        history: List<Content>,
        userQuestion: String,
        player: Superstar,
        opponent: Superstar,
        difficulty: Difficulty,
        onChunk: (String) -> Unit,
    ): String {
        val contextualQuestion =
            "[Matchup context: ${player.name} vs ${opponent.name} on ${difficulty.label}] $userQuestion"
        return runWithFallback { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(contextualQuestion).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }
}
