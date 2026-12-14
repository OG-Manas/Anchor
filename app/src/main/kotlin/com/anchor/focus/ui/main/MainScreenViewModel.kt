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
import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.service.AnchorMonitorService
import com.anchor.focus.service.LiveMonitorState
import com.anchor.focus.service.MonitorStateHolder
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
    data class RelaxAppRule(val app: AppUsageSummary, val targetMode: AppRuleMode) : ProtectedAction
}

@Immutable
data class DashboardUiState(
    val settings: AnchorSettings = AnchorSettings(),
    val permissions: PermissionHealthState = PermissionHealthState(),
    val monitorState: LiveMonitorState = LiveMonitorState(),
    val topApps: List<AppUsageSummary> = emptyList(),
    val appRulesByPackage: Map<String, AppRuleEntity> = emptyMap(),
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
    private val _circuitTripped = MutableStateFlow(SafetyGuard.isCircuitBreakerTripped(app))
    private val _pinFeedback = MutableStateFlow<String?>(null)
    private val _pendingAction = MutableStateFlow<ProtectedAction?>(null)
    private val _pinVerifyError = MutableStateFlow<String?>(null)
    private val _showPinSetup = MutableStateFlow(false)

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

    private val uiExtrasFlow = combine(
        _circuitTripped,
        _pinFeedback,
        _pendingAction,
        _pinVerifyError,
        _showPinSetup
    ) { tripped, pinFeedback, pendingAction, verifyError, showPinSetup ->
        UiExtras(tripped, pinFeedback, pendingAction, verifyError, showPinSetup)
    }

    val uiState: StateFlow<DashboardUiState> = combine(baseStateFlow, uiExtrasFlow) { base, extras ->
        base.copy(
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

        if (currentPermissions.usageAccessGranted) {
            viewModelScope.launch(Dispatchers.IO) {
                _topApps.value = usageStatsHelper.getTodayTopApps(limit = 8)
            }
        } else {
            _topApps.value = emptyList()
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

    fun toggleTimeBoxedPromptForApp(appSummary: AppUsageSummary, enabled: Boolean) {
        setAppRuleMode(appSummary, if (enabled) AppRuleMode.TIME_BOX else AppRuleMode.OFF)
    }

    fun cycleAppRuleMode(appSummary: AppUsageSummary) {
        val existing = uiState.value.appRulesByPackage[appSummary.packageName]
        val currentMode = when {
            existing?.isBlocked == true -> AppRuleMode.BLOCKED
            (existing?.breathingDelaySeconds ?: 0) > 0 -> AppRuleMode.TIME_BOX
            else -> AppRuleMode.OFF
        }
        val nextMode = when (currentMode) {
            AppRuleMode.OFF -> AppRuleMode.TIME_BOX
            AppRuleMode.TIME_BOX -> AppRuleMode.BLOCKED
            AppRuleMode.BLOCKED -> AppRuleMode.OFF
        }
        setAppRuleMode(appSummary, nextMode)
    }

    fun setAppRuleMode(appSummary: AppUsageSummary, targetMode: AppRuleMode) {
        val existing = uiState.value.appRulesByPackage[appSummary.packageName]
        val currentMode = when {
            existing?.isBlocked == true -> AppRuleMode.BLOCKED
            (existing?.breathingDelaySeconds ?: 0) > 0 -> AppRuleMode.TIME_BOX
            else -> AppRuleMode.OFF
        }
        val isRelaxing = targetMode.ordinal < currentMode.ordinal
        if (isRelaxing && uiState.value.settings.strictModeEnabled) {
            requestPinFor(ProtectedAction.RelaxAppRule(appSummary, targetMode))
            return
        }
        applyAppRuleMode(appSummary, targetMode)
    }

    private fun applyAppRuleMode(appSummary: AppUsageSummary, targetMode: AppRuleMode) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.getRule(appSummary.packageName)
            val updated = (existing ?: AppRuleEntity(
                packageName = appSummary.packageName,
                appName = appSummary.appName
            )).copy(
                isBlocked = targetMode == AppRuleMode.BLOCKED,
                breathingDelaySeconds = if (targetMode == AppRuleMode.TIME_BOX) 5 else 0,
                updatedAtMillis = System.currentTimeMillis()
            )
            dao.upsertRule(updated)
            if (targetMode != AppRuleMode.TIME_BOX) {
                preferences.clearTimeBoxUnlock(appSummary.packageName)
            }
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
                is ProtectedAction.RelaxAppRule -> applyAppRuleMode(action.app, action.targetMode)
            }
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDarkTheme(enabled)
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
