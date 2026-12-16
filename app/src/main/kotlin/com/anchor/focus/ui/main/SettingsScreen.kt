package com.anchor.focus.ui.main

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.anchor.focus.BuildConfig
import com.anchor.focus.data.reclaim.ReclaimCalculator
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.ui.design.AnchorCard
import com.anchor.focus.ui.design.AnchorPresets
import com.anchor.focus.ui.theme.AnchorSpacing
import com.anchor.focus.ui.theme.ThemeMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun SettingsScreen(
    uiState: DashboardUiState,
    openScrollBlockingInitially: Boolean = false,
    onBack: () -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onPauseProtection: (Int) -> Unit,
    onResumeProtection: () -> Unit,
    onSelectBudget: (Int) -> Unit,
    onSetDailyScreenTimeGoal: (Int) -> Unit,
    onToggleBePresent: (Boolean) -> Unit,
    onToggleNoScroll: (Boolean) -> Unit,
    onToggleBlockWholeTikTok: (Boolean) -> Unit,
    onToggleScrollPlatform: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onToggleStrict: (Boolean) -> Unit,
    onOpenPinSetup: () -> Unit,
    onEditAppRule: (AppUsageSummary) -> Unit,
    onOpenAddApp: () -> Unit,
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
    onResetAnchor: () -> Unit,
    onOpenPlanTab: () -> Unit,
    onOpenFocusTab: () -> Unit
) {
    var diagnosticsExpanded by rememberSaveable { mutableStateOf(false) }
    var showScrollBlocking by rememberSaveable(openScrollBlockingInitially) {
        mutableStateOf(openScrollBlockingInitially)
    }
    var confirmAction by remember { mutableStateOf<String?>(null) }
    val settings = uiState.settings
    val isPaused = settings.isProtectionPausedNow()

    if (showScrollBlocking) {
        ScrollBlockingSettingsContent(
            uiState = uiState,
            onBack = {
                if (openScrollBlockingInitially) onBack() else showScrollBlocking = false
            },
            onToggleNoScroll = onToggleNoScroll,
            onToggleBlockWholeTikTok = onToggleBlockWholeTikTok,
            onToggleScrollPlatform = onToggleScrollPlatform,
            onSelectBudget = onSelectBudget,
            onToggleInspector = onToggleInspector,
            onGrantAccessibility = onGrantAccessibility
        )
        return
    }

    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back"
                )
            }
            Column(modifier = Modifier.padding(start = 4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Protection, rules, goals & local privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. PROTECTION
            item(key = "settings_protection") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "PROTECTION",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Active Protection",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isPaused) "Temporarily paused" else "Enforces app rules, short-video limits & planned blocks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.masterProtectionEnabled,
                                onCheckedChange = onToggleMaster
                            )
                        }

                        if (isPaused) {
                            Button(
                                onClick = onResumeProtection,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Resume Protection Now")
                            }
                        } else if (settings.masterProtectionEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = { onPauseProtection(15) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Pause 15m")
                                }
                                TextButton(
                                    onClick = { onPauseProtection(30) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Pause 30m")
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        PermissionRow(
                            icon = Icons.Rounded.QueryStats,
                            title = "Usage Access",
                            description = "Tracks daily screen time & app opens",
                            granted = uiState.permissions.usageAccessGranted,
                            onClick = onGrantUsage
                        )
                        PermissionRow(
                            icon = Icons.Rounded.AccessibilityNew,
                            title = "Accessibility Service",
                            description = "Enables pause prompts & short-video limits",
                            granted = uiState.permissions.accessibilityEnabled,
                            onClick = onGrantAccessibility
                        )
                        PermissionRow(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Battery Exemption",
                            description = "Reduces background stops on some devices",
                            granted = uiState.permissions.batteryOptimizationIgnored,
                            onClick = onGrantBattery
                        )
                        if (!uiState.permissions.accessibilityEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Android 13+ \"Restricted setting\"? Open App info \u2192 \u22EE \u2192 Allow restricted settings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                TextButton(onClick = onOpenAppSettings) {
                                    Text("App info")
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showScrollBlocking = true }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Scroll Blocking",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (!uiState.permissions.accessibilityEnabled) {
                                        "Accessibility required \u2022 Tap to configure"
                                    } else if (settings.noScrollEnabled) {
                                        "Active (${settings.shortFormUsedSecondsToday / 60}m / ${settings.shortFormDailyLimitMinutes}m today)"
                                    } else {
                                        "Off \u2022 Platforms, budget & detection health"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (settings.noScrollEnabled && uiState.permissions.accessibilityEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Open Scroll Blocking",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { diagnosticsExpanded = !diagnosticsExpanded }
                                .semantics(mergeDescendants = true) {
                                    stateDescription = if (diagnosticsExpanded) "Expanded" else "Collapsed"
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Protection Diagnostics",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = uiState.monitorState.detectorConfidence.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (diagnosticsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = diagnosticsExpanded) {
                            val monitor = uiState.monitorState
                            Column(
                                modifier = Modifier.padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Accessibility: ${if (monitor.accessibilityConnected) "Connected" else "Inactive"} \u2022 Guard Service: ${if (monitor.foregroundServiceRunning) "Running" else "Stopped"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Short-video detector: ${monitor.detectorConfidence.label}" +
                                        (monitor.lastDetectorMatchLabel?.let { " ($it)" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (monitor.watchlistInspectionsWithoutMatch > 0) {
                                    Text(
                                        text = "Watchlist inspections without match: ${monitor.watchlistInspectionsWithoutMatch}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (monitor.lastServiceRecoveredMillis > 0L) {
                                    Text(
                                        text = "Boot/update service recovery active",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (settings.protectionAuditLog.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                    Text(
                                        text = "PROTECTION AUDIT HISTORY (TAMPER-EVIDENT)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    settings.protectionAuditLog.take(6).forEach { entry ->
                                        val timeText = Instant.ofEpochMilli(entry.timestampMillis)
                                            .atZone(ZoneId.systemDefault())
                                            .format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))
                                        Text(
                                            text = "$timeText \u2022 ${entry.detail.ifBlank { entry.event }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                Text(
                                    text = "WHY MIGHT ANCHOR STOP WORKING?",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "\u2022 Xiaomi / HyperOS: Apps \u2192 Anchor \u2192 Auto-start ON, Battery saver: No restrictions.\n" +
                                        "\u2022 Oppo / ColorOS: Battery \u2192 App battery management \u2192 Allow auto-start & background.\n" +
                                        "\u2022 Vivo / FuntouchOS: i-Manager \u2192 App manager \u2192 Allow auto-start & background pop-up.\n" +
                                        "\u2022 Samsung / One UI: Battery \u2192 Background usage limits \u2192 Remove Anchor from Sleeping apps.\n" +
                                        "\u2022 Huawei / HarmonyOS: Apps \u2192 Anchor \u2192 Launch \u2192 Manage manually (all 3 ON).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 2. APP RULES
            item(key = "settings_app_rules") {
                val managedApps = (uiState.distractingApps + uiState.allLaunchableApps
                    .filter { uiState.appRulesByPackage.containsKey(it.packageName) })
                    .distinctBy { it.packageName }
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "APP RULES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = onOpenAddApp) {
                                Text("+ Add App")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Take a pause prompts",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Gentle pause before opening distracting apps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.bePresentEnabled,
                                onCheckedChange = onToggleBePresent
                            )
                        }
                        if (managedApps.isEmpty()) {
                            Text(
                                text = "No app-specific rules yet. Tap + Add App to configure.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            managedApps.forEachIndexed { idx, app ->
                                val rule = uiState.appRulesByPackage[app.packageName]
                                val modeLabel = when {
                                    rule?.isBlocked == true -> "Blocked"
                                    (rule?.dailyLimitMinutes ?: 0) > 0 -> "${rule?.dailyLimitMinutes}m daily limit"
                                    (rule?.breathingDelaySeconds ?: 0) > 0 -> "Take a pause (${rule?.breathingDelaySeconds}s)"
                                    else -> "Off"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onEditAppRule(app) }
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = modeLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (idx < managedApps.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                }
                            }
                        }
                    }
                }
            }

            // 3. SHORT-VIDEO LIMITS
            item(key = "settings_short_video") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "SHORT-VIDEO LIMITS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Limit endless short feeds",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Used today: ${settings.shortFormUsedSecondsToday / 60}m / ${settings.shortFormDailyLimitMinutes}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.noScrollEnabled,
                                onCheckedChange = onToggleNoScroll
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0, 5, 10, 15).forEach { mins ->
                                FilterChip(
                                    selected = settings.shortFormDailyLimitMinutes == mins,
                                    onClick = { onSelectBudget(mins) },
                                    label = { Text("${mins}m") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Whole-app TikTok protection",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "TikTok counts as whole-app scope",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.blockWholeTikTokEnabled,
                                onCheckedChange = onToggleBlockWholeTikTok
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Node Inspector (advanced)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = settings.nodeInspectorEnabled,
                                onCheckedChange = onToggleInspector
                            )
                        }
                    }
                }
            }

            // 4. STRICT MODE AND PIN
            item(key = "settings_strict_pin") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "STRICT MODE AND PIN",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Strict Mode",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Require PIN before relaxing rules or disabling protection",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.strictModeEnabled,
                                onCheckedChange = onToggleStrict
                            )
                        }
                        Button(
                            onClick = onOpenPinSetup,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(if (settings.hasPinConfigured) "Change Strict PIN" else "Set Strict PIN")
                        }
                        if (uiState.pinFeedback != null) {
                            Text(
                                text = uiState.pinFeedback,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 5. SCHEDULES AND AUTOMATION
            item(key = "settings_schedules") {
                AnchorCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SCHEDULES AND AUTOMATION",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${uiState.scheduledBlocks.size} recurring planned activities",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Boot & update service recovery is active.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            onBack()
                            onOpenPlanTab()
                        }) {
                            Text("Open Plan")
                        }
                    }
                }
            }

            // 6. GOALS AND PREFERENCES
            item(key = "settings_goals") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "GOALS AND PREFERENCES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Daily screen-time goal: ${settings.dailyScreenTimeGoalMinutes / 60}h ${settings.dailyScreenTimeGoalMinutes % 60}m",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnchorPresets.ScreenTimeGoals.forEach { mins ->
                                FilterChip(
                                    selected = settings.dailyScreenTimeGoalMinutes == mins,
                                    onClick = { onSetDailyScreenTimeGoal(mins) },
                                    label = { Text("${mins / 60}h") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text(
                            text = "Daily time-saved goal: ${settings.dailyReclaimGoalMinutes} min",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnchorPresets.ReclaimGoals.forEach { mins ->
                                FilterChip(
                                    selected = settings.dailyReclaimGoalMinutes == mins,
                                    onClick = { onSetReclaimGoal(mins) },
                                    label = { Text("${mins}m") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text(
                            text = "Time-saved comparison unit",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReclaimCalculator.ComparisonUnit.entries.forEach { unit ->
                                FilterChip(
                                    selected = settings.comparisonUnit == unit,
                                    onClick = { onSetComparisonUnit(unit) },
                                    label = { Text(unit.label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        TextButton(onClick = onReplayRealityCheck) {
                            Text("Replay Onboarding Check")
                        }
                    }
                }
            }

            // 7. NOTIFICATIONS & 8. TIMER SETTINGS
            item(key = "settings_notifications_timer") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "NOTIFICATIONS & TIMER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            PermissionRow(
                                icon = Icons.Rounded.Notifications,
                                title = "Guard Notifications",
                                description = "Shows active protection status notification",
                                granted = uiState.permissions.notificationGranted,
                                onClick = onGrantNotifications
                            )
                        } else {
                            Text(
                                text = "Notifications: Active for foreground protection guard",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Timer settings",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Countdown, Pomodoro & Stopwatch modes with subject tracking",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = {
                                onBack()
                                onOpenFocusTab()
                            }) {
                                Text("Open Focus")
                            }
                        }
                    }
                }
            }

            // 9. APPEARANCE
            item(key = "settings_appearance") {
                val currentMode = settings.themeMode
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "APPEARANCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = currentMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 10. PRIVACY AND DATA
            item(key = "settings_privacy") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "PRIVACY AND DATA",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Your usage information stays on your device. Anchor declares zero network permissions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onExportData,
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Export Data")
                            }
                            Button(
                                onClick = { confirmAction = "clear" },
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Clear History")
                            }
                        }
                        TextButton(
                            onClick = { confirmAction = "reset" },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Reset Anchor", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // 11. ABOUT ANCHOR
            item(key = "settings_about") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "ABOUT ANCHOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Anchor ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Offline-first digital wellbeing & personal productivity. Strict Mode is a casual deterrent, not OS-level tamper-proof security.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (confirmAction != null) {
        val isReset = confirmAction == "reset"
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (isReset) "Reset Anchor?" else "Clear usage & focus history?") },
            text = {
                Text(
                    if (isReset) {
                        "This clears all rules, schedules, usage history, and preferences on this device."
                    } else {
                        "This removes recorded screen time, interventions, focus sessions, and schedule logs while keeping your rules."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isReset) onResetAnchor() else onClearHistory()
                        confirmAction = null
                    }
                ) {
                    Text(if (isReset) "Reset" else "Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

internal data class SupportedScrollPlatform(
    val title: String,
    val subtitle: String,
    val packages: Set<String>
)

internal val SUPPORTED_SCROLL_PLATFORMS = listOf(
    SupportedScrollPlatform(
        title = "Instagram Reels",
        subtitle = "Detects Reels feed via accessibility nodes",
        packages = setOf("com.instagram.android")
    ),
    SupportedScrollPlatform(
        title = "YouTube Shorts",
        subtitle = "Detects Shorts player via accessibility nodes",
        packages = setOf("com.google.android.youtube")
    ),
    SupportedScrollPlatform(
        title = "Facebook Reels",
        subtitle = "Detects Reels viewer via accessibility nodes",
        packages = setOf("com.facebook.katana")
    ),
    SupportedScrollPlatform(
        title = "Snapchat Spotlight",
        subtitle = "Detects Spotlight container via accessibility nodes",
        packages = setOf("com.snapchat.android")
    )
)

@Composable
private fun ScrollBlockingSettingsContent(
    uiState: DashboardUiState,
    onBack: () -> Unit,
    onToggleNoScroll: (Boolean) -> Unit,
    onToggleBlockWholeTikTok: (Boolean) -> Unit,
    onToggleScrollPlatform: (Set<String>, Boolean) -> Unit,
    onSelectBudget: (Int) -> Unit,
    onToggleInspector: (Boolean) -> Unit,
    onGrantAccessibility: () -> Unit
) {
    val settings = uiState.settings
    val monitor = uiState.monitorState
    val accessibilityReady = uiState.permissions.accessibilityEnabled

    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back"
                )
            }
            Column(modifier = Modifier.padding(start = 4.dp)) {
                Text(
                    text = "Scroll Blocking",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Short-form feed detection & daily budget",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (!accessibilityReady) {
                item(key = "scroll_accessibility_missing") {
                    AnchorCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Accessibility permission required",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Scroll Blocking uses Android's Accessibility Service on-device to recognize short-form video feeds (like Reels or Shorts) without blocking the rest of the app. Enable Accessibility to activate detection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onGrantAccessibility,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Enable Accessibility")
                            }
                        }
                    }
                }
            }

            item(key = "scroll_master") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Master Scroll Blocking",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "50% Awareness \u2192 100% Boundary \u2192 2m unlock \u2192 Gentle Stop",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.noScrollEnabled,
                                onCheckedChange = onToggleNoScroll
                            )
                        }
                    }
                }
            }

            item(key = "scroll_budget") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "DAILY SHORT-FORM BUDGET",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Used today: ${settings.shortFormUsedSecondsToday / 60}m of ${settings.shortFormDailyLimitMinutes}m",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnchorPresets.ShortFormBudgets.forEach { mins ->
                                FilterChip(
                                    selected = settings.shortFormDailyLimitMinutes == mins,
                                    onClick = { onSelectBudget(mins) },
                                    label = { Text("${mins}m") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text(
                            text = "At 50% of your budget, Anchor shows a gentle awareness prompt. At 100%, you get a Boundary check with an optional 2-minute unlock before Gentle Stop.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "scroll_platforms") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "SUPPORTED PLATFORMS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SUPPORTED_SCROLL_PLATFORMS.forEachIndexed { idx, platform ->
                            val enabled = settings.isScrollPlatformEnabled(platform.packages)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = platform.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = platform.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = enabled,
                                    enabled = settings.noScrollEnabled,
                                    onCheckedChange = { onToggleScrollPlatform(platform.packages, it) }
                                )
                            }
                            if (idx < SUPPORTED_SCROLL_PLATFORMS.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TikTok (whole-app protection)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "TikTok is an all-short-form app and uses whole-app scope",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.blockWholeTikTokEnabled,
                                enabled = settings.noScrollEnabled,
                                onCheckedChange = onToggleBlockWholeTikTok
                            )
                        }
                    }
                }
            }

            item(key = "scroll_detection_health") {
                val lastMatchText = if (monitor.lastDetectorMatchTimestampMillis > 0L) {
                    val timeStr = Instant.ofEpochMilli(monitor.lastDetectorMatchTimestampMillis)
                        .atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))
                    "${monitor.lastDetectorMatchLabel ?: "Feed"} at $timeStr"
                } else {
                    "No short-form feed detected yet"
                }
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "DETECTION HEALTH",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Status: ${monitor.detectorConfidence.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Last successful detection: $lastMatchText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (monitor.watchlistInspectionsWithoutMatch > 0) {
                            Text(
                                text = "Watchlist inspections without match: ${monitor.watchlistInspectionsWithoutMatch}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Node Inspector (advanced)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = settings.nodeInspectorEnabled,
                                onCheckedChange = onToggleInspector
                            )
                        }
                    }
                }
            }
        }
    }
}
