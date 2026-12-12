package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserStudyProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Aarav Kulkarni",
    val roleSubtitle: String = "3rd Yr CSE (AI/ML)",
    val currentDay: Long = 3L,
    val totalDays: Long = 121L,
    val focusedHoursTotal: Double = 11.5,
    val dailyTargetHours: Double = 4.0,
    val weeklyTargetHours: Double = 28.0,
    val streakDays: Long = 3L,
    val xpEarned: Long = 420L,
    val topicsCompleted: Long = 18L,
    val totalTopics: Long = 220L,
    val queuedForRevision: Long = 3L,
    val codingSolved: Long = 14L,
    val avgMockScore: Long = 86L,
    val quizzesTaken: Long = 2L,
    val seeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyTask(
    @DocumentId val id: String = "",
    val title: String = "",
    val durationMinutes: Long = 60L,
    val durationLabel: String = "60m",
    val tag: String = "Medium",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TimetableSlot(
    @DocumentId val id: String = "",
    val timeRange: String = "",
    val activity: String = "",
    val status: String = "Upcoming",
    val orderIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RoadmapPhase(
    @DocumentId val id: String = "",
    val phaseNumber: Long = 1L,
    val title: String = "",
    val completedTopics: Long = 0L,
    val totalTopics: Long = 20L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val progressPercent: Int
        get() = if (totalTopics <= 0L) 0 else ((completedTopics * 100L) / totalTopics).toInt().coerceIn(0, 100)
}

@Keep
@IgnoreExtraProperties
data class RoadmapChecklistItem(
    @DocumentId val id: String = "",
    val phaseNumber: Long = 1L,
    val title: String = "",
    val completed: Boolean = false,
    val orderIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyProject(
    @DocumentId val id: String = "",
    val title: String = "",
    val techStack: String = "",
    val progressPercent: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyAssessment(
    @DocumentId val id: String = "",
    val title: String = "",
    val scheduleLabel: String = "",
    val badgeLabel: String = "",
    val badgeTone: String = "secondary",
    val scorePercent: Long = 0L,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val description: String = "",
    val timeLabel: String = "",
    val iconType: String = "check",
    val hoursLogged: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val timeLabel: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyFlashcard(
    @DocumentId val id: String = "",
    val question: String = "",
    val answer: String = "",
    val codeSnippet: String = "",
    val topicTag: String = "",
    val phaseNumber: Long = 0L,
    val easeFactor: Double = 2.5,
    val intervalDays: Long = 0L,
    val repetitions: Long = 0L,
    val lapses: Long = 0L,
    val dueAtMillis: Long = 0L,
    val lastReviewedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class Sm2Quality(val label: String) {
    AGAIN("Again"),
    HARD("Hard"),
    GOOD("Good"),
    EASY("Easy"),
}

data class Sm2ReviewResult(
    val easeFactor: Double,
    val intervalDays: Long,
    val repetitions: Long,
    val lapses: Long,
    val dueAtMillis: Long,
    val intervalLabel: String,
)

object Sm2Scheduler {
    private const val DAY_MS = 86_400_000L

    fun schedule(
        card: StudyFlashcard,
        quality: Sm2Quality,
        nowMillis: Long = System.currentTimeMillis(),
    ): Sm2ReviewResult {
        val currentEf = card.easeFactor.coerceIn(1.3, 5.0)
        val reps = card.repetitions.coerceAtLeast(0L)
        val currentInterval = card.intervalDays.coerceAtLeast(0L)

        return when (quality) {
            Sm2Quality.AGAIN -> {
                val nextEf = (currentEf - 0.20).coerceIn(1.3, 5.0)
                Sm2ReviewResult(
                    easeFactor = nextEf,
                    intervalDays = 0L,
                    repetitions = 0L,
                    lapses = (card.lapses + 1L).coerceAtMost(1000L),
                    dueAtMillis = nowMillis,
                    intervalLabel = "Today",
                )
            }

            Sm2Quality.HARD -> {
                val nextEf = (currentEf - 0.14).coerceIn(1.3, 5.0)
                val nextInterval = when {
                    reps == 0L -> 1L
                    reps == 1L -> 3L
                    else -> maxOf(currentInterval + 1L, kotlin.math.round(currentInterval * 1.2).toLong())
                }.coerceIn(1L, 3650L)
                Sm2ReviewResult(
                    easeFactor = nextEf,
                    intervalDays = nextInterval,
                    repetitions = maxOf(1L, reps + 1L).coerceAtMost(1000L),
                    lapses = card.lapses,
                    dueAtMillis = nowMillis + nextInterval * DAY_MS,
                    intervalLabel = formatDays(nextInterval),
                )
            }

            Sm2Quality.GOOD -> {
                val nextInterval = when (reps) {
                    0L -> 1L
                    1L -> 6L
                    else -> maxOf(currentInterval + 1L, kotlin.math.round(currentInterval * currentEf).toLong())
                }.coerceIn(1L, 3650L)
                Sm2ReviewResult(
                    easeFactor = currentEf,
                    intervalDays = nextInterval,
                    repetitions = (reps + 1L).coerceAtMost(1000L),
                    lapses = card.lapses,
                    dueAtMillis = nowMillis + nextInterval * DAY_MS,
                    intervalLabel = formatDays(nextInterval),
                )
            }

            Sm2Quality.EASY -> {
                val nextEf = (currentEf + 0.15).coerceIn(1.3, 5.0)
                val nextInterval = when (reps) {
                    0L -> 4L
                    1L -> 10L
                    else -> maxOf(currentInterval + 2L, kotlin.math.round(currentInterval * currentEf * 1.3).toLong())
                }.coerceIn(1L, 3650L)
                Sm2ReviewResult(
                    easeFactor = nextEf,
                    intervalDays = nextInterval,
                    repetitions = (reps + 1L).coerceAtMost(1000L),
                    lapses = card.lapses,
                    dueAtMillis = nowMillis + nextInterval * DAY_MS,
                    intervalLabel = formatDays(nextInterval),
                )
            }
        }
    }

    private fun formatDays(days: Long): String {
        return when {
            days <= 0L -> "Today"
            days < 30L -> "${days}d"
            days < 365L -> "${(days / 30.0).let { if (it >= 10) it.toInt().toString() else String.format(java.util.Locale.US, "%.1f", it) }}mo"
            else -> "${String.format(java.util.Locale.US, "%.1f", days / 365.0)}y"
        }
    }
}
