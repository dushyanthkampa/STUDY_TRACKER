package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAssistantRepository
import com.example.ai.AiChatMessage
import com.example.ai.FlashcardAiGenerator
import com.example.ai.LiveVoiceTutorManager
import com.example.ai.LiveVoiceUiState
import com.example.ai.StudyAiModel
import com.example.data.ActivityLog
import com.example.data.RoadmapChecklistItem
import com.example.data.RoadmapPhase
import com.example.data.Sm2Quality
import com.example.data.Sm2Scheduler
import com.example.data.StudyAssessment
import com.example.data.StudyFlashcard
import com.example.data.StudyNotification
import com.example.data.StudyProject
import com.example.data.StudyRepository
import com.example.data.StudyTask
import com.example.data.TimetableSlot
import com.example.data.UserStudyProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

data class StudyDashboardData(
    val profile: UserStudyProfile,
    val tasks: List<StudyTask>,
    val slots: List<TimetableSlot>,
    val phases: List<RoadmapPhase>,
    val roadmapItems: List<RoadmapChecklistItem>,
    val flashcards: List<StudyFlashcard>,
    val projects: List<StudyProject>,
    val assessments: List<StudyAssessment>,
    val activities: List<ActivityLog>,
    val notifications: List<StudyNotification>,
)

data class FlashcardUiState(
    val isGenerating: Boolean = false,
    val errorMessage: String? = null,
    val lastGeneratedTopic: String? = null,
)

data class FocusTimerUiState(
    val isRunning: Boolean = false,
    val remainingSeconds: Int = 25 * 60,
    val selectedDurationMinutes: Int = 25,
    val activeSlotId: String? = null,
    val activeSlotLabel: String? = null,
)

data class AiAssistantUiState(
    val messages: List<AiChatMessage> = listOf(
        AiChatMessage(
            id = "welcome",
            isUser = false,
            text = "Ready for your 7 PM study block. Switch Gemini 4 models, enable Google Search grounding for live docs, or tap Voice Tutor for hands-free practice.",
            modelLabel = StudyAiModel.HYDROGEN.label,
        )
    ),
    val selectedModel: StudyAiModel = StudyAiModel.HYDROGEN,
    val isGoogleSearchEnabled: Boolean = false,
    val isGenerating: Boolean = false,
    val errorMessage: String? = null,
)

