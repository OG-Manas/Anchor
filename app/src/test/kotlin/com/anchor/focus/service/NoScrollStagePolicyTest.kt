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
            NoScrollStagePolicy.evaluateStage(10, 120, today, "", 0L, now)
        )
        assertEquals(
            NoScrollStagePolicy.Stage.AWARENESS,
            NoScrollStagePolicy.evaluateStage(10, 300, today, "", 0L, now)
        )
        // Once Stage 1 shown today, does not repeat before budget ends
        assertEquals(
            NoScrollStagePolicy.Stage.NONE,
            NoScrollStagePolicy.evaluateStage(10, 360, today, today, 0L, now)
        )
        // Budget reached -> Boundary
        assertEquals(
            NoScrollStagePolicy.Stage.BOUNDARY,
            NoScrollStagePolicy.evaluateStage(10, 600, today, today, 0L, now)
        )
        // Active temp unlock -> NONE
        assertEquals(
            NoScrollStagePolicy.Stage.NONE,
            NoScrollStagePolicy.evaluateStage(10, 600, today, today, now + 60_000L, now)
        )
        // Temp unlock expired -> Gentle Stop
        assertEquals(
            NoScrollStagePolicy.Stage.GENTLE_STOP,
            NoScrollStagePolicy.evaluateStage(10, 600, today, today, now - 1_000L, now)
        )
        // 0m budget -> Gentle Stop immediately
        assertEquals(
            NoScrollStagePolicy.Stage.GENTLE_STOP,
            NoScrollStagePolicy.evaluateStage(0, 0, today, "", 0L, now)
        )
    }
}
