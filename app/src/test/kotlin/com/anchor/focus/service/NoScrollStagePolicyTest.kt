package com.anchor.focus.service

import org.junit.Assert.assertEquals
import org.junit.Test

class NoScrollStagePolicyTest {

    @Test
    fun `progresses through awareness, boundary, and gentle stop cleanly`() {
        val today = "2026-12-14"
        val now = 10_000_000L

        assertEquals(
            NoScrollStagePolicy.Stage.NONE,
            NoScrollStagePolicy.evaluateStage(10, 120, today, "", 0L, now, today)
        )
        assertEquals(
            NoScrollStagePolicy.Stage.AWARENESS,
            NoScrollStagePolicy.evaluateStage(10, 300, today, "", 0L, now, today)
        )
        // Once Stage 1 shown today, does not repeat before budget ends
        assertEquals(
            NoScrollStagePolicy.Stage.NONE,
            NoScrollStagePolicy.evaluateStage(10, 360, today, today, 0L, now, today)
        )
        // Budget reached -> Boundary
        assertEquals(
            NoScrollStagePolicy.Stage.BOUNDARY,
            NoScrollStagePolicy.evaluateStage(10, 600, today, today, 0L, now, today)
        )
        // Active temp unlock -> NONE
        assertEquals(
            NoScrollStagePolicy.Stage.NONE,
            NoScrollStagePolicy.evaluateStage(10, 600, today, today, now + 60_000L, now, today)
        )
        // Temp unlock expired same day -> Gentle Stop
        assertEquals(
            NoScrollStagePolicy.Stage.GENTLE_STOP,
            NoScrollStagePolicy.evaluateStage(10, 600, today, today, now - 1_000L, now, today)
        )
        // 0m budget -> Gentle Stop immediately
        assertEquals(
            NoScrollStagePolicy.Stage.GENTLE_STOP,
            NoScrollStagePolicy.evaluateStage(0, 0, today, "", 0L, now, today)
        )
    }

    @Test
    fun `previous day temp unlock does not skip Boundary on a new day`() {
        val yesterday = "2026-12-13"
        val today = "2026-12-14"
        val yesterdayUnlockUntil = 1_000_000L
        val nowToday = 90_000_000L

        // Even though yesterday's tempUnlockUntilMillis > 0, today's exhausted budget must show BOUNDARY first
        val stage = NoScrollStagePolicy.evaluateStage(
            dailyLimitMinutes = 10,
            usedSecondsToday = 600,
            todayDateKey = today,
            stage1ShownDateKey = today,
            tempUnlockUntilMillis = yesterdayUnlockUntil,
            nowMillis = nowToday,
            tempUnlockDateKey = yesterday
        )
        assertEquals(NoScrollStagePolicy.Stage.BOUNDARY, stage)
    }

    @Test
    fun `per-platform scroll blocking defaults enabled and honors disabledScrollPackages`() {
        val defaults = com.anchor.focus.data.preferences.AnchorSettings()
        assertEquals(true, defaults.isScrollPlatformEnabled(setOf("com.instagram.android")))
        assertEquals(true, defaults.isScrollPlatformEnabled(setOf("com.google.android.youtube")))
        assertEquals(true, defaults.isScrollPlatformEnabled(setOf("com.facebook.katana")))
        assertEquals(true, defaults.isScrollPlatformEnabled(setOf("com.snapchat.android")))

        val disabledReels = defaults.copy(disabledScrollPackages = setOf("com.instagram.android"))
        assertEquals(false, disabledReels.isScrollPlatformEnabled(setOf("com.instagram.android")))
        assertEquals(true, disabledReels.isScrollPlatformEnabled(setOf("com.google.android.youtube")))
    }
}
