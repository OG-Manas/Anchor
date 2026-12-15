package com.anchor.focus.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DetectorConfidence(val label: String) {
    CONFIRMED("Confirmed (feed detected)"),
    WHOLE_APP_ONLY("Whole-app scope"),
    UNCERTAIN("Uncertain (watchlist inspected, no feed matched)"),
    IDLE("Waiting for feed activity"),
    UNAVAILABLE("Accessibility inactive")
}

data class LiveMonitorState(
    val accessibilityConnected: Boolean = false,
    val foregroundServiceRunning: Boolean = false,
    val currentForegroundPackage: String? = null,
    val lastEventTimestampMillis: Long = 0L,
    val eventsProcessedCount: Long = 0L,
    val lastBlockedEvent: String? = null,
    val inspectedViewIds: List<String> = emptyList(),
    val lastDetectorMatchTimestampMillis: Long = 0L,
    val lastDetectorMatchLabel: String? = null,
    val lastDetectorWasWholeApp: Boolean = false,
    val watchlistInspectionsWithoutMatch: Int = 0,
    val lastServiceRecoveredMillis: Long = 0L,
    val lastUsageSyncTimestampMillis: Long = 0L
) {
    val detectorConfidence: DetectorConfidence
        get() = when {
            !accessibilityConnected -> DetectorConfidence.UNAVAILABLE
            lastDetectorWasWholeApp && lastDetectorMatchTimestampMillis > 0L -> DetectorConfidence.WHOLE_APP_ONLY
            lastDetectorMatchTimestampMillis > 0L && watchlistInspectionsWithoutMatch < 15 -> DetectorConfidence.CONFIRMED
            watchlistInspectionsWithoutMatch >= 10 -> DetectorConfidence.UNCERTAIN
            else -> DetectorConfidence.IDLE
        }
}

object MonitorStateHolder {
    private val _state = MutableStateFlow(LiveMonitorState())
    val state: StateFlow<LiveMonitorState> = _state.asStateFlow()

    fun setAccessibilityConnected(connected: Boolean) {
        _state.value = _state.value.copy(accessibilityConnected = connected)
    }

    fun setForegroundServiceRunning(running: Boolean) {
        _state.value = _state.value.copy(foregroundServiceRunning = running)
    }

    fun onForegroundPackageChanged(packageName: String) {
        val current = _state.value
        _state.value = current.copy(
            currentForegroundPackage = packageName,
            lastEventTimestampMillis = System.currentTimeMillis(),
            eventsProcessedCount = current.eventsProcessedCount + 1
        )
    }

    fun onDetectorMatched(label: String, isWholeApp: Boolean) {
        _state.value = _state.value.copy(
            lastDetectorMatchTimestampMillis = System.currentTimeMillis(),
            lastDetectorMatchLabel = label,
            lastDetectorWasWholeApp = isWholeApp,
            watchlistInspectionsWithoutMatch = 0
        )
    }

    fun onWatchlistInspectionMissed() {
        val current = _state.value
        _state.value = current.copy(
            watchlistInspectionsWithoutMatch = (current.watchlistInspectionsWithoutMatch + 1).coerceAtMost(999)
        )
    }

    fun onServiceRecovered(timestampMillis: Long = System.currentTimeMillis()) {
        _state.value = _state.value.copy(lastServiceRecoveredMillis = timestampMillis)
    }

    fun onUsageSynced(timestampMillis: Long = System.currentTimeMillis()) {
        _state.value = _state.value.copy(lastUsageSyncTimestampMillis = timestampMillis)
    }

    fun onShortFormBlocked(label: String) {
        _state.value = _state.value.copy(lastBlockedEvent = "Blocked $label")
    }

    fun updateInspectedViewIds(ids: List<String>) {
        if (ids.isNotEmpty()) {
            _state.value = _state.value.copy(inspectedViewIds = ids)
        }
    }
}
