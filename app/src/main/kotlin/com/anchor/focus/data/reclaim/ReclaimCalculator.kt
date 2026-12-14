package com.anchor.focus.data.reclaim

/**
 * Conservative, transparent estimator for Anchor's Reclaim metrics.
 * Strictly separates:
 * 1. Actual screen time (from Android UsageEvents)
 * 2. Estimated reclaimed time (only when user stepped back from an intervention)
 * 3. Daily goal progress
 */
object ReclaimCalculator {

    enum class ComparisonUnit(val label: String, val minutesPerUnit: Int, val singular: String, val plural: String) {
        READING("Reading", 20, "chapter of reading", "chapters of reading"),
        WALKING("Walking", 15, "short walk", "short walks"),
        FOCUS("Focus", 25, "focus block", "focus blocks")
    }

    data class DailyStats(
        val dateKey: String,
        val actualScreenTimeMillis: Long,
        val estimatedReclaimedSeconds: Int,
        val nightScreenTimeMillis: Long,
        val interventionCount: Int,
        val leftCount: Int
    )

    data class ReclaimOverview(
        val actualScreenTimeMillis: Long,
        val estimatedReclaimedSeconds: Int,
        val dailyGoalMinutes: Int,
        val goalProgress: Float,
        val sevenDayAverageMillis: Long?,
        val changeVsAveragePercent: Int?
    )

    /**
     * Conservative saved-time estimate in seconds.
     * Never credits time when the user continued, and returns 0 for unknown/unestimable types.
     */
    fun conservativeSavedSeconds(interventionType: String, userLeft: Boolean): Int {
        if (!userLeft) return 0
        return when (interventionType) {
            "BE_PRESENT" -> 5 * 60   // 5m conservative session avoidance
            "NO_SCROLL" -> 7 * 60    // 7m conservative short-form feed avoidance
            else -> 0                // Unknown or hard-limit: do not invent an estimate
        }
    }

    fun computeOverview(
        todayActualMillis: Long,
        todayReclaimedSeconds: Int,
        dailyGoalMinutes: Int,
        priorDaysActualMillis: List<Long>
    ): ReclaimOverview {
        val safeGoal = dailyGoalMinutes.coerceAtLeast(1)
        val reclaimedMins = todayReclaimedSeconds / 60f
        val progress = (reclaimedMins / safeGoal.toFloat()).coerceIn(0f, 1f)

        val validPrior = priorDaysActualMillis.filter { it > 0L }
        val avg = if (validPrior.size >= 2) validPrior.sum() / validPrior.size else null
        val pct = if (avg != null && avg > 0L && todayActualMillis > 0L) {
            (((todayActualMillis - avg).toDouble() / avg.toDouble()) * 100.0).toInt()
        } else {
            null
        }

        return ReclaimOverview(
            actualScreenTimeMillis = todayActualMillis,
            estimatedReclaimedSeconds = todayReclaimedSeconds,
            dailyGoalMinutes = safeGoal,
            goalProgress = progress,
            sevenDayAverageMillis = avg,
            changeVsAveragePercent = pct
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
