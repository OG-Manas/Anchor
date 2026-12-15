package com.anchor.focus.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.ui.design.AnchorButton
import com.anchor.focus.ui.design.AnchorButtonVariant
import com.anchor.focus.ui.design.AnchorCard
import com.anchor.focus.ui.design.AnchorDialog
import com.anchor.focus.ui.design.AnchorEmptyState
import com.anchor.focus.ui.design.AnchorSectionHeader
import com.anchor.focus.ui.design.AnchorTopBar
import com.anchor.focus.ui.theme.AnchorSpacing
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun TodayTab(
    uiState: DashboardUiState,
    onToggleMaster: (Boolean) -> Unit,
    onSetDailyScreenTimeGoal: (Int) -> Unit,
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
    val sortedTopApps = remember(uiState.topApps) {
        uiState.topApps.sortedByDescending { it.foregroundMillis }.take(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AnchorSpacing.lg)
    ) {
        item(key = "today_header", contentType = "header") {
            AnchorTopBar(
                title = greeting,
                subtitle = todayLabel,
                trailingContent = {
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
            )
        }

        if (uiState.circuitBreakerTripped) {
            item(key = "circuit_breaker_banner", contentType = "banner") {
                WarningBanner(
                    title = "Protection paused",
                    subtitle = "Safety breaker triggered after rapid crashes",
                    actionLabel = "Resume",
                    onAction = onResetCircuit
                )
            }
        }

        if (!uiState.permissions.allCoreGranted) {
            item(key = "setup_banner", contentType = "banner") {
                WarningBanner(
                    title = "Finish setup (${uiState.permissions.coreReadyCount}/3)",
                    subtitle = "BePresent & NoScroll require remaining permissions",
                    actionLabel = "Setup",
                    onAction = onOpenYouTab
                )
            }
        }

        // A. Reclaimed Time
        item(key = "reclaim_orb", contentType = "reclaim_orb") {
            ReclaimedTimeOrbCard(
                overview = uiState.reclaimOverview,
                comparisonUnit = uiState.settings.comparisonUnit,
                onShowMethodology = { showMethodologyDialog = true }
            )
        }

        // B. Screen Time Summary
        item(key = "screen_time_summary", contentType = "stat_card") {
            ScreenTimeSummaryCard(
                usageAccessGranted = uiState.permissions.usageAccessGranted,
                overview = uiState.reclaimOverview,
                nightMillis = todayNightMillis,
                totalOpensToday = uiState.totalOpensToday,
                onOpenSystemTab = onOpenYouTab
            )
        }

        // C. Daily Screen-Time Goal
        item(key = "daily_screen_time_goal", contentType = "goal_card") {
            DailyScreenTimeGoalCard(
                usageAccessGranted = uiState.permissions.usageAccessGranted,
                actualScreenTimeMillis = uiState.reclaimOverview.actualScreenTimeMillis,
                goalMinutes = uiState.settings.dailyScreenTimeGoalMinutes,
                progress = uiState.reclaimOverview.screenTimeGoalProgress,
                isOverGoal = uiState.reclaimOverview.isOverScreenTimeGoal,
                onSelectGoalMinutes = onSetDailyScreenTimeGoal
            )
        }

        // C2. Momentum, Streaks & Daily Challenge Summary
        item(key = "momentum_summary", contentType = "momentum_card") {
            val g = uiState.gamification
            val completedChallenges = g.challenges.count { it.completed }
            AnchorCard(modifier = Modifier.clickable(onClick = onOpenYouTab)) {
                Column(
                    modifier = Modifier.padding(AnchorSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AnchorSpacing.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LVL ${g.level.level} \u2022 ${g.level.title.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${g.totalXp} XP \u2022 ${g.totalCoins} Coins",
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${g.dailyStreakDays}d streak \u00B7 ${g.weeklyConsistencyWeeks}w consistency",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$completedChallenges/${g.challenges.size} daily challenges",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // D. Most Used Today
        item(key = "most_used_today", contentType = "app_list") {
            Column(verticalArrangement = Arrangement.spacedBy(AnchorSpacing.md)) {
                AnchorSectionHeader(
                    title = "Most Used Today",
                    actionLabel = if (uiState.permissions.usageAccessGranted && sortedTopApps.isNotEmpty()) {
                        "Control"
                    } else {
                        null
                    },
                    onAction = onOpenControlTab
                )

                if (!uiState.permissions.usageAccessGranted) {
                    AnchorEmptyState(
                        title = "App breakdown unavailable",
                        message = "Enable Usage Access to view time spent and open counts per app.",
                        icon = Icons.Rounded.QueryStats,
                        actionLabel = "Enable",
                        onAction = onOpenYouTab
                    )
                } else if (sortedTopApps.isEmpty()) {
                    AnchorEmptyState(
                        title = "No app activity yet",
                        message = "Apps used today will appear here sorted by duration."
                    )
                } else {
                    val maxMinutes = sortedTopApps.maxOfOrNull { it.foregroundMinutes } ?: 1
                    val totalTracked = uiState.reclaimOverview.actualScreenTimeMillis
                        .coerceAtLeast(sortedTopApps.sumOf { it.foregroundMillis })

                    AnchorCard {
                        Column(modifier = Modifier.padding(vertical = AnchorSpacing.xs)) {
                            sortedTopApps.forEachIndexed { index, app ->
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
                                if (index < sortedTopApps.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = AnchorSpacing.lg),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Weekly Reclaim Insights
        item(key = "weekly_reclaim_insights", contentType = "weekly_chart") {
            Column(verticalArrangement = Arrangement.spacedBy(AnchorSpacing.md)) {
                AnchorSectionHeader(
                    title = "Weekly Insights",
                    subtitle = "Tap any day to inspect actual time, goal status & estimates"
                )
                WeeklyReclaimInsightsCard(
                    weeklyStats = uiState.weeklyStats,
                    usageLogsByDate = uiState.usageLogsByDate,
                    appDisplayNames = uiState.appDisplayNames
                )
            }
        }

        // E. Anchor Activity Timeline (BePresent + NoScroll + Focus sessions)
        item(key = "anchor_activity", contentType = "timeline") {
            Column(verticalArrangement = Arrangement.spacedBy(AnchorSpacing.md)) {
                AnchorSectionHeader(title = "Anchor Activity")
                AnchorActivityCard(
                    interventions = uiState.todayInterventions,
                    focusSessions = uiState.completedFocusToday
                )
            }
        }

        // Gentle Suggestion Footer
        item(key = "today_suggestion", contentType = "suggestion") {
            val suggestionText = when {
                uiState.completedFocusToday.isEmpty() ->
                    "Ready for quiet time? Try a 25-minute Focus session for what matters most today."
                uiState.reclaimOverview.reclaimGoalProgress >= 1f ->
                    "You've met your daily Reclaim target. Consider a Rest break away from the screen."
                else ->
                    "Small pauses add up. Keep BePresent on for apps you tend to open automatically."
            }
            AnchorCard {
                Row(
                    modifier = Modifier.padding(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.base),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = suggestionText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = AnchorSpacing.sm)
                    )
                    AnchorButton(
                        text = "Focus",
                        onClick = onOpenFocusTab,
                        variant = AnchorButtonVariant.TEXT
                    )
                }
            }
        }
    }

    if (showMethodologyDialog) {
        AnchorDialog(
            title = "How Reclaim Is Estimated",
            onDismissRequest = { showMethodologyDialog = false },
            confirmLabel = "Got it",
            onConfirm = { showMethodologyDialog = false },
            dismissLabel = null
        ) {
            Text(
                text = "Reclaimed time is a conservative estimate, never a proven deduction from actual screen time.\n\n" +
                    "\u2022 Stepping back from a BePresent doorway prompt adds +5m.\n" +
                    "\u2022 Stepping back from a NoScroll boundary adds +7m.\n" +
                    "\u2022 Completed Focus sessions (5m+) count focused minutes.\n" +
                    "\u2022 Continuing into an app adds 0m.\n\n" +
                    "Actual screen time is tracked separately from Android Usage Events.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