class StudyViewModel(
    private val repository: StudyRepository,
    private val aiRepository: AiAssistantRepository,
    private val liveVoiceManager: LiveVoiceTutorManager,
    private val currentUserId: String,
    private val flashcardGenerator: FlashcardAiGenerator = FlashcardAiGenerator(),
) : ViewModel() {

    private companion object {
        const val TAG = "StudyVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _focusTimer = MutableStateFlow(FocusTimerUiState())
    val focusTimer: StateFlow<FocusTimerUiState> = _focusTimer.asStateFlow()

    private val _aiState = MutableStateFlow(AiAssistantUiState())
    val aiState: StateFlow<AiAssistantUiState> = _aiState.asStateFlow()

    private val _flashcardState = MutableStateFlow(FlashcardUiState())
    val flashcardState: StateFlow<FlashcardUiState> = _flashcardState.asStateFlow()

    val liveVoiceState: StateFlow<LiveVoiceUiState> = liveVoiceManager.uiState

    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            val displayName = Firebase.auth.currentUser?.displayName
            repository.ensureInitialDataSeeded(currentUserId, displayName).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to initialize study data."
            }
        }
    }

    private fun <T> Flow<T>.toDataStateFlow(): Flow<DataState<T>> =
        map<T, DataState<T>> { DataState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing study stream", rootError)
                emit(DataState.Error(rootError.message ?: "Failed to sync study data"))
            }

    private val profileFlow = repository.observeProfile(currentUserId).toDataStateFlow()
    private val tasksFlow = repository.observeTasks(currentUserId).toDataStateFlow()
    private val slotsFlow = repository.observeTimetableSlots(currentUserId).toDataStateFlow()
    private val phasesFlow = repository.observePhases(currentUserId).toDataStateFlow()
    private val roadmapItemsFlow = repository.observeRoadmapItems(currentUserId).toDataStateFlow()
    private val flashcardsFlow = repository.observeFlashcards(currentUserId).toDataStateFlow()
    private val projectsFlow = repository.observeProjects(currentUserId).toDataStateFlow()
    private val assessmentsFlow = repository.observeAssessments(currentUserId).toDataStateFlow()
    private val activitiesFlow = repository.observeActivities(currentUserId).toDataStateFlow()
    private val notificationsFlow = repository.observeNotifications(currentUserId).toDataStateFlow()

    val dashboardState: StateFlow<DataState<StudyDashboardData>> = combine(
        listOf(
            profileFlow,
            tasksFlow,
            slotsFlow,
            phasesFlow,
            roadmapItemsFlow,
            flashcardsFlow,
            projectsFlow,
            assessmentsFlow,
            activitiesFlow,
            notificationsFlow,
        )
    ) { states ->
        val firstError = states.filterIsInstance<DataState.Error>().firstOrNull()
        if (firstError != null) {
            return@combine firstError
        }
        if (states.any { it is DataState.Loading }) {
            return@combine DataState.Loading
        }
        @Suppress("UNCHECKED_CAST")
        val profile = (states[0] as DataState.Success<UserStudyProfile?>).data ?: UserStudyProfile(userId = currentUserId)
        @Suppress("UNCHECKED_CAST")
        val tasks = (states[1] as DataState.Success<List<StudyTask>>).data
        @Suppress("UNCHECKED_CAST")
        val slots = (states[2] as DataState.Success<List<TimetableSlot>>).data
        @Suppress("UNCHECKED_CAST")
        val phases = (states[3] as DataState.Success<List<RoadmapPhase>>).data
        @Suppress("UNCHECKED_CAST")
        val roadmapItems = (states[4] as DataState.Success<List<RoadmapChecklistItem>>).data
        @Suppress("UNCHECKED_CAST")
        val flashcards = (states[5] as DataState.Success<List<StudyFlashcard>>).data
        @Suppress("UNCHECKED_CAST")
        val projects = (states[6] as DataState.Success<List<StudyProject>>).data
        @Suppress("UNCHECKED_CAST")
        val assessments = (states[7] as DataState.Success<List<StudyAssessment>>).data
        @Suppress("UNCHECKED_CAST")
        val activities = (states[8] as DataState.Success<List<ActivityLog>>).data
        @Suppress("UNCHECKED_CAST")
        val notifications = (states[9] as DataState.Success<List<StudyNotification>>).data

        DataState.Success(
            StudyDashboardData(
                profile = profile,
                tasks = tasks,
                slots = slots,
                phases = phases,
                roadmapItems = roadmapItems,
                flashcards = flashcards,
                projects = projects,
                assessments = assessments,
                activities = activities,
                notifications = notifications,
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = DataState.Loading,
    )

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun launchCountdownJob() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_focusTimer.value.remainingSeconds > 0) {
                delay(1000L)
                _focusTimer.update { state ->
                    val next = (state.remainingSeconds - 1).coerceAtLeast(0)
                    state.copy(remainingSeconds = next)
                }
            }
            val snapshot = _focusTimer.value
            val mins = snapshot.selectedDurationMinutes
            val slotId = snapshot.activeSlotId
            val slotLabel = snapshot.activeSlotLabel
            val note = if (!slotLabel.isNullOrBlank()) {
                "Completed ${mins}m evening block: $slotLabel"
            } else {
                "Completed ${mins}m Focus Session"
            }
            logFocusSession(mins, note, slotId)
        }
    }

    fun toggleFocusTimer() {
        val current = _focusTimer.value
        if (current.isRunning) {
            timerJob?.cancel()
            timerJob = null
            _focusTimer.update { it.copy(isRunning = false) }
        } else {
            _focusTimer.update { it.copy(isRunning = true) }
            launchCountdownJob()
        }
    }

    fun startSessionForSlot(slot: TimetableSlot, durationMinutes: Int = 60) {
        val clampedMins = durationMinutes.coerceIn(5, 180)
        timerJob?.cancel()
        timerJob = null
        _focusTimer.value = FocusTimerUiState(
            isRunning = true,
            remainingSeconds = clampedMins * 60,
            selectedDurationMinutes = clampedMins,
            activeSlotId = slot.id,
            activeSlotLabel = "${slot.timeRange} · ${slot.activity}",
        )
        launchCountdownJob()
        if (slot.status != "In Progress" && slot.status != "Break") {
            updateTimetableSlot(slot.id, slot.activity, "In Progress")
        }
        _statusMessage.value = "Started ${clampedMins}m timer for ${slot.timeRange}"
    }

    fun linkTimerToSlot(slot: TimetableSlot?) {
        _focusTimer.update {
            it.copy(
                activeSlotId = slot?.id,
                activeSlotLabel = slot?.let { s -> "${s.timeRange} · ${s.activity}" },
            )
        }
    }

    fun setFocusTimerDuration(minutes: Int) {
        timerJob?.cancel()
        timerJob = null
        _focusTimer.update {
            it.copy(
                isRunning = false,
                remainingSeconds = minutes * 60,
                selectedDurationMinutes = minutes,
            )
        }
    }

    fun resetFocusTimer() {
        timerJob?.cancel()
        timerJob = null
        _focusTimer.update {
            it.copy(isRunning = false, remainingSeconds = it.selectedDurationMinutes * 60)
        }
    }

    fun logFocusSession(
        minutes: Int,
        note: String,
        completedSlotId: String? = _focusTimer.value.activeSlotId,
    ) {
        timerJob?.cancel()
        timerJob = null
        _focusTimer.update { state ->
            val clearLinked = completedSlotId != null && completedSlotId == state.activeSlotId
            state.copy(
                isRunning = false,
                remainingSeconds = state.selectedDurationMinutes * 60,
                activeSlotId = if (clearLinked) null else state.activeSlotId,
                activeSlotLabel = if (clearLinked) null else state.activeSlotLabel,
            )
        }
        viewModelScope.launch {
            repository.logFocusSession(currentUserId, minutes, note, completedSlotId)
                .onSuccess {
                    _statusMessage.value = if (!completedSlotId.isNullOrBlank()) {
                        "Logged ${minutes}m session & completed study block"
                    } else {
                        "Logged ${minutes}m focus session"
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to log focus session"
                }
        }
    }

    fun addStudyTask(title: String, durationMinutes: Long, tag: String) {
        viewModelScope.launch {
            repository.addTask(currentUserId, title, durationMinutes, tag)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to save task"
                }
        }
    }

    fun toggleTaskCompleted(task: StudyTask) {
        viewModelScope.launch {
            repository.toggleTaskCompleted(currentUserId, task.id, !task.completed)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to update task"
                }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(currentUserId, taskId)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to delete task"
                }
        }
    }

    fun addTimetableSlot(timeRange: String, activity: String, status: String) {
        val slots = (dashboardState.value as? DataState.Success)?.data?.slots.orEmpty()
        val nextOrder = ((slots.maxOfOrNull { it.orderIndex } ?: -1L) + 1L).coerceAtMost(50L)
        viewModelScope.launch {
            repository.addTimetableSlot(currentUserId, timeRange, activity, status, nextOrder)
                .onSuccess {
                    _statusMessage.value = "Added evening study block"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to add timetable slot"
                }
        }
    }

    fun updateTimetableSlot(
        slotId: String,
        activity: String,
        status: String,
        timeRange: String? = null,
    ) {
        viewModelScope.launch {
            repository.updateTimetableSlot(currentUserId, slotId, activity, status, timeRange)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to update timetable slot"
                }
        }
    }

    fun deleteTimetableSlot(slotId: String) {
        if (_focusTimer.value.activeSlotId == slotId) {
            timerJob?.cancel()
            timerJob = null
            _focusTimer.update {
                it.copy(
                    isRunning = false,
                    remainingSeconds = it.selectedDurationMinutes * 60,
                    activeSlotId = null,
                    activeSlotLabel = null,
                )
            }
        }
        viewModelScope.launch {
            repository.deleteTimetableSlot(currentUserId, slotId)
                .onSuccess {
                    _statusMessage.value = "Removed evening block"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to delete timetable slot"
                }
        }
    }

    fun toggleRoadmapItem(item: RoadmapChecklistItem) {
        val loaded = (dashboardState.value as? DataState.Success)?.data ?: return
        val phase = loaded.phases.firstOrNull { it.phaseNumber == item.phaseNumber }
        val phaseId = phase?.id ?: "phase_${item.phaseNumber.toString().padStart(2, '0')}"
        val phaseItems = loaded.roadmapItems.filter { it.phaseNumber == item.phaseNumber }
        val nextCompleted = !item.completed
        val newPhaseCompleted = phaseItems.count {
            if (it.id == item.id) nextCompleted else it.completed
        }.toLong()
        val delta = if (nextCompleted) 1L else -1L
        val xpDelta = if (nextCompleted) 25L else if (loaded.profile.xpEarned >= 25L) -25L else 0L

        viewModelScope.launch {
            repository.toggleRoadmapItem(
                userId = currentUserId,
                itemId = item.id,
                phaseId = phaseId,
                completed = nextCompleted,
                newPhaseCompletedCount = newPhaseCompleted,
                topicsDelta = delta,
                xpDelta = xpDelta,
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to update roadmap checklist"
            }
        }
    }

    fun addRoadmapItem(phase: RoadmapPhase, title: String) {
        val loaded = (dashboardState.value as? DataState.Success)?.data ?: return
        val phaseItems = loaded.roadmapItems.filter { it.phaseNumber == phase.phaseNumber }
        val newPhaseTotal = maxOf(phase.totalTopics + 1L, phaseItems.size + 1L)
        val nextOrder = ((loaded.roadmapItems.maxOfOrNull { it.orderIndex } ?: -1L) + 1L).coerceAtMost(500L)

        viewModelScope.launch {
            repository.addRoadmapItem(
                userId = currentUserId,
                phaseNumber = phase.phaseNumber,
                phaseId = phase.id,
                title = title,
                newPhaseTotalTopics = newPhaseTotal,
                nextOrderIndex = nextOrder,
            ).onSuccess {
                _statusMessage.value = "Added checklist topic to Phase ${phase.phaseNumber}"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to add roadmap topic"
            }
        }
    }

    fun adjustPhaseTopics(phase: RoadmapPhase, delta: Long) {
        val next = (phase.completedTopics + delta).coerceIn(0L, phase.totalTopics)
        val actualDelta = next - phase.completedTopics
        if (actualDelta == 0L) return
        viewModelScope.launch {
            repository.updatePhaseTopics(currentUserId, phase.id, next, actualDelta)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to update phase progress"
                }
        }
    }

    fun updateProjectProgress(projectId: String, progressPercent: Long) {
        viewModelScope.launch {
            repository.updateProjectProgress(currentUserId, projectId, progressPercent)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to update project"
                }
        }
    }

    fun addProject(title: String, techStack: String) {
        viewModelScope.launch {
            repository.addProject(currentUserId, title, techStack)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to create project"
                }
        }
    }

    fun completeAssessment(assessmentId: String, scorePercent: Long) {
        viewModelScope.launch {
            repository.completeAssessment(currentUserId, assessmentId, scorePercent)
                .onSuccess {
                    _statusMessage.value = "Recorded mock test score: ${scorePercent}%"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to update assessment"
                }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(currentUserId, notificationId)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to update notification"
                }
        }
    }

    fun selectAiModel(model: StudyAiModel) {
        _aiState.update { it.copy(selectedModel = model, errorMessage = null) }
    }

    fun toggleGoogleSearch() {
        _aiState.update { it.copy(isGoogleSearchEnabled = !it.isGoogleSearchEnabled, errorMessage = null) }
    }

    fun clearAiChat() {
        if (_aiState.value.isGenerating) return
        _aiState.update {
            it.copy(
                messages = listOf(
                    AiChatMessage(
                        id = "welcome_${System.currentTimeMillis()}",
                        isUser = false,
                        text = "Started a fresh study thread. Ask me any Machine Learning, Deep Learning, DSA, SQL, or Python coding question.",
                        modelLabel = it.selectedModel.label,
                    )
                ),
                errorMessage = null,
            )
        }
    }

    fun startVoiceConversation() {
        liveVoiceManager.start(viewModelScope)
    }

    fun stopVoiceConversation() {
        liveVoiceManager.stop(viewModelScope)
    }

    fun clearFlashcardError() {
        _flashcardState.update { it.copy(errorMessage = null) }
    }

    fun generateFlashcards(
        topicPrompt: String,
        phaseNumber: Long,
        phaseContext: String?,
        count: Int,
    ) {
        val cleanTopic = topicPrompt.trim()
        if (cleanTopic.isEmpty() || _flashcardState.value.isGenerating) return

        _flashcardState.update {
            it.copy(isGenerating = true, errorMessage = null, lastGeneratedTopic = null)
        }

        viewModelScope.launch {
            try {
                val drafts = flashcardGenerator.generateFlashcards(
                    topicPrompt = cleanTopic,
                    phaseContext = phaseContext,
                    count = count,
                )
                repository.saveGeneratedFlashcards(currentUserId, drafts, phaseNumber)
                    .onSuccess { savedCount ->
                        _flashcardState.update {
                            it.copy(
                                isGenerating = false,
                                errorMessage = null,
                                lastGeneratedTopic = cleanTopic,
                            )
                        }
                        _statusMessage.value = "Generated $savedCount flashcards for $cleanTopic"
                    }
                    .onFailure { err ->
                        _flashcardState.update {
                            it.copy(
                                isGenerating = false,
                                errorMessage = err.localizedMessage ?: "Failed to save generated flashcards.",
                            )
                        }
                    }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Flashcard generation timed out", e)
                _flashcardState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Flashcard generation timed out. Please try a smaller deck or retry.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Flashcard generation failed", e)
                _flashcardState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "Failed to generate flashcards.",
                    )
                }
            }
        }
    }

    fun reviewFlashcard(card: StudyFlashcard, quality: Sm2Quality) {
        val nowMillis = System.currentTimeMillis()
        val result = Sm2Scheduler.schedule(card, quality, nowMillis)
        viewModelScope.launch {
            repository.reviewFlashcard(currentUserId, card.id, result, nowMillis)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to record flashcard review"
                }
        }
    }

    fun deleteFlashcard(cardId: String) {
        viewModelScope.launch {
            repository.deleteFlashcard(currentUserId, cardId)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to delete flashcard"
                }
        }
    }

    fun clearVoiceError() {
        liveVoiceManager.clearError()
    }

    fun sendAiPrompt(prompt: String) {
        val cleanPrompt = prompt.trim()
        val snapshot = _aiState.value
        if (cleanPrompt.isEmpty() || snapshot.isGenerating) return

        val historySnapshot = snapshot.messages
        val selectedModel = snapshot.selectedModel
        val useGoogleSearch = snapshot.isGoogleSearchEnabled

        val userMsg = AiChatMessage(
            id = "user_${System.currentTimeMillis()}",
            isUser = true,
            text = cleanPrompt,
        )
        val assistantMsgId = "ai_${System.currentTimeMillis() + 1}"
        val placeholderMsg = AiChatMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            isStreaming = true,
            modelLabel = selectedModel.label,
        )

        _aiState.update {
            it.copy(
                messages = it.messages + userMsg + placeholderMsg,
                isGenerating = true,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            try {
                aiRepository.streamStudyReply(
                    historyMessages = historySnapshot,
                    userPrompt = cleanPrompt,
                    selectedModel = selectedModel,
                    useGoogleSearch = useGoogleSearch,
                ).collect { update ->
                    _aiState.update { state ->
                        state.copy(
                            messages = state.messages.map { msg ->
                                if (msg.id == assistantMsgId) {
                                    msg.copy(
                                        text = update.text,
                                        modelLabel = update.modelLabel,
                                        sources = update.sources,
                                        searchQueries = update.searchQueries,
                                        isStreaming = true,
                                    )
                                } else {
                                    msg
                                }
                            }
                        )
                    }
                }
                _aiState.update { state ->
                    state.copy(
                        messages = state.messages.map { msg ->
                            if (msg.id == assistantMsgId) msg.copy(isStreaming = false) else msg
                        },
                        isGenerating = false,
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI assistant timed out", e)
                _aiState.update { state ->
                    state.copy(
                        messages = state.messages.filterNot { it.id == assistantMsgId && it.text.isBlank() },
                        isGenerating = false,
                        errorMessage = "Response timed out. Please try again.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI assistant failed", e)
                _aiState.update { state ->
                    state.copy(
                        messages = state.messages.filterNot { it.id == assistantMsgId && it.text.isBlank() },
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "Failed to reach AI Study Assistant.",
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        liveVoiceManager.shutdownBlocking()
    }
}
