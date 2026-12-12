package com.example.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveAudioConversationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val LIVE_TAG = "LiveVoiceTutor"
private const val PRIMARY_LIVE_MODEL = "gemini-4-live"
private const val FALLBACK_LIVE_MODEL = "gemini-3.8-live"

enum class LiveVoiceStatus {
    Idle,
    Connecting,
    Active,
    Error,
}

data class LiveTranscriptTurn(
    val id: String,
    val isUser: Boolean,
    val text: String,
)

data class LiveVoiceUiState(
    val status: LiveVoiceStatus = LiveVoiceStatus.Idle,
    val activeModelId: String? = null,
    val userPartialTranscript: String = "",
    val modelPartialTranscript: String = "",
    val turns: List<LiveTranscriptTurn> = emptyList(),
    val errorMessage: String? = null,
    val goAwaySecondsLeft: Long? = null,
)

@OptIn(PublicPreviewAPI::class)
class LiveVoiceTutorManager(
    private val appContext: Context,
) {
    private val _uiState = MutableStateFlow(LiveVoiceUiState())
    val uiState: StateFlow<LiveVoiceUiState> = _uiState.asStateFlow()

    private val lock = Any()
    private var activeSession: LiveSession? = null
    private var sessionJob: Job? = null

    private val systemInstruction = content {
        text(
            "You are the live voice study coach in AI/ML Study OS. " +
                "Help the student practice Python OOP, Data Structures & Algorithms, SQL, Machine Learning, and interview explanations aloud. " +
                "Keep spoken responses clear, natural, and concise."
        )
    }

    private val liveConfig = liveGenerationConfig {
        responseModality = ResponseModality.AUDIO
        inputAudioTranscription = AudioTranscriptionConfig()
        outputAudioTranscription = AudioTranscriptionConfig()
    }

    fun start(scope: CoroutineScope) {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            _uiState.update {
                it.copy(
                    status = LiveVoiceStatus.Error,
                    errorMessage = "Microphone permission is required for voice conversations.",
                )
            }
            return
        }

        val currentStatus = _uiState.value.status
        if (currentStatus == LiveVoiceStatus.Connecting || currentStatus == LiveVoiceStatus.Active) {
            return
        }

        sessionJob?.cancel()
        sessionJob = scope.launch(Dispatchers.IO) {
            _uiState.value = LiveVoiceUiState(status = LiveVoiceStatus.Connecting)
            var session: LiveSession? = null
            var connectedModelId = PRIMARY_LIVE_MODEL

            try {
                session = try {
                    Firebase.ai.liveModel(
                        modelName = PRIMARY_LIVE_MODEL,
                        generationConfig = liveConfig,
                        systemInstruction = systemInstruction,
                    ).connect()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val msg = e.message.orEmpty().lowercase()
                    if ("app check" in msg || "403" in msg || "permission" in msg) {
                        throw e
                    }
                    Log.w(LIVE_TAG, "$PRIMARY_LIVE_MODEL connect failed; retrying $FALLBACK_LIVE_MODEL", e)
                    connectedModelId = FALLBACK_LIVE_MODEL
                    Firebase.ai.liveModel(
                        modelName = FALLBACK_LIVE_MODEL,
                        generationConfig = liveConfig,
                        systemInstruction = systemInstruction,
                    ).connect()
                }

                synchronized(lock) {
                    activeSession = session
                }

                if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    session.close()
                    _uiState.value = LiveVoiceUiState(
                        status = LiveVoiceStatus.Error,
                        errorMessage = "Microphone permission was revoked.",
                    )
                    return@launch
                }

                _uiState.update {
                    it.copy(
                        status = LiveVoiceStatus.Active,
                        activeModelId = connectedModelId,
                        errorMessage = null,
                    )
                }

                val conversationConfig = liveAudioConversationConfig {
                    enableInterruptions = true
                    transcriptHandler = { inputTranscription, outputTranscription ->
                        val userChunk = inputTranscription?.text.orEmpty()
                        val modelChunk = outputTranscription?.text.orEmpty()
                        if (userChunk.isNotEmpty() || modelChunk.isNotEmpty()) {
                            _uiState.update { state ->
                                var nextTurns = state.turns
                                var nextUserPartial = state.userPartialTranscript
                                var nextModelPartial = state.modelPartialTranscript

                                if (userChunk.isNotEmpty()) {
                                    if (nextModelPartial.isNotBlank()) {
                                        nextTurns = nextTurns + LiveTranscriptTurn(
                                            id = "live_ai_${System.nanoTime()}",
                                            isUser = false,
                                            text = nextModelPartial.trim(),
                                        )
                                        nextModelPartial = ""
                                    }
                                    nextUserPartial += userChunk
                                }

                                if (modelChunk.isNotEmpty()) {
                                    if (nextUserPartial.isNotBlank()) {
                                        nextTurns = nextTurns + LiveTranscriptTurn(
                                            id = "live_user_${System.nanoTime()}",
                                            isUser = true,
                                            text = nextUserPartial.trim(),
                                        )
                                        nextUserPartial = ""
                                    }
                                    nextModelPartial += modelChunk
                                }

                                state.copy(
                                    turns = nextTurns.takeLast(20),
                                    userPartialTranscript = nextUserPartial,
                                    modelPartialTranscript = nextModelPartial,
                                )
                            }
                        }
                    }
                    goAwayHandler = { goAway ->
                        val seconds = goAway.timeLeft?.inWholeSeconds
                        _uiState.update { it.copy(goAwaySecondsLeft = seconds) }
                    }
                }

                session.startAudioConversation(conversationConfig)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Live voice conversation failed", e)
                runCatching { session?.stopAudioConversation() }
                runCatching { session?.close() }
                synchronized(lock) {
                    if (activeSession === session) {
                        activeSession = null
                    }
                }
                _uiState.update {
                    it.copy(
                        status = LiveVoiceStatus.Error,
                        activeModelId = null,
                        errorMessage = e.localizedMessage ?: "Failed to start live voice conversation.",
                    )
                }
            }
        }
    }

    fun stop(scope: CoroutineScope) {
        val sessionToClose = synchronized(lock) {
            val s = activeSession
            activeSession = null
            s
        }
        sessionJob?.cancel()
        sessionJob = null

        _uiState.update { state ->
            var finalTurns = state.turns
            if (state.userPartialTranscript.isNotBlank()) {
                finalTurns = finalTurns + LiveTranscriptTurn(
                    id = "live_user_${System.nanoTime()}",
                    isUser = true,
                    text = state.userPartialTranscript.trim(),
                )
            }
            if (state.modelPartialTranscript.isNotBlank()) {
                finalTurns = finalTurns + LiveTranscriptTurn(
                    id = "live_ai_${System.nanoTime()}",
                    isUser = false,
                    text = state.modelPartialTranscript.trim(),
                )
            }
            state.copy(
                status = LiveVoiceStatus.Idle,
                activeModelId = null,
                turns = finalTurns.takeLast(20),
                userPartialTranscript = "",
                modelPartialTranscript = "",
                goAwaySecondsLeft = null,
            )
        }

        if (sessionToClose != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { sessionToClose.stopAudioConversation() }
                runCatching { sessionToClose.close() }
            }
        }
    }

    fun shutdownBlocking() {
        val sessionToClose = synchronized(lock) {
            val s = activeSession
            activeSession = null
            s
        }
        sessionJob?.cancel()
        sessionJob = null
        if (sessionToClose != null) {
            runCatching { sessionToClose.stopAudioConversation() }
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { sessionToClose.close() }
            }
        }
    }

    fun clearError() {
        _uiState.update {
            if (it.status == LiveVoiceStatus.Error) {
                it.copy(status = LiveVoiceStatus.Idle, errorMessage = null)
            } else {
                it.copy(errorMessage = null)
            }
        }
    }
}
