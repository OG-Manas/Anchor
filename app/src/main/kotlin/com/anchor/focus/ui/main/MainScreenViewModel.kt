package com.anchor.focus.ui.main

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.anchor.focus.AnchorApplication
import com.anchor.focus.core.permissions.PermissionHealthChecker
import com.anchor.focus.core.permissions.PermissionHealthState
import com.anchor.focus.core.security.PinThrottlePolicy
import com.anchor.focus.core.security.SafetyGuard
import com.anchor.focus.data.local.AppRuleEntity
import com.anchor.focus.data.local.InterventionLogEntity
import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.data.reclaim.ReclaimCalculator
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.service.AnchorMonitorService
import com.anchor.focus.service.LiveMonitorState
import com.anchor.focus.service.MonitorStateHolder
import com.anchor.focus.ui.theme.ThemeMode
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppRuleMode {
    OFF,
    TIME_BOX,
    DAILY_LIMIT,
    BLOCKED
}

@Immutable
sealed interface ProtectedAction {
    data object DisableStrictMode : ProtectedAction
    data object DisableMasterProtection : ProtectedAction
    data object DisableBePresent : ProtectedAction
    data object DisableNoScroll : ProtectedAction
    data object DisableWholeTikTok : ProtectedAction
    data object UpdatePin : ProtectedAction
    data class ChangeShortFormLimit(val minutes: Int) : ProtectedAction
    data class RelaxAppRule(
        val app: AppUsageSummary,
        val targetMode: AppRuleMode,
        val dailyLimitMinutes: Int
    ) : ProtectedAction
}

