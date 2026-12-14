package com.anchor.focus.data.reclaim

import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.data.local.InterventionLogEntity
import com.anchor.focus.data.local.InterventionTypes
import com.anchor.focus.data.local.UsageLogEntity
import com.anchor.focus.data.usage.AppUsageSummary
import kotlin.math.roundToInt

/**
 * Pure-Kotlin, deterministic estimator and calculator for Anchor's Reclaim metrics.
 * Strictly separates:
 * 1. Actual screen time (from Android UsageEvents)
 * 2. Estimated reclaimed time (nullable; only when an intervention or focus session has a defensible estimate)
 * 3. Daily screen-time goal & Reclaim goal progress
 */
object ReclaimCalculator {

    const val SEVEN_DAY_BASELINE_REQUIRED_DAYS = 7

    enum class ComparisonUnit(val label: String, val minutesPerUnit: Int, val singular: String, val plural: String) {
        READING("Reading", 20, "chapter of reading", "chapters of reading"),
        WALKING("Walking", 15, "short walk", "short walks"),
        FOCUS("Focus", 25, "focus block", "focus blocks")
    }

    data class DailyStats(
        val dateKey: String,
        val actualScreenTimeMillis: Long,
        val estimatedReclaimedSeconds: Int?,
        val nightScreenTimeMillis: Long,
        val interventionCount: Int,
        val leftCount: Int,
        val bePresentCount: Int = 0,
        val noScrollCount: Int = 0,
        val dailyScreenTimeGoalMinutes: Int = 120,
        val screenTimeGoalProgress: Float = 0f,
        val hasTrackedUsage: Boolean = actualScreenTimeMillis > 0L
    ) {
        val metScreenTimeGoal: Boolean?
            get() = if (!hasTrackedUsage || dailyScreenTimeGoalMinutes <= 0) {
                null
            } else {
                actualScreenTimeMillis <= dailyScreenTimeGoalMinutes * 60_000L
            }
    }

    data class ReclaimOverview(
        val actualScreenTimeMillis: Long,
        val estimatedReclaimedSeconds: Int?,
        val dailyReclaimGoalMinutes: Int,
        val reclaimGoalProgress: Float,
        val dailyScreenTimeGoalMinutes: Int,
        val screenTimeGoalProgress: Float,
        val screenTimeGoalRatio: Float,
        val isOverScreenTimeGoal: Boolean,
        val sevenDayAverageMillis: Long?,
        val changeVsAveragePercent: Int?,
        val baselineDaysCount: Int,
        val hasFullSevenDayBaseline: Boolean
    ) {
        // Backwards-compatible aliases
        val dailyGoalMinutes: Int get() = dailyReclaimGoalMinutes
        val goalProgress: Float get() = reclaimGoalProgress
    }

    data class AppUsageDistributionItem(
        val packageName: String,
        val appName: String,
        val foregroundMillis: Long,
        val foregroundMinutes: Int,
        val percentageOfTotal: Float,
        val sharePercent: Int,
        val openCount: Int,
        val openCountAvailable: Boolean
    )

    data class DailyInterventionCounts(
        val totalCount: Int,
        val bePresentCount: Int,
        val noScrollCount: Int,
        val leftCount: Int,
        val continuedCount: Int,
        val estimatedReclaimedSeconds: Int?
    )

    /**
     * Conservative saved-time estimate in seconds.
     * Never credits time when the user continued, and returns 0 for unknown/unestimable types.
     */
    fun conservativeSavedSeconds(interventionType: String, userLeft: Boolean): Int {
        return conservativeSavedSecondsNullable(interventionType, userLeft) ?: 0
    }

    /**
     * Returns null when the user continued or the intervention type has no defensible estimate.
     */
    fun conservativeSavedSecondsNullable(interventionType: String, userLeft: Boolean): Int? {
        if (!userLeft) return null
        return when (interventionType) {
            InterventionTypes.BE_PRESENT -> 5 * 60   // 5m conservative session avoidance
            InterventionTypes.NO_SCROLL -> 7 * 60    // 7m conservative short-form feed avoidance
            else -> null                             // Unknown: do not invent an estimate
        }
    }

