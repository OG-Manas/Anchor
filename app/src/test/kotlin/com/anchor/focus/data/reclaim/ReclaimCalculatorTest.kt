package com.anchor.focus.data.reclaim

import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.data.local.InterventionLogEntity
import com.anchor.focus.data.local.InterventionTypes
import com.anchor.focus.data.local.UsageLogEntity
import com.anchor.focus.data.usage.AppUsageSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReclaimCalculatorTest {

    @Test
    fun `never credits saved time when user continues or type is unknown`() {
        assertNull(ReclaimCalculator.conservativeSavedSecondsNullable(InterventionTypes.BE_PRESENT, userLeft = false))
        assertNull(ReclaimCalculator.conservativeSavedSecondsNullable(InterventionTypes.NO_SCROLL, userLeft = false))
        assertNull(ReclaimCalculator.conservativeSavedSecondsNullable("UNKNOWN", userLeft = true))
        assertNull(ReclaimCalculator.conservativeSavedSecondsNullable("DAILY_LIMIT", userLeft = true))

        assertEquals(0, ReclaimCalculator.conservativeSavedSeconds(InterventionTypes.BE_PRESENT, userLeft = false))
        assertEquals(0, ReclaimCalculator.conservativeSavedSeconds(InterventionTypes.NO_SCROLL, userLeft = false))
        assertEquals(300, ReclaimCalculator.conservativeSavedSeconds(InterventionTypes.BE_PRESENT, userLeft = true))
        assertEquals(420, ReclaimCalculator.conservativeSavedSeconds(InterventionTypes.NO_SCROLL, userLeft = true))
    }

    @Test
    fun `seven day average requires full 7 days of baseline data and remains null on partial history`() {
        val sixPriorDays = ReclaimCalculator.computeOverview(
            todayActualMillis = 60 * 60_000L,
            todayReclaimedSeconds = 600,
            dailyGoalMinutes = 30,
            priorDaysActualMillis = List(6) { 50 * 60_000L },
            dailyScreenTimeGoalMinutes = 120
        )
        assertFalse(sixPriorDays.hasFullSevenDayBaseline)
        assertEquals(6, sixPriorDays.baselineDaysCount)
        assertNull(sixPriorDays.sevenDayAverageMillis)
        assertNull(sixPriorDays.changeVsAveragePercent)

        val sevenPriorDays = ReclaimCalculator.computeOverview(
            todayActualMillis = 45 * 60_000L,
            todayReclaimedSeconds = 900, // 15m of 30m reclaim goal = 0.5f
            dailyGoalMinutes = 30,
            priorDaysActualMillis = List(7) { 60 * 60_000L },
            dailyScreenTimeGoalMinutes = 120
        )
        assertTrue(sevenPriorDays.hasFullSevenDayBaseline)
        assertEquals(7, sevenPriorDays.baselineDaysCount)
        assertEquals(60 * 60_000L, sevenPriorDays.sevenDayAverageMillis)
        assertEquals(-25, sevenPriorDays.changeVsAveragePercent)
        assertEquals(0.5f, sevenPriorDays.reclaimGoalProgress, 0.001f)
        assertEquals(0.375f, sevenPriorDays.screenTimeGoalProgress, 0.001f)
        assertFalse(sevenPriorDays.isOverScreenTimeGoal)
    }

    @Test
    fun `daily screen time goal tracks 1h, 2h, custom goals and over-goal cleanly`() {
        val oneHourExceeded = ReclaimCalculator.computeOverview(
            todayActualMillis = 90 * 60_000L,
            todayReclaimedSeconds = null,
            dailyGoalMinutes = 30,
            priorDaysActualMillis = emptyList(),
            dailyScreenTimeGoalMinutes = 60
        )
        assertEquals(1.0f, oneHourExceeded.screenTimeGoalProgress, 0.001f)
        assertEquals(1.5f, oneHourExceeded.screenTimeGoalRatio, 0.001f)
        assertTrue(oneHourExceeded.isOverScreenTimeGoal)
        assertNull(oneHourExceeded.estimatedReclaimedSeconds)
        assertEquals(0f, oneHourExceeded.reclaimGoalProgress, 0.001f)
    }

    @Test
    fun `empty data produces zero screen time and null unavailable reclaimed estimate`() {
        val overview = ReclaimCalculator.computeOverview(
            todayActualMillis = 0L,
            todayReclaimedSeconds = null,
            dailyGoalMinutes = 30,
            priorDaysActualMillis = emptyList(),
            dailyScreenTimeGoalMinutes = 120
        )
        assertEquals(0L, overview.actualScreenTimeMillis)
        assertNull(overview.estimatedReclaimedSeconds)
        assertEquals(0f, overview.reclaimGoalProgress, 0.001f)
        assertEquals(0f, overview.screenTimeGoalProgress, 0.001f)
        assertFalse(overview.hasFullSevenDayBaseline)
        assertTrue(ReclaimCalculator.computeUsageDistribution(emptyList(), 0L).isEmpty())
    }

    @Test
    fun `summarizes intervention counts and excludes continued dismissals from saved estimate`() {
        val logs = listOf(
            InterventionLogEntity(1, "2026-12-14", 1000, "com.instagram.android", "Instagram", InterventionTypes.BE_PRESENT, userLeft = true, estimatedSavedSeconds = 300),
            InterventionLogEntity(2, "2026-12-14", 2000, "com.instagram.android", "Instagram", InterventionTypes.BE_PRESENT, userLeft = false, estimatedSavedSeconds = null),
            InterventionLogEntity(3, "2026-12-14", 3000, "com.google.android.youtube", "YouTube Shorts", InterventionTypes.NO_SCROLL, userLeft = true, estimatedSavedSeconds = 420)
        )
        val summary = ReclaimCalculator.summarizeInterventions(logs)
        assertEquals(3, summary.totalCount)
        assertEquals(2, summary.bePresentCount)
        assertEquals(1, summary.noScrollCount)
        assertEquals(2, summary.leftCount)
        assertEquals(1, summary.continuedCount)
        assertEquals(720, summary.estimatedReclaimedSeconds)

        // All-dismissed interventions return null (unavailable), never 0 invented credit or mixed actual time
        val allContinued = listOf(
            InterventionLogEntity(4, "2026-12-14", 4000, "com.instagram.android", "Instagram", InterventionTypes.NO_SCROLL, userLeft = false, estimatedSavedSeconds = null)
        )
        val dismissedSummary = ReclaimCalculator.summarizeInterventions(allContinued)
        assertEquals(1, dismissedSummary.totalCount)
        assertEquals(0, dismissedSummary.leftCount)
        assertNull(dismissedSummary.estimatedReclaimedSeconds)
    }

    @Test
    fun `builds daily stats separating actual usage from reclaimed time and goal status`() {
        val usageLogs = listOf(
            UsageLogEntity(1, "2026-12-14", "com.instagram.android", 45 * 60_000L, openCount = 6, blockedCount = 1, nightForegroundMillis = 10 * 60_000L),
            UsageLogEntity(2, "2026-12-14", "com.google.android.youtube", 30 * 60_000L, openCount = 2, blockedCount = 0, nightForegroundMillis = 0L)
        )
        val interventions = listOf(
            InterventionLogEntity(1, "2026-12-14", 1000L, "com.instagram.android", "Instagram", InterventionTypes.NO_SCROLL, userLeft = true, estimatedSavedSeconds = 420)
        )
        val focusSessions = listOf(
            CompletedFocusSessionEntity(1, "2026-12-14", 5000L, 605_000L, plannedMinutes = 10, actualSeconds = 600, modeName = "DEEP_FOCUS", completed = true, estimatedReclaimedSeconds = 600)
        )

        val stats = ReclaimCalculator.buildDailyStats(
            dateKey = "2026-12-14",
            usageLogs = usageLogs,
            interventions = interventions,
            focusSessions = focusSessions,
            dailyScreenTimeGoalMinutes = 120
        )

        assertEquals(75 * 60_000L, stats.actualScreenTimeMillis)
        assertEquals(10 * 60_000L, stats.nightScreenTimeMillis)
        assertEquals(1020, stats.estimatedReclaimedSeconds) // 420s + 600s; never adds actual 75m screen time
        assertEquals(1, stats.interventionCount)
        assertEquals(1, stats.leftCount)
        assertEquals(0.625f, stats.screenTimeGoalProgress, 0.001f)
        assertEquals(true, stats.metScreenTimeGoal)
    }

    @Test
    fun `computes app usage distribution sorted by duration with honest percentages`() {
        val apps = listOf(
            AppUsageSummary("com.b", "Beta", 15, 15 * 60_000L, openCount = 3, openCountAvailable = true),
            AppUsageSummary("com.a", "Alpha", 45, 45 * 60_000L, openCount = 0, openCountAvailable = false)
        )

        val dist = ReclaimCalculator.computeUsageDistribution(apps, totalTrackedMillis = 60 * 60_000L)
        assertEquals(2, dist.size)
        assertEquals("com.a", dist[0].packageName)
        assertEquals(75, dist[0].sharePercent)
        assertFalse(dist[0].openCountAvailable)
        assertEquals("com.b", dist[1].packageName)
        assertEquals(25, dist[1].sharePercent)
        assertTrue(dist[1].openCountAvailable)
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
