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
    fun `includes user-configured rules without falsely flagging heavily used neutral apps`() {
        assertTrue(
            DistractingAppsFilter.isLikelyDistracting(
                packageName = "com.android.chrome",
                appCategory = -1,
                hasSavedRule = true,
                todayUsedMillis = 0L
            )
        )
        // Study / productivity / neutral apps used today must NOT be auto-classified as distracting
        assertFalse(
            DistractingAppsFilter.isLikelyDistracting(
                packageName = "com.example.study.reader",
                appCategory = -1,
                hasSavedRule = false,
                todayUsedMillis = 2_700_000L
            )
        )
    }
}
