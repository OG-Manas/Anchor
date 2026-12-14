package com.anchor.focus.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortFormMatcherTest {

    private val igRule = ShortFormAppRule(
        packageName = "com.instagram.android",
        label = "Instagram Reels",
        matchWholeApp = false,
        viewIdContains = listOf("clips_viewer_view_pager", "reel_viewer_root"),
        contentDescContains = listOf("Reel by")
    )

    private val tiktokRule = ShortFormAppRule(
        packageName = "com.zhiliaoapp.musically",
        label = "TikTok",
        matchWholeApp = true,
        viewIdContains = emptyList(),
        contentDescContains = emptyList()
    )

    private val protectedKeywords = listOf("Anchor", "Accessibility", "Force stop", "Uninstall")

    @Test
    fun `matches Instagram Reels by viewId or contentDesc and ignores home feed`() {
        assertTrue(
            ShortFormMatcher.matchesRule(
                rule = igRule,
                viewIds = listOf("com.instagram.android:id/clips_viewer_view_pager"),
                contentDescriptions = emptyList()
            )
        )
        assertTrue(
            ShortFormMatcher.matchesRule(
                rule = igRule,
                viewIds = emptyList(),
                contentDescriptions = listOf("Reel by creator")
            )
        )
        assertFalse(
            ShortFormMatcher.matchesRule(
                rule = igRule,
                viewIds = listOf("com.instagram.android:id/feed_tab"),
                contentDescriptions = listOf("Home feed")
            )
        )
    }

    @Test
    fun `TikTok whole-app rule respects allowWholeAppBlock flag`() {
        assertTrue(ShortFormMatcher.matchesRule(tiktokRule, emptyList(), emptyList(), allowWholeAppBlock = true))
        assertFalse(ShortFormMatcher.matchesRule(tiktokRule, emptyList(), emptyList(), allowWholeAppBlock = false))
    }

    @Test
    fun `settings guard protects Anchor and system control screens only`() {
        assertTrue(
            ShortFormMatcher.isProtectedSettingsText(
                listOf("App info", "Anchor", "Force stop"),
                protectedKeywords
            )
        )
        assertTrue(
            ShortFormMatcher.isProtectedSettingsText(
                listOf("Accessibility", "Downloaded apps"),
                protectedKeywords
            )
        )
        assertFalse(
            ShortFormMatcher.isProtectedSettingsText(
                listOf("Display & Brightness", "Dark mode"),
                protectedKeywords
            )
        )
    }
}
