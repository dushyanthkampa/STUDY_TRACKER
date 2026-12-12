package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAssistantRepo"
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

enum class StudyAiModel(
    val modelId: String,
    val label: String,
    val subtitle: String,
    val thinkingLevel: ThinkingLevel,
) {
    HYDROGEN(
        modelId = "gemini-4-hydrogen",
        label = "4 Hydrogen",
        subtitle = "Default · Fast & capable",
        thinkingLevel = ThinkingLevel.LOW,
    ),
    FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        label = "3.5 Flash-Lite",
        subtitle = "Ultra-fast responses",
        thinkingLevel = ThinkingLevel.MINIMAL,
    ),
    NEON(
        modelId = "gemini-4-neon",
        label = "4 Neon",
        subtitle = "Multi-step reasoning",
        thinkingLevel = ThinkingLevel.LOW,
    ),
    CARBON(
        modelId = "gemini-4-carbon",
        label = "4 Carbon",
        subtitle = "Deep coding & math",
        thinkingLevel = ThinkingLevel.LOW,
    ),
}

data class GroundingSource(
    val title: String,
    val uri: String,
    val domain: String,
)

data class AiStreamUpdate(
    val text: String,
    val modelLabel: String,
    val sources: List<GroundingSource> = emptyList(),
    val searchQueries: List<String> = emptyList(),
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val modelLabel: String? = null,
    val sources: List<GroundingSource> = emptyList(),
    val searchQueries: List<String> = emptyList(),
)

class AiAssistantRepository {
    private val systemPrompt = content {
        text(
            "You are the AI/ML Study Assistant inside AI/ML Study OS. " +
                "Answer machine learning, deep learning, statistics, SQL, DSA, and Python coding questions clearly and accurately. " +
                "Help the student master their 10-phase AI/ML Engineer roadmap. " +
                "When answering coding or ML algorithm questions, include concise code snippets in fenced code blocks and explain time/space complexity or key intuition."
        )
    }

    private val modelCache = mutableMapOf<Pair<StudyAiModel, Boolean>, GenerativeModel>()

    private fun getOrCreateModel(
        studyModel: StudyAiModel,
        useGoogleSearch: Boolean,
    ): GenerativeModel {
        val key = studyModel to useGoogleSearch
        return synchronized(modelCache) {
            modelCache.getOrPut(key) {
                Firebase.ai.generativeModel(
                    modelName = studyModel.modelId,
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = studyModel.thinkingLevel
                        }
                    },
                    tools = if (useGoogleSearch) listOf(Tool.googleSearch()) else emptyList(),
                    systemInstruction = systemPrompt,
                )
            }
        }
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

    fun streamStudyReply(
        historyMessages: List<AiChatMessage>,
        userPrompt: String,
        selectedModel: StudyAiModel = StudyAiModel.HYDROGEN,
        useGoogleSearch: Boolean = false,
    ): Flow<AiStreamUpdate> = flow {
        val chatHistory = historyMessages
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .map { msg ->
                content(if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        suspend fun collectFromModel(studyModel: StudyAiModel): String {
            val model = getOrCreateModel(studyModel, useGoogleSearch)
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            val sourcesByUri = linkedMapOf<String, GroundingSource>()
            val queries = linkedSetOf<String>()

            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }

                chunk.candidates.firstOrNull()?.groundingMetadata?.let { grounding ->
                    grounding.webSearchQueries.forEach { q ->
                        if (q.isNotBlank()) queries.add(q)
                    }
                    grounding.groundingChunks.forEach { gChunk ->
                        val web = gChunk.web ?: return@forEach
                        val uri = web.uri?.takeIf { it.isNotBlank() } ?: return@forEach
                        val title = web.title?.takeIf { it.isNotBlank() } ?: web.domain ?: uri
                        val domain = web.domain?.takeIf { it.isNotBlank() } ?: ""
                        sourcesByUri[uri] = GroundingSource(
                            title = title,
                            uri = uri,
                            domain = domain,
                        )
                    }
                }

                if (buffer.isNotEmpty() || sourcesByUri.isNotEmpty() || queries.isNotEmpty()) {
                    emit(
                        AiStreamUpdate(
                            text = buffer.toString(),
                            modelLabel = studyModel.label,
                            sources = sourcesByUri.values.toList(),
                            searchQueries = queries.toList(),
                        )
                    )
                }
            }
            return buffer.toString()
        }

        val fullReply = if (selectedModel == StudyAiModel.FLASH_LITE) {
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectFromModel(StudyAiModel.FLASH_LITE)
            }
        } else {
            try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    collectFromModel(selectedModel)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "${selectedModel.modelId} timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    collectFromModel(StudyAiModel.FLASH_LITE)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) {
                    throw e
                }
                Log.w(TAG, "${selectedModel.modelId} hit transient error; falling back", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    collectFromModel(StudyAiModel.FLASH_LITE)
                }
            }
        }

        if (fullReply.isBlank()) {
            throw IllegalStateException("AI assistant returned an empty response.")
        }
    }
}
