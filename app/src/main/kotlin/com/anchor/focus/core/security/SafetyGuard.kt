package com.anchor.focus.core.security

import android.content.Context
import android.os.SystemClock

/**
 * Concrete safety escape hatch:
 * 1. Boot grace period: Never engage strict blocking for the first 30s after device boot.
 * 2. Crash-loop circuit breaker: If the app crashes twice within 15 seconds, automatically
 *    pause all blocking until manually re-enabled by the user.
 */
object SafetyGuard {

    private const val PREFS_NAME = "anchor_safety_guard"
    private const val KEY_LAST_CRASH_MS = "last_crash_ms"
    private const val KEY_CIRCUIT_TRIPPED = "circuit_tripped"

    const val BOOT_GRACE_MILLIS = 30_000L
    const val CRASH_WINDOW_MILLIS = 15_000L

    fun isInBootGracePeriod(elapsedRealtimeMillis: Long = SystemClock.elapsedRealtime()): Boolean {
        return elapsedRealtimeMillis < BOOT_GRACE_MILLIS
    }

    fun isCircuitBreakerTripped(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_CIRCUIT_TRIPPED, false)
    }

    fun resetCircuitBreaker(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CIRCUIT_TRIPPED, false)
            .putLong(KEY_LAST_CRASH_MS, 0L)
            .apply()
    }

    /**
     * Pure helper for testing crash-loop detection logic.
     */
    fun shouldTripCircuitBreaker(
        previousCrashMillis: Long,
        currentCrashMillis: Long
    ): Boolean {
        return previousCrashMillis > 0L && (currentCrashMillis - previousCrashMillis) <= CRASH_WINDOW_MILLIS
    }

    fun installUncaughtExceptionHandler(context: Context) {
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val now = System.currentTimeMillis()
                val prev = prefs.getLong(KEY_LAST_CRASH_MS, 0L)
                val tripped = shouldTripCircuitBreaker(prev, now)
                prefs.edit()
                    .putLong(KEY_LAST_CRASH_MS, now)
                    .putBoolean(KEY_CIRCUIT_TRIPPED, tripped || prefs.getBoolean(KEY_CIRCUIT_TRIPPED, false))
                    .commit()
            } catch (_: Exception) {
                // Never block original crash handler
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }
}
