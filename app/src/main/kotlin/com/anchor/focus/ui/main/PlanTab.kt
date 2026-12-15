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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.anchor.focus.data.local.FocusSessionEntity
import com.anchor.focus.data.local.ScheduleBlockLogEntity
import com.anchor.focus.data.local.ScheduleBlockStatus
import com.anchor.focus.service.ScheduleBlockType
import com.anchor.focus.service.ScheduleEngine
import com.anchor.focus.ui.design.AnchorCard
import com.anchor.focus.ui.theme.AnchorSpacing
import com.anchor.focus.ui.theme.AnchorTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanTab(
    uiState: DashboardUiState,
    onStartScheduledFocus: (FocusSessionEntity) -> Unit,
    onOpenFocusTab: () -> Unit,
    onSaveTimeBlock: (Long, String, ScheduleBlockType, Int, Int, Int, Int, Int, Set<String>, Boolean) -> Unit,
    onToggleTimeBlock: (FocusSessionEntity) -> Unit,
    onSkipTimeBlockToday: (FocusSessionEntity) -> Unit,
    onDeleteTimeBlock: (Long) -> Unit,
    onMarkScheduleCompleted: (ScheduleBlockLogEntity) -> Unit
) {
    val today = remember { LocalDate.now() }
    val weekStart = remember(today) { today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val weekDays = remember(weekStart) { (0L..6L).map { weekStart.plusDays(it) } }
    var selectedDateStr by rememberSaveable { mutableStateOf(today.toString()) }
    val selectedDate = remember(selectedDateStr) { LocalDate.parse(selectedDateStr) }

    var editingTimeBlock by remember { mutableStateOf<FocusSessionEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val availableApps = uiState.distractingApps.ifEmpty { uiState.topApps }
    val blocksForSelectedDay = remember(uiState.scheduledBlocks, selectedDate) {
        uiState.scheduledBlocks
            .filter { ScheduleEngine.isScheduledOnDay(it.daysMask, selectedDate.dayOfWeek) }
            .sortedBy { ScheduleEngine.startMinuteOfDay(it) }
    }
    val logsByScheduleAndDate = remember(uiState.scheduleBlockLogs) {
        uiState.scheduleBlockLogs.associateBy { it.scheduleId to it.dateKey }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AnchorSpacing.lg)
    ) {
        item(key = "plan_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Plan",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Daily timeline & recurring time blocks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("+ New Block")
                }
            }
        }

        // Weekly Calendar Strip
        item(key = "weekly_calendar") {
            AnchorCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "WEEKLY CALENDAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        weekDays.forEach { day ->
                            val isSelected = day == selectedDate
                            val dayBlocksCount = uiState.scheduledBlocks.count {
                                it.isEnabled && ScheduleEngine.isScheduledOnDay(it.daysMask, day.dayOfWeek)
                            }
                            Surface(
                                onClick = { selectedDateStr = day.toString() },
                                shape = MaterialTheme.shapes.medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = day.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (dayBlocksCount > 0) "$dayBlocksCount" else "\u2022",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (dayBlocksCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Timeline for Selected Day
        item(key = "daily_timeline") {
            val isToday = selectedDate == today
            val dayTitle = if (isToday) {
                "Today's Timeline"
            } else {
                "${selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}'s Timeline"
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = dayTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (blocksForSelectedDay.isEmpty()) {
                    AnchorCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No activities scheduled for this day",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Add a recurring Study, Deep Focus, Break, or Bedtime block to structure your day.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    AnchorCard {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            blocksForSelectedDay.forEachIndexed { idx, block ->
                                val type = ScheduleBlockType.fromRaw(block.blockType)
                                val startStr = ScheduleEngine.formatMinuteOfDay(ScheduleEngine.startMinuteOfDay(block))
                                val endStr = ScheduleEngine.formatMinuteOfDay(ScheduleEngine.endMinuteOfDay(block))
                                val log = logsByScheduleAndDate[block.id to selectedDateStr]
                                val isActiveNow = isToday && uiState.activeScheduledBlock?.id == block.id
                                val isSkipped = block.skippedDateKey == selectedDateStr || log?.status == ScheduleBlockStatus.SKIPPED

                                val statusText = when {
                                    !block.isEnabled -> "Paused"
                                    isActiveNow -> "Active now"
                                    log?.status == ScheduleBlockStatus.COMPLETED -> "Completed"
                                    isSkipped -> "Skipped"
                                    log?.status == ScheduleBlockStatus.MISSED -> "Missed"
                                    else -> ScheduleEngine.formatDaysMask(block.daysMask)
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                                text = "${type.title} \u2022 $startStr\u2013$endStr \u2022 $statusText",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isActiveNow || log?.status == ScheduleBlockStatus.COMPLETED) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        Switch(
                                            checked = block.isEnabled,
                                            onCheckedChange = { onToggleTimeBlock(block) }
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (block.isEnabled && isToday && !isSkipped && log?.status != ScheduleBlockStatus.COMPLETED) {
                                            Button(
                                                onClick = {
                                                    onStartScheduledFocus(block)
                                                    onOpenFocusTab()
                                                },
                                                shape = MaterialTheme.shapes.medium,
                                                modifier = Modifier.heightIn(min = 40.dp)
                                            ) {
                                                Text("Start Focus")
                                            }
                                            TextButton(onClick = { onSkipTimeBlockToday(block) }) {
                                                Text("Skip")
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
                                if (idx < blocksForSelectedDay.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Completed & Missed History
        if (uiState.scheduleBlockLogs.isNotEmpty()) {
            item(key = "plan_history") {
                val recentLogs = uiState.scheduleBlockLogs.take(8)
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
                                text = "COMPLETED & MISSED BLOCKS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$completedCount done \u00B7 $missedCount missed",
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
                                        Text("Mark Done")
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
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingTimeBlock != null) {
        TimeBlockEditorDialog(
            initial = editingTimeBlock,
            availableApps = availableApps,
            onDismiss = {
                showCreateDialog = false
                editingTimeBlock = null
            },
            onSave = { id, name, type, startH, startM, endH, endM, daysMask, restrictedPkgs, isStrict ->
                onSaveTimeBlock(id, name, type, startH, startM, endH, endM, daysMask, restrictedPkgs, isStrict)
                showCreateDialog = false
                editingTimeBlock = null
            }
        )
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
        title = { Text(if (initial == null) "New Planned Activity" else "Edit Planned Activity") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Activity name") },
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

@Preview(showBackground = true)
@Composable
private fun PlanTabPreview() {
    AnchorTheme {
        PlanTab(
            uiState = DashboardUiState(),
            onStartScheduledFocus = {},
            onOpenFocusTab = {},
            onSaveTimeBlock = { _, _, _, _, _, _, _, _, _, _ -> },
            onToggleTimeBlock = {},
            onSkipTimeBlockToday = {},
            onDeleteTimeBlock = {},
            onMarkScheduleCompleted = {}
        )
    }
}
