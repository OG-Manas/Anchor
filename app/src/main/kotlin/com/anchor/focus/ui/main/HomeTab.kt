package com.anchor.focus.ui.main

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
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.anchor.focus.ui.theme.AnchorTheme
import com.anchor.focus.data.local.FocusSessionEntity
import com.anchor.focus.data.local.InterventionTypes
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.service.FocusMode
import com.anchor.focus.service.ScheduleBlockType
import com.anchor.focus.service.ScheduleEngine
import com.anchor.focus.ui.design.AnchorButton
import com.anchor.focus.ui.design.AnchorButtonVariant
import com.anchor.focus.ui.design.AnchorCard
import com.anchor.focus.ui.design.AnchorDialog
import com.anchor.focus.ui.design.AnchorEmptyState
import com.anchor.focus.ui.design.AnchorSectionHeader
import com.anchor.focus.ui.design.AnchorTopBar
import com.anchor.focus.ui.theme.AnchorSpacing
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun HomeTab(
    uiState: DashboardUiState,
    onToggleMaster: (Boolean) -> Unit,
    onEditAppRule: (AppUsageSummary) -> Unit,
    onResetCircuit: () -> Unit,
    onStartScheduledFocus: (FocusSessionEntity) -> Unit,
    onOpenFocusTab: () -> Unit,
    onOpenPlanTab: () -> Unit,
    onOpenMeTab: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenScrollBlocking: () -> Unit = onOpenSettings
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
    val sortedTopApps = remember(uiState.topApps) {
        uiState.topApps.sortedByDescending { it.foregroundMillis }.take(5)
    }
    val todayPlanned = uiState.todayScheduledBlocks()
    val completedPlannedToday = uiState.completedPlannedTodayCount()
    val upcoming = uiState.upcomingScheduledBlock()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AnchorSpacing.lg)
    ) {
        item(key = "home_header", contentType = "header") {
            AnchorTopBar(
                title = greeting,
                subtitle = todayLabel,
                trailingContent = {
                    ProtectionStatusPill(
                        status = uiState.protectionStatus,
                        onClick = {
                            if (uiState.protectionStatus == ProtectionStatus.INACTIVE && uiState.permissions.allCoreGranted) {
                                onToggleMaster(true)
                            } else {
                                onOpenSettings()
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
                    title = "Finish protection setup (${uiState.permissions.coreReadyCount}/3)",
                    subtitle = "App rules & short-video limits need remaining permissions",
                    actionLabel = "Settings",
                    onAction = onOpenSettings
                )
            }
        }

        // 1. Time Saved & Daily Progress
        item(key = "time_saved_orb", contentType = "reclaim_orb") {
            ReclaimedTimeOrbCard(
                overview = uiState.reclaimOverview,
                comparisonUnit = uiState.settings.comparisonUnit,
                onShowMethodology = { showMethodologyDialog = true }
            )
        }

        // 2. Screen Time vs Distracting App Time vs Study Time (strictly separated)
        item(key = "daily_time_balance", contentType = "stat_card") {
            val screenMinutes = (uiState.reclaimOverview.actualScreenTimeMillis / 60_000L).toInt()
            val distractingMinutes = (uiState.distractingAppTimeMillis / 60_000L).toInt()
            val studyMinutes = uiState.todayProductivity.completedMinutes

            AnchorCard {
                Column(
                    modifier = Modifier.padding(AnchorSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AnchorSpacing.md)
                ) {
                    Text(
                        text = "TODAY'S TIME BALANCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.permissions.usageAccessGranted) formatMinutesCompact(screenMinutes) else "\u2014",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Screen time",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (uiState.permissions.usageAccessGranted) formatMinutesCompact(distractingMinutes) else "\u2014",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Distracting apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatMinutesCompact(studyMinutes),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Study time",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val goalMins = uiState.settings.dailyScreenTimeGoalMinutes
                    if (uiState.permissions.usageAccessGranted && goalMins > 0) {
                        LinearProgressIndicator(
                            progress = { uiState.reclaimOverview.screenTimeGoalProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (uiState.reclaimOverview.isOverScreenTimeGoal) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Text(
                            text = "Screen-time goal: ${formatMinutesCompact(screenMinutes)} of ${formatMinutesCompact(goalMins)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    val scrollStatus = when {
                        !uiState.permissions.accessibilityEnabled -> "Accessibility off"
                        !uiState.settings.noScrollEnabled -> "Off"
                        else -> "Active \u2022 ${uiState.settings.shortFormUsedSecondsToday / 60}m / ${uiState.settings.shortFormDailyLimitMinutes}m"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenScrollBlocking),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Scroll Blocking",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = scrollStatus,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.settings.noScrollEnabled && uiState.permissions.accessibilityEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }

        // 3. Planned vs Completed & Upcoming Activity (launches Focus directly)
        item(key = "planned_upcoming", contentType = "plan_card") {
            AnchorCard {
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
                            text = "PLANNED ACTIVITIES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = onOpenPlanTab) {
                            Text(
                                text = if (todayPlanned.isNotEmpty()) {
                                    "$completedPlannedToday/${todayPlanned.size} done"
                                } else {
                                    "Open Plan"
                                }
                            )
                        }
                    }

                    if (upcoming != null) {
                        val type = ScheduleBlockType.fromRaw(upcoming.blockType)
                        val startStr = ScheduleEngine.formatMinuteOfDay(ScheduleEngine.startMinuteOfDay(upcoming))
                        val endStr = ScheduleEngine.formatMinuteOfDay(ScheduleEngine.endMinuteOfDay(upcoming))
                        val isActiveNow = uiState.activeScheduledBlock?.id == upcoming.id

                        Text(
                            text = if (isActiveNow) "Active now: ${upcoming.name}" else "Next: ${upcoming.name}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${type.title} \u2022 $startStr\u2013$endStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                onStartScheduledFocus(upcoming)
                                onOpenFocusTab()
                            },
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Start Focus")
                        }
                    } else {
                        Text(
                            text = if (todayPlanned.isEmpty()) {
                                "No planned activities for today yet."
                            } else {
                                "All planned activities for today are done."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenFocusTab,
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Start Focus Session")
                        }
                    }
                }
            }
        }

        // 4. Streak & Reward Summary + 7-Day Sparkline
        item(key = "streak_reward_summary", contentType = "momentum_card") {
            val g = uiState.gamification
            val completedChallenges = g.challenges.count { it.completed }
            AnchorCard(modifier = Modifier.clickable(onClick = onOpenMeTab)) {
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
                            text = "$completedChallenges/${g.challenges.size} challenges",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 4b. 7-Day Trend Sparkline
        if (uiState.weeklyStats.any { it.hasTrackedUsage }) {
            item(key = "weekly_sparkline", contentType = "sparkline") {
                WeeklySparklineCard(
                    weeklyStats = uiState.weeklyStats,
                    onClick = onOpenMeTab
                )
            }
        }

        // 5. Unified Activity Timeline
        item(key = "unified_timeline", contentType = "timeline") {
            val timeline = remember(uiState.completedFocusToday, uiState.todayInterventions) {
                buildUnifiedTimeline(uiState)
            }
            Column(verticalArrangement = Arrangement.spacedBy(AnchorSpacing.md)) {
                AnchorSectionHeader(title = "Today's Timeline")
                if (timeline.isEmpty()) {
                    AnchorEmptyState(
                        title = "Quiet day so far",
                        message = "Completed focus sessions, pauses, and short-video stops will appear here."
                    )
                } else {
                    AnchorCard {
                        Column(modifier = Modifier.padding(vertical = AnchorSpacing.xs)) {
                            timeline.take(6).forEachIndexed { idx, row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = AnchorSpacing.lg, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = row.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = row.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = row.timeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (idx < timeline.take(6).lastIndex) {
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

        // 6. Most Used Apps
        item(key = "most_used_today", contentType = "app_list") {
            Column(verticalArrangement = Arrangement.spacedBy(AnchorSpacing.md)) {
                AnchorSectionHeader(
                    title = "Most Used Today",
                    actionLabel = if (uiState.permissions.usageAccessGranted && sortedTopApps.isNotEmpty()) "App Rules" else null,
                    onAction = onOpenSettings
                )

                if (!uiState.permissions.usageAccessGranted) {
                    AnchorEmptyState(
                        title = "App usage unavailable",
                        message = "Enable Usage Access in Settings to see time spent per app.",
                        icon = Icons.Rounded.QueryStats,
                        actionLabel = "Settings",
                        onAction = onOpenSettings
                    )
                } else if (sortedTopApps.isEmpty()) {
                    AnchorEmptyState(
                        title = "No app activity yet",
                        message = "Apps used today will appear here sorted by screen time."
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
    }

    if (showMethodologyDialog) {
        AnchorDialog(
            title = "How time saved is estimated",
            confirmLabel = "Got it",
            onConfirm = { showMethodologyDialog = false },
            onDismissRequest = { showMethodologyDialog = false }
        ) {
            Text(
                text = "Time saved is a conservative estimate. Anchor only adds time when you choose to leave a distracting prompt or finish a Focus session of 5+ minutes. Actual screen time is tracked separately and never mixed with study time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class TimelineRow(
    val timestampMillis: Long,
    val title: String,
    val subtitle: String,
    val timeLabel: String
)

private fun buildUnifiedTimeline(uiState: DashboardUiState): List<TimelineRow> {
    val formatter = DateTimeFormatter.ofPattern("HH:mm")
    val zone = ZoneId.systemDefault()
    val focusRows = uiState.completedFocusToday.map { session ->
        val mins = (session.actualSeconds / 60).coerceAtLeast(1)
        val modeTitle = FocusMode.entries.firstOrNull { it.name == session.modeName }?.title ?: session.modeName
        val label = listOf(session.subject, session.taskName).filter { it.isNotBlank() }.joinToString(" \u2022 ")
        TimelineRow(
            timestampMillis = session.endMillis,
            title = if (label.isNotBlank()) label else modeTitle,
            subtitle = "Completed activity \u2022 ${mins}m study time",
            timeLabel = Instant.ofEpochMilli(session.endMillis).atZone(zone).format(formatter)
        )
    }
    val interventionRows = uiState.todayInterventions.map { item ->
        val actionLabel = if (item.interventionType == InterventionTypes.NO_SCROLL) {
            "Short-video limit"
        } else {
            "Take a pause"
        }
        val outcome = if (item.userLeft) {
            val savedMins = (item.estimatedSavedSeconds ?: 0) / 60
            if (savedMins > 0) "Left (+${savedMins}m saved)" else "Left"
        } else {
            "Continued"
        }
        TimelineRow(
            timestampMillis = item.timestampMillis,
            title = "${item.appName} \u2022 $actionLabel",
            subtitle = outcome,
            timeLabel = Instant.ofEpochMilli(item.timestampMillis).atZone(zone).format(formatter)
        )
    }
    return (focusRows + interventionRows).sortedByDescending { it.timestampMillis }
}

private fun formatMinutesCompact(minutes: Int): String {
    if (minutes <= 0) return "0m"
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

@Preview(showBackground = true)
@Composable
private fun HomeTabPreview() {
    AnchorTheme {
        HomeTab(
            uiState = DashboardUiState(),
            onToggleMaster = {},
            onEditAppRule = {},
            onResetCircuit = {},
            onStartScheduledFocus = {},
            onOpenFocusTab = {},
            onOpenPlanTab = {},
            onOpenMeTab = {},
            onOpenSettings = {}
        )
    }
}
