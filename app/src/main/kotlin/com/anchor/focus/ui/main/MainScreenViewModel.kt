package com.anchor.focus.ui.main

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.anchor.focus.AnchorApplication
import com.anchor.focus.core.permissions.PermissionHealthChecker
import com.anchor.focus.core.permissions.PermissionHealthState
import com.anchor.focus.core.security.PinThrottlePolicy
import com.anchor.focus.core.security.SafetyGuard
import com.anchor.focus.data.local.AppRuleEntity
import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.data.local.FocusSessionEntity
import com.anchor.focus.data.local.InterventionLogEntity
import com.anchor.focus.data.local.PersonalDataExporter
import com.anchor.focus.data.local.ScheduleBlockLogEntity
import com.anchor.focus.data.local.ScheduleBlockStatus
import com.anchor.focus.data.preferences.ActiveFocusState
import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.data.reclaim.GamificationEngine
import com.anchor.focus.data.reclaim.ProductivityAnalytics
import com.anchor.focus.data.reclaim.ReclaimCalculator
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.service.AnchorMonitorService
import com.anchor.focus.service.FocusEngineHelper
import com.anchor.focus.service.FocusMode
import com.anchor.focus.service.FocusTimerStyle
import com.anchor.focus.service.LiveMonitorState
import com.anchor.focus.service.MonitorStateHolder
import com.anchor.focus.service.ScheduleBlockType
import com.anchor.focus.service.ScheduleEngine
import com.anchor.focus.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

enum class AppRuleMode {
    OFF,
    TIME_BOX,
    DAILY_LIMIT,
    BLOCKED
}

enum class ProtectionStatus {
    ACTIVE,
    NEEDS_ATTENTION,
    INACTIVE
}

