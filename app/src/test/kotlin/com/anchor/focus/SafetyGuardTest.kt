package com.anchor.focus

import com.anchor.focus.core.security.SafetyGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyGuardTest {

    @Test
    fun `boot grace period is active under 30 seconds`() {
        assertTrue(SafetyGuard.isInBootGracePeriod(5_000L))
        assertTrue(SafetyGuard.isInBootGracePeriod(29_999L))
        assertFalse(SafetyGuard.isInBootGracePeriod(30_000L))
    }

    @Test
    fun `circuit breaker trips on two crashes within 15 seconds`() {
        assertTrue(SafetyGuard.shouldTripCircuitBreaker(10_000L, 20_000L))
        assertTrue(SafetyGuard.shouldTripCircuitBreaker(10_000L, 25_000L))
        assertFalse(SafetyGuard.shouldTripCircuitBreaker(10_000L, 26_000L))
        assertFalse(SafetyGuard.shouldTripCircuitBreaker(0L, 10_000L))
    }
}
