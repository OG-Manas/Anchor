package com.anchor.focus.service

import com.anchor.focus.data.preferences.ActiveFocusState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class FocusModeTest {

    @Test
    fun `computes remaining and elapsed seconds using monotonic clock and reboot fallback`() {
        val startWall = 1_000_000L
        val startElapsed = 500_000L
        val state = ActiveFocusState(
            mode = FocusMode.DEEP_FOCUS,
            plannedMinutes = 25,
            startedAtMillis = startWall,
            endAtMillis = startWall + 25 * 60_000L,
            startedElapsedMillis = startElapsed,
            endElapsedMillis = startElapsed + 25 * 60_000L
        )
        // Wall clock jumped +1h forward, but monotonic elapsed clock only moved +10m
        val skewedWall = startWall + 60 * 60_000L
        val midElapsed = startElapsed + 10 * 60_000L
        assertEquals(15 * 60, FocusEngineHelper.remainingSeconds(state, skewedWall, midElapsed))
        assertEquals(10 * 60, FocusEngineHelper.elapsedSeconds(state, skewedWall, midElapsed))

        // Across reboot: elapsedRealtime resets below startedElapsedMillis -> falls back to wall clock
        val rebootElapsed = 12_000L
        val midWall = startWall + 10 * 60_000L
        assertEquals(15 * 60, FocusEngineHelper.remainingSeconds(state, midWall, rebootElapsed))

        assertEquals(0, FocusEngineHelper.conservativeFocusReclaimSeconds(1500, completed = false))
        assertEquals(0, FocusEngineHelper.conservativeFocusReclaimSeconds(180, completed = true))
        assertEquals(1500, FocusEngineHelper.conservativeFocusReclaimSeconds(1500, completed = true))
        assertFalse(FocusMode.REST.restrictsApps)
    }

    @Test
    fun `splits midnight-crossing focus session proportionally across calendar days`() {
        val dec14 = LocalDate.of(2026, 12, 14)
        val midnightUtc = dec14.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val startMillis = midnightUtc - 15 * 60_000L // 23:45 Dec 14
        val endMillis = midnightUtc + 10 * 60_000L   // 00:10 Dec 15

        val slices = FocusEngineHelper.splitSessionAcrossDays(
            startMillis = startMillis,
            endMillis = endMillis,
            totalActualSeconds = 25 * 60,
            completed = true,
            zoneId = ZoneOffset.UTC
        )

        assertEquals(2, slices.size)
        assertEquals("2026-12-14", slices[0].dateKey)
        assertEquals(15 * 60, slices[0].actualSeconds)
        assertEquals(15 * 60, slices[0].estimatedReclaimedSeconds)

        assertEquals("2026-12-15", slices[1].dateKey)
        assertEquals(10 * 60, slices[1].actualSeconds)
        assertEquals(10 * 60, slices[1].estimatedReclaimedSeconds)
    }

    @Test
    fun `stopwatch tracks monotonic elapsed time across pause and resume`() {
        val pausedState = ActiveFocusState(
            mode = FocusMode.STUDY,
            timerStyle = FocusTimerStyle.STOPWATCH,
            subject = "Physics",
            taskName = "Optics",
            plannedMinutes = 0,
            startedAtMillis = 10_000L,
            endAtMillis = 0L,
            startedElapsedMillis = 5_000L,
            endElapsedMillis = 0L,
            isPaused = true,
            accumulatedPausedSeconds = 300,
            interruptionCount = 1
        )
        assertEquals(300, FocusEngineHelper.elapsedSeconds(pausedState, 999_000L, 999_000L))
        assertEquals(300, FocusEngineHelper.displaySeconds(pausedState, 999_000L, 999_000L))
        assertEquals(0, FocusEngineHelper.remainingSeconds(pausedState, 999_000L, 999_000L))

        // Resumed for 120s more (wall clock skewed, monotonic clock moves +120s)
        val resumedState = pausedState.copy(
            isPaused = false,
            startedAtMillis = 200_000L,
            startedElapsedMillis = 100_000L
        )
        val elapsed = FocusEngineHelper.elapsedSeconds(
            state = resumedState,
            nowMillis = 5_000_000L,
            nowElapsedMillis = 220_000L
        )
        assertEquals(420, elapsed)
        assertEquals(420, FocusEngineHelper.displaySeconds(resumedState, 5_000_000L, 220_000L))
        assertEquals(420, FocusEngineHelper.conservativeFocusReclaimSeconds(elapsed, completed = true))
    }
}
