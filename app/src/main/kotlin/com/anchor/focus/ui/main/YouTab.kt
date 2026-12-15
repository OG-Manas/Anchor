package com.anchor.focus.ui.main

import android.os.Build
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.anchor.focus.data.reclaim.ReclaimCalculator
import com.anchor.focus.ui.design.AnchorCard
import com.anchor.focus.ui.theme.ThemeMode

@Composable
internal fun YouTab(
    uiState: DashboardUiState,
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
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "you_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "You",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Progress, preferences & local-only privacy",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // --- YOUR PROGRESS ---
        item(key = "your_progress_section") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your Progress",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onOpenWeeklyRecap,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Weekly Recap", color = MaterialTheme.colorScheme.primary)
                    }
                }
                WeeklyReclaimInsightsCard(
                    weeklyStats = uiState.weeklyStats,
                    usageLogsByDate = uiState.usageLogsByDate,
                    appDisplayNames = uiState.appDisplayNames
                )
            }
        }

        item(key = "monthly_heatmap") {
            MonthlyHeatmapCard(monthlyHeatmapMillis = uiState.monthlyHeatmapMillis)
        }

        item(key = "gamification_progress") {
            val g = uiState.gamification
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "LEVEL ${g.level.level} \u2022 ${g.level.title.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${g.totalXp} XP \u00B7 ${g.totalCoins} Coins",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (g.dailyXpCapReached) {
                                "Daily cap (${g.todayXp} XP)"
                            } else {
                                "+${g.todayXp} XP today"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LinearProgressIndicator(
                        progress = { g.level.progressFraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        text = "${g.level.xpIntoLevel} / ${g.level.xpForNextLevel} XP to next level",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${g.dailyStreakDays} days",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Daily focus streak",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${g.weeklyConsistencyWeeks} weeks",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Weekly consistency (3+ days/wk)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "Daily XP is capped at ${com.anchor.focus.data.reclaim.GamificationEngine.DAILY_XP_CAP} XP. Resting never resets your weekly consistency.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "daily_challenges") {
            val g = uiState.gamification
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "DAILY CHALLENGES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    g.challenges.forEachIndexed { idx, challenge ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = challenge.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (challenge.completed) {
                                        "Done (+${challenge.rewardXp} XP)"
                                    } else {
                                        "${challenge.progress}/${challenge.target}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (challenge.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { challenge.progressFraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                        if (idx < g.challenges.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        }

        item(key = "achievement_badges") {
            val g = uiState.gamification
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
                            text = "MILESTONES & BADGES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${g.unlockedBadgeCount}/${g.badges.size} unlocked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    g.badges.forEachIndexed { idx, badge ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = badge.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (badge.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = badge.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (badge.unlocked) "Unlocked" else "Locked",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (badge.unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < g.badges.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        }

        // --- YOUR ANCHOR ---
        item(key = "your_anchor") {
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Reclaim Goal",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Target minutes returned each day",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = onReplayRealityCheck,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Reality Check", color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 30, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = uiState.settings.dailyReclaimGoalMinutes == mins,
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
                            text = "Time Unit",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "How reclaimed time is compared on Today",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReclaimCalculator.ComparisonUnit.entries.forEach { unit ->
                            FilterChip(
                                selected = uiState.settings.comparisonUnit == unit,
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

        // --- PROTECTION & PERMISSIONS ---
        item(key = "permissions_card") {
            val showNotifications =
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.permissions.notificationGranted

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Protection & Permissions",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                AnchorCard {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        PermissionRow(
                            icon = Icons.Rounded.QueryStats,
                            title = "Usage Access",
                            description = "Tracks daily app time & open counts",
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
                            description = "Enables BePresent & NoScroll overlays",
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
                            description = "Reduces background stops on some devices",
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
                        if (!uiState.permissions.accessibilityEnabled) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 18.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Android 13+ \"Restricted setting\"? Tap App info \u2192 \u22EE \u2192 Allow restricted settings.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                TextButton(
                                    onClick = onOpenAppSettings,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("App info", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- APPEARANCE ---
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
                            FilterChip(
                                selected = currentMode == mode,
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

        // --- PRIVACY ---
        item(key = "privacy_card") {
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Privacy",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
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
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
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
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Clear History")
                        }
                    }
                    TextButton(
                        onClick = { confirmAction = "reset" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                    ) {
                        Text("Reset Anchor", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // --- ADVANCED DIAGNOSTICS ---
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
                                text = "Protection Diagnostics",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${uiState.monitorState.detectorConfidence.label} \u2022 Node Inspector",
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
                                val monitor = uiState.monitorState
                                Text(
                                    text = "Accessibility: ${if (monitor.accessibilityConnected) "Connected" else "Inactive"} \u2022 Foreground Guard: ${if (monitor.foregroundServiceRunning) "Running" else "Stopped"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "NoScroll Detector: ${monitor.detectorConfidence.label}" +
                                        (monitor.lastDetectorMatchLabel?.let { " ($it)" } ?: ""),
                                    style = MaterialTheme.typography.bodyMedium,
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
                                if (uiState.settings.protectionAuditLog.isNotEmpty()) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                    )
                                    Text(
                                        text = "PROTECTION AUDIT HISTORY (TAMPER-EVIDENT)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    uiState.settings.protectionAuditLog.take(6).forEach { entry ->
                                        val timeText = java.time.Instant.ofEpochMilli(entry.timestampMillis)
                                            .atZone(java.time.ZoneId.systemDefault())
                                            .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, HH:mm"))
                                        Text(
                                            text = "$timeText \u2022 ${entry.detail.ifBlank { entry.event }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Strict Mode is a casual deterrent, not OS-level tamper-proof security.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Usage Sync: ${if (monitor.lastUsageSyncTimestampMillis > 0L) "Fresh (${monitor.eventsProcessedCount} window events)" else "Waiting for sync"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Foreground: ${monitor.currentForegroundPackage ?: "\u2014"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (monitor.lastBlockedEvent != null) {
                                    Text(
                                        text = "Last intervention: ${monitor.lastBlockedEvent}",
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

    if (confirmAction != null) {
        val isReset = confirmAction == "reset"
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (isReset) "Reset Anchor?" else "Clear usage history?") },
            text = {
                Text(
                    text = if (isReset) {
                        "This removes all saved app rules, usage logs, focus history, and preferences from this device."
                    } else {
                        "This deletes stored usage, intervention, and focus history while keeping your rules and PIN."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isReset) onResetAnchor() else onClearHistory()
                        confirmAction = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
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