    fun summarizeInterventions(interventions: List<InterventionLogEntity>): DailyInterventionCounts {
        if (interventions.isEmpty()) {
            return DailyInterventionCounts(
                totalCount = 0,
                bePresentCount = 0,
                noScrollCount = 0,
                leftCount = 0,
                continuedCount = 0,
                estimatedReclaimedSeconds = null
            )
        }
        var bePresent = 0
        var noScroll = 0
        var left = 0
        var estimatedSum = 0
        var hasEstimableSaved = false

        for (item in interventions) {
            when (item.interventionType) {
                InterventionTypes.BE_PRESENT -> bePresent++
                InterventionTypes.NO_SCROLL -> noScroll++
            }
            if (item.userLeft) {
                left++
                val saved = item.estimatedSavedSeconds
                if (saved != null && saved > 0) {
                    estimatedSum += saved
                    hasEstimableSaved = true
                }
            }
        }

        return DailyInterventionCounts(
            totalCount = interventions.size,
            bePresentCount = bePresent,
            noScrollCount = noScroll,
            leftCount = left,
            continuedCount = interventions.size - left,
            estimatedReclaimedSeconds = if (hasEstimableSaved) estimatedSum else null
        )
    }

    fun calculateEstimatedReclaimedSeconds(
        interventions: List<InterventionLogEntity>,
        focusSessions: List<CompletedFocusSessionEntity>
    ): Int? {
        val interventionEstimate = summarizeInterventions(interventions).estimatedReclaimedSeconds
        val focusEstimate = focusSessions
            .filter { it.estimatedReclaimedSeconds > 0 }
            .sumOf { it.estimatedReclaimedSeconds }
            .takeIf { it > 0 }

        return when {
            interventionEstimate == null && focusEstimate == null -> null
            else -> (interventionEstimate ?: 0) + (focusEstimate ?: 0)
        }
    }

