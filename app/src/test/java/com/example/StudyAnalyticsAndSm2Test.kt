package com.example

import com.example.data.ActivityLog
import com.example.data.RoadmapChecklistItem
import com.example.data.RoadmapPhase
import com.example.data.Sm2Quality
import com.example.data.Sm2Scheduler
import com.example.data.StudyFlashcard
import com.example.ui.buildDailyStudyBuckets
import com.example.ui.buildPhaseTrendPoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyAnalyticsAndSm2Test {

    @Test
    fun sm2SchedulerSchedulesFourLevelsAccurately() {
        val now = 1_700_000_000_000L
        val card = StudyFlashcard(
            id = "c1",
            question = "What is LayerNorm?",
            answer = "Normalizes across features.",
            easeFactor = 2.5,
            intervalDays = 0L,
            repetitions = 0L,
            lapses = 0L,
        )

        val good1 = Sm2Scheduler.schedule(card, Sm2Quality.GOOD, now)
        assertEquals(1L, good1.intervalDays)
        assertEquals(1L, good1.repetitions)
        assertEquals("1d", good1.intervalLabel)

        val cardRep1 = card.copy(repetitions = good1.repetitions, intervalDays = good1.intervalDays, easeFactor = good1.easeFactor)
        val good2 = Sm2Scheduler.schedule(cardRep1, Sm2Quality.GOOD, now)
        assertEquals(6L, good2.intervalDays)
        assertEquals(2L, good2.repetitions)
        assertEquals("6d", good2.intervalLabel)

        val again = Sm2Scheduler.schedule(cardRep1, Sm2Quality.AGAIN, now)
        assertEquals(0L, again.intervalDays)
        assertEquals(0L, again.repetitions)
        assertEquals(1L, again.lapses)
        assertEquals("Today", again.intervalLabel)
        assertTrue(again.easeFactor < cardRep1.easeFactor)

        val easy = Sm2Scheduler.schedule(card, Sm2Quality.EASY, now)
        assertEquals(4L, easy.intervalDays)
        assertEquals("4d", easy.intervalLabel)
        assertTrue(easy.easeFactor > card.easeFactor)

        val hard = Sm2Scheduler.schedule(cardRep1, Sm2Quality.HARD, now)
        assertEquals(3L, hard.intervalDays)
        assertEquals("3d", hard.intervalLabel)
    }

    @Test
    fun buildDailyStudyBucketsAndPhaseTrendsAggregateCorrectly() {
        val activities = listOf(
            ActivityLog(id = "a1", description = "Today session", timeLabel = "Today · 8:00 PM", hoursLogged = 2.0),
            ActivityLog(id = "a2", description = "Yesterday session", timeLabel = "Yesterday", hoursLogged = 1.5),
        )
        val buckets = buildDailyStudyBuckets(
            activities = activities,
            focusedHoursTotal = 3.5,
            daysCount = 7,
        )
        assertEquals(7, buckets.size)
        assertEquals(2.0, buckets.last().hours, 0.01)
        assertEquals(1.5, buckets[buckets.size - 2].hours, 0.01)

        val phases = listOf(
            RoadmapPhase(id = "p1", phaseNumber = 1L, title = "Python", completedTopics = 0L, totalTopics = 2L),
            RoadmapPhase(id = "p2", phaseNumber = 2L, title = "Math", completedTopics = 0L, totalTopics = 2L),
        )
        val items = listOf(
            RoadmapChecklistItem(id = "i1", phaseNumber = 1L, title = "OOP", completed = true),
            RoadmapChecklistItem(id = "i2", phaseNumber = 1L, title = "NumPy", completed = false),
            RoadmapChecklistItem(id = "i3", phaseNumber = 2L, title = "LinAlg", completed = true),
            RoadmapChecklistItem(id = "i4", phaseNumber = 2L, title = "Calc", completed = true),
        )
        val trends = buildPhaseTrendPoints(phases, items)
        assertEquals(2, trends.size)
        assertEquals(50, trends[0].percent)
        assertEquals(100, trends[1].percent)
    }
}
