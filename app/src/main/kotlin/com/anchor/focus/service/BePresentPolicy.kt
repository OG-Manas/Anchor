package com.anchor.focus.service

/**
 * Pure-Kotlin progressive doorway prompt policy for BePresent (Section 3 of Blueprint).
 * Keeps copy calm, non-shaming, and transparent based on today's opens and minutes.
 */
object BePresentPolicy {

    enum class FrictionTier(val prompt: String) {
        NORMAL("What are you here for?"),
        INCREASED("Take a moment before continuing."),
        HIGH("You've spent quite a while here today."),
        GOAL_EXCEEDED("Would you like to spend this time elsewhere?")
    }

    data class PromptContent(
        val tier: FrictionTier,
        val headline: String,
        val subtitle: String,
        val allowContinue: Boolean
    )

    fun evaluate(
        appName: String,
        openCountToday: Int,
        usedMinutesToday: Int,
        isAlwaysBlocked: Boolean,
        dailyLimitMinutes: Int
    ): PromptContent {
        if (isAlwaysBlocked) {
            return PromptContent(
                tier = FrictionTier.GOAL_EXCEEDED,
                headline = appName,
                subtitle = "This app is paused by your Control rules.",
                allowContinue = false
            )
        }

        val limitReached = dailyLimitMinutes > 0 && usedMinutesToday >= dailyLimitMinutes
        if (limitReached) {
            return PromptContent(
                tier = FrictionTier.GOAL_EXCEEDED,
                headline = "Daily limit reached",
                subtitle = "You've reached your ${dailyLimitMinutes}m daily limit for $appName. Would you like to spend this time elsewhere?",
                allowContinue = false
            )
        }

        val tier = when {
            openCountToday >= 25 || usedMinutesToday >= 60 -> FrictionTier.GOAL_EXCEEDED
            openCountToday >= 15 || usedMinutesToday >= 35 -> FrictionTier.HIGH
            openCountToday >= 5 || usedMinutesToday >= 15 -> FrictionTier.INCREASED
            else -> FrictionTier.NORMAL
        }

        val opensText = when {
            openCountToday <= 0 -> null
            openCountToday == 1 -> "You've opened $appName 1 time today."
            else -> "You've opened $appName $openCountToday times today."
        }
        val subtitle = if (opensText != null) {
            "$opensText ${tier.prompt}"
        } else {
            tier.prompt
        }

        return PromptContent(
            tier = tier,
            headline = "One moment.",
            subtitle = subtitle,
            allowContinue = true
        )
    }
}
