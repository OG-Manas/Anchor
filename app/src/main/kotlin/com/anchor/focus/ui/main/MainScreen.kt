package com.anchor.focus.ui.main

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.anchor.focus.core.permissions.PermissionHealthChecker
import com.anchor.focus.core.permissions.PermissionHealthState
import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.data.reclaim.ReclaimCalculator
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.service.LiveMonitorState
import com.anchor.focus.ui.theme.AnchorTheme
import com.anchor.focus.ui.theme.ThemeMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class AnchorTab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Rounded.Home),
    RULES("Rules", Icons.Rounded.Tune),
    SYSTEM("System", Icons.Rounded.Settings)
}

@Composable
fun MainScreen(
    onItemClick: (NavKey) -> Unit = {},
    viewModel: MainScreenViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableStateOf(AnchorTab.TODAY) }
    var editingApp by remember { mutableStateOf<AppUsageSummary?>(null) }
    var showAddAppSheet by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshHealthAndUsage()
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshHealthAndUsage()
        onPauseOrDispose { }
    }

    MainScreenContent(
        uiState = uiState,
        selectedTab = selectedTab,
        onSelectTab = { selectedTab = it },
        onToggleMaster = viewModel::toggleMasterProtection,
        onSelectBudget = viewModel::setShortFormDailyLimit,
        onEditAppRule = { editingApp = it },
        onOpenAddApp = { showAddAppSheet = true },
        onResetCircuit = viewModel::resetCircuitBreaker,
        onToggleBePresent = viewModel::toggleBePresent,
        onToggleNoScroll = viewModel::toggleNoScroll,
        onToggleBlockWholeTikTok = viewModel::toggleBlockWholeTikTok,
        onToggleStrict = viewModel::toggleStrictMode,
        onOpenPinSetup = viewModel::requestPinSetupOrUpdate,
        onGrantUsage = { context.startActivity(PermissionHealthChecker.usageAccessIntent(context)) },
        onGrantAccessibility = { context.startActivity(PermissionHealthChecker.accessibilitySettingsIntent()) },
        onGrantBattery = { context.startActivity(PermissionHealthChecker.batteryOptimizationIntent(context)) },
        onGrantNotifications = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onSetThemeMode = viewModel::setThemeMode,
        onSetReclaimGoal = viewModel::setDailyReclaimGoalMinutes,
        onSetComparisonUnit = viewModel::setComparisonUnit,
        onToggleInspector = viewModel::toggleNodeInspector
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
}

@Composable
private fun MainScreenContent(
    uiState: DashboardUiState,
    selectedTab: AnchorTab,
    onSelectTab: (AnchorTab) -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onSelectBudget: (Int) -> Unit,
    onEditAppRule: (AppUsageSummary) -> Unit,
    onOpenAddApp: () -> Unit,
    onResetCircuit: () -> Unit,
    onToggleBePresent: (Boolean) -> Unit,
    onToggleNoScroll: (Boolean) -> Unit,
    onToggleBlockWholeTikTok: (Boolean) -> Unit,
    onToggleStrict: (Boolean) -> Unit,
    onOpenPinSetup: () -> Unit,
    onGrantUsage: () -> Unit,
    onGrantAccessibility: () -> Unit,
    onGrantBattery: () -> Unit,
    onGrantNotifications: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetReclaimGoal: (Int) -> Unit,
    onSetComparisonUnit: (ReclaimCalculator.ComparisonUnit) -> Unit,
    onToggleInspector: (Boolean) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    AnchorTab.entries.forEach { tab ->
                        val selected = selectedTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { onSelectTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Crossfade(
                targetState = selectedTab,
                animationSpec = tween(durationMillis = 180),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
                label = "tabCrossfade"
            ) { tab ->
                when (tab) {
                    AnchorTab.TODAY -> TodayTab(
                        uiState = uiState,
                        onToggleMaster = onToggleMaster,
                        onSelectBudget = onSelectBudget,
                        onResetCircuit = onResetCircuit,
                        onOpenRulesTab = { onSelectTab(AnchorTab.RULES) },
                        onOpenSystemTab = { onSelectTab(AnchorTab.SYSTEM) }
                    )

                    AnchorTab.RULES -> RulesTab(
                        uiState = uiState,
                        onToggleBePresent = onToggleBePresent,
                        onToggleNoScroll = onToggleNoScroll,
                        onToggleBlockWholeTikTok = onToggleBlockWholeTikTok,
                        onToggleStrict = onToggleStrict,
                        onOpenPinSetup = onOpenPinSetup,
                        onEditAppRule = onEditAppRule,
                        onOpenAddApp = onOpenAddApp,
                        onOpenSystemTab = { onSelectTab(AnchorTab.SYSTEM) }
                    )

                    AnchorTab.SYSTEM -> SystemTab(
                        uiState = uiState,
                        onGrantUsage = onGrantUsage,
                        onGrantAccessibility = onGrantAccessibility,
                        onGrantBattery = onGrantBattery,
                        onGrantNotifications = onGrantNotifications,
                        onSetThemeMode = onSetThemeMode,
                        onSetReclaimGoal = onSetReclaimGoal,
                        onSetComparisonUnit = onSetComparisonUnit,
                        onToggleInspector = onToggleInspector
                    )
                }
            }
        }
    }
}

