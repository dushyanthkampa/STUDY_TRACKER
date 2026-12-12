package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActivityLog
import com.example.data.RoadmapPhase
import com.example.data.StudyAssessment
import com.example.data.StudyProject
import com.example.data.StudyTask
import com.example.data.TimetableSlot
import com.example.ui.theme.LocalStudySemanticColors
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle
import java.util.Locale

@Composable
fun DashboardScreen(
    data: StudyDashboardData,
    focusTimer: FocusTimerUiState,
    onToggleFocusTimer: () -> Unit,
    onOpenAddTask: () -> Unit,
    onToggleTask: (StudyTask) -> Unit,
    onNavigate: (StudyDestination) -> Unit,
    onCycleSlotStatus: (TimetableSlot) -> Unit,
) {
    val profile = data.profile
    val firstName = remember(profile.displayName) {
        profile.displayName.split(" ").firstOrNull()?.ifBlank { "Aarav" } ?: "Aarav"
    }
    val overallPercent = remember(profile.topicsCompleted, profile.totalTopics) {
        if (profile.totalTopics <= 0L) 0.0
        else (profile.topicsCompleted.toDouble() * 100.0) / profile.totalTopics.toDouble()
    }
    val formattedPercent = remember(overallPercent) {
        String.format(Locale.US, "%.1f%%", overallPercent)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val isWide = maxWidth >= 900.dp
        val isMedium = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isMedium) 24.dp else 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 1440.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // 1. Welcome & Roadmap Progress Banner
                WelcomeBannerCard(
                    firstName = firstName,
                    formattedPercent = formattedPercent,
                    overallProgressFraction = (overallPercent / 100.0).toFloat().coerceIn(0f, 1f),
                    topicsCompleted = profile.topicsCompleted,
                    totalTopics = profile.totalTopics,
                    focusTimer = focusTimer,
                    isWide = isWide,
                    onOpenAddTask = onOpenAddTask,
                    onToggleFocusTimer = onToggleFocusTimer,
                )

                // 2. 4 KPI Metric Cards
                KpiMetricsGrid(
                    data = data,
                    isWide = isWide,
                    isMedium = isMedium,
                )

                // 3. Primary Split: Today's Evening Timetable (7) & Today's Study Tasks (5)
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        TimetableCard(
                            slots = data.slots,
                            onEditSlots = { onNavigate(StudyDestination.DailyTimetable) },
                            onCycleSlotStatus = onCycleSlotStatus,
                            modifier = Modifier.weight(7f),
                        )
                        TodayTasksCard(
                            tasks = data.tasks,
                            onToggleTask = onToggleTask,
                            onOpenPlanner = { onNavigate(StudyDestination.StudyPlanner) },
                            modifier = Modifier.weight(5f),
                        )
                    }
                } else {
                    TimetableCard(
                        slots = data.slots,
                        onEditSlots = { onNavigate(StudyDestination.DailyTimetable) },
                        onCycleSlotStatus = onCycleSlotStatus,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TodayTasksCard(
                        tasks = data.tasks,
                        onToggleTask = onToggleTask,
                        onOpenPlanner = { onNavigate(StudyDestination.StudyPlanner) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // 4. Interactive Analytics Charts Row
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        StudyHoursChartCard(
                            focusedHours = profile.focusedHoursTotal,
                            modifier = Modifier.weight(1f),
                        )
                        PhaseMasteryChartCard(
                            phases = data.phases,
                            codingSolved = profile.codingSolved,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    StudyHoursChartCard(
                        focusedHours = profile.focusedHoursTotal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PhaseMasteryChartCard(
                        phases = data.phases,
                        codingSolved = profile.codingSolved,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // 5. Bottom 3-Column Row
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        DeadlinesCard(
                            assessments = data.assessments,
                            onViewAll = { onNavigate(StudyDestination.MockTests) },
                            modifier = Modifier.weight(1f),
                        )
                        ProjectsSummaryCard(
                            projects = data.projects,
                            onManage = { onNavigate(StudyDestination.Projects) },
                            modifier = Modifier.weight(1f),
                        )
                        RecentActivityCard(
                            activities = data.activities,
                            onHistory = { onNavigate(StudyDestination.Analytics) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    DeadlinesCard(
                        assessments = data.assessments,
                        onViewAll = { onNavigate(StudyDestination.MockTests) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ProjectsSummaryCard(
                        projects = data.projects,
                        onManage = { onNavigate(StudyDestination.Projects) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    RecentActivityCard(
                        activities = data.activities,
                        onHistory = { onNavigate(StudyDestination.Analytics) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StudyCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        content()
    }
}

@Composable
private fun WelcomeBannerCard(
    firstName: String,
    formattedPercent: String,
    overallProgressFraction: Float,
    topicsCompleted: Long,
    totalTopics: Long,
    focusTimer: FocusTimerUiState,
    isWide: Boolean,
    onOpenAddTask: () -> Unit,
    onToggleFocusTimer: () -> Unit,
) {
    val timerMinutes = focusTimer.remainingSeconds / 60
    val timerSeconds = focusTimer.remainingSeconds % 60
    val focusButtonText = if (focusTimer.isRunning) {
        String.format(Locale.US, "Focus Active (%02d:%02d)", timerMinutes, timerSeconds)
    } else {
        "Start Focus Session"
    }

    StudyCard(modifier = Modifier.fillMaxWidth()) {
        val textColumn: @Composable (Modifier) -> Unit = { colMod ->
            Column(
                modifier = colMod,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "Phase 1 of 10 · Python + Fundamentals",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = "Target: Apr 10, 2027",
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "Good evening, $firstName — ready for your 7 PM block",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Overall 4-month roadmap progress: $formattedPercent ($topicsCompleted of $totalTopics topics completed). Tonight focuses on OOP, Inheritance & CLI Student Manager.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(overallProgressFraction.coerceAtLeast(0.03f))
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }

        val actionButtons: @Composable () -> Unit = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onOpenAddTask,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("add_study_task_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Study Task", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = onToggleFocusTimer,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("start_focus_session_button"),
                ) {
                    Icon(
                        imageVector = if (focusTimer.isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(focusButtonText, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                textColumn(Modifier.weight(1f).padding(end = 24.dp))
                actionButtons()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                textColumn(Modifier.fillMaxWidth())
                actionButtons()
            }
        }
    }
}

@Composable
private fun KpiMetricsGrid(
    data: StudyDashboardData,
    isWide: Boolean,
    isMedium: Boolean,
) {
    val profile = data.profile
    val semantic = LocalStudySemanticColors.current
    val hoursText = String.format(Locale.US, "%.1fh", profile.focusedHoursTotal)
    val dailyTargetText = String.format(Locale.US, "%.1fh", profile.dailyTargetHours)
    val weeklyTargetText = String.format(Locale.US, "%.1fh", profile.weeklyTargetHours)
    val pendingTopics = (profile.totalTopics - profile.topicsCompleted).coerceAtLeast(0L)

    val kpis = listOf(
        Triple("Focused Hours", hoursText, "Daily target: $dailyTargetText · Weekly: $hoursText / $weeklyTargetText") to
            (Icons.Outlined.Schedule to MaterialTheme.colorScheme.onSurfaceVariant),
        Triple("Current Streak", "${profile.streakDays} days", "${profile.xpEarned} XP earned · Level 2 (Apprentice)") to
            (Icons.Outlined.LocalFireDepartment to semantic.warning),
        Triple("Topics Completed", "${profile.topicsCompleted}", "$pendingTopics pending · ${profile.queuedForRevision} queued for revision") to
            (Icons.Outlined.TaskAlt to semantic.success),
        Triple("Coding & Tests", "${profile.codingSolved} solved", "Avg mock score: ${profile.avgMockScore}% · ${profile.quizzesTaken} quizzes taken") to
            (Icons.Outlined.Terminal to MaterialTheme.colorScheme.primary),
    )

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            kpis.forEach { (texts, iconMeta) ->
                KpiCard(
                    title = texts.first,
                    value = texts.second,
                    subtitle = texts.third,
                    icon = iconMeta.first,
                    iconTint = iconMeta.second,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else if (isMedium) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KpiCard(
                    title = kpis[0].first.first,
                    value = kpis[0].first.second,
                    subtitle = kpis[0].first.third,
                    icon = kpis[0].second.first,
                    iconTint = kpis[0].second.second,
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    title = kpis[1].first.first,
                    value = kpis[1].first.second,
                    subtitle = kpis[1].first.third,
                    icon = kpis[1].second.first,
                    iconTint = kpis[1].second.second,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KpiCard(
                    title = kpis[2].first.first,
                    value = kpis[2].first.second,
                    subtitle = kpis[2].first.third,
                    icon = kpis[2].second.first,
                    iconTint = kpis[2].second.second,
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    title = kpis[3].first.first,
                    value = kpis[3].first.second,
                    subtitle = kpis[3].first.third,
                    icon = kpis[3].second.first,
                    iconTint = kpis[3].second.second,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KpiCard(
                    title = kpis[0].first.first,
                    value = kpis[0].first.second,
                    subtitle = kpis[0].first.third,
                    icon = kpis[0].second.first,
                    iconTint = kpis[0].second.second,
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    title = kpis[1].first.first,
                    value = kpis[1].first.second,
                    subtitle = kpis[1].first.third,
                    icon = kpis[1].second.first,
                    iconTint = kpis[1].second.second,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KpiCard(
                    title = kpis[2].first.first,
                    value = kpis[2].first.second,
                    subtitle = kpis[2].first.third,
                    icon = kpis[2].second.first,
                    iconTint = kpis[2].second.second,
                    modifier = Modifier.weight(1f),
                )
                KpiCard(
                    title = kpis[3].first.first,
                    value = kpis[3].first.second,
                    subtitle = kpis[3].first.third,
                    icon = kpis[3].second.first,
                    iconTint = kpis[3].second.second,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    StudyCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TimetableCard(
    slots: List<TimetableSlot>,
    onEditSlots: () -> Unit,
    onCycleSlotStatus: (TimetableSlot) -> Unit,
    modifier: Modifier = Modifier,
) {
    StudyCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Today’s Evening Timetable",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Saturday theme: Weekly deliverable & practical work (4h incl. 15m break)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    onClick = onEditSlots,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("edit_slots_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Edit Slots",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Time Slot",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(106.dp),
                        )
                        Text(
                            text = "Activity",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Status",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    slots.forEachIndexed { index, slot ->
                        val rowBg = if (slot.status == "In Progress") {
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .clickable { onCycleSlotStatus(slot) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = slot.timeRange,
                                style = MonoSmallStyle,
                                color = if (slot.status == "Break") {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.width(106.dp),
                            )
                            Text(
                                text = slot.activity,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (slot.status == "Break") {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                            StatusPill(status = slot.status)
                        }
                        if (index < slots.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusPill(status: String) {
    val semantic = LocalStudySemanticColors.current
    val (bg, fg) = when (status) {
        "Completed" -> semantic.successContainer to semantic.onSuccessContainer
        "In Progress" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainer to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = CircleShape,
        color = bg,
    ) {
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun TodayTasksCard(
    tasks: List<StudyTask>,
    onToggleTask: (StudyTask) -> Unit,
    onOpenPlanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val completedCount = tasks.count { it.completed }
    val remainingMins = tasks.filterNot { it.completed }.sumOf { it.durationMinutes }
    val remHours = remainingMins / 60
    val remMins = remainingMins % 60
    val remainingFormatted = if (remHours > 0) "${remHours}h ${remMins}m" else "${remMins}m"

    StudyCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Today’s Study Tasks",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$completedCount / ${tasks.size} done",
                    style = MonoSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("task_counter_text"),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tasks.take(5).forEach { task ->
                    StudyTaskRow(
                        task = task,
                        onToggle = { onToggleTask(task) },
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Estimated remaining: $remainingFormatted",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Open Planner",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenPlanner() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("open_planner_link"),
                )
            }
        }
    }
}

@Composable
fun StudyTaskRow(
    task: StudyTask,
    onToggle: () -> Unit,
) {
    val semantic = LocalStudySemanticColors.current
    val (tagBg, tagFg) = when (task.tag) {
        "Phase 1" -> semantic.successContainer to semantic.onSuccessContainer
        "High" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        "Revision" -> semantic.warningContainer to semantic.onWarningContainer
        else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(8.dp),
        color = if (task.completed) {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_item_${task.id}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(
                checked = task.completed,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    uncheckedColor = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier.size(24.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (task.completed) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = task.durationLabel,
                        style = MonoSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = CircleShape,
                        color = tagBg,
                    ) {
                        Text(
                            text = task.tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = tagFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyHoursChartCard(
    focusedHours: Double,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf("weekly") }

    val weeklyBars = remember(focusedHours) {
        val satHours = (focusedHours - 7.5).coerceIn(0.0, 10.0)
        listOf(
            Triple("Mon", "0h", 0.04f to false),
            Triple("Tue", "0h", 0.04f to false),
            Triple("Wed", "0h", 0.04f to false),
            Triple("Thu", "3.5h", 0.75f to true),
            Triple("Fri", "4.0h", 0.88f to true),
            Triple("Sat", String.format(Locale.US, "%.1fh", satHours), (satHours / 4.5).toFloat().coerceIn(0.1f, 1f) to true),
            Triple("Sun", "Plan", 0.88f to false),
        )
    }

    val monthlyBars = remember(focusedHours) {
        listOf(
            Triple("Dec Wk1", String.format(Locale.US, "%.1fh", focusedHours), (focusedHours / 28.0).toFloat().coerceIn(0.15f, 1f) to true),
            Triple("Dec Wk2", "28h goal", 0.85f to false),
            Triple("Dec Wk3", "28h goal", 0.85f to false),
            Triple("Dec Wk4", "28h goal", 0.85f to false),
        )
    }

    StudyCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Study Hours & Productivity",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Recorded evening sessions vs 4.0h daily target",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SegmentedTabPair(
                    leftLabel = "Weekly",
                    rightLabel = "Monthly",
                    isLeftSelected = selectedTab == "weekly",
                    onSelectLeft = { selectedTab = "weekly" },
                    onSelectRight = { selectedTab = "monthly" },
                )
            }

            val bars = if (selectedTab == "weekly") weeklyBars else monthlyBars
            val primaryColor = MaterialTheme.colorScheme.primary
            val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
            val emptyBarColor = MaterialTheme.colorScheme.surfaceContainer
            val plannedFill = MaterialTheme.colorScheme.surfaceContainerLow
            val plannedOutline = MaterialTheme.colorScheme.outline

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    bars.forEachIndexed { idx, (label, valueText, meta) ->
                        val (fraction, isFilled) = meta
                        val isPlanned = valueText == "Plan" || valueText.contains("goal")
                        val barColor = when {
                            isFilled && idx == 5 && selectedTab == "weekly" -> primaryContainerColor
                            isFilled -> primaryColor
                            else -> emptyBarColor
                        }
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(
                                text = valueText,
                                style = MonoSmallStyle,
                                color = if (isFilled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Canvas(
                                modifier = Modifier
                                    .width(if (selectedTab == "weekly") 28.dp else 44.dp)
                                    .height((128 * fraction).dp),
                            ) {
                                val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                if (isPlanned) {
                                    drawRoundRect(
                                        color = plannedFill,
                                        size = Size(size.width, size.height),
                                        cornerRadius = corner,
                                    )
                                    drawRoundRect(
                                        color = plannedOutline,
                                        size = Size(size.width, size.height),
                                        cornerRadius = corner,
                                        style = Stroke(
                                            width = 1.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                                        ),
                                    )
                                } else {
                                    drawRoundRect(
                                        color = barColor,
                                        size = Size(size.width, size.height),
                                        cornerRadius = corner,
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    bars.forEach { (label, _, _) ->
                        Text(
                            text = label,
                            style = MonoSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhaseMasteryChartCard(
    phases: List<RoadmapPhase>,
    codingSolved: Long,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf("phases") }

    val phase1Pct = phases.firstOrNull { it.phaseNumber == 1L }?.progressPercent ?: 68
    val phase2Pct = phases.firstOrNull { it.phaseNumber == 2L }?.progressPercent ?: 12
    val phase34Pct = phases.filter { it.phaseNumber in 3L..4L }.let { list ->
        val total = list.sumOf { it.totalTopics }.coerceAtLeast(1L)
        ((list.sumOf { it.completedTopics } * 100L) / total).toInt()
    }
    val phase56Pct = phases.filter { it.phaseNumber in 5L..6L }.let { list ->
        val total = list.sumOf { it.totalTopics }.coerceAtLeast(1L)
        ((list.sumOf { it.completedTopics } * 100L) / total).toInt()
    }
    val phase710Pct = phases.filter { it.phaseNumber in 7L..10L }.let { list ->
        val total = list.sumOf { it.totalTopics }.coerceAtLeast(1L)
        ((list.sumOf { it.completedTopics } * 100L) / total).toInt()
    }

    StudyCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Phase Completion & Mastery",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "10-phase AI/ML curriculum & assessment readiness",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SegmentedTabPair(
                    leftLabel = "Phases",
                    rightLabel = "Skills & Scores",
                    isLeftSelected = selectedTab == "phases",
                    onSelectLeft = { selectedTab = "phases" },
                    onSelectRight = { selectedTab = "skills" },
                )
            }

            if (selectedTab == "phases") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PhaseProgressRow(
                        label = "1. Python + Fundamentals",
                        percent = phase1Pct,
                        barColor = MaterialTheme.colorScheme.primary,
                    )
                    PhaseProgressRow(
                        label = "2. DSA + Problem Solving",
                        percent = phase2Pct,
                        barColor = MaterialTheme.colorScheme.secondary,
                    )
                    PhaseProgressRow(
                        label = "3. SQL + Databases · 4. Math & Stats",
                        percent = phase34Pct,
                        barColor = MaterialTheme.colorScheme.secondary,
                    )
                    PhaseProgressRow(
                        label = "5. Machine Learning · 6. Deep Learning",
                        percent = phase56Pct,
                        barColor = MaterialTheme.colorScheme.secondary,
                    )
                    PhaseProgressRow(
                        label = "7. GenAI · 8. Deploy · 9. Projects · 10. Internships",
                        percent = phase710Pct,
                        barColor = MaterialTheme.colorScheme.secondary,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Python Syntax Quiz",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "92%",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Data Structures Quiz",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "80%",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    Text(
                        text = "Coding Practice: $codingSolved problems solved (12 Easy · 2 Medium) with 88% first-pass accuracy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PhaseProgressRow(
    label: String,
    percent: Int,
    barColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (percent > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
                text = "$percent%",
                style = MonoSmallStyle,
                color = if (percent >= 50) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            if (percent > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((percent / 100f).coerceIn(0.02f, 1f))
                        .clip(CircleShape)
                        .background(barColor),
                )
            }
        }
    }
}

@Composable
private fun SegmentedTabPair(
    leftLabel: String,
    rightLabel: String,
    isLeftSelected: Boolean,
    onSelectLeft: () -> Unit,
    onSelectRight: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
            Surface(
                onClick = onSelectLeft,
                shape = RoundedCornerShape(6.dp),
                color = if (isLeftSelected) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent,
            ) {
                Text(
                    text = leftLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLeftSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Surface(
                onClick = onSelectRight,
                shape = RoundedCornerShape(6.dp),
                color = if (!isLeftSelected) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent,
            ) {
                Text(
                    text = rightLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!isLeftSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun DeadlinesCard(
    assessments: List<StudyAssessment>,
    onViewAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalStudySemanticColors.current
    StudyCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Deadlines & Assessments",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "View all",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onViewAll() }
                        .padding(4.dp)
                        .testTag("view_all_assessments_link"),
                )
            }

            assessments.take(3).forEachIndexed { idx, item ->
                val (bg, fg) = when (item.badgeTone) {
                    "error" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                    "warning" -> semantic.warningContainer to semantic.onWarningContainer
                    "success" -> semantic.successContainer to semantic.onSuccessContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = item.scheduleLabel,
                            style = MonoSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(shape = CircleShape, color = bg) {
                        Text(
                            text = item.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = fg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                if (idx < minOf(2, assessments.lastIndex)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun ProjectsSummaryCard(
    projects: List<StudyProject>,
    onManage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StudyCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Current Projects",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Manage",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onManage() }
                        .padding(4.dp)
                        .testTag("manage_projects_link"),
                )
            }

            projects.take(3).forEachIndexed { idx, project ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = project.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${project.progressPercent}%",
                                style = MonoSmallStyle,
                                color = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = project.techStack,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
                                    .fillMaxWidth((project.progressPercent / 100f).coerceIn(0.02f, 1f))
                                    .clip(CircleShape)
                                    .background(if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentActivityCard(
    activities: List<ActivityLog>,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalStudySemanticColors.current
    StudyCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Recent Activity",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "History",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onHistory() }
                        .padding(4.dp)
                        .testTag("history_link"),
                )
            }

            activities.take(3).forEach { act ->
                val (icon, tint) = when (act.iconType) {
                    "timer" -> Icons.Outlined.Schedule to MaterialTheme.colorScheme.primary
                    "revision" -> Icons.Outlined.Replay to semantic.warning
                    else -> Icons.Outlined.CheckCircle to semantic.success
                }
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp),
                    )
                    Column {
                        Text(
                            text = act.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = act.timeLabel,
                            style = MonoSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
