package com.anchor.focus

import android.app.Application
import com.anchor.focus.core.security.SafetyGuard
import com.anchor.focus.data.local.AnchorDatabase
import com.anchor.focus.data.preferences.AnchorPreferences
import com.anchor.focus.data.usage.UsageStatsHelper

class AnchorApplication : Application() {

    lateinit var database: AnchorDatabase
        private set

    lateinit var preferences: AnchorPreferences
        private set

    lateinit var usageStatsHelper: UsageStatsHelper
        private set

    override fun onCreate() {
        super.onCreate()
        SafetyGuard.installUncaughtExceptionHandler(this)
        database = AnchorDatabase.getInstance(this)
        preferences = AnchorPreferences(this)
        usageStatsHelper = UsageStatsHelper(this)
    }
}
