package com.anchor.focus.data.usage

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DistractingAppsFilterTest {

    @Test
    fun `includes social, video, game, and known distracting apps while excluding utility apps`() {
        assertTrue(
            DistractingAppsFilter.isLikelyDistracting(
                packageName = "com.instagram.android",
                appCategory = -1,
                hasSavedRule = false,
                todayUsedMillis = 0L
            )
        )
        assertTrue(
            DistractingAppsFilter.isLikelyDistracting(
                packageName = "com.some.newgame",
                appCategory = DistractingAppsFilter.CATEGORY_GAME,
                hasSavedRule = false,
                todayUsedMillis = 0L
            )
        )
        assertFalse(
            DistractingAppsFilter.isLikelyDistracting(
                packageName = "com.android.calculator2",
                appCategory = -1,
                hasSavedRule = false,
                todayUsedMillis = 0L
            )
        )
    }

    @Test
    fun `always includes apps with saved rules or today usage`() {
        assertTrue(
            DistractingAppsFilter.isLikelyDistracting(
                packageName = "com.android.chrome",
                appCategory = -1,
                hasSavedRule = true,
                todayUsedMillis = 0L
            )
        )
        assertTrue(
            DistractingAppsFilter.isLikelyDistracting(
                packageName = "com.android.chrome",
                appCategory = -1,
                hasSavedRule = false,
                todayUsedMillis = 120_000L
            )
        )
    }
}
