package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

private const val FLASHCARD_TAG = "FlashcardAiGen"
private const val PRIMARY_FLASHCARD_TIMEOUT_MS = 25_000L
private const val FALLBACK_FLASHCARD_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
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

data class GeneratedFlashcardDraft(
    val question: String,
    val answer: String,
    val codeSnippet: String,
    val topicTag: String,
)

class FlashcardAiGenerator {
    private val flashcardSchema = Schema.obj(
        properties = mapOf(
            "cards" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(
                            description = "Concise active-recall question testing a core ML, math, SQL, DSA, or Python concept"
                        ),
                        "answer" to Schema.string(
                            description = "Clear, high-signal 1-3 sentence explanation with key intuition or complexity"
                        ),
                        "codeSnippet" to Schema.string(
                            description = "Optional short Python, PyTorch, or SQL snippet illustrating the concept, or empty string if purely conceptual"
                        ),
                        "topicTag" to Schema.string(
                            description = "Short topic label such as PyTorch, Transformers, SQL, or DSA"
                        ),
                    ),
                    optionalProperties = listOf("codeSnippet"),
                ),
                description = "List of generated study flashcards",
            )
        )
    )

    private val systemPrompt = content {
        text(
            "You generate high-yield spaced repetition flashcards for an AI/ML Engineer student. " +
                "Each card must test one crisp, testable concept (never vague trivia). " +
                "Include concise Python, PyTorch, SQL, or NumPy code snippets when the concept involves syntax, APIs, or algorithms, " +
                "or return an empty string for codeSnippet when purely conceptual."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = flashcardSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt,
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt,
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun runWithFallback(
        block: suspend (GenerativeModel) -> String,
    ): String {
        try {
            return withTimeout(PRIMARY_FLASHCARD_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(FLASHCARD_TAG, "Primary flashcard model timed out; failing over to Flash-Lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(FLASHCARD_TAG, "Primary flashcard model hit transient error; failing over to Flash-Lite", e)
        }
        return withTimeout(FALLBACK_FLASHCARD_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateFlashcards(
        topicPrompt: String,
        phaseContext: String?,
        count: Int,
    ): List<GeneratedFlashcardDraft> {
        val clampedCount = count.coerceIn(3, 12)
        val prompt = buildString {
            append("Generate exactly $clampedCount distinct, exam-ready spaced-repetition flashcards ")
            if (!phaseContext.isNullOrBlank()) {
                append("for curriculum context: \"$phaseContext\". ")
            }
            append("Focus topic: \"${topicPrompt.trim()}\". ")
            append("Keep questions <= 240 chars, answers <= 700 chars, and topicTag <= 30 chars.")
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI flashcard generator returned an empty response.")
        }

        val root = JSONObject(jsonString)
        val array = root.getJSONArray("cards")
        val results = mutableListOf<GeneratedFlashcardDraft>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val question = obj.optString("question", "").trim().take(400)
            val answer = obj.optString("answer", "").trim().take(1200)
            val codeSnippet = obj.optString("codeSnippet", "").trim().take(1200)
            val topicTag = obj.optString("topicTag", topicPrompt.trim())
                .trim()
                .ifEmpty { "AI/ML" }
                .take(60)
            if (question.isNotEmpty() && answer.isNotEmpty()) {
                results.add(
                    GeneratedFlashcardDraft(
                        question = question,
                        answer = answer,
                        codeSnippet = codeSnippet,
                        topicTag = topicTag,
                    )
                )
            }
        }

        if (results.isEmpty()) {
            throw IllegalStateException("No valid flashcards were parsed from AI response.")
        }
        return results
    }
}
