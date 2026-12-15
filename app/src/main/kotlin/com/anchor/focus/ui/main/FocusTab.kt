package com.anchor.focus.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.data.local.FocusSessionEntity
import com.anchor.focus.data.local.ScheduleBlockLogEntity
import com.anchor.focus.data.local.ScheduleBlockStatus
import com.anchor.focus.service.FocusMode
import com.anchor.focus.service.FocusSubjects
import com.anchor.focus.service.FocusTimerStyle
import com.anchor.focus.service.ScheduleBlockType
import com.anchor.focus.service.ScheduleEngine
import com.anchor.focus.ui.design.AnchorCard
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FocusTab(
    uiState: DashboardUiState,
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
    onMarkScheduleCompleted: (ScheduleBlockLogEntity) -> Unit
) {
    val activeFocus = uiState.settings.activeFocusState
    val completedSession = uiState.lastCompletedFocus

    if (activeFocus != null) {
        ActiveFocusScreen(
            mode = activeFocus.mode,
            timerStyle = activeFocus.timerStyle,
            subject = activeFocus.subject,
            taskName = activeFocus.taskName,
            isPaused = activeFocus.isPaused,
            displaySeconds = uiState.focusRemainingSeconds,
            interruptionCount = activeFocus.interruptionCount,
            restrictedCount = activeFocus.restrictedPackages.size,
            onTogglePause = onTogglePauseFocus,
            onFinishStopwatch = onFinishStopwatch,
            onEndSession = onEndFocusEarly
        )
        return
    }

    if (completedSession != null) {
        FocusCompleteScreen(
            session = completedSession,
            onSaveReflection = { reflection -> onSaveReflection(completedSession.id, reflection) },
            onDone = onDismissCompletedFocus
        )
        return
    }

    var selectedStyle by rememberSaveable { mutableStateOf(FocusTimerStyle.COUNTDOWN) }
    var selectedMode by rememberSaveable { mutableStateOf(FocusMode.DEEP_FOCUS) }
    var selectedMinutes by rememberSaveable { mutableStateOf(25) }
    var selectedSubject by rememberSaveable { mutableStateOf("") }
    var customSubjectInput by rememberSaveable { mutableStateOf("") }
    var taskNameInput by rememberSaveable { mutableStateOf("") }
    var showCustomDurationDialog by remember { mutableStateOf(false) }
    var showCustomSubjectDialog by remember { mutableStateOf(false) }
    var editingTimeBlock by remember { mutableStateOf<FocusSessionEntity?>(null) }
    var showCreateTimeBlockDialog by remember { mutableStateOf(false) }

    val availableDistracting = uiState.distractingApps.ifEmpty { uiState.topApps }
    var selectedPackages by remember(availableDistracting.size) {
        mutableStateOf(availableDistracting.map { it.packageName }.toSet())
    }

    val effectiveSubject = customSubjectInput.trim().ifBlank { selectedSubject }
    val todayProd = uiState.todayProductivity
    val weeklyProd = uiState.weeklyProductivity

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "focus_header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Focus",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Productive timer, study tracking, and intentional focus",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "focus_timer_style") {
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "TIMER STYLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FocusTimerStyle.entries.forEach { style ->
                            val selected = selectedStyle == style
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedStyle = style
                                    if (style == FocusTimerStyle.POMODORO) {
                                        selectedMinutes = 25
                                    }
                                },
                                label = {
                                    Text(
                                        text = style.title,
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                            )
                        }
                    }
                    Text(
                        text = selectedStyle.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "focus_subject_task") {
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "SUBJECT & TASK",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FocusSubjects.PRESETS.forEach { preset ->
                            val active = effectiveSubject == preset
                            FilterChip(
                                selected = active,
                                onClick = {
                                    customSubjectInput = ""
                                    selectedSubject = if (selectedSubject == preset) "" else preset
                                },
                                label = { Text(preset) }
                            )
                        }
                        val hasCustomSubject = customSubjectInput.isNotBlank()
                        FilterChip(
                            selected = hasCustomSubject,
                            onClick = { showCustomSubjectDialog = true },
                            label = {
                                Text(if (hasCustomSubject) customSubjectInput.trim() else "+ Custom")
                            }
                        )
                    }
                    OutlinedTextField(
                        value = taskNameInput,
                        onValueChange = { if (it.length <= 60) taskNameInput = it },
                        label = { Text("Task or topic (optional)") },
                        placeholder = { Text("e.g., Thermodynamics Ch. 4") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "focus_modes") {
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "FOCUS MODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FocusMode.entries.forEach { mode ->
                        val isSelected = selectedMode == mode
                        Surface(
                            onClick = { selectedMode = mode },
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = mode.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "focus_duration") {
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (selectedStyle != FocusTimerStyle.STOPWATCH) {
                        Text(
                            text = "DURATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val presets = listOf(15, 25, 45, 60)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { mins ->
                                val selected = selectedMinutes == mins
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedMinutes = mins },
                                    label = {
                                        Text(
                                            text = "${mins}m",
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = TextAlign.Center
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                )
                            }
                            val isCustom = selectedMinutes !in presets
                            FilterChip(
                                selected = isCustom,
                                onClick = { showCustomDurationDialog = true },
                                label = {
                                    Text(
                                        text = if (isCustom) "${selectedMinutes}m" else "Custom",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "OPEN-ENDED STOPWATCH",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Counts upward until you tap Finish & Save. Sessions of 5+ min count toward reclaimed time.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (selectedMode.restrictsApps && availableDistracting.isNotEmpty()) {
                        Text(
                            text = "${selectedPackages.size} distracting apps paused during this session",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availableDistracting.take(4).forEach { app ->
                                val included = selectedPackages.contains(app.packageName)
                                FilterChip(
                                    selected = included,
                                    onClick = {
                                        selectedPackages = if (included) {
                                            selectedPackages - app.packageName
                                        } else {
                                            selectedPackages + app.packageName
                                        }
                                    },
                                    label = { Text(app.appName.take(10)) },
                                    modifier = Modifier.heightIn(min = 40.dp)
                                )
                            }
                        }
                    }

                    val ctaLabel = buildString {
                        append("Start ")
                        append(selectedMode.title)
                        if (effectiveSubject.isNotBlank()) {
                            append(" \u00B7 ")
                            append(effectiveSubject)
                        }
                        if (selectedStyle == FocusTimerStyle.STOPWATCH) {
                            append(" (Stopwatch)")
                        } else {
                            append(" (${selectedMinutes}m)")
                        }
                    }
                    Button(
                        onClick = {
                            onStartFocus(
                                selectedMode,
                                selectedStyle,
                                selectedMinutes,
                                effectiveSubject,
                                taskNameInput.trim(),
                                selectedPackages
                            )
                        },
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text(ctaLabel)
                    }
                }
            }
        }

        item(key = "productivity_today") {
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "TODAY'S PRODUCTIVITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${todayProd.completedMinutes} min focused",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (todayProd.plannedMinutes > 0) {
                                    "Planned: ${todayProd.plannedMinutes} min \u00B7 ${todayProd.completedSessionCount}/${todayProd.sessionCount} sessions"
                                } else {
                                    "${todayProd.completedSessionCount}/${todayProd.sessionCount} sessions recorded today"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val rate = todayProd.completionRatePercent
                        if (rate != null) {
                            Text(
                                text = "${rate}%",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (todayProd.interruptionCount > 0) {
                        Text(
                            text = "Pauses / interruptions today: ${todayProd.interruptionCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Tracked separately from Android screen time so study & offline work are never mixed with phone usage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (weeklyProd.subjectBreakdowns.isNotEmpty()) {
            item(key = "study_by_subject") {
                AnchorCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "7-DAY STUDY BY SUBJECT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        weeklyProd.subjectBreakdowns.take(6).forEach { entry ->
                            val mins = (entry.totalSeconds / 60).coerceAtLeast(1)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = entry.subject,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${mins}m (${entry.sessionCount} ${if (entry.sessionCount == 1) "session" else "sessions"})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (entry.sharePercent / 100f).coerceIn(0.04f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.activeScheduledBlock != null) {
            item(key = "active_scheduled_block") {
                val activeBlock = uiState.activeScheduledBlock
                val blockType = ScheduleBlockType.fromRaw(activeBlock.blockType)
                val endLabel = ScheduleEngine.formatMinuteOfDay(ScheduleEngine.endMinuteOfDay(activeBlock))
                AnchorCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "ACTIVE SCHEDULE \u2022 ${blockType.title.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = activeBlock.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (blockType.restrictsApps) {
                                    "Distracting apps paused until $endLabel"
                                } else {
                                    "Rest window active until $endLabel"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onSkipTimeBlockToday(activeBlock) }) {
                            Text("Skip Today")
                        }
                    }
                }
            }
        }

        item(key = "time_blocking_schedules") {
            val todayKey = LocalDate.now().toString()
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TIME BLOCKING & SCHEDULES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Recurring study, break & bedtime blocks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { showCreateTimeBlockDialog = true }) {
                            Text("+ Add Block")
                        }
                    }

                    if (uiState.scheduledBlocks.isEmpty()) {
                        Text(
                            text = "No time blocks yet. Add a recurring Study, Deep Focus, Break, or Bedtime schedule.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.scheduledBlocks.forEachIndexed { idx, block ->
                            val type = ScheduleBlockType.fromRaw(block.blockType)
                            val startStr = ScheduleEngine.formatMinuteOfDay(ScheduleEngine.startMinuteOfDay(block))
                            val endStr = ScheduleEngine.formatMinuteOfDay(ScheduleEngine.endMinuteOfDay(block))
                            val daysStr = ScheduleEngine.formatDaysMask(block.daysMask)
                            val isSkippedToday = block.skippedDateKey == todayKey

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = block.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${type.title} \u2022 $startStr\u2013$endStr \u2022 $daysStr",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isSkippedToday) {
                                            Text(
                                                text = "Skipped today",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = block.isEnabled,
                                        onCheckedChange = { onToggleTimeBlock(block) }
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (block.isEnabled && !isSkippedToday) {
                                        TextButton(onClick = { onSkipTimeBlockToday(block) }) {
                                            Text("Skip Today")
                                        }
                                    }
                                    TextButton(onClick = { editingTimeBlock = block }) {
                                        Text("Edit")
                                    }
                                    TextButton(onClick = { onDeleteTimeBlock(block.id) }) {
                                        Text("Delete")
                                    }
                                }
                            }
                            if (idx < uiState.scheduledBlocks.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.scheduleBlockLogs.isNotEmpty()) {
            item(key = "schedule_block_history") {
                val recentLogs = uiState.scheduleBlockLogs.take(6)
                val completedCount = uiState.scheduleBlockLogs.count { it.status == ScheduleBlockStatus.COMPLETED }
                val missedCount = uiState.scheduleBlockLogs.count { it.status == ScheduleBlockStatus.MISSED }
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
                                text = "SCHEDULE HISTORY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$completedCount completed \u00B7 $missedCount missed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        recentLogs.forEachIndexed { idx, log ->
                            val startStr = ScheduleEngine.formatMinuteOfDay(log.plannedStartMinuteOfDay)
                            val endStr = ScheduleEngine.formatMinuteOfDay(log.plannedEndMinuteOfDay)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = log.scheduleName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${log.dateKey} \u2022 $startStr\u2013$endStr",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (log.status == ScheduleBlockStatus.MISSED) {
                                    TextButton(onClick = { onMarkScheduleCompleted(log) }) {
                                        Text("Missed \u00B7 Mark Done")
                                    }
                                } else {
                                    Text(
                                        text = log.status.lowercase().replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (log.status == ScheduleBlockStatus.COMPLETED) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            if (idx < recentLogs.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.focusHistory.isNotEmpty()) {
            item(key = "focus_history") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Recent Sessions",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    AnchorCard {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            val recent = uiState.focusHistory.take(8)
                            recent.forEachIndexed { idx, session ->
                                val mins = (session.actualSeconds / 60).coerceAtLeast(1)
                                val modeTitle = FocusMode.entries.firstOrNull { it.name == session.modeName }?.title
                                    ?: session.modeName
                                val titleLine = buildString {
                                    if (session.subject.isNotBlank()) {
                                        append(session.subject)
                                        append(" \u2022 ")
                                    }
                                    append(modeTitle)
                                }
                                val subtitleParts = buildList {
                                    add(session.dateKey)
                                    if (session.taskName.isNotBlank()) add(session.taskName)
                                    if (session.interruptionCount > 0) add("${session.interruptionCount} pauses")
                                    if (session.reflection.isNotBlank()) add(session.reflection)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = titleLine,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = subtitleParts.joinToString(" \u2022 "),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = if (session.completed) "${mins}m" else "${mins}m (ended)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (session.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (idx < recent.lastIndex) {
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

    if (showCustomDurationDialog) {
        var input by remember { mutableStateOf(selectedMinutes.toString()) }
        val parsed = input.toIntOrNull()
        AlertDialog(
            onDismissRequest = { showCustomDurationDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Custom Focus Duration") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { v -> if (v.length <= 3 && v.all { it.isDigit() }) input = v },
                    label = { Text("Minutes (1\u2013180)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (parsed != null) selectedMinutes = parsed.coerceIn(1, 180)
                        showCustomDurationDialog = false
                    },
                    enabled = parsed != null && parsed in 1..180
                ) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDurationDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCustomSubjectDialog) {
        var subjectInput by remember { mutableStateOf(customSubjectInput) }
        AlertDialog(
            onDismissRequest = { showCustomSubjectDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Custom Subject") },
            text = {
                OutlinedTextField(
                    value = subjectInput,
                    onValueChange = { if (it.length <= 30) subjectInput = it },
                    label = { Text("Subject name") },
                    placeholder = { Text("e.g., Economics, History, Guitar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        customSubjectInput = subjectInput.trim()
                        if (customSubjectInput.isNotBlank()) selectedSubject = ""
                        showCustomSubjectDialog = false
                    },
                    enabled = subjectInput.trim().isNotEmpty()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomSubjectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCreateTimeBlockDialog || editingTimeBlock != null) {
        TimeBlockEditorDialog(
            initial = editingTimeBlock,
            availableApps = availableDistracting,
            onDismiss = {
                showCreateTimeBlockDialog = false
                editingTimeBlock = null
            },
            onSave = { id, name, type, startH, startM, endH, endM, daysMask, restrictedPkgs, isStrict ->
                onSaveTimeBlock(id, name, type, startH, startM, endH, endM, daysMask, restrictedPkgs, isStrict)
                showCreateTimeBlockDialog = false
                editingTimeBlock = null
            }
        )
    }
}

@Composable
private fun ActiveFocusScreen(
    mode: FocusMode,
    timerStyle: FocusTimerStyle,
    subject: String,
    taskName: String,
    isPaused: Boolean,
    displaySeconds: Int,
    interruptionCount: Int,
    restrictedCount: Int,
    onTogglePause: () -> Unit,
    onFinishStopwatch: () -> Unit,
    onEndSession: () -> Unit
) {
    val mins = displaySeconds / 60
    val secs = displaySeconds % 60
    val clockText = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "${mode.title.uppercase()} \u2022 ${timerStyle.title.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        if (subject.isNotBlank() || taskName.isNotBlank()) {
            val label = listOf(subject, taskName).filter { it.isNotBlank() }.joinToString(" \u2022 ")
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Text(
            text = clockText,
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(vertical = 18.dp)
        )
        val statusText = buildString {
            append(
                when {
                    isPaused -> "Session paused"
                    mode.restrictsApps && restrictedCount > 0 -> "$restrictedCount distracting apps paused"
                    else -> mode.subtitle
                }
            )
            if (interruptionCount > 0) {
                append(" \u00B7 $interruptionCount ${if (interruptionCount == 1) "pause" else "pauses"}")
            }
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (timerStyle == FocusTimerStyle.STOPWATCH) {
                OutlinedButton(
                    onClick = onEndSession,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                ) {
                    Text("End Early")
                }
                Button(
                    onClick = onFinishStopwatch,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                ) {
                    Text("Finish & Save")
                }
            } else {
                OutlinedButton(
                    onClick = onEndSession,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                ) {
                    Text("End Session")
                }
                Button(
                    onClick = onTogglePause,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                ) {
                    Text(if (isPaused) "Resume" else "Pause")
                }
            }
        }
        if (timerStyle == FocusTimerStyle.STOPWATCH) {
            TextButton(
                onClick = onTogglePause,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(if (isPaused) "Resume Stopwatch" else "Pause Stopwatch")
            }
        }
    }
}

@Composable
private fun FocusCompleteScreen(
    session: CompletedFocusSessionEntity,
    onSaveReflection: (String) -> Unit,
    onDone: () -> Unit
) {
    var reflection by remember { mutableStateOf("") }
    val actualMins = (session.actualSeconds / 60).coerceAtLeast(1)
    val reclaimedMins = session.estimatedReclaimedSeconds / 60
    val modeTitle = FocusMode.entries.firstOrNull { it.name == session.modeName }?.title ?: session.modeName
    val subjectLabel = listOf(session.subject, session.taskName).filter { it.isNotBlank() }.joinToString(" \u2022 ")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnchorCard {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (session.completed) "Focus session complete." else "Focus session ended.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (subjectLabel.isNotBlank()) {
                    Text(
                        text = subjectLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = buildString {
                        append("Completed $actualMins min in $modeTitle.")
                        if (session.interruptionCount > 0) {
                            append(" ${session.interruptionCount} ${if (session.interruptionCount == 1) "pause" else "pauses"}.")
                        }
                        if (reclaimedMins > 0) {
                            append(" +${reclaimedMins}m counted toward today's reclaimed time.")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = reflection,
                    onValueChange = { reflection = it },
                    label = { Text("Study notes or reflection (optional)") },
                    singleLine = false,
                    maxLines = 3,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = onDone,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Skip")
                    }
                    Button(
                        onClick = { onSaveReflection(reflection) },
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeBlockEditorDialog(
    initial: FocusSessionEntity?,
    availableApps: List<com.anchor.focus.data.usage.AppUsageSummary>,
    onDismiss: () -> Unit,
    onSave: (Long, String, ScheduleBlockType, Int, Int, Int, Int, Int, Set<String>, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "Morning Study") }
    var blockType by remember {
        mutableStateOf(
            initial?.let { ScheduleBlockType.fromRaw(it.blockType) } ?: ScheduleBlockType.STUDY
        )
    }
    var startHour by remember { mutableStateOf(initial?.startHour?.toString()?.padStart(2, '0') ?: "09") }
    var startMin by remember { mutableStateOf(initial?.startMinute?.toString()?.padStart(2, '0') ?: "00") }
    var endHour by remember { mutableStateOf(initial?.endHour?.toString()?.padStart(2, '0') ?: "11") }
    var endMin by remember { mutableStateOf(initial?.endMinute?.toString()?.padStart(2, '0') ?: "00") }
    var daysMask by remember { mutableStateOf(initial?.daysMask ?: ScheduleEngine.WEEKDAYS_MASK) }
    var selectedPackages by remember {
        mutableStateOf(
            initial?.let { ScheduleEngine.restrictedPackages(it) }
                ?: availableApps.map { it.packageName }.toSet()
        )
    }

    val sh = startHour.toIntOrNull()
    val sm = startMin.toIntOrNull()
    val eh = endHour.toIntOrNull()
    val em = endMin.toIntOrNull()
    val timesValid = sh != null && sh in 0..23 &&
        sm != null && sm in 0..59 &&
        eh != null && eh in 0..23 &&
        em != null && em in 0..59 &&
        (sh * 60 + sm) != (eh * 60 + em)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "New Time Block" else "Edit Time Block") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Block name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ScheduleBlockType.entries.forEach { type ->
                        FilterChip(
                            selected = blockType == type,
                            onClick = {
                                blockType = type
                                if (type == ScheduleBlockType.BEDTIME && initial == null) {
                                    name = "Bedtime Wind-Down"
                                    startHour = "22"
                                    startMin = "30"
                                    endHour = "06"
                                    endMin = "30"
                                    daysMask = ScheduleEngine.ALL_DAYS_MASK
                                } else if (type == ScheduleBlockType.BREAK && initial == null) {
                                    name = "Rest Break"
                                }
                            },
                            label = { Text(type.title) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = startHour,
                        onValueChange = { v -> if (v.length <= 2 && v.all { it.isDigit() }) startHour = v },
                        label = { Text("Start H") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = startMin,
                        onValueChange = { v -> if (v.length <= 2 && v.all { it.isDigit() }) startMin = v },
                        label = { Text("Start M") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHour,
                        onValueChange = { v -> if (v.length <= 2 && v.all { it.isDigit() }) endHour = v },
                        label = { Text("End H") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endMin,
                        onValueChange = { v -> if (v.length <= 2 && v.all { it.isDigit() }) endMin = v },
                        label = { Text("End M") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                    dayLabels.forEachIndexed { idx, label ->
                        val bit = 1 shl idx
                        val active = (daysMask and bit) != 0
                        FilterChip(
                            selected = active,
                            onClick = { daysMask = daysMask xor bit },
                            label = { Text(label) }
                        )
                    }
                }

                if (blockType.restrictsApps && availableApps.isNotEmpty()) {
                    Text(
                        text = "Paused apps (${selectedPackages.size} selected)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableApps.take(5).forEach { app ->
                            val included = selectedPackages.contains(app.packageName)
                            FilterChip(
                                selected = included,
                                onClick = {
                                    selectedPackages = if (included) {
                                        selectedPackages - app.packageName
                                    } else {
                                        selectedPackages + app.packageName
                                    }
                                },
                                label = { Text(app.appName.take(10)) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (sh != null && sm != null && eh != null && em != null && (sh * 60 + sm) != (eh * 60 + em)) {
                        onSave(
                            initial?.id ?: 0L,
                            name,
                            blockType,
                            sh,
                            sm,
                            eh,
                            em,
                            daysMask,
                            selectedPackages,
                            blockType == ScheduleBlockType.DEEP_FOCUS
                        )
                    }
                },
                enabled = timesValid && daysMask != 0
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