@Immutable
data class DashboardUiState(
    val settings: AnchorSettings = AnchorSettings(),
    val permissions: PermissionHealthState = PermissionHealthState(),
    val monitorState: LiveMonitorState = LiveMonitorState(),
    val topApps: List<AppUsageSummary> = emptyList(),
    val distractingApps: List<AppUsageSummary> = emptyList(),
    val allLaunchableApps: List<AppUsageSummary> = emptyList(),
    val appRulesByPackage: Map<String, AppRuleEntity> = emptyMap(),
    val reclaimOverview: ReclaimCalculator.ReclaimOverview = ReclaimCalculator.ReclaimOverview(0L, 0, 30, 0f, null, null),
    val todayInterventions: List<InterventionLogEntity> = emptyList(),
    val weeklyStats: List<ReclaimCalculator.DailyStats> = emptyList(),
    val circuitBreakerTripped: Boolean = false,
    val pinFeedback: String? = null,
    val pendingProtectedAction: ProtectedAction? = null,
    val pinVerifyError: String? = null,
    val showPinSetupDialog: Boolean = false
)

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AnchorApplication
    private val preferences = app.preferences
    private val dao = app.database.anchorDao()
    private val usageStatsHelper = app.usageStatsHelper

    private val _permissions = MutableStateFlow(PermissionHealthChecker.checkAll(app))
    private val _topApps = MutableStateFlow<List<AppUsageSummary>>(emptyList())
    private val _distractingApps = MutableStateFlow<List<AppUsageSummary>>(emptyList())
    private val _allLaunchableApps = MutableStateFlow<List<AppUsageSummary>>(emptyList())
    private val _todayTotalMillis = MutableStateFlow(0L)
    private val _circuitTripped = MutableStateFlow(SafetyGuard.isCircuitBreakerTripped(app))
    private val _pinFeedback = MutableStateFlow<String?>(null)
    private val _pendingAction = MutableStateFlow<ProtectedAction?>(null)
    private val _pinVerifyError = MutableStateFlow<String?>(null)
    private val _showPinSetup = MutableStateFlow(false)

    private val todayKey: String get() = LocalDate.now().toString()
    private val weekStartKey: String get() = LocalDate.now().minusDays(6).toString()

    private val baseStateFlow = combine(
        preferences.settingsFlow,
        _permissions,
        MonitorStateHolder.state,
        _topApps,
        dao.observeAllRules()
    ) { settings, permissions, monitor, topApps, rules ->
        DashboardUiState(
            settings = settings,
            permissions = permissions,
            monitorState = monitor,
            topApps = topApps,
            appRulesByPackage = rules.associateBy { it.packageName }
        )
    }

    private val reclaimDataFlow = combine(
        _todayTotalMillis,
        dao.observeUsageBetween(weekStartKey, todayKey),
        dao.observeInterventionsBetween(weekStartKey, todayKey)
    ) { todayLiveMillis, weekUsage, weekInterventions ->
        Triple(todayLiveMillis, weekUsage, weekInterventions)
    }

    private val appCatalogFlow = combine(_distractingApps, _allLaunchableApps) { distracting, all ->
        distracting to all
    }

    private val uiExtrasFlow = combine(
        _circuitTripped,
        _pinFeedback,
        _pendingAction,
        _pinVerifyError,
        _showPinSetup
    ) { tripped, pinFeedback, pendingAction, verifyError, showPinSetup ->
        UiExtras(tripped, pinFeedback, pendingAction, verifyError, showPinSetup)
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        baseStateFlow,
        appCatalogFlow,
        reclaimDataFlow,
        uiExtrasFlow
    ) { base, catalog, reclaimData, extras ->
        val today = todayKey
        val (todayLiveMillis, weekUsage, weekInterventions) = reclaimData
        val usageByDate = weekUsage.groupBy { it.dateKey }
        val interventionsByDate = weekInterventions.groupBy { it.dateKey }

        val dailyList = (6 downTo 0).map { offset ->
            val key = LocalDate.now().minusDays(offset.toLong()).toString()
            val dayLogs = usageByDate[key].orEmpty()
            val dayInterventions = interventionsByDate[key].orEmpty()
            val actualMs = if (key == today && todayLiveMillis > 0L) {
                todayLiveMillis
            } else {
                dayLogs.sumOf { it.foregroundMillis }
            }
            val nightMs = dayLogs.sumOf { it.nightForegroundMillis }
            val reclaimedSecs = dayInterventions.sumOf { it.estimatedSavedSeconds }
            ReclaimCalculator.DailyStats(
                dateKey = key,
                actualScreenTimeMillis = actualMs,
                estimatedReclaimedSeconds = reclaimedSecs,
                nightScreenTimeMillis = nightMs,
                interventionCount = dayInterventions.size,
                leftCount = dayInterventions.count { it.userLeft }
            )
        }

        val todayStats = dailyList.last()
        val priorActuals = dailyList.dropLast(1).map { it.actualScreenTimeMillis }
        val overview = ReclaimCalculator.computeOverview(
            todayActualMillis = todayStats.actualScreenTimeMillis,
            todayReclaimedSeconds = todayStats.estimatedReclaimedSeconds,
            dailyGoalMinutes = base.settings.dailyReclaimGoalMinutes,
            priorDaysActualMillis = priorActuals
        )

        base.copy(
            distractingApps = catalog.first,
            allLaunchableApps = catalog.second,
            reclaimOverview = overview,
            todayInterventions = interventionsByDate[today].orEmpty().take(5),
            weeklyStats = dailyList,
            circuitBreakerTripped = extras.circuitTripped,
            pinFeedback = extras.pinFeedback,
            pendingProtectedAction = extras.pendingAction,
            pinVerifyError = extras.verifyError,
            showPinSetupDialog = extras.showPinSetup
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    init {
        refreshHealthAndUsage()
    }

    fun refreshHealthAndUsage() {
        val currentPermissions = PermissionHealthChecker.checkAll(app)
        _permissions.value = currentPermissions
        _circuitTripped.value = SafetyGuard.isCircuitBreakerTripped(app)

        viewModelScope.launch(Dispatchers.IO) {
            val statsByPkg = if (currentPermissions.usageAccessGranted) {
                usageStatsHelper.getTodayUsageStatsByPackage()
            } else {
                emptyMap()
            }
            _todayTotalMillis.value = statsByPkg.values.sumOf { it.foregroundMillis }
            if (currentPermissions.usageAccessGranted) {
                usageStatsHelper.syncTodayUsageLogs(dao, statsByPkg)
            }
            val savedRulePackages = uiState.value.appRulesByPackage.keys
            _topApps.value = if (currentPermissions.usageAccessGranted) {
                usageStatsHelper.getTodayTopApps(limit = 8, statsByPkg = statsByPkg)
            } else {
                emptyList()
            }
            _distractingApps.value = usageStatsHelper.getDistractingApps(
                savedRulePackages = savedRulePackages,
                statsByPkg = statsByPkg,
                includeAllLaunchable = false
            )
            _allLaunchableApps.value = usageStatsHelper.getDistractingApps(
                savedRulePackages = savedRulePackages,
                statsByPkg = statsByPkg,
                includeAllLaunchable = true
            )
        }
    }

    fun resetCircuitBreaker() {
        SafetyGuard.resetCircuitBreaker(app)
        _circuitTripped.value = false
    }

    fun toggleMasterProtection(enabled: Boolean) {
        if (!enabled && uiState.value.settings.strictModeEnabled) {
            requestPinFor(ProtectedAction.DisableMasterProtection)
            return
        }
        applyMasterProtection(enabled)
    }

    fun toggleBePresent(enabled: Boolean) {
        if (!enabled && uiState.value.settings.strictModeEnabled) {
            requestPinFor(ProtectedAction.DisableBePresent)
            return
        }
        viewModelScope.launch { preferences.setBePresentEnabled(enabled) }
    }

    fun toggleNoScroll(enabled: Boolean) {
        if (!enabled && uiState.value.settings.strictModeEnabled) {
            requestPinFor(ProtectedAction.DisableNoScroll)
            return
        }
        viewModelScope.launch { preferences.setNoScrollEnabled(enabled) }
    }

    fun toggleBlockWholeTikTok(enabled: Boolean) {
        if (!enabled && uiState.value.settings.strictModeEnabled) {
            requestPinFor(ProtectedAction.DisableWholeTikTok)
            return
        }
        viewModelScope.launch { preferences.setBlockWholeTikTokEnabled(enabled) }
    }

    fun setShortFormDailyLimit(minutes: Int) {
        val current = uiState.value.settings
        if (current.strictModeEnabled && minutes > current.shortFormDailyLimitMinutes) {
            requestPinFor(ProtectedAction.ChangeShortFormLimit(minutes))
            return
        }
        viewModelScope.launch { preferences.setShortFormDailyLimitMinutes(minutes) }
    }

    fun toggleNodeInspector(enabled: Boolean) {
        viewModelScope.launch { preferences.setNodeInspectorEnabled(enabled) }
    }

    fun setAppRuleConfig(
        appSummary: AppUsageSummary,
        targetMode: AppRuleMode,
        dailyLimitMinutes: Int = 30
    ) {
        val existing = uiState.value.appRulesByPackage[appSummary.packageName]
        val currentMode = when {
            existing?.isBlocked == true -> AppRuleMode.BLOCKED
            (existing?.dailyLimitMinutes ?: 0) > 0 -> AppRuleMode.DAILY_LIMIT
            (existing?.breathingDelaySeconds ?: 0) > 0 -> AppRuleMode.TIME_BOX
            else -> AppRuleMode.OFF
        }
        val currentLimit = existing?.dailyLimitMinutes ?: 0
        val effectiveLimit = if (targetMode == AppRuleMode.DAILY_LIMIT) dailyLimitMinutes.coerceAtLeast(1) else 0
        val isRelaxing = targetMode.ordinal < currentMode.ordinal ||
            (targetMode == AppRuleMode.DAILY_LIMIT && currentMode == AppRuleMode.DAILY_LIMIT && effectiveLimit > currentLimit)

        if (isRelaxing && uiState.value.settings.strictModeEnabled) {
            requestPinFor(ProtectedAction.RelaxAppRule(appSummary, targetMode, effectiveLimit))
            return
        }
        applyAppRuleConfig(appSummary, targetMode, effectiveLimit)
    }

    private fun applyAppRuleConfig(
        appSummary: AppUsageSummary,
        targetMode: AppRuleMode,
        dailyLimitMinutes: Int
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.getRule(appSummary.packageName)
            val updated = (existing ?: AppRuleEntity(
                packageName = appSummary.packageName,
                appName = appSummary.appName
            )).copy(
                isBlocked = targetMode == AppRuleMode.BLOCKED,
                dailyLimitMinutes = if (targetMode == AppRuleMode.DAILY_LIMIT) dailyLimitMinutes else 0,
                breathingDelaySeconds = if (targetMode == AppRuleMode.TIME_BOX) 5 else 0,
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.upsertRule(updated)
            if (targetMode != AppRuleMode.TIME_BOX) {
                preferences.clearTimeBoxUnlock(appSummary.packageName)
            }
            refreshHealthAndUsage()
        }
    }

    fun toggleStrictMode(enabled: Boolean) {
        if (!enabled && uiState.value.settings.strictModeEnabled) {
            requestPinFor(ProtectedAction.DisableStrictMode)
            return
        }
        viewModelScope.launch { preferences.setStrictMode(enabled) }
    }

    fun requestPinSetupOrUpdate() {
        _pinFeedback.value = null
        if (uiState.value.settings.strictModeEnabled) {
            requestPinFor(ProtectedAction.UpdatePin)
        } else {
            _showPinSetup.value = true
        }
    }

    fun dismissPinSetupDialog() {
        _showPinSetup.value = false
    }

    fun dismissPinVerifyDialog() {
        _pendingAction.value = null
        _pinVerifyError.value = null
    }

    fun confirmProtectedActionWithPin(pin: String) {
        val action = _pendingAction.value ?: return
        viewModelScope.launch {
            val (valid, throttle) = preferences.verifyPinWithThrottle(pin)
            if (!valid) {
                _pinVerifyError.value = if (throttle.isLocked) {
                    "Too many wrong attempts. Try again in ${throttle.remainingSeconds}s."
                } else {
                    val remainingTries = (PinThrottlePolicy.FREE_ATTEMPTS - throttle.failedAttempts).coerceAtLeast(1)
                    "Incorrect PIN ($remainingTries ${if (remainingTries == 1) "try" else "tries"} left before cooldown)."
                }
                return@launch
            }
            _pendingAction.value = null
            _pinVerifyError.value = null

            when (action) {
                ProtectedAction.DisableStrictMode -> preferences.setStrictMode(false)
                ProtectedAction.DisableMasterProtection -> applyMasterProtection(false)
                ProtectedAction.DisableBePresent -> preferences.setBePresentEnabled(false)
                ProtectedAction.DisableNoScroll -> preferences.setNoScrollEnabled(false)
                ProtectedAction.DisableWholeTikTok -> preferences.setBlockWholeTikTokEnabled(false)
                ProtectedAction.UpdatePin -> _showPinSetup.value = true
                is ProtectedAction.ChangeShortFormLimit -> preferences.setShortFormDailyLimitMinutes(action.minutes)
                is ProtectedAction.RelaxAppRule -> applyAppRuleConfig(action.app, action.targetMode, action.dailyLimitMinutes)
            }
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDarkTheme(enabled)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setDailyReclaimGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            preferences.setDailyReclaimGoalMinutes(minutes)
        }
    }

    fun setComparisonUnit(unit: ReclaimCalculator.ComparisonUnit) {
        viewModelScope.launch {
            preferences.setComparisonUnit(unit)
        }
    }

    fun saveStrictPin(pin: String) {
        viewModelScope.launch {
            try {
                preferences.configurePin(pin)
                preferences.setStrictMode(true)
                _showPinSetup.value = false
                _pinFeedback.value = "Strict Mode PIN saved (PBKDF2 hashed)"
            } catch (e: IllegalArgumentException) {
                _pinFeedback.value = e.message ?: "Invalid PIN"
            }
        }
    }

    private fun requestPinFor(action: ProtectedAction) {
        _pinVerifyError.value = null
        _pendingAction.value = action
    }

    private fun applyMasterProtection(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setMasterProtection(enabled)
            if (enabled) {
                AnchorMonitorService.start(app)
            } else {
                AnchorMonitorService.stop(app)
            }
        }
    }

    private data class UiExtras(
        val circuitTripped: Boolean,
        val pinFeedback: String?,
        val pendingAction: ProtectedAction?,
        val verifyError: String?,
        val showPinSetup: Boolean
    )
}
