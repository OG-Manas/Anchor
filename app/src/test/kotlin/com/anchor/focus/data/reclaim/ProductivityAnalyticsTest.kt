package com.anchor.focus.data.reclaim

import com.anchor.focus.data.local.CompletedFocusSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProductivityAnalyticsTest {

    @Test
    fun `empty session list returns zeroed today summary and empty breakdowns`() {
        val today = ProductivityAnalytics.summarizeToday(emptyList())
        assertEquals(0, today.plannedMinutes)
        assertEquals(0, today.completedMinutes)
        assertNull(today.completionRatePercent)
        assertEquals(0, today.sessionCount)
        assertEquals(0, today.interruptionCount)
        assertTrue(ProductivityAnalytics.summarizeSubjects(emptyList()).isEmpty())
    }

    @Test
    fun `today summary separates planned countdown rate from open-ended stopwatch sessions`() {
        val sessions = listOf(
            CompletedFocusSessionEntity(
                dateKey = "2026-12-15",
                startMillis = 1_000L,
                endMillis = 1_501_000L,
                plannedMinutes = 25,
                actualSeconds = 1_500, // 25m
                modeName = "STUDY",
                completed = true,
                timerStyle = "COUNTDOWN",
                subject = "Physics",
                interruptionCount = 1
            ),
            CompletedFocusSessionEntity(
                dateKey = "2026-12-15",
                startMillis = 2_000_000L,
                endMillis = 2_900_000L,
                plannedMinutes = 0,
                actualSeconds = 900, // 15m stopwatch
                modeName = "STUDY",
                completed = true,
                timerStyle = "STOPWATCH",
                subject = "Mathematics",
                interruptionCount = 2
            )
        )

        val summary = ProductivityAnalytics.summarizeToday(sessions)
        assertEquals(25, summary.plannedMinutes)
        assertEquals(40, summary.completedMinutes)
        assertEquals(100, summary.completionRatePercent)
        assertEquals(2, summary.sessionCount)
        assertEquals(2, summary.completedSessionCount)
        assertEquals(3, summary.interruptionCount)
    }

    @Test
    fun `stopwatch-only day returns null completion rate instead of misleading percentage`() {
        val sessions = listOf(
            CompletedFocusSessionEntity(
                dateKey = "2026-12-15",
                startMillis = 1_000L,
                endMillis = 1_201_000L,
                plannedMinutes = 0,
                actualSeconds = 1_200,
                modeName = "DEEP_FOCUS",
                completed = true,
                timerStyle = "STOPWATCH",
                subject = "Coding"
            )
        )
        val summary = ProductivityAnalytics.summarizeToday(sessions)
        assertEquals(0, summary.plannedMinutes)
        assertEquals(20, summary.completedMinutes)
        assertNull(summary.completionRatePercent)
    }

    @Test
    fun `weekly and subject analytics aggregate by subject and exclude out-of-window days`() {
        val today = LocalDate.of(2026, 12, 15)
        val sessions = listOf(
            CompletedFocusSessionEntity(
                dateKey = "2026-12-15",
                startMillis = 1_000L,
                endMillis = 3_601_000L,
                plannedMinutes = 60,
                actualSeconds = 3_600,
                modeName = "STUDY",
                completed = true,
                subject = "Physics"
            ),
            CompletedFocusSessionEntity(
                dateKey = "2026-12-14",
                startMillis = 1_000L,
                endMillis = 1_801_000L,
                plannedMinutes = 30,
                actualSeconds = 1_800,
                modeName = "STUDY",
                completed = true,
                subject = "Mathematics"
            ),
            CompletedFocusSessionEntity(
                dateKey = "2026-12-13",
                startMillis = 1_000L,
                endMillis = 601_000L,
                plannedMinutes = 15,
                actualSeconds = 600,
                modeName = "DEEP_FOCUS",
                completed = false,
                subject = ""
            ),
            CompletedFocusSessionEntity(
                dateKey = "2026-12-01", // outside 7-day window
                startMillis = 1_000L,
                endMillis = 7_201_000L,
                plannedMinutes = 120,
                actualSeconds = 7_200,
                modeName = "STUDY",
                completed = true,
                subject = "Chemistry"
            )
        )

        val weekly = ProductivityAnalytics.summarizeWeekly(sessions, today = today)
        assertEquals(6_000, weekly.totalFocusSeconds)
        assertEquals(105, weekly.totalPlannedMinutes)
        assertEquals(2, weekly.completedSessions)
        assertEquals(3, weekly.totalSessions)
        assertEquals(7, weekly.dailyFocusMinutes.size)
        assertEquals("2026-12-15" to 60, weekly.dailyFocusMinutes.last())

        assertEquals(3, weekly.subjectBreakdowns.size)
        assertEquals("Physics", weekly.subjectBreakdowns[0].subject)
        assertEquals(60, weekly.subjectBreakdowns[0].sharePercent)
        assertEquals("Mathematics", weekly.subjectBreakdowns[1].subject)
        assertEquals("General", weekly.subjectBreakdowns[2].subject)
    }
}
