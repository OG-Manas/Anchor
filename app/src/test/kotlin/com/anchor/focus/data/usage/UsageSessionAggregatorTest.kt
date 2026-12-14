package com.anchor.focus.data.usage

import org.junit.Assert.assertEquals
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

        val result = UsageSessionAggregator.computeForegroundMillisByPackage(events, startOfDay, now)
        assertEquals(30_000L, result["com.example.reader"])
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
