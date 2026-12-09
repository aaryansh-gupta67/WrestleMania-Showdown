const { initializeApp } = require("firebase-admin/app");
const { defineSecret } = require("firebase-functions/params");
const { HttpsError, onCall } = require("firebase-functions/v2/https");

initializeApp();

const openAiApiKey = defineSecret("OPENAI_API_KEY");

const MAX_HISTORY_ITEMS = 8;
const MAX_QUESTION_LENGTH = 1200;

function cleanText(value, maxLength) {
  return typeof value === "string" ? value.trim().slice(0, maxLength) : "";
}

function extractOutputText(payload) {
  if (typeof payload.output_text === "string" && payload.output_text.trim()) {
    return payload.output_text.trim();
  }

  const chunks = [];
  for (const item of payload.output || []) {
    for (const part of item.content || []) {
      if (part.type === "output_text" && typeof part.text === "string") {
        chunks.push(part.text);
      }
    }
  }
  return chunks.join("\n").trim();
}

exports.openAiCornerCoach = onCall(
  {
    region: "us-central1",
    enforceAppCheck: true,
    secrets: [openAiApiKey],
    timeoutSeconds: 55,
    maxInstances: 5,
  },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Sign in before using Corner Coach.");
    }

    const data = request.data || {};
    const question = cleanText(data.question, MAX_QUESTION_LENGTH);
    if (!question) {
      throw new HttpsError("invalid-argument", "Enter a question for Corner Coach.");
    }

    const playerName = cleanText(data.playerName, 80) || "Player";
    const opponentName = cleanText(data.opponentName, 80) || "Opponent";
    const difficulty = cleanText(data.difficulty, 40) || "Contender";

    const history = Array.isArray(data.history)
      ? data.history.slice(-MAX_HISTORY_ITEMS).flatMap((entry) => {
          if (!entry || typeof entry !== "object") return [];
          const role = entry.role === "assistant" ? "assistant" : entry.role === "user" ? "user" : null;
          const content = cleanText(entry.content, 800);
          return role && content ? [{ role, content }] : [];
        })
      : [];

    const input = [
      ...history,
      {
        role: "user",
        content:
          "Match context: " + playerName + " vs " + opponentName +
          " on " + difficulty + " difficulty.\n" +
          "Question: " + question,
      },
    ];

    let apiResponse;
    try {
      apiResponse = await fetch("https://api.openai.com/v1/responses", {
        method: "POST",
        headers: {
          "Authorization": "Bearer " + openAiApiKey.value(),
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          model: "gpt-5-mini",
          instructions:
            "You are the Corner Coach for WrestleMania Showdown, a fictional 2D wrestling game. " +
            "Give concise, friendly, game-focused strategy about controls, timing, matchups, " +
            "and game mechanics. Do not claim to control the game. Keep replies under 140 words.",
          input,
          max_output_tokens: 240,
          store: false,
        }),
        signal: AbortSignal.timeout(45000),
      });
    } catch (_error) {
      throw new HttpsError("unavailable", "ChatGPT could not be reached. Please try again.");
    }

    const payload = await apiResponse.json().catch(() => ({}));
    if (!apiResponse.ok) {
      if (apiResponse.status === 429) {
        throw new HttpsError("resource-exhausted", "ChatGPT is busy or the API usage limit was reached.");
      }
      if (apiResponse.status === 401) {
        throw new HttpsError("failed-precondition", "The server-side OpenAI key is not configured correctly.");
      }
      throw new HttpsError("internal", "ChatGPT could not complete the request. Please try again.");
    }

    const text = extractOutputText(payload);
    if (!text) {
      throw new HttpsError("internal", "ChatGPT returned an empty response.");
    }
    return { text };
  },
);
