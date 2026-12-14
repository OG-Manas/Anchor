package com.anchor.focus.data.reclaim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReclaimCalculatorTest {

    @Test
    fun `never credits saved time when user continues or type is unknown`() {
        assertEquals(0, ReclaimCalculator.conservativeSavedSeconds("BE_PRESENT", userLeft = false))
        assertEquals(0, ReclaimCalculator.conservativeSavedSeconds("NO_SCROLL", userLeft = false))
        assertEquals(0, ReclaimCalculator.conservativeSavedSeconds("UNKNOWN", userLeft = true))
        assertEquals(0, ReclaimCalculator.conservativeSavedSeconds("DAILY_LIMIT", userLeft = true))

        assertEquals(300, ReclaimCalculator.conservativeSavedSeconds("BE_PRESENT", userLeft = true))
        assertEquals(420, ReclaimCalculator.conservativeSavedSeconds("NO_SCROLL", userLeft = true))
    }

    @Test
    fun `seven day average is null until at least 2 prior days exist`() {
        val singleDay = ReclaimCalculator.computeOverview(
            todayActualMillis = 60 * 60_000L,
            todayReclaimedSeconds = 600,
            dailyGoalMinutes = 30,
            priorDaysActualMillis = listOf(50 * 60_000L)
        )
        assertNull(singleDay.sevenDayAverageMillis)
        assertNull(singleDay.changeVsAveragePercent)

        val multiDay = ReclaimCalculator.computeOverview(
            todayActualMillis = 45 * 60_000L,
            todayReclaimedSeconds = 900, // 15m of 30m goal = 0.5f
            dailyGoalMinutes = 30,
            priorDaysActualMillis = listOf(60 * 60_000L, 60 * 60_000L)
        )
        assertEquals(60 * 60_000L, multiDay.sevenDayAverageMillis)
        assertEquals(-25, multiDay.changeVsAveragePercent)
        assertEquals(0.5f, multiDay.goalProgress, 0.001f)
    }

    @Test
    fun `formats comparison unit conservatively`() {
        assertEquals(
            "Every mindful pause returns time to your day.",
            ReclaimCalculator.formatComparison(3, ReclaimCalculator.ComparisonUnit.READING)
        )
        assertEquals(
            "That's approximately one chapter of reading.",
            ReclaimCalculator.formatComparison(22, ReclaimCalculator.ComparisonUnit.READING)
        )
        assertEquals(
            "That's approximately two short walks.",
            ReclaimCalculator.formatComparison(35, ReclaimCalculator.ComparisonUnit.WALKING)
        )
    }
}
