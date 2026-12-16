package com.anchor.focus.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

                if (blocksForSelectedDay.isNotEmpty()) {
                    DayTimeAxisBar(blocks = blocksForSelectedDay)
                }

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
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = when (type) {
                                                ScheduleBlockType.STUDY -> Icons.Rounded.MenuBook
                                                ScheduleBlockType.BREAK -> Icons.Rounded.FreeBreakfast
                                                ScheduleBlockType.BEDTIME -> Icons.Rounded.NightsStay
                                                ScheduleBlockType.DEEP_FOCUS -> Icons.Rounded.Schedule
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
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

        // Suggested Quick Schedules (1-tap add)
        item(key = "suggested_schedules") {
            val presets = remember {
                listOf(
                    Triple("Morning Study", ScheduleBlockType.STUDY, Pair(6, 0) to Pair(8, 0)),
                    Triple("Evening Study", ScheduleBlockType.STUDY, Pair(18, 0) to Pair(20, 0)),
                    Triple("Bedtime Wind-down", ScheduleBlockType.BEDTIME, Pair(22, 30) to Pair(23, 30))
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "SUGGESTED SCHEDULES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(presets, key = { it.first }) { (title, type, times) ->
                        val (startPair, endPair) = times
                        val timeRange = "${startPair.first.toString().padStart(2, '0')}:${startPair.second.toString().padStart(2, '0')}\u2013${endPair.first.toString().padStart(2, '0')}:${endPair.second.toString().padStart(2, '0')}"
                        AnchorCard(modifier = Modifier.width(240.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = when (type) {
                                                ScheduleBlockType.BEDTIME -> Icons.Rounded.NightsStay
                                                else -> Icons.Rounded.WbSunny
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "$timeRange \u2022 Mon\u2013Fri",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    IconButton(
                                        onClick = {
                                            onSaveTimeBlock(
                                                0L,
                                                title,
                                                type,
                                                startPair.first,
                                                startPair.second,
                                                endPair.first,
                                                endPair.second,
                                                0b0011111, // Mon-Fri
                                                availableApps.map { it.packageName }.toSet(),
                                                true
                                            )
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Add $title",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Completed",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$completedCount",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Cancel,
                                        contentDescription = "Missed",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$missedCount",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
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
                                when (log.status) {
                                    ScheduleBlockStatus.COMPLETED -> Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Completed",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    ScheduleBlockStatus.MISSED -> IconButton(
                                        onClick = { onMarkScheduleCompleted(log) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Cancel,
                                            contentDescription = "Missed — tap to mark completed",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    else -> Icon(
                                        imageVector = Icons.Rounded.RemoveCircleOutline,
                                        contentDescription = "Skipped",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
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

@Composable
private fun DayTimeAxisBar(blocks: List<FocusSessionEntity>) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary
    val breakColor = MaterialTheme.colorScheme.secondary
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val totalMins = 1440f
            val r = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            drawRoundRect(color = trackColor, size = size, cornerRadius = r)
            blocks.filter { it.isEnabled }.forEach { block ->
                val start = ScheduleEngine.startMinuteOfDay(block).toFloat()
                val end = ScheduleEngine.endMinuteOfDay(block).toFloat()
                val blockColor = if (ScheduleBlockType.fromRaw(block.blockType).restrictsApps) {
                    activeColor
                } else {
                    breakColor
                }
                if (end > start) {
                    val left = (start / totalMins) * size.width
                    val width = ((end - start) / totalMins) * size.width
                    drawRoundRect(
                        color = blockColor,
                        topLeft = Offset(left, 0f),
                        size = Size(width.coerceAtLeast(4f), size.height),
                        cornerRadius = r
                    )
                } else {
                    val left1 = (start / totalMins) * size.width
                    val width1 = ((totalMins - start) / totalMins) * size.width
                    drawRoundRect(
                        color = blockColor,
                        topLeft = Offset(left1, 0f),
                        size = Size(width1.coerceAtLeast(4f), size.height),
                        cornerRadius = r
                    )
                    val width2 = (end / totalMins) * size.width
                    if (width2 > 0f) {
                        drawRoundRect(
                            color = blockColor,
                            topLeft = Offset(0f, 0f),
                            size = Size(width2.coerceAtLeast(4f), size.height),
                            cornerRadius = r
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("00:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("12:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("24:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    var startHour by remember { mutableIntStateOf(initial?.startHour ?: 9) }
    var startMin by remember { mutableIntStateOf(initial?.startMinute ?: 0) }
    var endHour by remember { mutableIntStateOf(initial?.endHour ?: 11) }
    var endMin by remember { mutableIntStateOf(initial?.endMinute ?: 0) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }
    var daysMask by remember { mutableIntStateOf(initial?.daysMask ?: ScheduleEngine.WEEKDAYS_MASK) }
    var selectedPackages by remember {
        mutableStateOf(
            initial?.let { ScheduleEngine.restrictedPackages(it) }
                ?: availableApps.map { it.packageName }.toSet()
        )
    }

    val timesValid = (startHour * 60 + startMin) != (endHour * 60 + endMin)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (initial == null) "New Planned Activity" else "Edit Planned Activity") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                                    startHour = 22
                                    startMin = 30
                                    endHour = 6
                                    endMin = 30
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pickingStart = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Start: ${ScheduleEngine.formatMinuteOfDay(startHour * 60 + startMin)}")
                    }
                    OutlinedButton(
                        onClick = { pickingEnd = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("End: ${ScheduleEngine.formatMinuteOfDay(endHour * 60 + endMin)}")
                    }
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 140.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableApps.forEach { app ->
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
                                label = { Text(app.appName.take(14)) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (timesValid) {
                        onSave(
                            initial?.id ?: 0L,
                            name,
                            blockType,
                            startHour,
                            startMin,
                            endHour,
                            endMin,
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

    if (pickingStart || pickingEnd) {
        val isStart = pickingStart
        val pickerState = rememberTimePickerState(
            initialHour = if (isStart) startHour else endHour,
            initialMinute = if (isStart) startMin else endMin,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = {
                pickingStart = false
                pickingEnd = false
            },
            title = { Text(if (isStart) "Select start time" else "Select end time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                Button(
                    onClick = {
                        if (isStart) {
                            startHour = pickerState.hour
                            startMin = pickerState.minute
                        } else {
                            endHour = pickerState.hour
                            endMin = pickerState.minute
                        }
                        pickingStart = false
                        pickingEnd = false
                    }
                ) {
                    Text("Set")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pickingStart = false
                    pickingEnd = false
                }) {
                    Text("Cancel")
                }
            }
        )
    }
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
