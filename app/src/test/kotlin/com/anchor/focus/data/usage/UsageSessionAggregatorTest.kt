package com.anchor.focus.data.usage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageSessionAggregatorTest {

    @Test
    fun `credits midnight-spanning foreground app without duplicate stop credit`() {
        val startOfDay = 1_000_000L
        val now = startOfDay + 120_000L

        val events = listOf(
            // App was already open at midnight; pauses 30s after midnight, then stops at 35s
            UsageSessionAggregator.RawUsageEvent("com.example.reader", "MainActivity", UsageSessionAggregator.EVENT_PAUSED, startOfDay + 30_000L),
            UsageSessionAggregator.RawUsageEvent("com.example.reader", "MainActivity", UsageSessionAggregator.EVENT_STOPPED, startOfDay + 35_000L)
        )

        val stats = UsageSessionAggregator.computeUsageStatsByPackage(events, startOfDay, now).getValue("com.example.reader")
        assertEquals(30_000L, stats.foregroundMillis)
        assertEquals(0, stats.openCount) // Pre-midnight open should not fabricate today's open count
    }

    @Test
    fun `pre-midnight RESUMED lookback clips interval to startOfDay and never inflates yesterday time`() {
        val startOfDay = 10_000_000L
        val now = startOfDay + 3_600_000L

        val events = listOf(
            // Resumed 10m before midnight, paused 5m after midnight
            UsageSessionAggregator.RawUsageEvent("com.example.video", "MainActivity", UsageSessionAggregator.EVENT_RESUMED, startOfDay - 600_000L),
            UsageSessionAggregator.RawUsageEvent("com.example.video", "MainActivity", UsageSessionAggregator.EVENT_PAUSED, startOfDay + 300_000L)
        )

        val stats = UsageSessionAggregator.computeUsageStatsByPackage(events, startOfDay, now).getValue("com.example.video")
        assertEquals(300_000L, stats.foregroundMillis)
        assertEquals(0, stats.openCount)
    }

    @Test
    fun `closes active foreground session on screen off or shutdown when pause event is missing`() {
        val startOfDay = 0L
        val hour = 3_600_000L
        val now = 12L * hour

        val events = listOf(
            UsageSessionAggregator.RawUsageEvent("com.instagram.android", "MainActivity", UsageSessionAggregator.EVENT_RESUMED, 8L * hour),
            // No PAUSED event emitted; screen turns off 20 minutes later
            UsageSessionAggregator.RawUsageEvent("android", null, UsageSessionAggregator.EVENT_SCREEN_NON_INTERACTIVE, 8L * hour + 1_200_000L),
            // Later phone shuts down cleanly while reading for 10m
            UsageSessionAggregator.RawUsageEvent("com.example.notes", "MainActivity", UsageSessionAggregator.EVENT_RESUMED, 10L * hour),
            UsageSessionAggregator.RawUsageEvent("android", null, UsageSessionAggregator.EVENT_DEVICE_SHUTDOWN, 10L * hour + 600_000L)
        )

        val result = UsageSessionAggregator.computeUsageStatsByPackage(events, startOfDay, now)
        assertEquals(1_200_000L, result.getValue("com.instagram.android").foregroundMillis)
        assertEquals(1, result.getValue("com.instagram.android").openCount)
        assertEquals(600_000L, result.getValue("com.example.notes").foregroundMillis)
    }

    @Test
    fun `drops unclosed ghost session from earlier sleep cycle when screen becomes interactive`() {
        val startOfDay = 0L
        val hour = 3_600_000L
        val now = 10L * hour

        val events = listOf(
            UsageSessionAggregator.RawUsageEvent("com.example.browser", "TabActivity", UsageSessionAggregator.EVENT_RESUMED, 1L * hour),
            // Dropped PAUSED and SCREEN_NON_INTERACTIVE overnight, then fresh screen wake at 08:00
            UsageSessionAggregator.RawUsageEvent("android", null, UsageSessionAggregator.EVENT_SCREEN_INTERACTIVE, 8L * hour),
            UsageSessionAggregator.RawUsageEvent("com.example.browser", "TabActivity", UsageSessionAggregator.EVENT_RESUMED, 8L * hour + 60_000L),
            UsageSessionAggregator.RawUsageEvent("com.example.browser", "TabActivity", UsageSessionAggregator.EVENT_PAUSED, 8L * hour + 360_000L)
        )

        val stats = UsageSessionAggregator.computeUsageStatsByPackage(events, startOfDay, now).getValue("com.example.browser")
        // Only the 5-minute session after wake is credited, not 7 hours overnight
        assertEquals(300_000L, stats.foregroundMillis)
    }

    @Test
    fun `sorts out-of-order events before aggregating`() {
        val startOfDay = 0L
        val now = 1_000_000L

        val events = listOf(
            UsageSessionAggregator.RawUsageEvent("com.example.app", "A", UsageSessionAggregator.EVENT_PAUSED, 250_000L),
            UsageSessionAggregator.RawUsageEvent("com.example.app", "A", UsageSessionAggregator.EVENT_RESUMED, 100_000L)
        )

        val stats = UsageSessionAggregator.computeUsageStatsByPackage(events, startOfDay, now).getValue("com.example.app")
        assertEquals(150_000L, stats.foregroundMillis)
        assertEquals(1, stats.openCount)
    }

    @Test
    fun `returns empty map when events are empty or window is invalid`() {
        assertTrue(UsageSessionAggregator.computeUsageStatsByPackage(emptyList(), 0L, 1_000L).isEmpty())
        assertTrue(
            UsageSessionAggregator.computeUsageStatsByPackage(
                listOf(UsageSessionAggregator.RawUsageEvent("com.example.app", "A", UsageSessionAggregator.EVENT_RESUMED, 500L)),
                startOfDayMillis = 1_000L,
                nowMillis = 1_000L
            ).isEmpty()
        )
    }

    @Test
    fun `merges overlapping multi-activity sessions in same package without double counting`() {
        val startOfDay = 0L
        val now = 200_000L

        val events = listOf(
            // MainActivity active [10s .. 60s], PlayerActivity overlaps [40s .. 100s] => total should be 90s (10s..100s)
            UsageSessionAggregator.RawUsageEvent("com.google.android.youtube", "HomeActivity", UsageSessionAggregator.EVENT_RESUMED, 10_000L),
            UsageSessionAggregator.RawUsageEvent("com.google.android.youtube", "PlayerActivity", UsageSessionAggregator.EVENT_RESUMED, 40_000L),
            UsageSessionAggregator.RawUsageEvent("com.google.android.youtube", "HomeActivity", UsageSessionAggregator.EVENT_PAUSED, 60_000L),
            UsageSessionAggregator.RawUsageEvent("com.google.android.youtube", "PlayerActivity", UsageSessionAggregator.EVENT_PAUSED, 100_000L)
        )

        val result = UsageSessionAggregator.computeForegroundMillisByPackage(events, startOfDay, now)
        assertEquals(90_000L, result["com.google.android.youtube"])
    }

    @Test
    fun `credits currently open foreground app up to now and excludes self package`() {
        val startOfDay = 0L
        val now = 100_000L

        val events = listOf(
            UsageSessionAggregator.RawUsageEvent("com.anchor.focus", "MainActivity", UsageSessionAggregator.EVENT_RESUMED, 10_000L),
            UsageSessionAggregator.RawUsageEvent("com.instagram.android", "MainActivity", UsageSessionAggregator.EVENT_RESUMED, 55_000L)
        )

        val result = UsageSessionAggregator.computeForegroundMillisByPackage(
            events = events,
            startOfDayMillis = startOfDay,
            nowMillis = now,
            excludedPackage = "com.anchor.focus"
        )
        assertEquals(null, result["com.anchor.focus"])
        assertEquals(45_000L, result["com.instagram.android"])
    }

    @Test
    fun `tracks open counts without inflating intra-app transitions and computes night usage`() {
        val startOfDay = 0L
        val hour = 3_600_000L
        val now = 24L * hour

        val events = listOf(
            // Late night 01:00..01:30 (30m night)
            UsageSessionAggregator.RawUsageEvent("com.instagram.android", "MainActivity", UsageSessionAggregator.EVENT_RESUMED, 1L * hour),
            UsageSessionAggregator.RawUsageEvent("com.instagram.android", "DetailActivity", UsageSessionAggregator.EVENT_RESUMED, 1L * hour + 300_000L),
            UsageSessionAggregator.RawUsageEvent("com.instagram.android", "MainActivity", UsageSessionAggregator.EVENT_PAUSED, 1L * hour + 600_000L),
            UsageSessionAggregator.RawUsageEvent("com.instagram.android", "DetailActivity", UsageSessionAggregator.EVENT_PAUSED, 1L * hour + 1_800_000L),
            // Daytime 14:00..14:15 (0m night)
            UsageSessionAggregator.RawUsageEvent("com.instagram.android", "MainActivity", UsageSessionAggregator.EVENT_RESUMED, 14L * hour),
            UsageSessionAggregator.RawUsageEvent("com.instagram.android", "MainActivity", UsageSessionAggregator.EVENT_PAUSED, 14L * hour + 900_000L)
        )

        val stats = UsageSessionAggregator.computeUsageStatsByPackage(events, startOfDay, now).getValue("com.instagram.android")
        assertEquals(2, stats.openCount)
        assertEquals(2_700_000L, stats.foregroundMillis)
        assertEquals(1_800_000L, stats.nightForegroundMillis)
    }
}