    fun buildDailyStats(
        dateKey: String,
        usageLogs: List<UsageLogEntity>,
        interventions: List<InterventionLogEntity>,
        focusSessions: List<CompletedFocusSessionEntity>,
        dailyScreenTimeGoalMinutes: Int,
        liveOverrideActualMillis: Long? = null
    ): DailyStats {
        val loggedActualMillis = usageLogs.sumOf { it.foregroundMillis.coerceAtLeast(0L) }
        val actualMillis = liveOverrideActualMillis?.coerceAtLeast(0L) ?: loggedActualMillis
        val nightMillis = usageLogs.sumOf { it.nightForegroundMillis.coerceAtLeast(0L) }
        val summary = summarizeInterventions(interventions)
        val reclaimedSeconds = calculateEstimatedReclaimedSeconds(interventions, focusSessions)
        val safeGoalMinutes = dailyScreenTimeGoalMinutes.coerceAtLeast(1)
        val goalMillis = safeGoalMinutes * 60_000L
        val goalProgress = if (actualMillis > 0L) {
            (actualMillis.toFloat() / goalMillis.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        return DailyStats(
            dateKey = dateKey,
            actualScreenTimeMillis = actualMillis,
            estimatedReclaimedSeconds = reclaimedSeconds,
            nightScreenTimeMillis = nightMillis,
            interventionCount = summary.totalCount,
            leftCount = summary.leftCount,
            bePresentCount = summary.bePresentCount,
            noScrollCount = summary.noScrollCount,
            dailyScreenTimeGoalMinutes = safeGoalMinutes,
            screenTimeGoalProgress = goalProgress,
            hasTrackedUsage = actualMillis > 0L
        )
    }

    fun computeUsageDistribution(
        apps: List<AppUsageSummary>,
        totalTrackedMillis: Long
    ): List<AppUsageDistributionItem> {
        if (apps.isEmpty()) return emptyList()
        val sorted = apps.filter { it.foregroundMillis > 0L }
            .sortedByDescending { it.foregroundMillis }
        if (sorted.isEmpty()) return emptyList()

        val denominator = totalTrackedMillis.coerceAtLeast(sorted.sumOf { it.foregroundMillis })
        return sorted.map { app ->
            val pct = if (denominator > 0L) {
                ((app.foregroundMillis.toDouble() / denominator.toDouble()) * 100.0).toFloat()
                    .coerceIn(0f, 100f)
            } else {
                0f
            }
            AppUsageDistributionItem(
                packageName = app.packageName,
                appName = app.appName,
                foregroundMillis = app.foregroundMillis,
                foregroundMinutes = (app.foregroundMillis / 60_000L).toInt(),
                percentageOfTotal = pct,
                sharePercent = pct.roundToInt().coerceIn(0, 100),
                openCount = app.openCount.coerceAtLeast(0),
                openCountAvailable = app.openCountAvailable
            )
        }
    }

    fun computeOverview(
        todayActualMillis: Long,
        todayReclaimedSeconds: Int?,
        dailyGoalMinutes: Int,
        priorDaysActualMillis: List<Long>,
        dailyScreenTimeGoalMinutes: Int = 120
    ): ReclaimOverview {
        val safeReclaimGoal = dailyGoalMinutes.coerceAtLeast(1)
        val safeScreenGoal = dailyScreenTimeGoalMinutes.coerceAtLeast(1)
        val sanitizedTodayMillis = todayActualMillis.coerceAtLeast(0L)

        val reclaimProgress = if (todayReclaimedSeconds != null && todayReclaimedSeconds > 0) {
            ((todayReclaimedSeconds / 60f) / safeReclaimGoal.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val goalMillis = safeScreenGoal * 60_000L
        val screenTimeRatio = if (sanitizedTodayMillis > 0L) {
            sanitizedTodayMillis.toFloat() / goalMillis.toFloat()
        } else {
            0f
        }

        val validPrior = priorDaysActualMillis.filter { it > 0L }
        val hasSevenDayBaseline = validPrior.size >= SEVEN_DAY_BASELINE_REQUIRED_DAYS
        val avg = if (hasSevenDayBaseline) {
            val recentSeven = validPrior.takeLast(SEVEN_DAY_BASELINE_REQUIRED_DAYS)
            recentSeven.sum() / recentSeven.size
        } else {
            null
        }
        val pct = if (avg != null && avg > 0L && sanitizedTodayMillis > 0L) {
            (((sanitizedTodayMillis - avg).toDouble() / avg.toDouble()) * 100.0).roundToInt()
        } else {
            null
        }

        return ReclaimOverview(
            actualScreenTimeMillis = sanitizedTodayMillis,
            estimatedReclaimedSeconds = todayReclaimedSeconds,
            dailyReclaimGoalMinutes = safeReclaimGoal,
            reclaimGoalProgress = reclaimProgress,
            dailyScreenTimeGoalMinutes = safeScreenGoal,
            screenTimeGoalProgress = screenTimeRatio.coerceIn(0f, 1f),
            screenTimeGoalRatio = screenTimeRatio,
            isOverScreenTimeGoal = sanitizedTodayMillis > goalMillis,
            sevenDayAverageMillis = avg,
            changeVsAveragePercent = pct,
            baselineDaysCount = validPrior.size.coerceAtMost(SEVEN_DAY_BASELINE_REQUIRED_DAYS),
            hasFullSevenDayBaseline = hasSevenDayBaseline
        )
    }

    fun formatComparison(reclaimedMinutes: Int, unit: ComparisonUnit): String {
        if (reclaimedMinutes < 5) {
            return "Every mindful pause returns time to your day."
        }
        val count = (reclaimedMinutes / unit.minutesPerUnit).coerceAtLeast(1)
        val phrase = if (count == 1) unit.singular else unit.plural
        val approxWord = when (count) {
            1 -> "one"
            2 -> "two"
            3 -> "three"
            else -> count.toString()
        }
        return "That's approximately $approxWord $phrase."
    }
}