@Immutable
sealed interface ProtectedAction {
    data object DisableStrictMode : ProtectedAction
    data object DisableMasterProtection : ProtectedAction
    data object DisableBePresent : ProtectedAction
    data object DisableNoScroll : ProtectedAction
    data object DisableWholeTikTok : ProtectedAction
    data class DisableScrollPlatform(val packages: Set<String>) : ProtectedAction
    data object UpdatePin : ProtectedAction
    data class PauseProtection(val minutes: Int) : ProtectedAction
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
    val totalOpensToday: Int = 0,
    val todayInterventions: List<InterventionLogEntity> = emptyList(),
    val allInterventions: List<InterventionLogEntity> = emptyList(),
    val weeklyStats: List<ReclaimCalculator.DailyStats> = emptyList(),
    val usageLogsByDate: Map<String, List<com.anchor.focus.data.local.UsageLogEntity>> = emptyMap(),
    val appDisplayNames: Map<String, String> = emptyMap(),
    val monthlyHeatmapMillis: Map<String, Long> = emptyMap(),
    val completedFocusToday: List<CompletedFocusSessionEntity> = emptyList(),
    val focusHistory: List<CompletedFocusSessionEntity> = emptyList(),
    val todayProductivity: ProductivityAnalytics.TodayProductivitySummary = ProductivityAnalytics.summarizeToday(emptyList()),
    val weeklyProductivity: ProductivityAnalytics.WeeklyProductivitySummary = ProductivityAnalytics.summarizeWeekly(emptyList()),
    val scheduledBlocks: List<FocusSessionEntity> = emptyList(),
    val activeScheduledBlock: FocusSessionEntity? = null,
    val scheduleBlockLogs: List<ScheduleBlockLogEntity> = emptyList(),
    val gamification: GamificationEngine.GamificationSnapshot = GamificationEngine.computeSnapshot(
        focusSessions = emptyList(),
        interventions = emptyList(),
        scheduleBlockLogs = emptyList()
    ),
    val focusRemainingSeconds: Int = 0,
    val lastCompletedFocus: CompletedFocusSessionEntity? = null,
    val showRealityCheckOverride: Boolean = false,
    val exportedJson: String? = null,
    val circuitBreakerTripped: Boolean = false,
    val pinFeedback: String? = null,
    val pendingProtectedAction: ProtectedAction? = null,
    val pinVerifyError: String? = null,
    val showPinSetupDialog: Boolean = false,
    val reclaimOverview: ReclaimCalculator.ReclaimOverview = ReclaimCalculator.computeOverview(
        todayActualMillis = 0L,
        todayReclaimedSeconds = null,
        dailyGoalMinutes = 30,
        priorDaysActualMillis = emptyList(),
        dailyScreenTimeGoalMinutes = 120
    )
) {
    val protectionStatus: ProtectionStatus
        get() = when {
            !settings.masterProtectionEnabled ||
                settings.isProtectionPausedNow() ||
                circuitBreakerTripped ||
                !permissions.accessibilityEnabled -> ProtectionStatus.INACTIVE
            !permissions.allCoreGranted || !monitorState.foregroundServiceRunning -> ProtectionStatus.NEEDS_ATTENTION
            else -> ProtectionStatus.ACTIVE
        }

    val distractingAppTimeMillis: Long
        get() = distractingApps.sumOf { it.foregroundMillis }

    fun todayScheduledBlocks(now: ZonedDateTime = ZonedDateTime.now()): List<FocusSessionEntity> {
        val today = now.toLocalDate()
        val todayKey = today.toString()
        return scheduledBlocks
            .filter { it.isEnabled && ScheduleEngine.isScheduledOnDay(it.daysMask, today.dayOfWeek) && it.skippedDateKey != todayKey }
            .sortedBy { ScheduleEngine.startMinuteOfDay(it) }
    }

    fun upcomingScheduledBlock(now: ZonedDateTime = ZonedDateTime.now()): FocusSessionEntity? {
        activeScheduledBlock?.let { return it }
        val nowMin = now.hour * 60 + now.minute
        return todayScheduledBlocks(now).firstOrNull { ScheduleEngine.startMinuteOfDay(it) >= nowMin }
    }

    fun completedPlannedTodayCount(todayKey: String = LocalDate.now().toString()): Int {
        return scheduleBlockLogs.count {
            it.dateKey == todayKey && it.status == ScheduleBlockStatus.COMPLETED
        }
    }
}

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AnchorApplication
    private val preferences = app.preferences
    private val dao = app.database.anchorDao()
    private val usageStatsHelper = app.usageStatsHelper

    private val _permissions = MutableStateFlow(PermissionHealthChecker.checkAll(app))
    private val _topApps = MutableStateFlow<List<AppUsageSummary>>(emptyList())
    private val _distractingApps = MutableStateFlow<List<AppUsageSummary>>(emptyList())
    private val _allLaunchableApps = MutableStateFlow<List<AppUsageSummary>>(emptyList())
    private val _appDisplayNames = MutableStateFlow<Map<String, String>>(emptyMap())
    private val _todayTotalMillis = MutableStateFlow(0L)
    private val _todayTotalOpens = MutableStateFlow(0)
    private val _circuitTripped = MutableStateFlow(SafetyGuard.isCircuitBreakerTripped(app))
    private val _pinFeedback = MutableStateFlow<String?>(null)
    private val _pendingAction = MutableStateFlow<ProtectedAction?>(null)
    private val _pinVerifyError = MutableStateFlow<String?>(null)
    private val _showPinSetup = MutableStateFlow(false)
    private val _focusRemainingSeconds = MutableStateFlow(0)
    private val _lastCompletedFocus = MutableStateFlow<CompletedFocusSessionEntity?>(null)
    private val _showRealityCheckOverride = MutableStateFlow(false)
    private val _exportedJson = MutableStateFlow<String?>(null)
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private var focusTickerJob: Job? = null

    @Volatile
    private var latestActiveFocusState: ActiveFocusState? = null

    private val todayKey: String get() = LocalDate.now().toString()
    private val monthStartKey: String get() = LocalDate.now().minusDays(29).toString()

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

    private val historyFlow = combine(
        _todayTotalMillis,
        _todayTotalOpens,
        dao.observeUsageBetween(monthStartKey, todayKey),
        dao.observeInterventionsBetween(monthStartKey, todayKey),
        dao.observeAllCompletedFocusSessions()
    ) { todayLiveMillis, todayOpens, monthUsage, monthInterventions, focusSessions ->
        HistorySnapshot(todayLiveMillis, todayOpens, monthUsage, monthInterventions, focusSessions)
    }

    private val appCatalogFlow = combine(_distractingApps, _allLaunchableApps, _appDisplayNames) { distracting, all, names ->
        Triple(distracting, all, names)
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

    private val focusUiFlow = combine(
        _focusRemainingSeconds,
        _lastCompletedFocus,
        _showRealityCheckOverride,
        _exportedJson,
        dao.observeFocusSessions()
    ) { remaining, completed, realityOverride, exported, schedules ->
        FocusAndModalExtras(remaining, completed, realityOverride, exported, schedules)
    }

    private val scheduleLogsFlow = dao.observeScheduleBlockLogsBetween(monthStartKey, todayKey)

    val uiState: StateFlow<DashboardUiState> = combine(
        baseStateFlow,
        appCatalogFlow,
        historyFlow,
        uiExtrasFlow,
        focusUiFlow,
        scheduleLogsFlow
    ) { arr ->
        val base = arr[0] as DashboardUiState
        @Suppress("UNCHECKED_CAST")
        val catalog = arr[1] as Triple<List<AppUsageSummary>, List<AppUsageSummary>, Map<String, String>>
        val history = arr[2] as HistorySnapshot
        val extras = arr[3] as UiExtras
        val focusModal = arr[4] as FocusAndModalExtras
        @Suppress("UNCHECKED_CAST")
        val blockLogs = arr[5] as List<ScheduleBlockLogEntity>
        val nowZoned = ZonedDateTime.now()
        val activeSchedule = ScheduleEngine.findActiveBlock(focusModal.schedules, nowZoned)
        val today = todayKey
        val usageByDate = history.monthUsage.groupBy { it.dateKey }
        val interventionsByDate = history.monthInterventions.groupBy { it.dateKey }
        val focusByDate = history.focusSessions.groupBy { it.dateKey }

        val screenTimeGoalMins = base.settings.dailyScreenTimeGoalMinutes
        val dailyList = (6 downTo 0).map { offset ->
            val key = LocalDate.now().minusDays(offset.toLong()).toString()
            val dayLogs = usageByDate[key].orEmpty()
            val dayInterventions = interventionsByDate[key].orEmpty()
            val dayFocus = focusByDate[key].orEmpty()
            val liveOverride = if (key == today && history.todayLiveMillis > 0L) history.todayLiveMillis else null

            ReclaimCalculator.buildDailyStats(
                dateKey = key,
                usageLogs = dayLogs,
                interventions = dayInterventions,
                focusSessions = dayFocus,
                dailyScreenTimeGoalMinutes = screenTimeGoalMins,
                liveOverrideActualMillis = liveOverride
            )
        }

        val monthlyHeatmap = (29 downTo 0).associate { offset ->
            val key = LocalDate.now().minusDays(offset.toLong()).toString()
            val ms = if (key == today && history.todayLiveMillis > 0L) {
                history.todayLiveMillis
            } else {
                usageByDate[key].orEmpty().sumOf { it.foregroundMillis }
            }
            key to ms
        }

        val priorActuals = (7 downTo 1).map { offset ->
            val key = LocalDate.now().minusDays(offset.toLong()).toString()
            usageByDate[key].orEmpty().sumOf { it.foregroundMillis }
        }
        val todayStats = dailyList.last()
        val overview = ReclaimCalculator.computeOverview(
            todayActualMillis = todayStats.actualScreenTimeMillis,
            todayReclaimedSeconds = todayStats.estimatedReclaimedSeconds,
            dailyGoalMinutes = base.settings.dailyReclaimGoalMinutes,
            priorDaysActualMillis = priorActuals,
            dailyScreenTimeGoalMinutes = screenTimeGoalMins
        )

        base.copy(
            distractingApps = catalog.first,
            allLaunchableApps = catalog.second,
            appDisplayNames = catalog.third,
            totalOpensToday = history.todayOpens,
            reclaimOverview = overview,
            todayInterventions = interventionsByDate[today].orEmpty(),
            allInterventions = history.monthInterventions,
            weeklyStats = dailyList,
            usageLogsByDate = usageByDate,
            monthlyHeatmapMillis = monthlyHeatmap,
            completedFocusToday = focusByDate[today].orEmpty(),
            focusHistory = history.focusSessions,
            todayProductivity = ProductivityAnalytics.summarizeToday(focusByDate[today].orEmpty()),
            weeklyProductivity = ProductivityAnalytics.summarizeWeekly(history.focusSessions),
            scheduledBlocks = focusModal.schedules,
            activeScheduledBlock = activeSchedule,
            scheduleBlockLogs = blockLogs,
            gamification = GamificationEngine.computeSnapshot(
                focusSessions = history.focusSessions,
                interventions = history.monthInterventions,
                scheduleBlockLogs = blockLogs
            ),
            focusRemainingSeconds = focusModal.remainingSeconds,
            lastCompletedFocus = focusModal.lastCompleted,
            showRealityCheckOverride = focusModal.realityOverride,
            exportedJson = focusModal.exportedJson,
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
        observeActiveFocusTicker()
    }

    private fun observeActiveFocusTicker() {
        viewModelScope.launch {
            preferences.settingsFlow.collect { settings ->
                val active = settings.activeFocusState
                latestActiveFocusState = active
                if (active == null) {
                    focusTickerJob?.cancel()
                    _focusRemainingSeconds.value = 0
                } else {
                    _focusRemainingSeconds.value = FocusEngineHelper.displaySeconds(
                        state = active,
                        nowMillis = System.currentTimeMillis(),
                        nowElapsedMillis = SystemClock.elapsedRealtime()
                    )
                    if (focusTickerJob == null || focusTickerJob?.isActive == false) {
                        startFocusCountdownLoop()
                    }
                }
            }
        }
    }

    private fun startFocusCountdownLoop() {
        focusTickerJob?.cancel()
        focusTickerJob = viewModelScope.launch {
            while (isActive) {
                val active = latestActiveFocusState ?: uiState.value.settings.activeFocusState ?: break
                val now = System.currentTimeMillis()
                val elapsedNow = SystemClock.elapsedRealtime()
                val displaySecs = FocusEngineHelper.displaySeconds(active, now, elapsedNow)
                _focusRemainingSeconds.value = displaySecs
                if (active.timerStyle != FocusTimerStyle.STOPWATCH && !active.isPaused && displaySecs <= 0) {
                    completeActiveFocusSession(completed = true, nowMillis = now, nowElapsedMillis = elapsedNow)
                    break
                }
                delay(1_000L)
            }
        }
    }

    fun refreshHealthAndUsage() {
        val currentPermissions = PermissionHealthChecker.checkAll(app)
        _permissions.value = currentPermissions
        _circuitTripped.value = SafetyGuard.isCircuitBreakerTripped(app)

        viewModelScope.launch(Dispatchers.IO) {
            _isRefreshing.value = true
            try {
                val statsByPkg = if (currentPermissions.usageAccessGranted) {
                usageStatsHelper.getTodayUsageStatsByPackage()
            } else {
                emptyMap()
            }
            _todayTotalMillis.value = statsByPkg.values.sumOf { it.foregroundMillis }
            _todayTotalOpens.value = statsByPkg.values.sumOf { it.openCount }
            if (currentPermissions.usageAccessGranted) {
                usageStatsHelper.syncTodayUsageLogs(dao, statsByPkg)
                usageStatsHelper.syncRecentUsageLogs(dao)
                MonitorStateHolder.onUsageSynced(System.currentTimeMillis())
            }
            usageStatsHelper.enforceRetentionPolicy(dao)
            reconcileScheduledBlocks()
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
            val launchable = usageStatsHelper.getDistractingApps(
                savedRulePackages = savedRulePackages,
                statsByPkg = statsByPkg,
                includeAllLaunchable = true
            )
            _allLaunchableApps.value = launchable
            _appDisplayNames.value = launchable.associate { it.packageName to it.appName }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    // --- Reality Check ---
    fun completeRealityCheck(goalMinutes: Int, unit: ReclaimCalculator.ComparisonUnit, shortFormLimitMinutes: Int) {
        viewModelScope.launch {
            preferences.setDailyReclaimGoalMinutes(goalMinutes)
            preferences.setComparisonUnit(unit)
            preferences.setShortFormDailyLimitMinutes(shortFormLimitMinutes)
            preferences.setHasCompletedRealityCheck(true)
            _showRealityCheckOverride.value = false
        }
    }

    fun replayRealityCheck() {
        _showRealityCheckOverride.value = true
    }

    fun dismissRealityCheckReplay() {
        _showRealityCheckOverride.value = false
    }

    // --- Focus Timer Engine ---
    fun startFocusFromSchedule(schedule: FocusSessionEntity) {
        val blockType = ScheduleBlockType.fromRaw(schedule.blockType)
        val mode = when (blockType) {
            ScheduleBlockType.STUDY -> FocusMode.STUDY
            ScheduleBlockType.DEEP_FOCUS, ScheduleBlockType.BEDTIME -> FocusMode.DEEP_FOCUS
            ScheduleBlockType.BREAK -> FocusMode.REST
        }
        val startMin = ScheduleEngine.startMinuteOfDay(schedule)
        val endMin = ScheduleEngine.endMinuteOfDay(schedule)
        val rawDuration = if (endMin > startMin) endMin - startMin else (24 * 60 - startMin) + endMin
        val durationMinutes = rawDuration.coerceIn(5, 180)
        val customPkgs = ScheduleEngine.restrictedPackages(schedule)
        val targetPkgs = if (!mode.restrictsApps) {
            emptySet()
        } else if (customPkgs.isNotEmpty()) {
            customPkgs
        } else {
            uiState.value.distractingApps.map { it.packageName }.toSet()
        }
        startFocusSession(
            mode = mode,
            timerStyle = FocusTimerStyle.COUNTDOWN,
            durationMinutes = durationMinutes,
            subject = blockType.title,
            taskName = schedule.name,
            restrictedPackages = targetPkgs,
            scheduleId = schedule.id,
            scheduleName = schedule.name
        )
    }

    fun startFocusSession(
        mode: FocusMode,
        timerStyle: FocusTimerStyle = FocusTimerStyle.COUNTDOWN,
        durationMinutes: Int = 25,
        subject: String = "",
        taskName: String = "",
        restrictedPackages: Set<String> = emptySet(),
        scheduleId: Long? = null,
        scheduleName: String = ""
    ) {
        val isStopwatch = timerStyle == FocusTimerStyle.STOPWATCH
        val mins = if (isStopwatch) 0 else durationMinutes.coerceIn(1, 180)
        val now = System.currentTimeMillis()
        val elapsedNow = SystemClock.elapsedRealtime()
        val state = ActiveFocusState(
            mode = mode,
            timerStyle = timerStyle,
            subject = subject.trim(),
            taskName = taskName.trim(),
            plannedMinutes = mins,
            startedAtMillis = now,
            endAtMillis = if (isStopwatch) 0L else now + mins * 60_000L,
            startedElapsedMillis = elapsedNow,
            endElapsedMillis = if (isStopwatch) 0L else elapsedNow + mins * 60_000L,
            isPaused = false,
            pausedRemainingSeconds = if (isStopwatch) 0 else mins * 60,
            accumulatedPausedSeconds = 0,
            interruptionCount = 0,
            restrictedPackages = if (mode.restrictsApps) restrictedPackages else emptySet(),
            scheduleId = scheduleId,
            scheduleName = scheduleName.trim()
        )
        _lastCompletedFocus.value = null
        latestActiveFocusState = state
        _focusRemainingSeconds.value = if (isStopwatch) 0 else mins * 60
        startFocusCountdownLoop()
        viewModelScope.launch {
            preferences.saveActiveFocusState(state)
        }
    }

    fun togglePauseFocusSession() {
        val current = uiState.value.settings.activeFocusState ?: return
        val now = System.currentTimeMillis()
        val elapsedNow = SystemClock.elapsedRealtime()
        val updated = if (current.isPaused) {
            if (current.timerStyle == FocusTimerStyle.STOPWATCH) {
                current.copy(
                    isPaused = false,
                    startedAtMillis = now,
                    startedElapsedMillis = elapsedNow
                )
            } else {
                current.copy(
                    isPaused = false,
                    endAtMillis = now + current.pausedRemainingSeconds * 1_000L,
                    startedElapsedMillis = elapsedNow,
                    endElapsedMillis = elapsedNow + current.pausedRemainingSeconds * 1_000L
                )
            }
        } else {
            if (current.timerStyle == FocusTimerStyle.STOPWATCH) {
                val elapsed = FocusEngineHelper.elapsedSeconds(current, now, elapsedNow)
                current.copy(
                    isPaused = true,
                    accumulatedPausedSeconds = elapsed,
                    interruptionCount = current.interruptionCount + 1
                )
            } else {
                val rem = FocusEngineHelper.remainingSeconds(current, now, elapsedNow)
                current.copy(
                    isPaused = true,
                    pausedRemainingSeconds = rem,
                    interruptionCount = current.interruptionCount + 1
                )
            }
        }
        latestActiveFocusState = updated
        viewModelScope.launch {
            preferences.saveActiveFocusState(updated)
        }
    }

    fun finishFocusStopwatch() {
        viewModelScope.launch {
            completeActiveFocusSession(
                completed = true,
                nowMillis = System.currentTimeMillis(),
                nowElapsedMillis = SystemClock.elapsedRealtime()
            )
        }
    }

    fun endFocusSessionEarly() {
        viewModelScope.launch {
            completeActiveFocusSession(
                completed = false,
                nowMillis = System.currentTimeMillis(),
                nowElapsedMillis = SystemClock.elapsedRealtime()
            )
        }
    }

    private suspend fun completeActiveFocusSession(
        completed: Boolean,
        nowMillis: Long,
        nowElapsedMillis: Long = SystemClock.elapsedRealtime()
    ) {
        val active = uiState.value.settings.activeFocusState ?: return
        preferences.saveActiveFocusState(null)
        val actualSecs = FocusEngineHelper.elapsedSeconds(active, nowMillis, nowElapsedMillis)
        val slices = FocusEngineHelper.splitSessionAcrossDays(
            startMillis = active.startedAtMillis,
            endMillis = nowMillis,
            totalActualSeconds = actualSecs,
            completed = completed
        )
        var lastSaved: CompletedFocusSessionEntity? = null
        for (slice in slices) {
            val entity = CompletedFocusSessionEntity(
                dateKey = slice.dateKey,
                startMillis = slice.startMillis,
                endMillis = slice.endMillis,
                plannedMinutes = active.plannedMinutes,
                actualSeconds = slice.actualSeconds,
                modeName = active.mode.name,
                completed = completed,
                estimatedReclaimedSeconds = slice.estimatedReclaimedSeconds,
                timerStyle = active.timerStyle.name,
                subject = active.subject,
                taskName = active.taskName,
                interruptionCount = active.interruptionCount,
                scheduleId = active.scheduleId,
                scheduleName = active.scheduleName
            )
            val rowId = dao.insertCompletedFocusSession(entity)
            lastSaved = entity.copy(id = rowId)
        }
        val linkedScheduleId = active.scheduleId
        if (completed && actualSecs >= 300 && linkedScheduleId != null && linkedScheduleId > 0L) {
            val schedule = uiState.value.scheduledBlocks.firstOrNull { it.id == linkedScheduleId }
            val dateKey = lastSaved?.dateKey ?: todayKey
            val existingLog = dao.getScheduleBlockLog(linkedScheduleId, dateKey)
            dao.upsertScheduleBlockLog(
                ScheduleBlockLogEntity(
                    id = existingLog?.id ?: 0L,
                    scheduleId = linkedScheduleId,
                    dateKey = dateKey,
                    scheduleName = schedule?.name ?: active.scheduleName.ifBlank { "Planned Activity" },
                    blockType = schedule?.blockType ?: ScheduleBlockType.STUDY.name,
                    plannedStartMinuteOfDay = schedule?.let { ScheduleEngine.startMinuteOfDay(it) } ?: 0,
                    plannedEndMinuteOfDay = schedule?.let { ScheduleEngine.endMinuteOfDay(it) } ?: 0,
                    status = ScheduleBlockStatus.COMPLETED,
                    recordedAtMillis = nowMillis,
                    completedFocusSessionId = lastSaved?.id
                )
            )
        }
        reconcileScheduledBlocks()
        _lastCompletedFocus.value = lastSaved
    }

    fun saveFocusReflection(sessionId: Long, reflection: String) {
        val trimmed = reflection.trim()
        val current = _lastCompletedFocus.value
        if (current != null && current.id == sessionId) {
            val updated = current.copy(reflection = trimmed)
            viewModelScope.launch(Dispatchers.IO) {
                dao.insertCompletedFocusSession(updated)
                _lastCompletedFocus.value = null
            }
        } else {
            _lastCompletedFocus.value = null
        }
    }

    fun dismissCompletedFocus() {
        _lastCompletedFocus.value = null
    }

    // --- Protection & Rules ---
    fun resetCircuitBreaker() {
        SafetyGuard.resetCircuitBreaker(app)
        _circuitTripped.value = false
        viewModelScope.launch {
            preferences.appendProtectionAudit("CIRCUIT_BREAKER_RESET", "Safety breaker manually cleared")
        }
    }

    fun pauseProtectionForMinutes(minutes: Int) {
        if (uiState.value.settings.strictModeEnabled) {
            requestPinFor(ProtectedAction.PauseProtection(minutes))
            return
        }
        viewModelScope.launch {
            preferences.triggerEmergencyPause(minutes * 60_000L)
            preferences.appendProtectionAudit("PROTECTION_PAUSED", "Paused for $minutes min")
        }
    }

    fun resumeProtectionNow() {
        viewModelScope.launch {
            preferences.clearEmergencyPause()
            preferences.appendProtectionAudit("PROTECTION_RESUMED", "Protection resumed manually")
        }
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

    fun toggleScrollPlatform(packages: Set<String>, enabled: Boolean) {
        if (!enabled && uiState.value.settings.strictModeEnabled) {
            requestPinFor(ProtectedAction.DisableScrollPlatform(packages))
            return
        }
        viewModelScope.launch { preferences.setScrollPlatformEnabled(packages, enabled) }
    }

    fun addBlockedWebsite(domain: String) {
        viewModelScope.launch { preferences.addBlockedWebsite(domain) }
    }

    fun removeBlockedWebsite(domain: String) {
        viewModelScope.launch { preferences.removeBlockedWebsite(domain) }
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
        viewModelScope.launch {
            preferences.setStrictMode(enabled)
            preferences.appendProtectionAudit(
                if (enabled) "STRICT_MODE_ENABLED" else "STRICT_MODE_DISABLED",
                if (enabled) "Strict Mode enabled" else "Strict Mode disabled"
            )
        }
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
                if (throttle.isLocked) {
                    preferences.appendProtectionAudit(
                        "PIN_LOCKOUT",
                        "Cooldown triggered (${throttle.remainingSeconds}s) after ${throttle.failedAttempts} failed attempts"
                    )
                }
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
                ProtectedAction.DisableStrictMode -> {
                    preferences.setStrictMode(false)
                    preferences.appendProtectionAudit("STRICT_MODE_DISABLED", "Disabled via PIN verification")
                }
                ProtectedAction.DisableMasterProtection -> applyMasterProtection(false)
                ProtectedAction.DisableBePresent -> {
                    preferences.setBePresentEnabled(false)
                    preferences.appendProtectionAudit("BE_PRESENT_DISABLED", "Disabled via PIN verification")
                }
                ProtectedAction.DisableNoScroll -> {
                    preferences.setNoScrollEnabled(false)
                    preferences.appendProtectionAudit("NO_SCROLL_DISABLED", "Disabled via PIN verification")
                }
                ProtectedAction.DisableWholeTikTok -> preferences.setBlockWholeTikTokEnabled(false)
                is ProtectedAction.DisableScrollPlatform -> preferences.setScrollPlatformEnabled(action.packages, false)
                ProtectedAction.UpdatePin -> _showPinSetup.value = true
                is ProtectedAction.PauseProtection -> {
                    preferences.triggerEmergencyPause(action.minutes * 60_000L)
                    preferences.appendProtectionAudit("PROTECTION_PAUSED", "Paused for ${action.minutes}m via PIN")
                }
                is ProtectedAction.ChangeShortFormLimit -> preferences.setShortFormDailyLimitMinutes(action.minutes)
                is ProtectedAction.RelaxAppRule -> applyAppRuleConfig(action.app, action.targetMode, action.dailyLimitMinutes)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setDailyReclaimGoalMinutes(minutes: Int) {
        viewModelScope.launch { preferences.setDailyReclaimGoalMinutes(minutes) }
    }

    fun setDailyScreenTimeGoalMinutes(minutes: Int) {
        viewModelScope.launch { preferences.setDailyScreenTimeGoalMinutes(minutes) }
    }

    fun setComparisonUnit(unit: ReclaimCalculator.ComparisonUnit) {
        viewModelScope.launch { preferences.setComparisonUnit(unit) }
    }

    // --- Time Blocking & Recurring Schedules ---
    fun saveTimeBlock(
        id: Long = 0L,
        name: String,
        blockType: ScheduleBlockType,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        daysMask: Int,
        restrictedPackages: Set<String>,
        isStrict: Boolean
    ) {
        val cleanName = name.trim().ifBlank { blockType.title }
        val csv = if (blockType.restrictsApps) {
            restrictedPackages.sorted().joinToString(",")
        } else {
            ""
        }
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertFocusSession(
                FocusSessionEntity(
                    id = id,
                    name = cleanName,
                    startHour = startHour.coerceIn(0, 23),
                    startMinute = startMinute.coerceIn(0, 59),
                    endHour = endHour.coerceIn(0, 23),
                    endMinute = endMinute.coerceIn(0, 59),
                    daysMask = if (daysMask == 0) ScheduleEngine.ALL_DAYS_MASK else daysMask,
                    isEnabled = true,
                    isStrict = isStrict,
                    blockType = blockType.name,
                    restrictedPackagesCsv = csv,
                    skippedDateKey = ""
                )
            )
            reconcileScheduledBlocks()
        }
    }

    fun toggleTimeBlockEnabled(session: FocusSessionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertFocusSession(session.copy(isEnabled = !session.isEnabled))
            reconcileScheduledBlocks()
        }
    }

    fun skipTimeBlockToday(session: FocusSessionEntity) {
        val today = todayKey
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertFocusSession(session.copy(skippedDateKey = today))
            dao.upsertScheduleBlockLog(
                ScheduleBlockLogEntity(
                    id = dao.getScheduleBlockLog(session.id, today)?.id ?: 0L,
                    scheduleId = session.id,
                    dateKey = today,
                    scheduleName = session.name,
                    blockType = session.blockType,
                    plannedStartMinuteOfDay = ScheduleEngine.startMinuteOfDay(session),
                    plannedEndMinuteOfDay = ScheduleEngine.endMinuteOfDay(session),
                    status = ScheduleBlockStatus.SKIPPED,
                    recordedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteTimeBlock(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteFocusSession(id)
        }
    }

    fun markScheduleBlockCompleted(log: ScheduleBlockLogEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertScheduleBlockLog(
                log.copy(
                    status = ScheduleBlockStatus.COMPLETED,
                    recordedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    private suspend fun reconcileScheduledBlocks() {
        val schedules = dao.observeFocusSessions().first()
        val now = ZonedDateTime.now()
        val weekStart = now.toLocalDate().minusDays(6).toString()
        val existing = dao.observeScheduleBlockLogsBetween(weekStart, now.toLocalDate().toString()).first()
        val completed = dao.observeAllCompletedFocusSessions().first()
        val toInsert = ScheduleEngine.computeLogsToRecord(
            sessions = schedules,
            existingLogs = existing,
            completedFocusSessions = completed,
            now = now
        )
        for (log in toInsert) {
            dao.upsertScheduleBlockLog(log)
        }
    }

    // --- Privacy ---
    fun clearUsageHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearAllUsageLogs()
            dao.clearAllInterventions()
            dao.clearAllFocusHistory()
            dao.clearAllScheduleBlockLogs()
            refreshHealthAndUsage()
        }
    }

    fun exportPersonalData() {
        viewModelScope.launch(Dispatchers.IO) {
            val state = uiState.value
            val rules = dao.observeAllRules().first()
            val usage = dao.observeAllUsageLogs().first()
            val interventions = dao.observeAllInterventions().first()
            val focus = dao.observeAllCompletedFocusSessions().first()
            val blockLogs = dao.observeAllScheduleBlockLogs().first()
            _exportedJson.value = PersonalDataExporter.buildExportJson(
                settings = state.settings,
                rules = rules,
                usageLogs = usage,
                interventions = interventions,
                focusSessions = focus,
                scheduleBlockLogs = blockLogs
            )
        }
    }

    fun clearExportedJson() {
        _exportedJson.value = null
    }

    fun resetAnchor() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearAllRules()
            dao.clearAllUsageLogs()
            dao.clearAllInterventions()
            dao.clearAllFocusHistory()
            dao.clearAllFocusSchedules()
            dao.clearAllScheduleBlockLogs()
            preferences.resetAllPreferences()
            refreshHealthAndUsage()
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

    private data class HistorySnapshot(
        val todayLiveMillis: Long,
        val todayOpens: Int,
        val monthUsage: List<com.anchor.focus.data.local.UsageLogEntity>,
        val monthInterventions: List<InterventionLogEntity>,
        val focusSessions: List<CompletedFocusSessionEntity>
    )

    private data class FocusAndModalExtras(
        val remainingSeconds: Int,
        val lastCompleted: CompletedFocusSessionEntity?,
        val realityOverride: Boolean,
        val exportedJson: String?,
        val schedules: List<FocusSessionEntity>
    )

    private data class UiExtras(
        val circuitTripped: Boolean,
        val pinFeedback: String?,
        val pendingAction: ProtectedAction?,
        val verifyError: String?,
        val showPinSetup: Boolean
    )
}
