package com.anchor.focus.core.security

/**
 * Pure-Kotlin rate-limiting policy for Strict Mode PIN verification.
 * Allows up to [FREE_ATTEMPTS] tries before enforcing an escalating cooldown.
 */
object PinThrottlePolicy {

    const val FREE_ATTEMPTS = 5

    data class ThrottleState(
        val isLocked: Boolean,
        val remainingSeconds: Long,
        val failedAttempts: Int,
        val lockedUntilMillis: Long
    )

    fun evaluate(
        failedAttempts: Int,
        lockedUntilMillis: Long,
        nowMillis: Long
    ): ThrottleState {
        val locked = nowMillis < lockedUntilMillis
        val remaining = if (locked) {
            ((lockedUntilMillis - nowMillis + 999L) / 1000L).coerceAtLeast(1L)
        } else {
            0L
        }
        return ThrottleState(
            isLocked = locked,
            remainingSeconds = remaining,
            failedAttempts = failedAttempts,
            lockedUntilMillis = lockedUntilMillis
        )
    }

    fun recordFailure(
        previousFailedAttempts: Int,
        nowMillis: Long
    ): ThrottleState {
        val nextAttempts = previousFailedAttempts + 1
        val cooldownMillis = when {
            nextAttempts < FREE_ATTEMPTS -> 0L
            nextAttempts == FREE_ATTEMPTS -> 30_000L
            nextAttempts == FREE_ATTEMPTS + 1 -> 60_000L
            nextAttempts == FREE_ATTEMPTS + 2 -> 120_000L
            else -> 300_000L
        }
        val lockedUntil = if (cooldownMillis > 0L) nowMillis + cooldownMillis else 0L
        return evaluate(
            failedAttempts = nextAttempts,
            lockedUntilMillis = lockedUntil,
            nowMillis = nowMillis
        )
    }
}
