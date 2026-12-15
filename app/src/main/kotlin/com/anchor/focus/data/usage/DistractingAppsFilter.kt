package com.anchor.focus.data.usage

/**
 * Pure-Kotlin filter for identifying likely distracting apps (social, video, short-form, games)
 * without misclassifying legitimate study, reading, or utility apps purely by usage duration.
 */
object DistractingAppsFilter {

    // Mirrors Android ApplicationInfo.CATEGORY_* constants so this stays JVM-testable
    const val CATEGORY_GAME = 0
    const val CATEGORY_AUDIO = 1
    const val CATEGORY_VIDEO = 2
    const val CATEGORY_SOCIAL = 4

    val KNOWN_DISTRACTING_PACKAGES: Set<String> = setOf(
        "com.instagram.android",
        "com.google.android.youtube",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.facebook.katana",
        "com.facebook.orca",
        "com.snapchat.android",
        "com.reddit.frontpage",
        "com.twitter.android",
        "com.instagram.barcelona", // Threads
        "com.pinterest",
        "com.netflix.mediaclient",
        "tv.twitch.android.app",
        "com.discord",
        "com.amazon.avod.thirdpartyclient",
        "in.startv.hotstar",
        "com.spotify.music"
    )

    private val DISTRACTING_CATEGORIES: Set<Int> = setOf(
        CATEGORY_GAME,
        CATEGORY_AUDIO,
        CATEGORY_VIDEO,
        CATEGORY_SOCIAL
    )

    fun isLikelyDistracting(
        packageName: String,
        appCategory: Int,
        hasSavedRule: Boolean,
        @Suppress("UNUSED_PARAMETER") todayUsedMillis: Long = 0L
    ): Boolean {
        if (hasSavedRule) return true
        if (KNOWN_DISTRACTING_PACKAGES.contains(packageName)) return true
        return DISTRACTING_CATEGORIES.contains(appCategory)
    }
}
