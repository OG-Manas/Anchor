package com.anchor.focus.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinThrottlePolicyTest {

    @Test
    fun `allows free attempts before triggering escalating lockout`() {
        val t0 = 1_000_000L

        // Attempts 1..4 do not lock
        for (prev in 0 until PinThrottlePolicy.FREE_ATTEMPTS - 1) {
            val state = PinThrottlePolicy.recordFailure(prev, t0)
            assertFalse(state.isLocked)
            assertEquals(prev + 1, state.failedAttempts)
        }

        // Attempt 5 triggers 30s lockout
        val fifth = PinThrottlePolicy.recordFailure(4, t0)
        assertTrue(fifth.isLocked)
        assertEquals(30L, fifth.remainingSeconds)

        // Still locked 10s later
        val during = PinThrottlePolicy.evaluate(fifth.failedAttempts, fifth.lockedUntilMillis, t0 + 10_000L)
        assertTrue(during.isLocked)
        assertEquals(20L, during.remainingSeconds)

        // Unlocked after 30s
        val after = PinThrottlePolicy.evaluate(fifth.failedAttempts, fifth.lockedUntilMillis, t0 + 30_000L)
        assertFalse(after.isLocked)
        assertEquals(0L, after.remainingSeconds)
    }

    @Test
    fun `escalates cooldown on repeated failures`() {
        val t0 = 5_000_000L
        val sixth = PinThrottlePolicy.recordFailure(5, t0)
        assertEquals(60L, sixth.remainingSeconds)

        val seventh = PinThrottlePolicy.recordFailure(6, t0)
        assertEquals(120L, seventh.remainingSeconds)

        val eighth = PinThrottlePolicy.recordFailure(7, t0)
        assertEquals(300L, eighth.remainingSeconds)
    }
}
