package com.anchor.focus.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anchor.focus.data.usage.AppUsageSummary
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun TodayTab(
    uiState: DashboardUiState,
    onToggleMaster: (Boolean) -> Unit,
    onEditAppRule: (AppUsageSummary) -> Unit,
    onResetCircuit: () -> Unit,
    onOpenControlTab: () -> Unit,
    onOpenFocusTab: () -> Unit,
    onOpenYouTab: () -> Unit
) {
    var showMethodologyDialog by remember { mutableStateOf(false) }

    val greeting = remember {
        val hour = LocalTime.now().hour
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val todayLabel = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
    }
    val todayNightMillis = uiState.weeklyStats.lastOrNull()?.nightScreenTimeMillis ?: 0L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "today_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = todayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                ProtectionStatusPill(
                    status = uiState.protectionStatus,
                    onClick = {
                        when (uiState.protectionStatus) {
                            ProtectionStatus.NEEDS_ATTENTION -> onOpenYouTab()
                            ProtectionStatus.INACTIVE -> {
                                if (!uiState.permissions.allCoreGranted) {
                                    onOpenYouTab()
                                } else {
                                    onToggleMaster(true)
                                }
                            }
                            ProtectionStatus.ACTIVE -> onOpenControlTab()
                        }
                    }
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
                    subtitle = "BePresent & NoScroll require remaining permissions",
                    actionLabel = "Setup",
                    onAction = onOpenYouTab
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
                totalOpensToday = uiState.totalOpensToday,
                onOpenSystemTab = onOpenYouTab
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
                            onClick = onOpenControlTab,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Control", color = MaterialTheme.colorScheme.primary)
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
                                text = "Unavailable \u2014 Enable Usage Access to view top apps",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onOpenYouTab,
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
                    val topFive = uiState.topApps.take(5)
                    val maxMinutes = topFive.maxOfOrNull { it.foregroundMinutes } ?: 1
                    val totalTracked = uiState.reclaimOverview.actualScreenTimeMillis
                        .coerceAtLeast(topFive.sumOf { it.foregroundMillis })

                    AnchorCard {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            topFive.forEachIndexed { index, app ->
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
                                    totalTrackedMillis = totalTracked,
                                    ruleMode = ruleMode,
                                    dailyLimitMinutes = rule?.dailyLimitMinutes ?: 0,
                                    onClick = { onEditAppRule(app) }
                                )
                                if (index < topFive.lastIndex) {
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

        item(key = "anchor_activity") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Anchor Activity",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                AnchorActivityCard(interventions = uiState.todayInterventions.take(4))
            }
        }

        item(key = "today_suggestion") {
            val suggestionText = when {
                uiState.completedFocusToday.isEmpty() ->
                    "Ready for quiet time? Try a 25-minute Focus session for what matters most today."
                uiState.reclaimOverview.goalProgress >= 1f ->
                    "You've met your daily Reclaim goal. Consider a Rest break away from the screen."
                else ->
                    "Small pauses add up. Keep BePresent on for apps you tend to open automatically."
            }
            AnchorCard {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = suggestionText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    TextButton(
                        onClick = onOpenFocusTab,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Focus", color = MaterialTheme.colorScheme.primary)
                    }
                }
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
                        "\u2022 Completed Focus sessions (5m+) count actual focused minutes.\n" +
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
