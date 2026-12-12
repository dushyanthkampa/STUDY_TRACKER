package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiAssistantRepository
import com.example.ai.LiveVoiceTutorManager
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.StudyRepository
import com.example.data.ThemePreferences
import com.example.data.UserStudyProfile
import com.example.firebase.configureAppCheck
import com.example.ui.AddTaskDialog
import com.example.ui.AiAssistantScreen
import com.example.ui.AnalyticsScreen
import com.example.ui.AuthScreen
import com.example.ui.DailyTimetableScreen
import com.example.ui.DashboardScreen
import com.example.ui.DataState
import com.example.ui.FlashcardsScreen
import com.example.ui.LearningRoadmapScreen
import com.example.ui.MockTestsScreen
import com.example.ui.NotificationsScreen
import com.example.ui.ProjectsScreen
import com.example.ui.StudyDashboardData
import com.example.ui.StudyDestination
import com.example.ui.StudyNavigationShell
import com.example.ui.StudyPlannerScreen
import com.example.ui.StudyTimerScreen
import com.example.ui.StudyViewModel
import com.example.ui.theme.StudyOsTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val themePreferences = remember(context) { ThemePreferences(context.applicationContext) }
            val isDarkTheme by themePreferences.isDarkTheme.collectAsStateWithLifecycle(initialValue = false)
            val scope = rememberCoroutineScope()

            StudyOsTheme(darkTheme = isDarkTheme) {
                AppContent(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = {
                        scope.launch {
                            themePreferences.setDarkTheme(!isDarkTheme)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AppContent(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    auth: FirebaseAuth = Firebase.auth,
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            onAuthSuccess = {},
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedStudyApp(
                currentUserId = uid,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
            )
        }
    }
}

@Composable
private fun AuthenticatedStudyApp(
    currentUserId: String,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: StudyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StudyViewModel(
                    repository = StudyRepository(db),
                    aiRepository = AiAssistantRepository(),
                    liveVoiceManager = LiveVoiceTutorManager(app.applicationContext),
                    currentUserId = currentUserId,
                )
            }
        },
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val focusTimer by viewModel.focusTimer.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val flashcardState by viewModel.flashcardState.collectAsStateWithLifecycle()
    val liveVoiceState by viewModel.liveVoiceState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var currentDestination by remember { mutableStateOf(StudyDestination.Dashboard) }
    var showAddTaskModal by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val loadedData = (dashboardState as? DataState.Success<StudyDashboardData>)?.data
    val profile = loadedData?.profile ?: UserStudyProfile(userId = currentUserId)
    val unreadCount = loadedData?.notifications?.count { !it.read } ?: 0

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { _ ->
        StudyNavigationShell(
            currentDestination = currentDestination,
            profile = profile,
            unreadNotificationCount = unreadCount,
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            onSelectDestination = { dest -> currentDestination = dest },
            onSignOut = {
                signOutUser(credentialManager = credentialManager, scope = scope)
            },
        ) {
            when (val state = dashboardState) {
                DataState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Syncing AI/ML Study OS...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is DataState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                }

                is DataState.Success -> {
                    val data = state.data
                    when (currentDestination) {
                        StudyDestination.Dashboard -> {
                            DashboardScreen(
                                data = data,
                                focusTimer = focusTimer,
                                onToggleFocusTimer = { viewModel.toggleFocusTimer() },
                                onOpenAddTask = { showAddTaskModal = true },
                                onToggleTask = { viewModel.toggleTaskCompleted(it) },
                                onNavigate = { dest -> currentDestination = dest },
                                onCycleSlotStatus = { slot ->
                                    val nextStatus = when (slot.status) {
                                        "Upcoming" -> "In Progress"
                                        "In Progress" -> "Completed"
                                        "Completed" -> "Upcoming"
                                        else -> "Break"
                                    }
                                    if (slot.status != "Break") {
                                        viewModel.updateTimetableSlot(slot.id, slot.activity, nextStatus)
                                    }
                                },
                            )
                        }

                        StudyDestination.LearningRoadmap -> {
                            LearningRoadmapScreen(
                                phases = data.phases,
                                roadmapItems = data.roadmapItems,
                                onToggleChecklistItem = { item ->
                                    viewModel.toggleRoadmapItem(item)
                                },
                                onAddChecklistItem = { phase, title ->
                                    viewModel.addRoadmapItem(phase, title)
                                },
                                onBack = { currentDestination = StudyDestination.Dashboard },
                            )
                        }

                        StudyDestination.DailyTimetable -> {
                            DailyTimetableScreen(
                                slots = data.slots,
                                focusTimer = focusTimer,
                                onToggleTimer = { viewModel.toggleFocusTimer() },
                                onStartSlotTimer = { slot, mins ->
                                    viewModel.startSessionForSlot(slot, mins)
                                },
                                onResetTimer = { viewModel.resetFocusTimer() },
                                onCompleteActiveSession = { mins, note ->
                                    viewModel.logFocusSession(mins, note)
                                },
                                onAddSlot = { timeRange, activity, status ->
                                    viewModel.addTimetableSlot(timeRange, activity, status)
                                },
                                onUpdateSlot = { id, act, st, range ->
                                    viewModel.updateTimetableSlot(id, act, st, range)
                                },
                                onDeleteSlot = { id ->
                                    viewModel.deleteTimetableSlot(id)
                                },
                                onOpenFullTimer = { currentDestination = StudyDestination.StudyTimer },
                                onBack = { currentDestination = StudyDestination.Dashboard },
                            )
                        }

                        StudyDestination.StudyPlanner -> {
                            StudyPlannerScreen(
                                tasks = data.tasks,
                                onToggleTask = { viewModel.toggleTaskCompleted(it) },
                                onDeleteTask = { viewModel.deleteTask(it) },
                                onOpenAddTask = { showAddTaskModal = true },
                                onBack = { currentDestination = StudyDestination.Dashboard },
                            )
                        }

                        StudyDestination.StudyTimer -> {
                            StudyTimerScreen(
                                focusTimer = focusTimer,
                                slots = data.slots,
                                onToggleTimer = { viewModel.toggleFocusTimer() },
                                onSelectDuration = { viewModel.setFocusTimerDuration(it) },
                                onLinkSlot = { slot -> viewModel.linkTimerToSlot(slot) },
                                onResetTimer = { viewModel.resetFocusTimer() },
                                onLogSessionNow = { mins, note ->
                                    viewModel.logFocusSession(mins, note)
                                },
                                onBack = { currentDestination = StudyDestination.Dashboard },
                            )
                        }

                        StudyDestination.MockTests -> {
                            MockTestsScreen(
                                assessments = data.assessments,
                                onCompleteAssessment = { id, score ->
                                    viewModel.completeAssessment(id, score)
                                },
                                onBack = { currentDestination = StudyDestination.Dashboard },
                            )
                        }

                        StudyDestination.Flashcards -> {
                            FlashcardsScreen(
                                flashcards = data.flashcards,
                                phases = data.phases,
                                flashcardState = flashcardState,
                                onGenerateFlashcards = { topicPrompt, phaseNumber, phaseContext, count ->
                                    viewModel.generateFlashcards(topicPrompt, phaseNumber, phaseContext, count)
                                },
                                onReviewCard = { card, quality ->
                                    viewModel.reviewFlashcard(card, quality)
                                },
                                onDeleteCard = { cardId ->
                                    viewModel.deleteFlashcard(cardId)
                                },
                                onClearError = { viewModel.clearFlashcardError() },
                                onBack = { currentDestination = StudyDestination.Dashboard },
                            )
                        }

                        StudyDestination.AiAssistant -> {
                            AiAssistantScreen(
                                aiState = aiState,
                                liveVoiceState = liveVoiceState,
                                onSendPrompt = { viewModel.sendAiPrompt(it) },
                                onSelectModel = { viewModel.selectAiModel(it) },
                                onToggleGoogleSearch = { viewModel.toggleGoogleSearch() },
                                onClearChat = { viewModel.clearAiChat() },
                                onStartVoiceConversation = { viewModel.startVoiceConversation() },
                                onStopVoiceConversation = { viewModel.stopVoiceConversation() },
                                onClearVoiceError = { viewModel.clearVoiceError() },
                                onBack = { currentDestination = StudyDestination.Dashboard },
                            )
                        }

                        StudyDestination.Projects -> {
                            ProjectsScreen(
                                projects = data.projects,
                                onUpdateProgress = { id, pct ->
                                    viewModel.updateProjectProgress(id, pct)
                                },
                                onAddProject = { title, stack ->
                                    viewModel.addProject(title, stack)
                                },
                                onBack = { currentDestination = StudyDestination.Dashboard },
                            )
                        }

                        StudyDestination.Analytics -> {
                            AnalyticsScreen(
                                data = data,
                                onBack = { currentDestination = StudyDestination.Dashboard },
                            )
                        }

                        StudyDestination.Notifications -> {
                            NotificationsScreen(
                                notifications = data.notifications,
                                onMarkRead = { viewModel.markNotificationRead(it) },
                                onBack = { currentDestination = StudyDestination.Dashboard },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddTaskModal) {
        AddTaskDialog(
            onDismiss = { showAddTaskModal = false },
            onSave = { title, mins, tag ->
                viewModel.addStudyTask(title, mins, tag)
                showAddTaskModal = false
            },
        )
    }
}
