package com.anchor.focus.service

import com.anchor.focus.data.preferences.ActiveFocusState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class FocusMode(val title: String, val subtitle: String, val restrictsApps: Boolean) {
    DEEP_FOCUS("Deep Focus", "Selected distracting apps stay paused", true),
    STUDY("Study", "Quiet study timer with chosen app exceptions", true),
    REST("Rest", "Optional break timer (no app blocking)", false),
    CUSTOM("Custom", "Custom duration and app restrictions", true)
}

enum class FocusTimerStyle(val title: String, val subtitle: String) {
    COUNTDOWN("Countdown", "Fixed duration timer"),
    POMODORO("Pomodoro", "25m focus \u00B7 5m break rhythm"),
    STOPWATCH("Stopwatch", "Open-ended focus, finish when ready")
}

object FocusSubjects {
    val PRESETS = listOf(
        "Physics",
        "Mathematics",
        "Chemistry",
        "Biology",
        "Coding",
        "Reading",
        "Writing"
    )
}

data class DailyFocusSlice(
    val dateKey: String,
    val startMillis: Long,
    val endMillis: Long,
    val actualSeconds: Int,
    val estimatedReclaimedSeconds: Int
)

object FocusEngineHelper {

    /**
     * Computes remaining seconds preferring monotonic [nowElapsedMillis] within the same boot session
     * so wall-clock adjustments cannot shorten or extend an active session. Falls back to persisted
     * wall-clock [endAtMillis] only across device reboots (when [nowElapsedMillis] < [startedElapsedMillis]).
     */
    fun remainingSeconds(
        state: ActiveFocusState,
        nowMillis: Long,
        nowElapsedMillis: Long = -1L
    ): Int {
        if (state.timerStyle == FocusTimerStyle.STOPWATCH) return 0
        if (state.isPaused) return state.pausedRemainingSeconds.coerceAtLeast(0)
        val canUseMonotonic = nowElapsedMillis >= 0L &&
            state.endElapsedMillis > 0L &&
            nowElapsedMillis >= state.startedElapsedMillis
        val diffMillis = if (canUseMonotonic) {
            state.endElapsedMillis - nowElapsedMillis
        } else {
            state.endAtMillis - nowMillis
        }
        return ((diffMillis + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    fun elapsedSeconds(
        state: ActiveFocusState,
        nowMillis: Long,
        nowElapsedMillis: Long = -1L
    ): Int {
        if (state.timerStyle == FocusTimerStyle.STOPWATCH) {
            if (state.isPaused) return state.accumulatedPausedSeconds.coerceAtLeast(0)
            val canUseMonotonic = nowElapsedMillis >= 0L &&
                state.startedElapsedMillis > 0L &&
                nowElapsedMillis >= state.startedElapsedMillis
            val deltaMillis = if (canUseMonotonic) {
                nowElapsedMillis - state.startedElapsedMillis
            } else {
                nowMillis - state.startedAtMillis
            }
            val runSecs = (deltaMillis / 1000L).toInt().coerceAtLeast(0)
            return (state.accumulatedPausedSeconds + runSecs).coerceIn(0, 24 * 3600)
        }
        val plannedSeconds = state.plannedMinutes * 60
        val remaining = remainingSeconds(state, nowMillis, nowElapsedMillis)
        return (plannedSeconds - remaining).coerceIn(0, plannedSeconds)
    }

    /**
     * Seconds shown on the active focus clock: elapsed count-up for STOPWATCH,
     * remaining countdown for COUNTDOWN and POMODORO.
     */
    fun displaySeconds(
        state: ActiveFocusState,
        nowMillis: Long,
        nowElapsedMillis: Long = -1L
    ): Int = if (state.timerStyle == FocusTimerStyle.STOPWATCH) {
        elapsedSeconds(state, nowMillis, nowElapsedMillis)
    } else {
        remainingSeconds(state, nowMillis, nowElapsedMillis)
    }

    /**
     * Only completed focus sessions of >= 5 minutes contribute conservatively to reclaimed time.
     */
    fun conservativeFocusReclaimSeconds(actualSeconds: Int, completed: Boolean): Int {
        if (!completed || actualSeconds < 300) return 0
        return actualSeconds
    }

    /**
     * Splits a Focus session across midnight boundaries so pre-midnight minutes are credited
     * to the starting calendar day and post-midnight minutes to the ending day.
     */
    fun splitSessionAcrossDays(
        startMillis: Long,
        endMillis: Long,
        totalActualSeconds: Int,
        completed: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DailyFocusSlice> {
        val safeActual = totalActualSeconds.coerceAtLeast(0)
        if (endMillis <= startMillis || safeActual == 0) {
            val dateKey = Instant.ofEpochMilli(startMillis.coerceAtLeast(0L)).atZone(zoneId).toLocalDate().toString()
            return listOf(
                DailyFocusSlice(
                    dateKey = dateKey,
                    startMillis = startMillis,
                    endMillis = maxOf(startMillis, endMillis),
                    actualSeconds = safeActual,
                    estimatedReclaimedSeconds = conservativeFocusReclaimSeconds(safeActual, completed)
                )
            )
        }

        val startDate = Instant.ofEpochMilli(startMillis).atZone(zoneId).toLocalDate()
        val endDate = Instant.ofEpochMilli(endMillis).atZone(zoneId).toLocalDate()
        val totalReclaimed = conservativeFocusReclaimSeconds(safeActual, completed)

        if (startDate == endDate) {
            return listOf(
                DailyFocusSlice(
                    dateKey = startDate.toString(),
                    startMillis = startMillis,
                    endMillis = endMillis,
                    actualSeconds = safeActual,
                    estimatedReclaimedSeconds = totalReclaimed
                )
            )
        }

        val spanMillis = (endMillis - startMillis).coerceAtLeast(1L)
        val dayBoundaries = mutableListOf<Triple<LocalDate, Long, Long>>()
        var cursorDate = startDate
        while (!cursorDate.isAfter(endDate)) {
            val dayStart = cursorDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val dayEnd = cursorDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val segStart = maxOf(startMillis, dayStart)
            val segEnd = minOf(endMillis, dayEnd)
            if (segEnd > segStart) {
                dayBoundaries.add(Triple(cursorDate, segStart, segEnd))
            }
            cursorDate = cursorDate.plusDays(1)
        }

        if (dayBoundaries.isEmpty()) {
            return listOf(
                DailyFocusSlice(
                    dateKey = endDate.toString(),
                    startMillis = startMillis,
                    endMillis = endMillis,
                    actualSeconds = safeActual,
                    estimatedReclaimedSeconds = totalReclaimed
                )
            )
        }

        var remainingActual = safeActual
        var remainingReclaimed = totalReclaimed
        return dayBoundaries.mapIndexed { index, (date, segStart, segEnd) ->
            val isLast = index == dayBoundaries.lastIndex
            val segActual = if (isLast) {
                remainingActual
            } else {
                val share = ((segEnd - segStart).toDouble() / spanMillis.toDouble() * safeActual).toInt()
                    .coerceIn(0, remainingActual)
                remainingActual -= share
                share
            }
            val segReclaimed = if (isLast) {
                remainingReclaimed
            } else {
                val share = ((segEnd - segStart).toDouble() / spanMillis.toDouble() * totalReclaimed).toInt()
                    .coerceIn(0, remainingReclaimed)
                remainingReclaimed -= share
                share
            }
            DailyFocusSlice(
                dateKey = date.toString(),
                startMillis = segStart,
                endMillis = segEnd,
                actualSeconds = segActual,
                estimatedReclaimedSeconds = segReclaimed
            )
        }.filter { it.actualSeconds > 0 || it.estimatedReclaimedSeconds > 0 }
    }
}
