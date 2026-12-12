package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActivityLog
import com.example.data.RoadmapChecklistItem
import com.example.data.RoadmapPhase
import com.example.data.StudyAssessment
import com.example.data.StudyNotification
import com.example.data.StudyProject
import com.example.data.StudyTask
import com.example.data.TimetableSlot
import com.example.ui.theme.LocalStudySemanticColors
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle
import java.util.Locale
import kotlin.math.roundToLong

@Composable
private fun SecondaryScreenHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null,
) {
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
                modifier = Modifier.size(40.dp).testTag("secondary_back_button"),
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
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailingAction != null) {
            trailingAction()
        }
    }
}

@Composable
fun LearningRoadmapScreen(
    phases: List<RoadmapPhase>,
    roadmapItems: List<RoadmapChecklistItem>,
    onToggleChecklistItem: (RoadmapChecklistItem) -> Unit,
    onAddChecklistItem: (RoadmapPhase, String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val semantic = LocalStudySemanticColors.current
    val itemsByPhase = remember(roadmapItems) {
        roadmapItems.groupBy { it.phaseNumber }
    }
    var expandedPhases by remember { mutableStateOf(setOf(1L)) }
    var addingTopicForPhase by remember { mutableStateOf<RoadmapPhase?>(null) }

    val totalTopics = remember(phases, itemsByPhase) {
        if (roadmapItems.isNotEmpty()) {
            phases.sumOf { (itemsByPhase[it.phaseNumber]?.size ?: it.totalTopics.toInt()).toLong() }.coerceAtLeast(1L)
        } else {
            phases.sumOf { it.totalTopics }.coerceAtLeast(1L)
        }
    }
    val doneTopics = remember(phases, itemsByPhase) {
        if (roadmapItems.isNotEmpty()) {
            phases.sumOf { (itemsByPhase[it.phaseNumber]?.count { item -> item.completed } ?: it.completedTopics.toInt()).toLong() }
        } else {
            phases.sumOf { it.completedTopics }
        }
    }
    val masteredPhasesCount = remember(phases, itemsByPhase) {
        phases.count { phase ->
            val list = itemsByPhase[phase.phaseNumber].orEmpty()
            if (list.isNotEmpty()) list.all { it.completed } else phase.totalTopics > 0L && phase.completedTopics >= phase.totalTopics
        }
    }
    val overallPercent = ((doneTopics * 100L) / totalTopics).toInt().coerceIn(0, 100)
    val animatedOverallFraction by animateFloatAsState(
        targetValue = (overallPercent / 100f).coerceIn(0f, 1f),
        label = "overall_roadmap_progress",
    )
    val allExpanded = phases.isNotEmpty() && expandedPhases.size >= phases.size

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 1000.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SecondaryScreenHeader(
                    title = "10-Phase AI/ML Roadmap",
                    subtitle = "$doneTopics of $totalTopics checklist topics completed · $masteredPhasesCount/10 phases mastered",
                    onBack = onBack,
                    trailingAction = {
                        OutlinedButton(
                            onClick = {
                                expandedPhases = if (allExpanded) {
                                    emptySet()
                                } else {
                                    phases.map { it.phaseNumber }.toSet()
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("roadmap_expand_all_button"),
                        ) {
                            Text(if (allExpanded) "Collapse All" else "Expand All")
                        }
                    },
                )

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Overall Curriculum Progress",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Check off milestones below to earn +25 XP each",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "$overallPercent%",
                                style = MonoMediumStyle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            if (animatedOverallFraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(animatedOverallFraction.coerceAtLeast(0.02f))
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                            }
                        }
                    }
                }
            }
        }

        items(phases, key = { it.id }) { phase ->
            val phaseItems = itemsByPhase[phase.phaseNumber].orEmpty()
            val completedCount = if (phaseItems.isNotEmpty()) {
                phaseItems.count { it.completed }
            } else {
                phase.completedTopics.toInt()
            }
            val totalCount = if (phaseItems.isNotEmpty()) {
                phaseItems.size
            } else {
                phase.totalTopics.toInt().coerceAtLeast(1)
            }
            val progressPercent = ((completedCount * 100) / totalCount.coerceAtLeast(1)).coerceIn(0, 100)
            val animatedPhaseFraction by animateFloatAsState(
                targetValue = (progressPercent / 100f).coerceIn(0f, 1f),
                label = "phase_progress_${phase.phaseNumber}",
            )
            val isExpanded = phase.phaseNumber in expandedPhases
            val isMastered = completedCount >= totalCount && totalCount > 0

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isMastered) semantic.success.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth().widthIn(max = 1000.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = {
                            expandedPhases = if (isExpanded) {
                                expandedPhases - phase.phaseNumber
                            } else {
                                expandedPhases + phase.phaseNumber
                            }
                        },
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("roadmap_phase_${phase.phaseNumber}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        isMastered -> semantic.successContainer
                                        progressPercent > 0 -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainer
                                    },
                                ) {
                                    Text(
                                        text = phase.phaseNumber.toString().padStart(2, '0'),
                                        style = MonoMediumStyle,
                                        color = when {
                                            isMastered -> semantic.onSuccessContainer
                                            progressPercent > 0 -> MaterialTheme.colorScheme.onSecondaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = phase.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = phase.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "$completedCount / $totalCount",
                                    style = MonoMediumStyle,
                                    color = if (isMastered) semantic.success else MaterialTheme.colorScheme.primary,
                                )
                                Icon(
                                    imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (isExpanded) "Collapse phase ${phase.phaseNumber}" else "Expand phase ${phase.phaseNumber}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                if (animatedPhaseFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(animatedPhaseFraction.coerceAtLeast(0.02f))
                                            .clip(CircleShape)
                                            .background(if (isMastered) semantic.success else MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "$progressPercent% complete",
                                    style = MonoSmallStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                when {
                                    isMastered -> StatusPill(status = "Completed")
                                    progressPercent > 0 -> StatusPill(status = "In Progress")
                                    else -> StatusPill(status = "Upcoming")
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(2.dp))

                            phaseItems.forEach { item ->
                                Surface(
                                    onClick = { onToggleChecklistItem(item) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (item.completed) {
                                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.35f)
                                    },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("roadmap_item_${item.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Checkbox(
                                            checked = item.completed,
                                            onCheckedChange = { onToggleChecklistItem(item) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = if (isMastered) semantic.success else MaterialTheme.colorScheme.primary,
                                                uncheckedColor = MaterialTheme.colorScheme.outline,
                                            ),
                                            modifier = Modifier.size(24.dp),
                                        )
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                            color = if (item.completed) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { addingTopicForPhase = phase },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("add_phase_topic_${phase.phaseNumber}"),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Topic to Phase ${phase.phaseNumber}")
                            }
                        }
                    }
                }
            }
        }
    }

    addingTopicForPhase?.let { phase ->
        var topicTitle by remember(phase.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addingTopicForPhase = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = { Text("Add Topic · Phase ${phase.phaseNumber}") },
            text = {
                OutlinedTextField(
                    value = topicTitle,
                    onValueChange = { topicTitle = it },
                    label = { Text("Checklist Topic Title") },
                    placeholder = { Text("e.g., Implement Multi-Head Attention") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("roadmap_add_topic_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (topicTitle.isNotBlank()) {
                            onAddChecklistItem(phase, topicTitle)
                            addingTopicForPhase = null
                        }
                    },
                    enabled = topicTitle.isNotBlank(),
                    modifier = Modifier.testTag("roadmap_add_topic_confirm"),
                ) {
                    Text("Add Topic")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { addingTopicForPhase = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
fun DailyTimetableScreen(
    slots: List<TimetableSlot>,
    focusTimer: FocusTimerUiState,
    onToggleTimer: () -> Unit,
    onStartSlotTimer: (TimetableSlot, Int) -> Unit,
    onResetTimer: () -> Unit,
    onCompleteActiveSession: (Int, String) -> Unit,
    onAddSlot: (timeRange: String, activity: String, status: String) -> Unit,
    onUpdateSlot: (slotId: String, activity: String, status: String, timeRange: String) -> Unit,
    onDeleteSlot: (slotId: String) -> Unit,
    onOpenFullTimer: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var editingSlot by remember { mutableStateOf<TimetableSlot?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val activeOrSuggestedSlot = remember(slots, focusTimer.activeSlotId) {
        slots.firstOrNull { it.id == focusTimer.activeSlotId }
            ?: slots.firstOrNull { it.status == "In Progress" }
            ?: slots.firstOrNull { it.status == "Upcoming" }
    }
    val completedCount = slots.count { it.status == "Completed" }
    val mins = focusTimer.remainingSeconds / 60
    val secs = focusTimer.remainingSeconds % 60
    val formattedCountdown = String.format(Locale.US, "%02d:%02d", mins, secs)
    val totalSecs = (focusTimer.selectedDurationMinutes * 60).coerceAtLeast(1)
    val timerFraction = (focusTimer.remainingSeconds.toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 1000.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SecondaryScreenHeader(
                title = "Evening Study Scheduler",
                subtitle = "$completedCount of ${slots.size} evening blocks completed · 7:00 – 11:00 PM",
                onBack = onBack,
                trailingAction = {
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("add_timetable_slot_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Block")
                    }
                },
            )

            // Dedicated Evening Session Timer Card
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (focusTimer.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (focusTimer.isRunning) "SESSION RUNNING" else "EVENING SESSION TIMER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = focusTimer.activeSlotLabel
                                    ?: activeOrSuggestedSlot?.let { "${it.timeRange} · ${it.activity}" }
                                    ?: "No evening block selected — start a free focus timer",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = formattedCountdown,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("scheduler_timer_countdown"),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(timerFraction.coerceAtLeast(0.02f))
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = {
                                if (focusTimer.isRunning) {
                                    onToggleTimer()
                                } else if (focusTimer.activeSlotId != null) {
                                    onToggleTimer()
                                } else if (activeOrSuggestedSlot != null) {
                                    onStartSlotTimer(activeOrSuggestedSlot, focusTimer.selectedDurationMinutes)
                                } else {
                                    onToggleTimer()
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("scheduler_timer_toggle"),
                        ) {
                            Icon(
                                imageVector = if (focusTimer.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (focusTimer.isRunning) "Pause" else "Start Block Timer")
                        }

                        OutlinedButton(
                            onClick = {
                                val note = focusTimer.activeSlotLabel
                                    ?: activeOrSuggestedSlot?.let { "${it.timeRange} · ${it.activity}" }
                                    ?: "Evening Study Session"
                                onCompleteActiveSession(focusTimer.selectedDurationMinutes, note)
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("scheduler_timer_complete"),
                        ) {
                            Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Complete")
                        }

                        OutlinedButton(
                            onClick = onResetTimer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("scheduler_timer_reset"),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Reset timer", modifier = Modifier.size(18.dp))
                        }

                        TextButton(
                            onClick = onOpenFullTimer,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("scheduler_open_full_timer"),
                        ) {
                            Text("Full Timer")
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Evening Study Blocks List
            slots.forEach { slot ->
                val isLinkedToTimer = focusTimer.activeSlotId == slot.id
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isLinkedToTimer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timetable_slot_${slot.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = slot.timeRange,
                                style = MonoMediumStyle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            StatusPill(status = slot.status)
                        }

                        Text(
                            text = slot.activity,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (slot.status != "Break") {
                                val runningThisSlot = isLinkedToTimer && focusTimer.isRunning
                                OutlinedButton(
                                    onClick = {
                                        if (runningThisSlot) {
                                            onToggleTimer()
                                        } else {
                                            onStartSlotTimer(slot, 60)
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("focus_slot_${slot.id}"),
                                ) {
                                    Icon(
                                        imageVector = if (runningThisSlot) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (runningThisSlot) "Pause ($formattedCountdown)" else "Focus (60m)")
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            OutlinedButton(
                                onClick = { editingSlot = slot },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("edit_slot_${slot.id}"),
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var timeRangeInput by remember { mutableStateOf("11:00 – 11:45 PM") }
        var activityInput by remember { mutableStateOf("") }
        var statusInput by remember { mutableStateOf("Upcoming") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = { Text("Add Evening Study Block") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = timeRangeInput,
                        onValueChange = { timeRangeInput = it },
                        label = { Text("Time Range") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_slot_time_input"),
                    )
                    OutlinedTextField(
                        value = activityInput,
                        onValueChange = { activityInput = it },
                        label = { Text("Study Activity") },
                        placeholder = { Text("e.g., PyTorch Autograd Practice") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_slot_activity_input"),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Status",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("Upcoming", "In Progress", "Break", "Completed").forEach { status ->
                                val selected = statusInput == status
                                Surface(
                                    onClick = { statusInput = status },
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
                                ) {
                                    Text(
                                        text = status,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (timeRangeInput.isNotBlank() && activityInput.isNotBlank()) {
                            onAddSlot(timeRangeInput, activityInput, statusInput)
                            showAddDialog = false
                        }
                    },
                    enabled = timeRangeInput.isNotBlank() && activityInput.isNotBlank(),
                    modifier = Modifier.testTag("add_slot_confirm_button"),
                ) {
                    Text("Add Block")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    editingSlot?.let { slot ->
        var timeRangeInput by remember(slot.id) { mutableStateOf(slot.timeRange) }
        var activityInput by remember(slot.id) { mutableStateOf(slot.activity) }
        var statusInput by remember(slot.id) { mutableStateOf(slot.status) }

        AlertDialog(
            onDismissRequest = { editingSlot = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = { Text("Edit Evening Block") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = timeRangeInput,
                        onValueChange = { timeRangeInput = it },
                        label = { Text("Time Range") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = activityInput,
                        onValueChange = { activityInput = it },
                        label = { Text("Activity") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Status",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("Completed", "In Progress", "Break", "Upcoming").forEach { status ->
                                val selected = statusInput == status
                                Surface(
                                    onClick = { statusInput = status },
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
                                ) {
                                    Text(
                                        text = status,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = {
                            onDeleteSlot(slot.id)
                            editingSlot = null
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier.testTag("delete_slot_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Remove Evening Block")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (activityInput.isNotBlank() && timeRangeInput.isNotBlank()) {
                            onUpdateSlot(slot.id, activityInput, statusInput, timeRangeInput)
                            editingSlot = null
                        }
                    },
                    enabled = activityInput.isNotBlank() && timeRangeInput.isNotBlank(),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { editingSlot = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
fun StudyPlannerScreen(
    tasks: List<StudyTask>,
    onToggleTask: (StudyTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onOpenAddTask: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var filter by remember { mutableStateOf("All") }
    val filtered = remember(tasks, filter) {
        when (filter) {
            "Pending" -> tasks.filterNot { it.completed }
            "Done" -> tasks.filter { it.completed }
            else -> tasks
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 1000.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SecondaryScreenHeader(
                title = "Study Planner",
                subtitle = "${tasks.count { it.completed }} of ${tasks.size} tasks completed",
                onBack = onBack,
                trailingAction = {
                    Button(
                        onClick = onOpenAddTask,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("planner_add_task_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Task")
                    }
                },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Pending", "Done").forEach { tab ->
                    val selected = filter == tab
                    Surface(
                        onClick = { filter = tab },
                        shape = CircleShape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = tab,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { task ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            StudyTaskRow(task = task, onToggle = { onToggleTask(task) })
                        }
                        IconButton(onClick = { onDeleteTask(task.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete task",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudyTimerScreen(
    focusTimer: FocusTimerUiState,
    slots: List<TimetableSlot>,
    onToggleTimer: () -> Unit,
    onSelectDuration: (Int) -> Unit,
    onLinkSlot: (TimetableSlot?) -> Unit,
    onResetTimer: () -> Unit,
    onLogSessionNow: (Int, String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var sessionNote by remember(focusTimer.activeSlotId) {
        mutableStateOf(
            focusTimer.activeSlotLabel ?: "OOP & CLI Student Manager Deep Work"
        )
    }
    val mins = focusTimer.remainingSeconds / 60
    val secs = focusTimer.remainingSeconds % 60
    val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)
    val totalSecs = (focusTimer.selectedDurationMinutes * 60).coerceAtLeast(1)
    val sweepFraction = (focusTimer.remainingSeconds.toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainer
    val ringColor = MaterialTheme.colorScheme.primary
    val studySlots = remember(slots) { slots.filter { it.status != "Break" } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SecondaryScreenHeader(
                title = "Focus Timer",
                subtitle = "Link a dedicated evening block and log focused hours toward your 4.0h goal",
                onBack = onBack,
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(15, 25, 45, 60, 90).forEach { preset ->
                            val selected = focusTimer.selectedDurationMinutes == preset
                            Surface(
                                onClick = { onSelectDuration(preset) },
                                shape = CircleShape,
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
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("timer_preset_${preset}"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${preset}m",
                                        style = MonoMediumStyle,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Circular Countdown Ring
                    Box(
                        modifier = Modifier.size(210.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 10.dp.toPx()
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * sweepFraction,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = formatted,
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("timer_countdown_text"),
                            )
                            Text(
                                text = if (focusTimer.isRunning) "Focusing" else "Paused / Ready",
                                style = MonoSmallStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onToggleTimer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("timer_toggle_button"),
                        ) {
                            Icon(
                                imageVector = if (focusTimer.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (focusTimer.isRunning) "Pause" else "Start Focus")
                        }

                        OutlinedButton(
                            onClick = onResetTimer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("timer_reset_button"),
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Reset")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Linked Evening Block (optional — auto-completes block on finish)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val freeSelected = focusTimer.activeSlotId == null
                            Surface(
                                onClick = { onLinkSlot(null) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (freeSelected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (freeSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Free Focus",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    )
                                }
                            }

                            studySlots.forEach { slot ->
                                val selected = focusTimer.activeSlotId == slot.id
                                Surface(
                                    onClick = { onLinkSlot(slot) },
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
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = slot.timeRange,
                                            style = MonoSmallStyle,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = sessionNote,
                        onValueChange = { sessionNote = it },
                        label = { Text("Session note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedButton(
                        onClick = { onLogSessionNow(focusTimer.selectedDurationMinutes, sessionNote) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("timer_complete_button"),
                    ) {
                        Icon(Icons.Outlined.DoneAll, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (focusTimer.activeSlotId != null) {
                                "Complete Block & Log ${focusTimer.selectedDurationMinutes}m"
                            } else {
                                "Log ${focusTimer.selectedDurationMinutes}m Session to Cloud History"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MockTestsScreen(
    assessments: List<StudyAssessment>,
    onCompleteAssessment: (assessmentId: String, scorePercent: Long) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var activeAssessment by remember { mutableStateOf<StudyAssessment?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 1000.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SecondaryScreenHeader(
                title = "Mock Tests & Assessments",
                subtitle = "Upcoming quizzes, diagnostic tests & academic deadlines",
                onBack = onBack,
            )

            assessments.forEach { item ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = item.scheduleLabel,
                                style = MonoSmallStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (item.completed) {
                            StatusPill(status = "Completed")
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${item.scorePercent}%",
                                style = MonoMediumStyle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Button(
                                onClick = { activeAssessment = item },
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text("Log Score")
                            }
                        }
                    }
                }
            }
        }
    }

    activeAssessment?.let { item ->
        var scoreSlider by remember(item.id) { mutableFloatStateOf(85f) }
        AlertDialog(
            onDismissRequest = { activeAssessment = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = { Text("Record Score · ${item.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Score: ${scoreSlider.roundToLong()}%",
                        style = MonoMediumStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Slider(
                        value = scoreSlider,
                        onValueChange = { scoreSlider = it },
                        valueRange = 0f..100f,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCompleteAssessment(item.id, scoreSlider.roundToLong())
                        activeAssessment = null
                    },
                ) {
                    Text("Save Score")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { activeAssessment = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
fun ProjectsScreen(
    projects: List<StudyProject>,
    onUpdateProgress: (projectId: String, progressPercent: Long) -> Unit,
    onAddProject: (title: String, techStack: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 1000.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SecondaryScreenHeader(
                title = "Engineering Projects",
                subtitle = "Hands-on Python & AI/ML portfolio deliverables",
                onBack = onBack,
                trailingAction = {
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Project")
                    }
                },
            )

            projects.forEach { project ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = project.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = project.techStack,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "${project.progressPercent}%",
                                style = MonoMediumStyle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth((project.progressPercent / 100f).coerceIn(0.02f, 1f))
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { onUpdateProgress(project.id, (project.progressPercent - 10L).coerceAtLeast(0L)) },
                                enabled = project.progressPercent > 0L,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text("-10%")
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { onUpdateProgress(project.id, (project.progressPercent + 10L).coerceAtMost(100L)) },
                                enabled = project.progressPercent < 100L,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text("+10%")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var stack by remember { mutableStateOf("Python · PyTorch · FastAPI") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = { Text("New Portfolio Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Project Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = stack,
                        onValueChange = { stack = it },
                        label = { Text("Tech Stack") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onAddProject(title, stack)
                            showAddDialog = false
                        }
                    },
                    enabled = title.isNotBlank(),
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
fun AnalyticsScreen(
    data: StudyDashboardData,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val semantic = LocalStudySemanticColors.current
    var selectedTimeframe by remember { mutableStateOf(AnalyticsTimeframe.SEVEN_DAYS) }

    val dailyBuckets = remember(data.activities, data.profile.focusedHoursTotal, selectedTimeframe) {
        val daysCount = when (selectedTimeframe) {
            AnalyticsTimeframe.SEVEN_DAYS -> 7
            AnalyticsTimeframe.THIRTY_DAYS -> 30
            AnalyticsTimeframe.ALL_PHASES -> 14
        }
        buildDailyStudyBuckets(
            activities = data.activities,
            focusedHoursTotal = data.profile.focusedHoursTotal,
            daysCount = daysCount,
        )
    }
    val phasePoints = remember(data.phases, data.roadmapItems) {
        buildPhaseTrendPoints(
            phases = data.phases,
            roadmapItems = data.roadmapItems,
        )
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
            modifier = Modifier.fillMaxWidth().widthIn(max = 1000.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SecondaryScreenHeader(
                title = "Study Analytics & Trends",
                subtitle = String.format(
                    Locale.US,
                    "%.1fh total focused · %d XP earned · %d-day streak",
                    data.profile.focusedHoursTotal,
                    data.profile.xpEarned,
                    data.profile.streakDays,
                ),
                onBack = onBack,
            )

            AnalyticsTimeframeChips(
                selected = selectedTimeframe,
                onSelect = { selectedTimeframe = it },
            )

            AnalyticsKpiStrip(
                data = data,
                phasePoints = phasePoints,
            )

            if (selectedTimeframe == AnalyticsTimeframe.ALL_PHASES) {
                CompletionTrendsChartCard(
                    phasePoints = phasePoints,
                    data = data,
                )
                WeeklyProgressLineChartCard(
                    buckets = dailyBuckets,
                    dailyTargetHours = data.profile.dailyTargetHours,
                    weeklyTargetHours = data.profile.weeklyTargetHours,
                )
                StudyHoursColumnChartCard(
                    buckets = dailyBuckets,
                    dailyTargetHours = data.profile.dailyTargetHours,
                    timeframe = selectedTimeframe,
                )
            } else {
                StudyHoursColumnChartCard(
                    buckets = dailyBuckets,
                    dailyTargetHours = data.profile.dailyTargetHours,
                    timeframe = selectedTimeframe,
                )
                WeeklyProgressLineChartCard(
                    buckets = dailyBuckets,
                    dailyTargetHours = data.profile.dailyTargetHours,
                    weeklyTargetHours = data.profile.weeklyTargetHours,
                )
                CompletionTrendsChartCard(
                    phasePoints = phasePoints,
                    data = data,
                )
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Recent Study Activity Log",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (data.activities.isEmpty()) {
                        Text(
                            text = "Complete a focus session, roadmap item, or flashcard review to populate your activity log.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        data.activities.forEachIndexed { idx, act ->
                            val (icon, tint) = when (act.iconType) {
                                "timer" -> Icons.Outlined.Schedule to MaterialTheme.colorScheme.primary
                                "revision" -> Icons.Outlined.Replay to semantic.warning
                                else -> Icons.Outlined.CheckCircle to semantic.success
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = act.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = act.timeLabel,
                                        style = MonoSmallStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (act.hoursLogged > 0.0) {
                                    Text(
                                        text = String.format(Locale.US, "+%.1fh", act.hoursLogged),
                                        style = MonoSmallStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            if (idx < data.activities.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<StudyNotification>,
    onMarkRead: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 1000.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SecondaryScreenHeader(
                title = "Notifications",
                subtitle = "${notifications.count { !it.read }} unread study alerts",
                onBack = onBack,
            )

            notifications.forEach { item ->
                Surface(
                    onClick = { if (!item.read) onMarkRead(item.id) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (item.read) {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        if (!item.read) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(8.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = item.timeLabel,
                                    style = MonoSmallStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = item.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