// ==========================================
// TAB 1: TODAY
// ==========================================

@Composable
private fun TodayTab(
    uiState: DashboardUiState,
    onToggleMaster: (Boolean) -> Unit,
    onSelectBudget: (Int) -> Unit,
    onResetCircuit: () -> Unit,
    onOpenRulesTab: () -> Unit,
    onOpenSystemTab: () -> Unit
) {
    val guardActive = uiState.settings.masterProtectionEnabled && uiState.monitorState.foregroundServiceRunning
    var showMethodologyDialog by remember { mutableStateOf(false) }
    val todayLabel = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    }
    val todayNightMillis = uiState.weeklyStats.lastOrNull()?.nightScreenTimeMillis ?: 0L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item(key = "today_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Anchor",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = todayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                GuardStatusPill(
                    active = guardActive,
                    onToggle = { onToggleMaster(!guardActive) }
                )
            }
        }

        if (uiState.circuitBreakerTripped) {
            item(key = "circuit_breaker_banner") {
                WarningBanner(
                    title = "Protection paused",
                    subtitle = "Safety breaker triggered after rapid crashes",
                    actionLabel = "Resume",
                    onAction = onResetCircuit
                )
            }
        }

        if (!uiState.permissions.allCoreGranted) {
            item(key = "setup_banner") {
                WarningBanner(
                    title = "Finish setup (${uiState.permissions.coreReadyCount}/3)",
                    subtitle = "Grant remaining permissions to enable blocking",
                    actionLabel = "Setup",
                    onAction = onOpenSystemTab
                )
            }
        }

        item(key = "reclaim_orb") {
            ReclaimedTimeOrbCard(
                overview = uiState.reclaimOverview,
                comparisonUnit = uiState.settings.comparisonUnit,
                onShowMethodology = { showMethodologyDialog = true }
            )
        }

        item(key = "screen_time_summary") {
            ScreenTimeSummaryCard(
                usageAccessGranted = uiState.permissions.usageAccessGranted,
                overview = uiState.reclaimOverview,
                nightMillis = todayNightMillis,
                onOpenSystemTab = onOpenSystemTab
            )
        }

        item(key = "hero_budget") {
            HeroBudgetModule(
                limitMins = uiState.settings.shortFormDailyLimitMinutes,
                usedSecs = uiState.settings.shortFormUsedSecondsToday,
                exhausted = uiState.settings.isShortFormBudgetExhausted,
                onSelectBudget = onSelectBudget
            )
        }

        item(key = "most_used_today") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Most Used Today",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (uiState.permissions.usageAccessGranted && uiState.topApps.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenRulesTab,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Manage", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                if (!uiState.permissions.usageAccessGranted) {
                    AnchorCard {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Enable Usage Access to view screen time",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onOpenSystemTab,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Enable", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                } else if (uiState.topApps.isEmpty()) {
                    AnchorCard {
                        Text(
                            text = "No app activity recorded yet today.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                } else {
                    val topFour = uiState.topApps.take(4)
                    val maxMinutes = topFour.maxOfOrNull { it.foregroundMinutes } ?: 1
                    AnchorCard {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            topFour.forEachIndexed { index, app ->
                                val rule = uiState.appRulesByPackage[app.packageName]
                                val ruleMode = when {
                                    rule?.isBlocked == true -> AppRuleMode.BLOCKED
                                    (rule?.dailyLimitMinutes ?: 0) > 0 -> AppRuleMode.DAILY_LIMIT
                                    (rule?.breathingDelaySeconds ?: 0) > 0 -> AppRuleMode.TIME_BOX
                                    else -> AppRuleMode.OFF
                                }
                                AppUsageInsightRow(
                                    app = app,
                                    maxMinutes = maxMinutes,
                                    ruleMode = ruleMode,
                                    dailyLimitMinutes = rule?.dailyLimitMinutes ?: 0
                                )
                                if (index < topFour.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 18.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "weekly_chart") {
            WeeklyReclaimChartCard(weeklyStats = uiState.weeklyStats)
        }

        item(key = "anchor_activity") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Anchor Activity",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                AnchorActivityCard(interventions = uiState.todayInterventions)
            }
        }
    }

    if (showMethodologyDialog) {
        AlertDialog(
            onDismissRequest = { showMethodologyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("How Reclaim Is Estimated") },
            text = {
                Text(
                    text = "Reclaimed time is a conservative estimate, not a measured screen-time deduction.\n\n" +
                        "\u2022 Stepping back from a BePresent prompt adds +5m.\n" +
                        "\u2022 Stepping back from a NoScroll boundary adds +7m.\n" +
                        "\u2022 Continuing into an app adds 0m.\n\n" +
                        "Actual screen time is tracked separately from Android Usage Events.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { showMethodologyDialog = false }) {
                    Text("Got it", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

// ==========================================
// TAB 2: RULES
// ==========================================

@Composable
private fun RulesTab(
    uiState: DashboardUiState,
    onToggleBePresent: (Boolean) -> Unit,
    onToggleNoScroll: (Boolean) -> Unit,
    onToggleBlockWholeTikTok: (Boolean) -> Unit,
    onToggleStrict: (Boolean) -> Unit,
    onOpenPinSetup: () -> Unit,
    onEditAppRule: (AppUsageSummary) -> Unit,
    onOpenAddApp: () -> Unit,
    onOpenSystemTab: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item(key = "rules_header") {
            Text(
                text = "Focus Rules",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item(key = "core_rules") {
            AnchorCard {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    RuleToggleRow(
                        title = "Time-Boxed Prompts",
                        subtitle = "Ask 2m, 5m, or 10m before opening",
                        checked = uiState.settings.bePresentEnabled,
                        onCheckedChange = onToggleBePresent
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    RuleToggleRow(
                        title = "Short-Form Blocker",
                        subtitle = "Block Reels, Shorts & Spotlight feeds",
                        checked = uiState.settings.noScrollEnabled,
                        onCheckedChange = onToggleNoScroll
                    )
                    if (uiState.settings.noScrollEnabled) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                        RuleToggleRow(
                            title = "TikTok Full-App Block",
                            subtitle = "TikTok is feed-only; blocks entire app",
                            checked = uiState.settings.blockWholeTikTokEnabled,
                            onCheckedChange = onToggleBlockWholeTikTok
                        )
                    }
                }
            }
        }

        item(key = "strict_mode") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Strict Mode",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                AnchorCard {
                    Column(modifier = Modifier.padding(bottom = 16.dp)) {
                        RuleToggleRow(
                            title = "PIN Lock",
                            subtitle = if (uiState.settings.hasPinConfigured) {
                                "Require PIN to disable protection"
                            } else {
                                "Set a PIN first to enable"
                            },
                            checked = uiState.settings.strictModeEnabled,
                            enabled = uiState.settings.hasPinConfigured,
                            onCheckedChange = onToggleStrict
                        )

                        if (uiState.pinFeedback != null) {
                            Text(
                                text = uiState.pinFeedback,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                            )
                        }

                        Button(
                            onClick = onOpenPinSetup,
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(top = 6.dp)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(if (uiState.settings.hasPinConfigured) "Change PIN" else "Set PIN")
                        }
                    }
                }
            }
        }

        item(key = "app_timebox_list") {
            val appList = uiState.distractingApps.ifEmpty { uiState.topApps }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "App Controls",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Distracting apps \u2022 Tap to set Prompt, Limit, or Block",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onOpenAddApp,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Add app", color = MaterialTheme.colorScheme.primary)
                    }
                }

                if (appList.isEmpty()) {
                    AnchorCard {
                        Text(
                            text = "No distracting apps detected yet. Tap \"Add app\" to pick one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                } else {
                    AnchorCard {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            appList.forEachIndexed { index, app ->
                                val rule = uiState.appRulesByPackage[app.packageName]
                                val ruleMode = when {
                                    rule?.isBlocked == true -> AppRuleMode.BLOCKED
                                    (rule?.dailyLimitMinutes ?: 0) > 0 -> AppRuleMode.DAILY_LIMIT
                                    (rule?.breathingDelaySeconds ?: 0) > 0 -> AppRuleMode.TIME_BOX
                                    else -> AppRuleMode.OFF
                                }
                                AppUsageRow(
                                    app = app,
                                    ruleMode = ruleMode,
                                    dailyLimitMinutes = rule?.dailyLimitMinutes ?: 0,
                                    onEditRule = { onEditAppRule(app) }
                                )
                                if (index < appList.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 18.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 3: SYSTEM
// ==========================================

@Composable
private fun SystemTab(
    uiState: DashboardUiState,
    onGrantUsage: () -> Unit,
    onGrantAccessibility: () -> Unit,
    onGrantBattery: () -> Unit,
    onGrantNotifications: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetReclaimGoal: (Int) -> Unit,
    onSetComparisonUnit: (ReclaimCalculator.ComparisonUnit) -> Unit,
    onToggleInspector: (Boolean) -> Unit
) {
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item(key = "system_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "System",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "100% offline • ${uiState.permissions.coreReadyCount}/3 permissions ready",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "permissions_card") {
            val showNotifications =
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.permissions.notificationGranted

            AnchorCard {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    PermissionRow(
                        icon = Icons.Rounded.QueryStats,
                        title = "Usage Access",
                        description = "Tracks daily app time",
                        granted = uiState.permissions.usageAccessGranted,
                        onClick = onGrantUsage
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    PermissionRow(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Service",
                        description = "Detects Reels & Shorts",
                        granted = uiState.permissions.accessibilityEnabled,
                        onClick = onGrantAccessibility
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    PermissionRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Battery Exemption",
                        description = "Keeps guard active",
                        granted = uiState.permissions.batteryOptimizationIgnored,
                        onClick = onGrantBattery
                    )
                    if (showNotifications) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                        PermissionRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Notifications",
                            description = "Shows active guard status",
                            granted = false,
                            onClick = onGrantNotifications
                        )
                    }
                }
            }
        }

        item(key = "reclaim_preferences_card") {
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Daily Reclaim Goal",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Target minutes of intentional time returned per day",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 30, 45, 60).forEach { mins ->
                            val selected = uiState.settings.dailyReclaimGoalMinutes == mins
                            FilterChip(
                                selected = selected,
                                onClick = { onSetReclaimGoal(mins) },
                                label = { Text("${mins}m") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Comparison Unit",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Used on the Today Reclaim Orb",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReclaimCalculator.ComparisonUnit.entries.forEach { unit ->
                            val selected = uiState.settings.comparisonUnit == unit
                            FilterChip(
                                selected = selected,
                                onClick = { onSetComparisonUnit(unit) },
                                label = { Text(unit.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "appearance_card") {
            val currentMode = uiState.settings.themeMode
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Appearance",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when (currentMode) {
                                ThemeMode.SYSTEM -> "Follows device theme"
                                ThemeMode.LIGHT -> "Warm Ivory light mode"
                                ThemeMode.DARK -> "Deep Charcoal dark mode"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = currentMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        item(key = "advanced_diagnostics") {
            AnchorCard {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = if (advancedExpanded) "Collapse diagnostics" else "Expand diagnostics"
                            ) { advancedExpanded = !advancedExpanded }
                            .semantics(mergeDescendants = true) {
                                stateDescription = if (advancedExpanded) "Expanded" else "Collapsed"
                            }
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Advanced Diagnostics",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Service state & Node Inspector",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = advancedExpanded) {
                        Column(modifier = Modifier.padding(bottom = 14.dp)) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 18.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                            Column(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Accessibility: ${if (uiState.monitorState.accessibilityConnected) "Connected" else "Waiting"} • Events: ${uiState.monitorState.eventsProcessedCount}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Foreground: ${uiState.monitorState.currentForegroundPackage ?: "—"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (uiState.monitorState.lastBlockedEvent != null) {
                                    Text(
                                        text = "Last block: ${uiState.monitorState.lastBlockedEvent}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }

                            RuleToggleRow(
                                title = "Node Inspector",
                                subtitle = "Capture active Reels/Shorts view IDs",
                                checked = uiState.settings.nodeInspectorEnabled,
                                onCheckedChange = onToggleInspector
                            )

                            if (uiState.settings.nodeInspectorEnabled && uiState.monitorState.inspectedViewIds.isNotEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp)
                                        .padding(top = 6.dp)
                                ) {
                                    Text(
                                        text = uiState.monitorState.inspectedViewIds.joinToString(", "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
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
    topApps = listOf(
        AppUsageSummary(packageName = "com.instagram.android", appName = "Instagram", foregroundMinutes = 42, foregroundMillis = 42 * 60_000L),
        AppUsageSummary(packageName = "com.google.android.youtube", appName = "YouTube", foregroundMinutes = 68, foregroundMillis = 68 * 60_000L)
    )
)

@Preview(name = "Today - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun MainScreenDarkPreview() {
    AnchorTheme(darkTheme = true) {
        MainScreenContent(
            uiState = previewUiState(),
            selectedTab = AnchorTab.TODAY,
            onSelectTab = {},
            onToggleMaster = {},
            onSelectBudget = {},
            onEditAppRule = {},
            onOpenAddApp = {},
            onResetCircuit = {},
            onToggleBePresent = {},
            onToggleNoScroll = {},
            onToggleBlockWholeTikTok = {},
            onToggleStrict = {},
            onOpenPinSetup = {},
            onGrantUsage = {},
            onGrantAccessibility = {},
            onGrantBattery = {},
            onGrantNotifications = {},
            onSetThemeMode = {},
            onSetReclaimGoal = {},
            onSetComparisonUnit = {},
            onToggleInspector = {}
        )
    }
}

@Preview(name = "Today - Light", uiMode = Configuration.UI_MODE_NIGHT_NO, showBackground = true)
@Composable
private fun MainScreenLightPreview() {
    AnchorTheme(darkTheme = false) {
        MainScreenContent(
            uiState = previewUiState(),
            selectedTab = AnchorTab.TODAY,
            onSelectTab = {},
            onToggleMaster = {},
            onSelectBudget = {},
            onEditAppRule = {},
            onOpenAddApp = {},
            onResetCircuit = {},
            onToggleBePresent = {},
            onToggleNoScroll = {},
            onToggleBlockWholeTikTok = {},
            onToggleStrict = {},
            onOpenPinSetup = {},
            onGrantUsage = {},
            onGrantAccessibility = {},
            onGrantBattery = {},
            onGrantNotifications = {},
            onSetThemeMode = {},
            onSetReclaimGoal = {},
            onSetComparisonUnit = {},
            onToggleInspector = {}
        )
    }
}
