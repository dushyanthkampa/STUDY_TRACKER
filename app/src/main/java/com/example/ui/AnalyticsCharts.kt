package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActivityLog
import com.example.data.RoadmapChecklistItem
import com.example.data.RoadmapPhase
import com.example.ui.theme.LocalStudySemanticColors
import com.example.ui.theme.MonoMediumStyle
import com.example.ui.theme.MonoSmallStyle
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnSeries
import com.patrykandpatrick.vico.compose.cartesian.data.lineSeries
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Insets
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class AnalyticsTimeframe(val label: String, val tag: String) {
    SEVEN_DAYS("7 Days", "analytics_filter_7d"),
    THIRTY_DAYS("30 Days", "analytics_filter_30d"),
    ALL_PHASES("All Phases", "analytics_filter_all"),
}

data class DailyStudyBucket(
    val label: String,
    val hours: Double,
)

data class PhaseTrendPoint(
    val shortLabel: String,
    val title: String,
    val percent: Int,
    val completedTopics: Int,
    val totalTopics: Int,
)

private fun startOfDayMillis(date: Date): Long {
    val cal = Calendar.getInstance().apply {
        time = date
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

fun buildDailyStudyBuckets(
    activities: List<ActivityLog>,
    focusedHoursTotal: Double,
    daysCount: Int,
): List<DailyStudyBucket> {
    val dayMs = 86_400_000L
    val todayStartMs = startOfDayMillis(Date())
    val dayTotals = DoubleArray(daysCount) { 0.0 }
    val daysAgoRegex = Regex("(\\d+)\\s+days?\\s+ago", RegexOption.IGNORE_CASE)

    activities.forEach { act ->
        val hrs = act.hoursLogged.coerceAtLeast(0.0)
        if (hrs <= 0.0) return@forEach

        val label = act.timeLabel.lowercase(Locale.US)
        val parsedDaysAgoFromLabel = when {
            label.contains("yesterday") -> 1
            daysAgoRegex.containsMatchIn(label) -> {
                daysAgoRegex.find(label)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
            label.contains("today") || label.contains("just now") -> 0
            else -> null
        }

        val timestampDayStart = act.createdAt?.toDate()?.let { startOfDayMillis(it) }
        val daysAgoFromTimestamp = timestampDayStart?.let {
            ((todayStartMs - it) / dayMs).toInt()
        }

        val daysAgo = when {
            daysAgoFromTimestamp != null && daysAgoFromTimestamp > 0 -> daysAgoFromTimestamp
            parsedDaysAgoFromLabel != null -> parsedDaysAgoFromLabel
            else -> 0
        }

        if (daysAgo in 0 until daysCount) {
            val bucketIndex = (daysCount - 1) - daysAgo
            dayTotals[bucketIndex] += hrs
        }
    }

    val loggedSum = dayTotals.sum()
    val remainder = (focusedHoursTotal - loggedSum).coerceAtLeast(0.0)
    if (remainder > 0.1) {
        val anchorDays = minOf(daysCount, 4)
        val weights = List(anchorDays) { idx -> (idx + 1).toDouble() }
        val weightSum = weights.sum().coerceAtLeast(1.0)
        for (i in 0 until anchorDays) {
            val targetIdx = (daysCount - anchorDays + i).coerceIn(0, daysCount - 1)
            dayTotals[targetIdx] += (remainder * (weights[i] / weightSum))
        }
    }

    val shortDayFormat = SimpleDateFormat("EEE", Locale.US)
    val monthDayFormat = SimpleDateFormat("M/d", Locale.US)
    val cal = Calendar.getInstance()

    return (0 until daysCount).map { idx ->
        val daysAgo = (daysCount - 1) - idx
        cal.timeInMillis = todayStartMs
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        val date = cal.time
        val label = if (daysCount <= 7) {
            shortDayFormat.format(date)
        } else {
            monthDayFormat.format(date)
        }
        val rounded = (dayTotals[idx] * 10.0).roundToInt() / 10.0
        DailyStudyBucket(label = label, hours = rounded)
    }
}

fun buildPhaseTrendPoints(
    phases: List<RoadmapPhase>,
    roadmapItems: List<RoadmapChecklistItem>,
): List<PhaseTrendPoint> {
    val itemsByPhase = roadmapItems.groupBy { it.phaseNumber }
    return phases.sortedBy { it.phaseNumber }.map { phase ->
        val items = itemsByPhase[phase.phaseNumber].orEmpty()
        val total = if (items.isNotEmpty()) items.size else phase.totalTopics.toInt().coerceAtLeast(1)
        val completed = if (items.isNotEmpty()) items.count { it.completed } else phase.completedTopics.toInt()
        val pct = ((completed * 100) / total.coerceAtLeast(1)).coerceIn(0, 100)
        PhaseTrendPoint(
            shortLabel = "P${phase.phaseNumber}",
            title = phase.title,
            percent = pct,
            completedTopics = completed,
            totalTopics = total,
        )
    }
}

@Composable
fun AnalyticsKpiStrip(
    data: StudyDashboardData,
    phasePoints: List<PhaseTrendPoint>,
) {
    val semantic = LocalStudySemanticColors.current
    val nowMillis = remember(data.flashcards) { System.currentTimeMillis() }
    val weeklyTarget = data.profile.weeklyTargetHours.coerceAtLeast(1.0)
    val weeklyPct = ((data.profile.focusedHoursTotal / weeklyTarget) * 100.0).roundToInt().coerceIn(0, 200)
    val doneTopics = phasePoints.sumOf { it.completedTopics }
    val totalTopics = phasePoints.sumOf { it.totalTopics }.coerceAtLeast(1)
    val dueCards = data.flashcards.count { it.dueAtMillis <= nowMillis }
    val masteredCards = data.flashcards.count { it.repetitions >= 2L && it.intervalDays >= 6L }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnalyticsMetricTile(
                title = "Focused Hours",
                value = String.format(Locale.US, "%.1fh", data.profile.focusedHoursTotal),
                subtitle = String.format(Locale.US, "Target %.0fh/wk · %d XP", weeklyTarget, data.profile.xpEarned),
                icon = Icons.Outlined.Schedule,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            AnalyticsMetricTile(
                title = "Weekly Pace",
                value = "$weeklyPct%",
                subtitle = String.format(
                    Locale.US,
                    "%.1fh / %.0fh weekly goal",
                    data.profile.focusedHoursTotal,
                    weeklyTarget,
                ),
                icon = Icons.Outlined.TrendingUp,
                tint = semantic.warning,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnalyticsMetricTile(
                title = "Curriculum Topics",
                value = "$doneTopics/$totalTopics",
                subtitle = "${(doneTopics * 100) / totalTopics}% roadmap mastery",
                icon = Icons.Outlined.CheckCircle,
                tint = semantic.success,
                modifier = Modifier.weight(1f),
            )
            AnalyticsMetricTile(
                title = "Flashcard Deck",
                value = "$dueCards due",
                subtitle = "$masteredCards mastered · ${data.flashcards.size} cards",
                icon = Icons.Outlined.Style,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AnalyticsMetricTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MonoSmallStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AnalyticsTimeframeChips(
    selected: AnalyticsTimeframe,
    onSelect: (AnalyticsTimeframe) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnalyticsTimeframe.entries.forEach { timeframe ->
            val isSelected = timeframe == selected
            Surface(
                onClick = { onSelect(timeframe) },
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                },
                border = BorderStroke(
                    1.dp,
                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag(timeframe.tag),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = timeframe.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun StudyHoursColumnChartCard(
    buckets: List<DailyStudyBucket>,
    dailyTargetHours: Double,
    timeframe: AnalyticsTimeframe,
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val primaryColor = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val totalWindowHours = buckets.sumOf { it.hours }
    val avgHours = if (buckets.isEmpty()) 0.0 else totalWindowHours / buckets.size
    val peakBucket = buckets.maxByOrNull { it.hours }
    val goalDays = buckets.count { it.hours >= dailyTargetHours }

    LaunchedEffect(buckets) {
        val values = if (buckets.isEmpty()) listOf(0.0) else buckets.map { it.hours }
        modelProducer.runTransaction {
            columnSeries {
                series(values)
            }
        }
    }

    val bottomFormatter = remember(buckets) {
        CartesianValueFormatter { _, value, _ ->
            val index = value.toInt()
            if (index in buckets.indices) buckets[index].label else ""
        }
    }
    val startFormatter = remember {
        CartesianValueFormatter { _, value, _ ->
            String.format(Locale.US, "%.1fh", value)
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_study_hours_chart"),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "Daily Study Hours (${timeframe.label})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = String.format(Locale.US, "Daily target: %.1fh · Tap bar to inspect", dailyTargetHours),
                            style = MaterialTheme.typography.bodySmall,
                            color = labelColor,
                        )
                    }
                }
                Text(
                    text = String.format(Locale.US, "%.1fh", totalWindowHours),
                    style = MonoMediumStyle,
                    color = primaryColor,
                )
            }

            ProvideVicoTheme(theme = rememberM3VicoTheme()) {
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberColumnCartesianLayer(
                            columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                                rememberLineComponent(
                                    fill = Fill(primaryColor),
                                    thickness = if (buckets.size > 14) 8.dp else 18.dp,
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                                )
                            )
                        ),
                        startAxis = VerticalAxis.rememberStart(
                            valueFormatter = startFormatter,
                        ),
                        bottomAxis = HorizontalAxis.rememberBottom(
                            valueFormatter = bottomFormatter,
                        ),
                        marker = rememberDefaultCartesianMarker(
                            label = rememberTextComponent(
                                style = TextStyle(color = MaterialTheme.colorScheme.onSurface),
                                padding = Insets(horizontal = 8.dp, vertical = 4.dp),
                                background = rememberShapeComponent(
                                    fill = Fill(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    shape = RoundedCornerShape(6.dp),
                                ),
                            )
                        ),
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniStatChip(
                    label = "Avg / Day",
                    value = String.format(Locale.US, "%.1fh", avgHours),
                    modifier = Modifier.weight(1f),
                )
                MiniStatChip(
                    label = "Peak Day",
                    value = peakBucket?.let { String.format(Locale.US, "%s · %.1fh", it.label, it.hours) } ?: "0.0h",
                    modifier = Modifier.weight(1f),
                )
                MiniStatChip(
                    label = "Target Met",
                    value = "$goalDays/${buckets.size}d",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun WeeklyProgressLineChartCard(
    buckets: List<DailyStudyBucket>,
    dailyTargetHours: Double,
    weeklyTargetHours: Double,
) {
    val semantic = LocalStudySemanticColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val targetColor = semantic.success
    val modelProducer = remember { CartesianChartModelProducer() }

    val windowBuckets = remember(buckets) {
        if (buckets.size <= 7) buckets else buckets.takeLast(7)
    }

    val actualCumulative = remember(windowBuckets) {
        var running = 0.0
        windowBuckets.map { bucket ->
            running += bucket.hours
            (running * 10.0).roundToInt() / 10.0
        }
    }
    val targetCumulative = remember(windowBuckets, dailyTargetHours) {
        windowBuckets.indices.map { idx ->
            val v = dailyTargetHours * (idx + 1)
            (v * 10.0).roundToInt() / 10.0
        }
    }

    LaunchedEffect(actualCumulative, targetCumulative) {
        val actual = if (actualCumulative.isEmpty()) listOf(0.0) else actualCumulative
        val target = if (targetCumulative.isEmpty()) listOf(dailyTargetHours) else targetCumulative
        modelProducer.runTransaction {
            lineSeries {
                series(actual)
                series(target)
            }
        }
    }

    val bottomFormatter = remember(windowBuckets) {
        CartesianValueFormatter { _, value, _ ->
            val idx = value.toInt()
            if (idx in windowBuckets.indices) windowBuckets[idx].label else ""
        }
    }
    val startFormatter = remember {
        CartesianValueFormatter { _, value, _ ->
            String.format(Locale.US, "%.0fh", value)
        }
    }

    val latestActual = actualCumulative.lastOrNull() ?: 0.0
    val pacePct = ((latestActual / weeklyTargetHours.coerceAtLeast(1.0)) * 100.0).roundToInt().coerceIn(0, 200)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_weekly_progress_chart"),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoGraph,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "Weekly Cumulative Progress",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1fh cumulative vs %.0fh weekly target",
                                latestActual,
                                weeklyTargetHours,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StatusPill(status = "$pacePct% Goal")
            }

            ProvideVicoTheme(theme = rememberM3VicoTheme()) {
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberLineCartesianLayer(
                            lineProvider = LineCartesianLayer.LineProvider.series(
                                LineCartesianLayer.rememberLine(
                                    fill = LineCartesianLayer.LineFill.single(Fill(primaryColor)),
                                ),
                                LineCartesianLayer.rememberLine(
                                    fill = LineCartesianLayer.LineFill.single(Fill(targetColor)),
                                ),
                            )
                        ),
                        startAxis = VerticalAxis.rememberStart(
                            valueFormatter = startFormatter,
                        ),
                        bottomAxis = HorizontalAxis.rememberBottom(
                            valueFormatter = bottomFormatter,
                        ),
                        marker = rememberDefaultCartesianMarker(
                            label = rememberTextComponent(
                                style = TextStyle(color = MaterialTheme.colorScheme.onSurface),
                                padding = Insets(horizontal = 8.dp, vertical = 4.dp),
                                background = rememberShapeComponent(
                                    fill = Fill(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    shape = RoundedCornerShape(6.dp),
                                ),
                            )
                        ),
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChartLegendItem(color = primaryColor, label = "Actual Cumulative (h)")
                ChartLegendItem(color = targetColor, label = "Target Pace (${dailyTargetHours.toInt()}h/day)")
            }
        }
    }
}

@Composable
fun CompletionTrendsChartCard(
    phasePoints: List<PhaseTrendPoint>,
    data: StudyDashboardData,
) {
    val semantic = LocalStudySemanticColors.current
    val barColor = semantic.success
    val modelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(phasePoints) {
        val values = if (phasePoints.isEmpty()) listOf(0) else phasePoints.map { it.percent }
        modelProducer.runTransaction {
            columnSeries {
                series(values)
            }
        }
    }

    val bottomFormatter = remember(phasePoints) {
        CartesianValueFormatter { _, value, _ ->
            val idx = value.toInt()
            if (idx in phasePoints.indices) phasePoints[idx].shortLabel else ""
        }
    }
    val startFormatter = remember {
        CartesianValueFormatter { _, value, _ ->
            "${value.toInt()}%"
        }
    }

    val tasksDone = data.tasks.count { it.completed }
    val tasksTotal = data.tasks.size.coerceAtLeast(1)
    val masteredCards = data.flashcards.count { it.repetitions >= 2L && it.intervalDays >= 6L }
    val activePhases = phasePoints.count { it.completedTopics > 0 }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_completion_trends_chart"),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TrendingUp,
                        contentDescription = null,
                        tint = barColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "10-Phase Completion Trends",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$activePhases of ${phasePoints.size} AI/ML phases active · Tap phase bar for %",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = "${data.profile.avgMockScore}% avg",
                    style = MonoMediumStyle,
                    color = barColor,
                )
            }

            ProvideVicoTheme(theme = rememberM3VicoTheme()) {
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberColumnCartesianLayer(
                            columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                                rememberLineComponent(
                                    fill = Fill(barColor),
                                    thickness = 16.dp,
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                                )
                            )
                        ),
                        startAxis = VerticalAxis.rememberStart(
                            valueFormatter = startFormatter,
                        ),
                        bottomAxis = HorizontalAxis.rememberBottom(
                            valueFormatter = bottomFormatter,
                        ),
                        marker = rememberDefaultCartesianMarker(
                            label = rememberTextComponent(
                                style = TextStyle(color = MaterialTheme.colorScheme.onSurface),
                                padding = Insets(horizontal = 8.dp, vertical = 4.dp),
                                background = rememberShapeComponent(
                                    fill = Fill(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    shape = RoundedCornerShape(6.dp),
                                ),
                            )
                        ),
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniStatChip(
                    label = "Tasks Done",
                    value = "$tasksDone/$tasksTotal",
                    modifier = Modifier.weight(1f),
                )
                MiniStatChip(
                    label = "Mock Score",
                    value = "${data.profile.avgMockScore}%",
                    modifier = Modifier.weight(1f),
                )
                MiniStatChip(
                    label = "Cards Mastered",
                    value = "$masteredCards/${data.flashcards.size}",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MiniStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MonoMediumStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChartLegendItem(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
