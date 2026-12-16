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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayDisabled
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
            val g = uiState.gamification
            AnchorTopBar(
                title = greeting,
                subtitle = todayLabel,
                trailingContent = {
                    Surface(
                        modifier = Modifier.clickable(onClick = onOpenMeTab),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(AnchorSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Level ${g.level.level}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFFEF3C7)
                            ) {
                                Text(
                                    text = "${g.totalXp} XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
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

        // 2. Time Saved & Daily Progress
        item(key = "time_saved_orb", contentType = "reclaim_orb") {
            ReclaimedTimeOrbCard(
                overview = uiState.reclaimOverview,
                comparisonUnit = uiState.settings.comparisonUnit,
                onShowMethodology = { showMethodologyDialog = true }
            )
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
                                    horizontalArrangement = Arrangement.spacedBy(AnchorSpacing.md),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when (row.kind) {
                                            TimelineKind.FOCUS -> Icons.Rounded.Timer
                                            TimelineKind.NO_SCROLL -> Icons.Rounded.PlayDisabled
                                            TimelineKind.BE_PRESENT -> Icons.Rounded.PauseCircleOutline
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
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

private enum class TimelineKind {
    FOCUS,
    NO_SCROLL,
    BE_PRESENT
}

private data class TimelineRow(
    val timestampMillis: Long,
    val title: String,
    val subtitle: String,
    val timeLabel: String,
    val kind: TimelineKind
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
            subtitle = "${mins}m focus",
            timeLabel = Instant.ofEpochMilli(session.endMillis).atZone(zone).format(formatter),
            kind = TimelineKind.FOCUS
        )
    }
    val interventionRows = uiState.todayInterventions.map { item ->
        val isNoScroll = item.interventionType == InterventionTypes.NO_SCROLL
        val rowTitle = if (isNoScroll) {
            val feedName = when {
                item.packageName.contains("youtube", ignoreCase = true) -> "Shorts"
                item.packageName.contains("instagram", ignoreCase = true) ||
                    item.packageName.contains("facebook", ignoreCase = true) -> "Reels"
                else -> item.appName
            }
            "Distracting Time \u2022 $feedName"
        } else {
            "${item.appName} \u2022 Pause"
        }
        val outcome = if (item.userLeft) {
            val savedMins = (item.estimatedSavedSeconds ?: 0) / 60
            if (savedMins > 0) "Left (+${savedMins}m)" else "Left"
        } else {
            "Continued"
        }
        TimelineRow(
            timestampMillis = item.timestampMillis,
            title = rowTitle,
            subtitle = outcome,
            timeLabel = Instant.ofEpochMilli(item.timestampMillis).atZone(zone).format(formatter),
            kind = if (isNoScroll) TimelineKind.NO_SCROLL else TimelineKind.BE_PRESENT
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
