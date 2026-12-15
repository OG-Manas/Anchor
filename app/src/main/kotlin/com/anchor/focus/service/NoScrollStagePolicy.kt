package com.anchor.focus.service

/**
 * Pure-Kotlin 3-stage progressive NoScroll intervention policy (Section 4 of Blueprint).
 */
object NoScrollStagePolicy {

    enum class Stage(
        val headline: String,
        val message: String,
        val allowTempUnlock: Boolean
    ) {
        NONE("", "", false),
        AWARENESS(
            headline = "Heads up",
            message = "Your short-form time is adding up.",
            allowTempUnlock = true
        ),
        BOUNDARY(
            headline = "Budget reached",
            message = "You've reached your planned scrolling time.",
            allowTempUnlock = true
        ),
        GENTLE_STOP(
            headline = "Gentle pause",
            message = "That's enough scrolling for now. Your time is waiting.",
            allowTempUnlock = false
        )
    }

    fun evaluateStage(
        dailyLimitMinutes: Int,
        usedSecondsToday: Int,
        todayDateKey: String,
        stage1ShownDateKey: String,
        tempUnlockUntilMillis: Long,
        nowMillis: Long,
        tempUnlockDateKey: String = todayDateKey
    ): Stage {
        val hasUnlockToday = tempUnlockDateKey == todayDateKey && tempUnlockUntilMillis > 0L
        if (hasUnlockToday && nowMillis < tempUnlockUntilMillis) {
            return Stage.NONE
        }
        if (dailyLimitMinutes <= 0) {
            return Stage.GENTLE_STOP
        }
        val limitSeconds = dailyLimitMinutes * 60
        if (usedSecondsToday >= limitSeconds) {
            // Only escalate to Stage 3 if a temporary unlock was actually used today
            return if (hasUnlockToday) Stage.GENTLE_STOP else Stage.BOUNDARY
        }
        if (usedSecondsToday >= limitSeconds / 2 && stage1ShownDateKey != todayDateKey) {
            return Stage.AWARENESS
        }
        return Stage.NONE
    }
}
