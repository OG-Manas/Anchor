package com.anchor.focus.data.reclaim

import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.data.local.InterventionLogEntity
import com.anchor.focus.data.local.InterventionTypes
import com.anchor.focus.data.local.ScheduleBlockLogEntity
import com.anchor.focus.data.local.ScheduleBlockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GamificationEngineTest {

    @Test
    fun `empty history starts at level 1 Seedling with zero streaks and locked badges`() {
        val snap = GamificationEngine.computeSnapshot(
            focusSessions = emptyList(),
            interventions = emptyList(),
            scheduleBlockLogs = emptyList(),
            today = LocalDate.of(2026, 12, 15)
        )
        assertEquals(0, snap.totalXp)
        assertEquals(0, snap.totalCoins)
        assertEquals(1, snap.level.level)
        assertEquals("Seedling", snap.level.title)
        assertEquals(0, snap.dailyStreakDays)
        assertEquals(0, snap.weeklyConsistencyWeeks)
        assertEquals(0, snap.unlockedBadgeCount)
        assertEquals(3, snap.challenges.size)
    }

    @Test
    fun `enforces daily XP cap and rewards completed challenges and badges`() {
        val today = LocalDate.of(2026, 12, 15)
        val todayKey = today.toString()
        val sessions = listOf(
            CompletedFocusSessionEntity(
                dateKey = todayKey,
                startMillis = 1_000L,
                endMillis = 3_601_000L,
                plannedMinutes = 60,
                actualSeconds = 3_600, // 60 XP + 10 coins
                modeName = "STUDY",
                completed = true,
                subject = "Physics"
            ),
            CompletedFocusSessionEntity(
                dateKey = todayKey,
                startMillis = 4_000_000L,
                endMillis = 11_200_000L,
                plannedMinutes = 120,
                actualSeconds = 7_200, // 120 XP + 10 coins
                modeName = "DEEP_FOCUS",
                completed = true,
                subject = "Mathematics"
            ),
            CompletedFocusSessionEntity(
                dateKey = todayKey,
                startMillis = 12_000_000L,
                endMillis = 19_200_000L,
                plannedMinutes = 120,
                actualSeconds = 7_200, // another 120 XP -> exceeds 300 daily cap with challenges
                modeName = "STUDY",
                completed = true,
                subject = "Chemistry"
            )
        )

        val snap = GamificationEngine.computeSnapshot(
            focusSessions = sessions,
            interventions = emptyList(),
            scheduleBlockLogs = emptyList(),
            today = today
        )

        assertEquals(GamificationEngine.DAILY_XP_CAP, snap.todayXp)
        assertTrue(snap.dailyXpCapReached)
        assertEquals(2, snap.level.level) // 300 XP >= 150 (Steady)
        assertEquals("Steady", snap.level.title)
        assertTrue(snap.badges.first { it.id == "first_session" }.unlocked)
        assertTrue(snap.badges.first { it.id == "deep_hour" }.unlocked)
        assertTrue(snap.badges.first { it.id == "subject_explorer" }.unlocked)
        assertFalse(snap.badges.first { it.id == "streak_3" }.unlocked)
    }

    @Test
    fun `non-punitive daily and weekly streaks survive before today completes and ignore rest days`() {
        val today = LocalDate.of(2026, 12, 16) // Wednesday
        // Active Mon Dec 14, Tue Dec 15 (not yet Wed Dec 16), plus 3 days last week (Mon, Wed, Fri)
        val dates = listOf(
            "2026-12-07", "2026-12-09", "2026-12-11",
            "2026-12-14", "2026-12-15"
        )
        val sessions = dates.map { d ->
            CompletedFocusSessionEntity(
                dateKey = d,
                startMillis = 1_000L,
                endMillis = 901_000L,
                plannedMinutes = 15,
                actualSeconds = 900,
                modeName = "STUDY",
                completed = true
            )
        }
        val blocks = listOf(
            ScheduleBlockLogEntity(
                scheduleId = 1L,
                dateKey = "2026-12-13", // Sunday Dec 13 -> extends daily streak to 3 days (13, 14, 15)
                scheduleName = "Review",
                blockType = "STUDY",
                plannedStartMinuteOfDay = 600,
                plannedEndMinuteOfDay = 660,
                status = ScheduleBlockStatus.COMPLETED,
                recordedAtMillis = 10_000L
            )
        )
        val interventions = (1..10).map { idx ->
            InterventionLogEntity(
                dateKey = "2026-12-15",
                timestampMillis = idx * 1_000L,
                packageName = "com.instagram.android",
                appName = "Instagram",
                interventionType = InterventionTypes.BE_PRESENT,
                userLeft = true,
                estimatedSavedSeconds = 120
            )
        }

        val snap = GamificationEngine.computeSnapshot(
            focusSessions = sessions,
            interventions = interventions,
            scheduleBlockLogs = blocks,
            today = today
        )

        assertEquals(3, snap.dailyStreakDays)
        assertEquals(1, snap.weeklyConsistencyWeeks) // Last week had 3 active days (Dec 7, 9, 11)
        assertTrue(snap.badges.first { it.id == "streak_3" }.unlocked)
        assertTrue(snap.badges.first { it.id == "mindful_10" }.unlocked)
    }

    @Test
    fun `prevents duplicate XP and coins when scheduled block is linked to a completed focus session`() {
        val today = LocalDate.of(2026, 12, 15)
        val todayKey = today.toString()
        val linkedSession = CompletedFocusSessionEntity(
            id = 42L,
            dateKey = todayKey,
            startMillis = 1_000L,
            endMillis = 1_501_000L,
            plannedMinutes = 25,
            actualSeconds = 1_500, // 25 XP + 10 coins
            modeName = "STUDY",
            completed = true,
            scheduleId = 7L,
            scheduleName = "Morning Study"
        )
        // Even if duplicate block logs existed for the same (scheduleId, dateKey), only one +10 XP adherence bonus applies
        val linkedBlocks = listOf(
            ScheduleBlockLogEntity(
                id = 1L,
                scheduleId = 7L,
                dateKey = todayKey,
                scheduleName = "Morning Study",
                blockType = "STUDY",
                plannedStartMinuteOfDay = 540,
                plannedEndMinuteOfDay = 600,
                status = ScheduleBlockStatus.COMPLETED,
                recordedAtMillis = 1_501_000L,
                completedFocusSessionId = 42L
            ),
            ScheduleBlockLogEntity(
                id = 2L,
                scheduleId = 7L,
                dateKey = todayKey,
                scheduleName = "Morning Study",
                blockType = "STUDY",
                plannedStartMinuteOfDay = 540,
                plannedEndMinuteOfDay = 600,
                status = ScheduleBlockStatus.COMPLETED,
                recordedAtMillis = 1_501_000L,
                completedFocusSessionId = 42L
            )
        )

        val snap = GamificationEngine.computeSnapshot(
            focusSessions = listOf(linkedSession),
            interventions = emptyList(),
            scheduleBlockLogs = linkedBlocks,
            today = today
        )

        // 25 XP (session) + 10 XP (single linked adherence bonus) = 35 XP, 10 coins (no extra block coins)
        assertEquals(35, snap.totalXp)
        assertEquals(10, snap.totalCoins)
        assertEquals(1, snap.dailyStreakDays)
    }
}
