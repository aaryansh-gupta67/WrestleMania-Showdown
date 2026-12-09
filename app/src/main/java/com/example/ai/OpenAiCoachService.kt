package com.example.ai

import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

/**
 * Calls the authenticated Firebase callable function. The OpenAI API key is kept
 * in Firebase Secret Manager and is never packaged in the Android application.
 */
class OpenAiCoachService {

    private val callable by lazy {
        FirebaseFunctions.getInstance("us-central1")
            .getHttpsCallable("openAiCornerCoach")
    }

    suspend fun reply(
        userQuestion: String,
        playerName: String,
        opponentName: String,
        difficulty: String,
        history: List<CoachChatEntry>,
    ): String {
        val request = mapOf(
            "question" to userQuestion.take(1200),
            "playerName" to playerName.take(80),
            "opponentName" to opponentName.take(80),
            "difficulty" to difficulty.take(40),
            "history" to history.takeLast(8).map { entry ->
                mapOf(
                    "role" to if (entry.isUser) "user" else "assistant",
                    "content" to entry.text.take(800),
                )
            },
        )

        val result = callable.call(request).await()
        val response = result.data as? Map<*, *>
            ?: throw IllegalStateException("ChatGPT service returned an invalid response.")
        return (response["text"] as? String)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw IllegalStateException("ChatGPT returned an empty response.")
    }
}
