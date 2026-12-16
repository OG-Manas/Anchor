package com.anchor.focus.ui.main

import android.Manifest
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.anchor.focus.core.permissions.PermissionHealthChecker
import com.anchor.focus.core.permissions.PermissionHealthState
import com.anchor.focus.data.local.FocusSessionEntity
import com.anchor.focus.data.local.ScheduleBlockLogEntity
import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.data.reclaim.ReclaimCalculator
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.service.FocusMode
import com.anchor.focus.service.FocusTimerStyle
import com.anchor.focus.service.LiveMonitorState
import com.anchor.focus.service.ScheduleBlockType
import com.anchor.focus.ui.design.AnchorBottomNavigation
import com.anchor.focus.ui.design.AnchorNavigationItem
import com.anchor.focus.ui.theme.AnchorTheme
import com.anchor.focus.ui.theme.ThemeMode

internal enum class AnchorTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    FOCUS("Focus", Icons.Rounded.Timer),
    PLAN("Plan", Icons.Rounded.EventNote),
    BLOCKS("Blocks", Icons.Rounded.Block)
}

@Composable
fun MainScreen(
    onItemClick: (NavKey) -> Unit = {},
    viewModel: MainScreenViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(AnchorTab.HOME) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var openScrollBlockingDirectly by rememberSaveable { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<AppUsageSummary?>(null) }
    var showAddAppSheet by remember { mutableStateOf(false) }
    var showWeeklyRecap by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshHealthAndUsage()
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshHealthAndUsage()
        onPauseOrDispose { }
    }

    val showRealityCheck = !uiState.settings.hasCompletedRealityCheck || uiState.showRealityCheckOverride
    if (showRealityCheck) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.widthIn(max = 600.dp)) {
                    RealityCheckFlow(
                        initialGoalMinutes = uiState.settings.dailyReclaimGoalMinutes,
                        initialUnit = uiState.settings.comparisonUnit,
                        initialShortFormMinutes = uiState.settings.shortFormDailyLimitMinutes,
                        canDismiss = uiState.settings.hasCompletedRealityCheck,
                        permissions = uiState.permissions,
                        onGrantUsage = { context.startActivity(PermissionHealthChecker.usageAccessIntent(context)) },
                        onGrantAccessibility = { context.startActivity(PermissionHealthChecker.accessibilitySettingsIntent()) },
                        onGrantBattery = { context.startActivity(PermissionHealthChecker.batteryOptimizationIntent(context)) },
                        onGrantNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onDismiss = viewModel::dismissRealityCheckReplay,
                        onComplete = viewModel::completeRealityCheck
                    )
                }
            }
        }
        return
    }

    MainScreenContent(
        uiState = uiState,
        selectedTab = selectedTab,
        showSettings = showSettings,
        openScrollBlockingInitially = openScrollBlockingDirectly,
        onSelectTab = {
            showSettings = false
            openScrollBlockingDirectly = false
            selectedTab = it
        },
        onOpenSettings = {
            openScrollBlockingDirectly = false
            showSettings = true
        },
        onOpenScrollBlocking = {
            openScrollBlockingDirectly = true
            showSettings = true
        },
        onCloseSettings = {
            showSettings = false
            openScrollBlockingDirectly = false
        },
        onToggleMaster = viewModel::toggleMasterProtection,
        onPauseProtection = viewModel::pauseProtectionForMinutes,
        onResumeProtection = viewModel::resumeProtectionNow,
        onSelectBudget = viewModel::setShortFormDailyLimit,
        onSetDailyScreenTimeGoal = viewModel::setDailyScreenTimeGoalMinutes,
        onToggleBePresent = viewModel::toggleBePresent,
        onToggleNoScroll = viewModel::toggleNoScroll,
        onToggleBlockWholeTikTok = viewModel::toggleBlockWholeTikTok,
        onToggleScrollPlatform = viewModel::toggleScrollPlatform,
        onAddBlockedWebsite = viewModel::addBlockedWebsite,
        onRemoveBlockedWebsite = viewModel::removeBlockedWebsite,
        onToggleStrict = viewModel::toggleStrictMode,
        onOpenPinSetup = viewModel::requestPinSetupOrUpdate,
        onEditAppRule = { editingApp = it },
        onOpenAddApp = { showAddAppSheet = true },
        onResetCircuit = viewModel::resetCircuitBreaker,
        onStartScheduledFocus = viewModel::startFocusFromSchedule,
        onStartFocus = { mode, style, mins, subject, task, pkgs ->
            viewModel.startFocusSession(mode, style, mins, subject, task, pkgs)
        },
        onTogglePauseFocus = viewModel::togglePauseFocusSession,
        onFinishStopwatch = viewModel::finishFocusStopwatch,
        onEndFocusEarly = viewModel::endFocusSessionEarly,
        onSaveReflection = viewModel::saveFocusReflection,
        onDismissCompletedFocus = viewModel::dismissCompletedFocus,
        onSaveTimeBlock = viewModel::saveTimeBlock,
        onToggleTimeBlock = viewModel::toggleTimeBlockEnabled,
        onSkipTimeBlockToday = viewModel::skipTimeBlockToday,
        onDeleteTimeBlock = viewModel::deleteTimeBlock,
        onMarkScheduleCompleted = viewModel::markScheduleBlockCompleted,
        onOpenWeeklyRecap = { showWeeklyRecap = true },
        onReplayRealityCheck = viewModel::replayRealityCheck,
        onSetReclaimGoal = viewModel::setDailyReclaimGoalMinutes,
        onSetComparisonUnit = viewModel::setComparisonUnit,
        onSetThemeMode = viewModel::setThemeMode,
        onGrantUsage = { context.startActivity(PermissionHealthChecker.usageAccessIntent(context)) },
        onGrantAccessibility = { context.startActivity(PermissionHealthChecker.accessibilitySettingsIntent()) },
        onGrantBattery = { context.startActivity(PermissionHealthChecker.batteryOptimizationIntent(context)) },
        onGrantNotifications = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onOpenAppSettings = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            )
            context.startActivity(intent)
        },
        onToggleInspector = viewModel::toggleNodeInspector,
        onExportData = viewModel::exportPersonalData,
        onClearHistory = viewModel::clearUsageHistory,
        onResetAnchor = viewModel::resetAnchor
    )

    if (uiState.showPinSetupDialog) {
        PinSetupDialog(
            onDismiss = viewModel::dismissPinSetupDialog,
            onSave = viewModel::saveStrictPin
        )
    }

    if (uiState.pendingProtectedAction != null) {
        VerifyPinDialog(
            errorMessage = uiState.pinVerifyError,
            onDismiss = viewModel::dismissPinVerifyDialog,
            onVerify = viewModel::confirmProtectedActionWithPin
        )
    }

    val activeEditingApp = editingApp
    if (activeEditingApp != null) {
        val rule = uiState.appRulesByPackage[activeEditingApp.packageName]
        val currentMode = when {
            rule?.isBlocked == true -> AppRuleMode.BLOCKED
            (rule?.dailyLimitMinutes ?: 0) > 0 -> AppRuleMode.DAILY_LIMIT
            (rule?.breathingDelaySeconds ?: 0) > 0 -> AppRuleMode.TIME_BOX
            else -> AppRuleMode.OFF
        }
        AppRuleEditorSheet(
            app = activeEditingApp,
            currentMode = currentMode,
            currentDailyLimitMinutes = rule?.dailyLimitMinutes ?: 30,
            onDismiss = { editingApp = null },
            onSave = { mode, limitMins ->
                editingApp = null
                viewModel.setAppRuleConfig(activeEditingApp, mode, limitMins)
            }
        )
    }

    if (showAddAppSheet) {
        AddDistractingAppSheet(
            distractingApps = uiState.distractingApps,
            allLaunchableApps = uiState.allLaunchableApps,
            onDismiss = { showAddAppSheet = false },
            onSelectApp = { selected ->
                showAddAppSheet = false
                editingApp = selected
            }
        )
    }

    if (showWeeklyRecap) {
        WeeklyRecapDialog(
            uiState = uiState,
            onDismiss = { showWeeklyRecap = false }
        )
    }

    val exportedJson = uiState.exportedJson
    if (exportedJson != null) {
        AlertDialog(
            onDismissRequest = viewModel::clearExportedJson,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Exported Personal Data") },
            text = {
                Text(
                    text = exportedJson.take(900) + if (exportedJson.length > 900) "\n\n...(${exportedJson.length} chars total)" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "Anchor Personal Data Export")
                            putExtra(Intent.EXTRA_TEXT, exportedJson)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Anchor Export"))
                        viewModel.clearExportedJson()
                    }
                ) {
                    Text("Share JSON")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::clearExportedJson) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
internal fun MainScreenContent(
    uiState: DashboardUiState,
    selectedTab: AnchorTab,
    showSettings: Boolean = false,
    openScrollBlockingInitially: Boolean = false,
    onSelectTab: (AnchorTab) -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenScrollBlocking: () -> Unit = {},
    onCloseSettings: () -> Unit = {},
    onToggleMaster: (Boolean) -> Unit,
    onPauseProtection: (Int) -> Unit,
    onResumeProtection: () -> Unit,
    onSelectBudget: (Int) -> Unit,
    onSetDailyScreenTimeGoal: (Int) -> Unit,
    onToggleBePresent: (Boolean) -> Unit,
    onToggleNoScroll: (Boolean) -> Unit,
    onToggleBlockWholeTikTok: (Boolean) -> Unit,
    onToggleScrollPlatform: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onAddBlockedWebsite: (String) -> Unit = {},
    onRemoveBlockedWebsite: (String) -> Unit = {},
    onToggleStrict: (Boolean) -> Unit,
    onOpenPinSetup: () -> Unit,
    onEditAppRule: (AppUsageSummary) -> Unit,
    onOpenAddApp: () -> Unit,
    onResetCircuit: () -> Unit,
    onStartScheduledFocus: (FocusSessionEntity) -> Unit = {},
    onStartFocus: (FocusMode, FocusTimerStyle, Int, String, String, Set<String>) -> Unit,
    onTogglePauseFocus: () -> Unit,
    onFinishStopwatch: () -> Unit,
    onEndFocusEarly: () -> Unit,
    onSaveReflection: (Long, String) -> Unit,
    onDismissCompletedFocus: () -> Unit,
    onSaveTimeBlock: (Long, String, ScheduleBlockType, Int, Int, Int, Int, Int, Set<String>, Boolean) -> Unit,
    onToggleTimeBlock: (FocusSessionEntity) -> Unit,
    onSkipTimeBlockToday: (FocusSessionEntity) -> Unit,
    onDeleteTimeBlock: (Long) -> Unit,
    onMarkScheduleCompleted: (ScheduleBlockLogEntity) -> Unit,
    onOpenWeeklyRecap: () -> Unit,
    onReplayRealityCheck: () -> Unit,
    onSetReclaimGoal: (Int) -> Unit,
    onSetComparisonUnit: (ReclaimCalculator.ComparisonUnit) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onGrantUsage: () -> Unit,
    onGrantAccessibility: () -> Unit,
    onGrantBattery: () -> Unit,
    onGrantNotifications: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleInspector: (Boolean) -> Unit,
    onExportData: () -> Unit,
    onClearHistory: () -> Unit,
    onResetAnchor: () -> Unit
) {
    val navItems = remember {
        AnchorTab.entries.map { tab ->
            AnchorNavigationItem(id = tab.name, label = tab.label, icon = tab.icon)
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!showSettings) {
                AnchorBottomNavigation(
                    items = navItems,
                    selectedId = selectedTab.name,
                    onSelect = { id ->
                        AnchorTab.entries.firstOrNull { it.name == id }?.let(onSelectTab)
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (showSettings) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                ) {
                    SettingsScreen(
                        uiState = uiState,
                        openScrollBlockingInitially = openScrollBlockingInitially,
                        onBack = onCloseSettings,
                        onToggleMaster = onToggleMaster,
                        onPauseProtection = onPauseProtection,
                        onResumeProtection = onResumeProtection,
                        onSelectBudget = onSelectBudget,
                        onSetDailyScreenTimeGoal = onSetDailyScreenTimeGoal,
                        onToggleBePresent = onToggleBePresent,
                        onToggleNoScroll = onToggleNoScroll,
                        onToggleBlockWholeTikTok = onToggleBlockWholeTikTok,
                        onToggleScrollPlatform = onToggleScrollPlatform,
                        onToggleStrict = onToggleStrict,
                        onOpenPinSetup = onOpenPinSetup,
                        onEditAppRule = onEditAppRule,
                        onOpenAddApp = onOpenAddApp,
                        onReplayRealityCheck = onReplayRealityCheck,
                        onSetReclaimGoal = onSetReclaimGoal,
                        onSetComparisonUnit = onSetComparisonUnit,
                        onSetThemeMode = onSetThemeMode,
                        onGrantUsage = onGrantUsage,
                        onGrantAccessibility = onGrantAccessibility,
                        onGrantBattery = onGrantBattery,
                        onGrantNotifications = onGrantNotifications,
                        onOpenAppSettings = onOpenAppSettings,
                        onToggleInspector = onToggleInspector,
                        onExportData = onExportData,
                        onClearHistory = onClearHistory,
                        onResetAnchor = onResetAnchor,
                        onOpenPlanTab = { onSelectTab(AnchorTab.PLAN) },
                        onOpenFocusTab = { onSelectTab(AnchorTab.FOCUS) }
                    )
                }
            } else {
                Crossfade(
                    targetState = selectedTab,
                    animationSpec = tween(durationMillis = 180),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize(),
                    label = "tabCrossfade"
                ) { tab ->
                    when (tab) {
                        AnchorTab.HOME -> HomeTab(
                            uiState = uiState,
                            onToggleMaster = onToggleMaster,
                            onEditAppRule = onEditAppRule,
                            onResetCircuit = onResetCircuit,
                            onStartScheduledFocus = onStartScheduledFocus,
                            onOpenFocusTab = { onSelectTab(AnchorTab.FOCUS) },
                            onOpenPlanTab = { onSelectTab(AnchorTab.PLAN) },
                            onOpenMeTab = onOpenWeeklyRecap,
                            onOpenSettings = onOpenSettings,
                            onOpenScrollBlocking = onOpenScrollBlocking
                        )

                        AnchorTab.FOCUS -> FocusTab(
                            uiState = uiState,
                            onStartFocus = onStartFocus,
                            onTogglePauseFocus = onTogglePauseFocus,
                            onFinishStopwatch = onFinishStopwatch,
                            onEndFocusEarly = onEndFocusEarly,
                            onSaveReflection = onSaveReflection,
                            onDismissCompletedFocus = onDismissCompletedFocus
                        )

                        AnchorTab.PLAN -> PlanTab(
                            uiState = uiState,
                            onStartScheduledFocus = onStartScheduledFocus,
                            onOpenFocusTab = { onSelectTab(AnchorTab.FOCUS) },
                            onSaveTimeBlock = onSaveTimeBlock,
                            onToggleTimeBlock = onToggleTimeBlock,
                            onSkipTimeBlockToday = onSkipTimeBlockToday,
                            onDeleteTimeBlock = onDeleteTimeBlock,
                            onMarkScheduleCompleted = onMarkScheduleCompleted
                        )

                        AnchorTab.BLOCKS -> BlocksTab(
                            uiState = uiState,
                            onEditAppRule = onEditAppRule,
                            onOpenAddApp = onOpenAddApp,
                            onToggleNoScroll = onToggleNoScroll,
                            onSelectBudget = onSelectBudget,
                            onToggleScrollPlatform = onToggleScrollPlatform,
                            onAddBlockedWebsite = onAddBlockedWebsite,
                            onRemoveBlockedWebsite = onRemoveBlockedWebsite,
                            onOpenSettings = onOpenSettings
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// PREVIEWS (Dark & Light)
// ==========================================

private fun previewUiState(): DashboardUiState = DashboardUiState(
    settings = AnchorSettings(
        masterProtectionEnabled = true,
        hasCompletedRealityCheck = true,
        shortFormDailyLimitMinutes = 10,
        shortFormUsedSecondsToday = 225,
        bePresentEnabled = true,
        noScrollEnabled = true
    ),
    permissions = PermissionHealthState(
        usageAccessGranted = true,
        accessibilityEnabled = true,
        batteryOptimizationIgnored = true,
        notificationGranted = true
    ),
    monitorState = LiveMonitorState(
        foregroundServiceRunning = true,
        accessibilityConnected = true
    ),
    reclaimOverview = ReclaimCalculator.computeOverview(
        todayActualMillis = 110 * 60_000L,
        todayReclaimedSeconds = 22 * 60,
        dailyGoalMinutes = 30,
        priorDaysActualMillis = List(7) { 135 * 60_000L },
        dailyScreenTimeGoalMinutes = 120
    ),
    totalOpensToday = 29,
    topApps = listOf(
        AppUsageSummary("com.instagram.android", "Instagram", 42, 42 * 60_000L, 18),
        AppUsageSummary("com.google.android.youtube", "YouTube", 68, 68 * 60_000L, 11)
    )
)

@Preview(name = "Today - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun MainScreenDarkPreview() {
    AnchorTheme(themeMode = ThemeMode.DARK) {
        PreviewHost()
    }
}

@Preview(name = "Today - Light", uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
private fun MainScreenLightPreview() {
    AnchorTheme(themeMode = ThemeMode.LIGHT) {
        PreviewHost()
    }
}

@Composable
private fun PreviewHost() {
    MainScreenContent(
        uiState = previewUiState(),
        selectedTab = AnchorTab.HOME,
        onSelectTab = {},
        onToggleMaster = {},
        onPauseProtection = {},
        onResumeProtection = {},
        onSelectBudget = {},
        onSetDailyScreenTimeGoal = {},
        onToggleBePresent = {},
        onToggleNoScroll = {},
        onToggleBlockWholeTikTok = {},
        onToggleStrict = {},
        onOpenPinSetup = {},
        onEditAppRule = {},
        onOpenAddApp = {},
        onResetCircuit = {},
        onStartFocus = { _, _, _, _, _, _ -> },
        onTogglePauseFocus = {},
        onFinishStopwatch = {},
        onEndFocusEarly = {},
        onSaveReflection = { _, _ -> },
        onDismissCompletedFocus = {},
        onSaveTimeBlock = { _, _, _, _, _, _, _, _, _, _ -> },
        onToggleTimeBlock = {},
        onSkipTimeBlockToday = {},
        onDeleteTimeBlock = {},
        onMarkScheduleCompleted = {},
        onOpenWeeklyRecap = {},
        onReplayRealityCheck = {},
        onSetReclaimGoal = {},
        onSetComparisonUnit = {},
        onSetThemeMode = {},
        onGrantUsage = {},
        onGrantAccessibility = {},
        onGrantBattery = {},
        onGrantNotifications = {},
        onOpenAppSettings = {},
        onToggleInspector = {},
        onExportData = {},
        onClearHistory = {},
        onResetAnchor = {}
    )
}
