package com.anchor.focus.service

import com.anchor.focus.data.preferences.ActiveFocusState

enum class FocusMode(val title: String, val subtitle: String, val restrictsApps: Boolean) {
    DEEP_FOCUS("Deep Focus", "Selected distracting apps stay paused", true),
    STUDY("Study", "Quiet study timer with chosen app exceptions", true),
    REST("Rest", "Screen-free break without interruptions", false),
    CUSTOM("Custom", "Custom duration and app restrictions", true)
}

object FocusEngineHelper {

    fun remainingSeconds(state: ActiveFocusState, nowMillis: Long): Int {
        if (state.isPaused) return state.pausedRemainingSeconds.coerceAtLeast(0)
        return ((state.endAtMillis - nowMillis + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    fun elapsedSeconds(state: ActiveFocusState, nowMillis: Long): Int {
        val plannedSeconds = state.plannedMinutes * 60
        val remaining = remainingSeconds(state, nowMillis)
        return (plannedSeconds - remaining).coerceIn(0, plannedSeconds)
    }

    /**
     * Only completed focus sessions of >= 5 minutes contribute conservatively to reclaimed time.
     */
    fun conservativeFocusReclaimSeconds(actualSeconds: Int, completed: Boolean): Int {
        if (!completed || actualSeconds < 300) return 0
        return actualSeconds
    }
}
