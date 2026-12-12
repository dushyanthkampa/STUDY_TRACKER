package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.RoadmapPhase
import com.example.data.Sm2Quality
import com.example.data.Sm2Scheduler
import com.example.data.StudyFlashcard
import com.example.ui.theme.LocalStudySemanticColors
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle
import java.util.Locale
import kotlin.math.max

private enum class FlashcardTab(val label: String, val tag: String) {
    REVIEW("Review Queue", "flashcards_tab_review"),
    GENERATOR("AI Generator", "flashcards_tab_generator"),
    BROWSE("All Cards", "flashcards_tab_browse"),
}

private enum class GeneratorSourceMode(val label: String) {
    ROADMAP_PHASE("Roadmap Phase (1–10)"),
    CUSTOM_TOPIC("Custom Topic"),
}

@Composable
fun FlashcardsScreen(
    flashcards: List<StudyFlashcard>,
    phases: List<RoadmapPhase>,
    flashcardState: FlashcardUiState,
    onGenerateFlashcards: (topicPrompt: String, phaseNumber: Long, phaseContext: String?, count: Int) -> Unit,
    onReviewCard: (StudyFlashcard, Sm2Quality) -> Unit,
    onDeleteCard: (String) -> Unit,
    onClearError: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val semantic = LocalStudySemanticColors.current

    var activeTab by remember { mutableStateOf(FlashcardTab.REVIEW) }
    var selectedPhaseFilter by remember { mutableLongStateOf(-1L) } // -1L = all phases
    var practiceAllMode by remember { mutableStateOf(false) }
    var practiceAllIndex by remember { mutableIntStateOf(0) }
    var isAnswerRevealed by remember { mutableStateOf(false) }
    var wasGenerating by remember { mutableStateOf(false) }

    LaunchedEffect(flashcardState.isGenerating, flashcardState.lastGeneratedTopic) {
        if (wasGenerating && !flashcardState.isGenerating && flashcardState.lastGeneratedTopic != null) {
            selectedPhaseFilter = -1L
            practiceAllMode = false
            isAnswerRevealed = false
            activeTab = FlashcardTab.REVIEW
        }
        wasGenerating = flashcardState.isGenerating
    }

    val nowMillis = remember(flashcards, practiceAllIndex) { System.currentTimeMillis() }
    val filteredCards = remember(flashcards, selectedPhaseFilter) {
        when (selectedPhaseFilter) {
            -1L -> flashcards
            else -> flashcards.filter { it.phaseNumber == selectedPhaseFilter }
        }
    }
    val dueCards = remember(filteredCards, nowMillis) {
        filteredCards.filter { it.dueAtMillis <= nowMillis }
            .sortedWith(compareBy<StudyFlashcard> { it.dueAtMillis }.thenBy { it.repetitions })
    }
    val masteredCount = remember(flashcards) {
        flashcards.count { it.repetitions >= 2L && it.intervalDays >= 6L }
    }

    val activeQueue = if (practiceAllMode || (dueCards.isEmpty() && practiceAllMode)) filteredCards else dueCards
    val currentCard = remember(activeQueue, practiceAllMode, practiceAllIndex) {
        if (activeQueue.isEmpty()) {
            null
        } else if (practiceAllMode) {
            activeQueue[practiceAllIndex % activeQueue.size]
        } else {
            activeQueue.first()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1000.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("flashcards_back_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back to Dashboard",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "AI Flashcards & SM-2",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${dueCards.size} due now · ${flashcards.size} total · $masteredCount mastered",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = { activeTab = FlashcardTab.GENERATOR },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("open_flashcard_generator_button"),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generate")
                }
            }

            // Tab Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlashcardTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val label = when (tab) {
                        FlashcardTab.REVIEW -> "Review (${dueCards.size})"
                        FlashcardTab.GENERATOR -> "AI Generator"
                        FlashcardTab.BROWSE -> "Deck (${flashcards.size})"
                    }
                    Surface(
                        onClick = { activeTab = tab },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag(tab.tag),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            // Phase Filter Chips (for Review & Browse)
            if (activeTab != FlashcardTab.GENERATOR) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChipButton(
                        label = "All Topics",
                        selected = selectedPhaseFilter == -1L,
                        onClick = {
                            selectedPhaseFilter = -1L
                            practiceAllIndex = 0
                            isAnswerRevealed = false
                        },
                    )
                    FilterChipButton(
                        label = "Custom",
                        selected = selectedPhaseFilter == 0L,
                        onClick = {
                            selectedPhaseFilter = 0L
                            practiceAllIndex = 0
                            isAnswerRevealed = false
                        },
                    )
                    phases.sortedBy { it.phaseNumber }.forEach { phase ->
                        FilterChipButton(
                            label = "P${phase.phaseNumber}",
                            selected = selectedPhaseFilter == phase.phaseNumber,
                            onClick = {
                                selectedPhaseFilter = phase.phaseNumber
                                practiceAllIndex = 0
                                isAnswerRevealed = false
                            },
                        )
                    }
                }
            }

            when (activeTab) {
                FlashcardTab.REVIEW -> {
                    if (currentCard == null) {
                        CaughtUpEmptyCard(
                            totalCards = filteredCards.size,
                            masteredCount = masteredCount,
                            onPracticeAll = {
                                if (filteredCards.isNotEmpty()) {
                                    practiceAllMode = true
                                    practiceAllIndex = 0
                                    isAnswerRevealed = false
                                }
                            },
                            onOpenGenerator = { activeTab = FlashcardTab.GENERATOR },
                        )
                    } else {
                        ReviewDeckContent(
                            card = currentCard,
                            queueSize = activeQueue.size,
                            currentPosition = if (practiceAllMode) (practiceAllIndex % activeQueue.size) + 1 else 1,
                            practiceAllMode = practiceAllMode,
                            isAnswerRevealed = isAnswerRevealed,
                            onTogglePracticeAll = {
                                practiceAllMode = !practiceAllMode
                                practiceAllIndex = 0
                                isAnswerRevealed = false
                            },
                            onRevealToggle = { isAnswerRevealed = !isAnswerRevealed },
                            onRateCard = { quality ->
                                onReviewCard(currentCard, quality)
                                isAnswerRevealed = false
                                if (practiceAllMode) {
                                    practiceAllIndex += 1
                                }
                            },
                        )
                    }
                }

                FlashcardTab.GENERATOR -> {
                    FlashcardGeneratorCard(
                        phases = phases,
                        flashcardState = flashcardState,
                        onGenerate = onGenerateFlashcards,
                        onClearError = onClearError,
                    )
                }

                FlashcardTab.BROWSE -> {
                    BrowseFlashcardsList(
                        cards = filteredCards,
                        nowMillis = nowMillis,
                        successColor = semantic.success,
                        warningColor = semantic.warning,
                        onDeleteCard = onDeleteCard,
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = label,
                style = MonoSmallStyle,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReviewDeckContent(
    card: StudyFlashcard,
    queueSize: Int,
    currentPosition: Int,
    practiceAllMode: Boolean,
    isAnswerRevealed: Boolean,
    onTogglePracticeAll: () -> Unit,
    onRevealToggle: () -> Unit,
    onRateCard: (Sm2Quality) -> Unit,
) {
    val semantic = LocalStudySemanticColors.current
    val clipboardManager = LocalClipboardManager.current
    var copiedCode by remember(card.id) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Queue status bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (practiceAllMode) {
                    "Free Practice · Card $currentPosition of $queueSize"
                } else {
                    "Due Queue · $queueSize remaining"
                },
                style = MonoSmallStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = onTogglePracticeAll,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (practiceAllMode) "Switch to Due Queue" else "Practice All")
            }
        }

        // Flashcard Surface
        Surface(
            onClick = onRevealToggle,
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(
                width = 1.dp,
                color = if (isAnswerRevealed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 230.dp)
                .testTag("flashcard_review_card"),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = card.topicTag.ifBlank { "ML Concept" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = if (card.phaseNumber > 0L) "Phase ${card.phaseNumber}" else "Custom",
                                style = MonoSmallStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Text(
                        text = if (card.repetitions == 0L) {
                            "New · EF ${String.format(Locale.US, "%.2f", card.easeFactor)}"
                        } else {
                            "Rep ${card.repetitions} · ${card.intervalDays}d · EF ${String.format(Locale.US, "%.2f", card.easeFactor)}"
                        },
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = card.question,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                if (!isAnswerRevealed) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap card or \"Show Answer\" to check your recall",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(
                    visible = isAnswerRevealed,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Text(
                            text = "ANSWER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = card.answer,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        if (card.codeSnippet.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "CODE SNIPPET",
                                            style = MonoSmallStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Surface(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(card.codeSnippet))
                                                copiedCode = true
                                            },
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = if (copiedCode) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                                    contentDescription = "Copy code snippet",
                                                    tint = if (copiedCode) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = if (copiedCode) "Copied" else "Copy",
                                                    style = MonoSmallStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = card.codeSnippet,
                                        style = MonoSmallStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Action Buttons (Reveal or SM-2 Rating)
        if (!isAnswerRevealed) {
            Button(
                onClick = onRevealToggle,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("show_flashcard_answer_button"),
            ) {
                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Show Answer")
            }
        } else {
            val againPreview = Sm2Scheduler.schedule(card, Sm2Quality.AGAIN).intervalLabel
            val hardPreview = Sm2Scheduler.schedule(card, Sm2Quality.HARD).intervalLabel
            val goodPreview = Sm2Scheduler.schedule(card, Sm2Quality.GOOD).intervalLabel
            val easyPreview = Sm2Scheduler.schedule(card, Sm2Quality.EASY).intervalLabel

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Rate recall to schedule next SM-2 review (+10 XP):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Sm2RatingButton(
                        title = "Again",
                        intervalLabel = againPreview,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        tag = "rate_again_button",
                        onClick = { onRateCard(Sm2Quality.AGAIN) },
                        modifier = Modifier.weight(1f),
                    )
                    Sm2RatingButton(
                        title = "Hard",
                        intervalLabel = hardPreview,
                        containerColor = semantic.warningContainer,
                        contentColor = semantic.onWarningContainer,
                        tag = "rate_hard_button",
                        onClick = { onRateCard(Sm2Quality.HARD) },
                        modifier = Modifier.weight(1f),
                    )
                    Sm2RatingButton(
                        title = "Good",
                        intervalLabel = goodPreview,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        tag = "rate_good_button",
                        onClick = { onRateCard(Sm2Quality.GOOD) },
                        modifier = Modifier.weight(1f),
                    )
                    Sm2RatingButton(
                        title = "Easy",
                        intervalLabel = easyPreview,
                        containerColor = semantic.successContainer,
                        contentColor = semantic.onSuccessContainer,
                        tag = "rate_easy_button",
                        onClick = { onRateCard(Sm2Quality.EASY) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun Sm2RatingButton(
    title: String,
    intervalLabel: String,
    containerColor: Color,
    contentColor: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.25f)),
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
            )
            Text(
                text = intervalLabel,
                style = MonoSmallStyle,
                color = contentColor.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun CaughtUpEmptyCard(
    totalCards: Int,
    masteredCount: Int,
    onPracticeAll: () -> Unit,
    onOpenGenerator: () -> Unit,
) {
    val semantic = LocalStudySemanticColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("flashcards_caught_up_card"),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(semantic.successContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.School,
                    contentDescription = null,
                    tint = semantic.onSuccessContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = if (totalCards == 0) "No flashcards in this filter yet" else "All caught up for now!",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (totalCards == 0) {
                    "Use Gemini AI Generator to create spaced-repetition cards from any of your 10 roadmap phases or a custom topic."
                } else {
                    "You have reviewed every card currently due ($masteredCount mastered overall). Generate a fresh AI deck or practice all cards."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (totalCards > 0) {
                    OutlinedButton(
                        onClick = onPracticeAll,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Practice All ($totalCards)")
                    }
                }
                Button(
                    onClick = onOpenGenerator,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generate AI Deck")
                }
            }
        }
    }
}

@Composable
private fun FlashcardGeneratorCard(
    phases: List<RoadmapPhase>,
    flashcardState: FlashcardUiState,
    onGenerate: (topicPrompt: String, phaseNumber: Long, phaseContext: String?, count: Int) -> Unit,
    onClearError: () -> Unit,
) {
    val sortedPhases = remember(phases) { phases.sortedBy { it.phaseNumber } }
    var sourceMode by remember { mutableStateOf(GeneratorSourceMode.ROADMAP_PHASE) }
    var selectedPhaseNumber by remember { mutableLongStateOf(sortedPhases.firstOrNull()?.phaseNumber ?: 1L) }
    var customTopic by remember { mutableStateOf("") }
    var selectedCount by remember { mutableIntStateOf(5) }

    val selectedPhase = sortedPhases.firstOrNull { it.phaseNumber == selectedPhaseNumber }
    val quickTopics = listOf(
        "Transformers & Self-Attention",
        "SQL Window Functions",
        "Bias-Variance Tradeoff",
        "Dynamic Programming Patterns",
        "PyTorch Autograd & Backprop",
    )

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("flashcard_generator_card"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = "Gemini Flashcard Studio",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Generate structured ML & coding cards saved straight to your SM-2 queue",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Source mode selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GeneratorSourceMode.entries.forEach { mode ->
                    val selected = sourceMode == mode
                    Surface(
                        onClick = { sourceMode = mode },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (sourceMode == GeneratorSourceMode.ROADMAP_PHASE) {
                Text(
                    text = "Select Curriculum Phase",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sortedPhases.forEach { phase ->
                        val selected = phase.phaseNumber == selectedPhaseNumber
                        Surface(
                            onClick = { selectedPhaseNumber = phase.phaseNumber },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = "Phase ${phase.phaseNumber}",
                                    style = MonoSmallStyle,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = phase.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                selectedPhase?.let { phase ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Phase ${phase.phaseNumber}: ${phase.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (phase.notes.isNotBlank()) {
                                Text(
                                    text = phase.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = customTopic,
                    onValueChange = { customTopic = it },
                    label = { Text("ML or Coding Topic") },
                    placeholder = { Text("e.g., LoRA Fine-Tuning & Rank Decomposition") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flashcard_custom_topic_input"),
                )
                Text(
                    text = "Quick Starters",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickTopics.forEach { starter ->
                        Surface(
                            onClick = { customTopic = starter },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = starter,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Card count
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Cards:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                listOf(5, 8, 12).forEach { count ->
                    val selected = selectedCount == count
                    Surface(
                        onClick = { selectedCount = count },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "$count",
                                style = MonoMediumStyle,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            // Error surface if failed
            flashcardState.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onClearError) {
                            Text("Dismiss", color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }

            val canGenerate = !flashcardState.isGenerating && (
                sourceMode == GeneratorSourceMode.ROADMAP_PHASE || customTopic.isNotBlank()
                )

            Button(
                onClick = {
                    if (sourceMode == GeneratorSourceMode.ROADMAP_PHASE) {
                        val phaseTitle = selectedPhase?.title ?: "Phase $selectedPhaseNumber AI/ML"
                        onGenerate(
                            "Phase $selectedPhaseNumber: $phaseTitle",
                            selectedPhaseNumber,
                            selectedPhase?.notes,
                            selectedCount,
                        )
                    } else {
                        onGenerate(
                            customTopic.trim(),
                            0L,
                            null,
                            selectedCount,
                        )
                    }
                },
                enabled = canGenerate,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("generate_flashcards_button"),
            ) {
                if (flashcardState.isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Generating $selectedCount Flashcards...")
                } else {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Generate $selectedCount Cards with Gemini")
                }
            }
        }
    }
}

@Composable
private fun BrowseFlashcardsList(
    cards: List<StudyFlashcard>,
    nowMillis: Long,
    successColor: Color,
    warningColor: Color,
    onDeleteCard: (String) -> Unit,
) {
    if (cards.isEmpty()) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LibraryBooks,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "No flashcards match this filter yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cards.forEach { card ->
            val isDue = card.dueAtMillis <= nowMillis
            val daysUntilDue = max(1L, (card.dueAtMillis - nowMillis) / 86_400_000L)
            val dueText = if (isDue) "Due now" else "Due in ${daysUntilDue}d"

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("browse_flashcard_${card.id}"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = card.topicTag.ifBlank { "Concept" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Text(
                                text = dueText,
                                style = MonoSmallStyle,
                                color = if (isDue) warningColor else successColor,
                            )
                        }
                        IconButton(
                            onClick = { onDeleteCard(card.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_flashcard_${card.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete flashcard",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = card.question,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = card.answer,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
