package com.anchor.focus.service

import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.data.local.FocusSessionEntity
import com.anchor.focus.data.local.ScheduleBlockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class ScheduleEngineTest {

    @Test
    fun `same-day study block activates within window and respects skippedDateKey exception`() {
        val study = FocusSessionEntity(
            id = 1L,
            name = "Morning Study",
            startHour = 9,
            startMinute = 0,
            endHour = 11,
            endMinute = 0,
            daysMask = ScheduleEngine.WEEKDAYS_MASK,
            isEnabled = true,
            blockType = ScheduleBlockType.STUDY.name
        )

        // Tuesday Dec 15, 2026 at 10:00 UTC
        val tuesday10am = ZonedDateTime.of(2026, 12, 15, 10, 0, 0, 0, ZoneOffset.UTC)
        assertTrue(ScheduleEngine.isActiveAt(study, tuesday10am))

        // Outside window (11:00 is exclusive)
        val tuesday11am = ZonedDateTime.of(2026, 12, 15, 11, 0, 0, 0, ZoneOffset.UTC)
        assertFalse(ScheduleEngine.isActiveAt(study, tuesday11am))

        // Saturday Dec 12, 2026 at 10:00 UTC -> weekday mask should be inactive
        val saturday10am = ZonedDateTime.of(2026, 12, 12, 10, 0, 0, 0, ZoneOffset.UTC)
        assertFalse(ScheduleEngine.isActiveAt(study, saturday10am))

        // Skipped today exception
        val skipped = study.copy(skippedDateKey = "2026-12-15")
        assertFalse(ScheduleEngine.isActiveAt(skipped, tuesday10am))
    }

    @Test
    fun `overnight bedtime block stays active across midnight and respects yesterday skip`() {
        val bedtime = FocusSessionEntity(
            id = 2L,
            name = "Bedtime",
            startHour = 22,
            startMinute = 30,
            endHour = 6,
            endMinute = 30,
            daysMask = ScheduleEngine.ALL_DAYS_MASK,
            isEnabled = true,
            blockType = ScheduleBlockType.BEDTIME.name
        )

        // 23:15 Dec 14 -> active (occurrence Dec 14)
        val night = ZonedDateTime.of(2026, 12, 14, 23, 15, 0, 0, ZoneOffset.UTC)
        assertTrue(ScheduleEngine.isActiveAt(bedtime, night))

        // 05:00 Dec 15 -> still active (occurrence Dec 14)
        val earlyMorning = ZonedDateTime.of(2026, 12, 15, 5, 0, 0, 0, ZoneOffset.UTC)
        assertTrue(ScheduleEngine.isActiveAt(bedtime, earlyMorning))

        // 07:00 Dec 15 -> ended
        val morning = ZonedDateTime.of(2026, 12, 15, 7, 0, 0, 0, ZoneOffset.UTC)
        assertFalse(ScheduleEngine.isActiveAt(bedtime, morning))

        // Skipping Dec 14 disables post-midnight portion at 05:00 Dec 15 too
        val skippedDec14 = bedtime.copy(skippedDateKey = "2026-12-14")
        assertFalse(ScheduleEngine.isActiveAt(skippedDec14, earlyMorning))
    }

    @Test
    fun `reconciles past blocks into completed, missed, and skipped without marking future blocks`() {
        val study = FocusSessionEntity(
            id = 3L,
            name = "Afternoon Study",
            startHour = 14,
            startMinute = 0,
            endHour = 16,
            endMinute = 0,
            daysMask = ScheduleEngine.ALL_DAYS_MASK,
            isEnabled = true,
            blockType = ScheduleBlockType.STUDY.name,
            skippedDateKey = "2026-12-14"
        )

        val now = ZonedDateTime.of(2026, 12, 15, 18, 0, 0, 0, ZoneOffset.UTC)

        // Completed focus session overlapping Dec 15 14:00-16:00
        val dec15FocusStart = ZonedDateTime.of(2026, 12, 15, 14, 15, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val dec15FocusEnd = ZonedDateTime.of(2026, 12, 15, 15, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val completedSessions = listOf(
            CompletedFocusSessionEntity(
                dateKey = "2026-12-15",
                startMillis = dec15FocusStart,
                endMillis = dec15FocusEnd,
                plannedMinutes = 45,
                actualSeconds = 2700,
                modeName = "STUDY",
                completed = true
            )
        )

        val logs = ScheduleEngine.computeLogsToRecord(
            sessions = listOf(study),
            existingLogs = emptyList(),
            completedFocusSessions = completedSessions,
            now = now,
            lookbackDays = 2
        )

        val byDate = logs.associateBy { it.dateKey }
        assertEquals(ScheduleBlockStatus.MISSED, byDate["2026-12-13"]?.status)
        assertEquals(ScheduleBlockStatus.SKIPPED, byDate["2026-12-14"]?.status)
        assertEquals(ScheduleBlockStatus.COMPLETED, byDate["2026-12-15"]?.status)
    }
}
