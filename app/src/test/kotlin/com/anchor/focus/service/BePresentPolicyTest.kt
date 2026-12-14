package com.anchor.focus.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BePresentPolicyTest {

    @Test
    fun `scales progressive friction copy calmly by open count and usage`() {
        val normal = BePresentPolicy.evaluate("Instagram", 2, 5, isAlwaysBlocked = false, dailyLimitMinutes = 0)
        assertEquals(BePresentPolicy.FrictionTier.NORMAL, normal.tier)
        assertTrue(normal.subtitle.contains("2 times today"))
        assertTrue(normal.allowContinue)

        val increased = BePresentPolicy.evaluate("Instagram", 7, 10, isAlwaysBlocked = false, dailyLimitMinutes = 0)
        assertEquals(BePresentPolicy.FrictionTier.INCREASED, increased.tier)

        val high = BePresentPolicy.evaluate("Instagram", 18, 20, isAlwaysBlocked = false, dailyLimitMinutes = 0)
        assertEquals(BePresentPolicy.FrictionTier.HIGH, high.tier)
        assertTrue(high.subtitle.contains("18 times today"))

        val exceeded = BePresentPolicy.evaluate("Instagram", 26, 65, isAlwaysBlocked = false, dailyLimitMinutes = 0)
        assertEquals(BePresentPolicy.FrictionTier.GOAL_EXCEEDED, exceeded.tier)
    }

    @Test
    fun `disallows continue when daily limit reached or always blocked`() {
        val limited = BePresentPolicy.evaluate("YouTube", 4, 30, isAlwaysBlocked = false, dailyLimitMinutes = 30)
        assertFalse(limited.allowContinue)

        val blocked = BePresentPolicy.evaluate("TikTok", 1, 0, isAlwaysBlocked = true, dailyLimitMinutes = 0)
        assertFalse(blocked.allowContinue)
    }
}
