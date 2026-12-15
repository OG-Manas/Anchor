package com.anchor.focus.ui.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.anchor.focus.core.HapticHelper
import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.service.FocusMode
import com.anchor.focus.service.FocusSubjects
import com.anchor.focus.service.FocusTimerStyle
import com.anchor.focus.ui.design.AnchorCard
import com.anchor.focus.ui.design.AnchorPresets
import com.anchor.focus.ui.theme.AnchorSpacing
import com.anchor.focus.ui.theme.AnchorTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FocusTab(
    uiState: DashboardUiState,
    onStartFocus: (FocusMode, FocusTimerStyle, Int, String, String, Set<String>) -> Unit,
    onTogglePauseFocus: () -> Unit,
    onFinishStopwatch: () -> Unit,
    onEndFocusEarly: () -> Unit,
    onSaveReflection: (Long, String) -> Unit,
    onDismissCompletedFocus: () -> Unit
) {
    val activeFocus = uiState.settings.activeFocusState
    val completedSession = uiState.lastCompletedFocus
    val stage = when {
        activeFocus != null -> 1
        completedSession != null -> 2
        else -> 0
    }
    val reducedMotion = rememberReducedMotion()
    val view = LocalView.current

    LaunchedEffect(completedSession?.id) {
        if (completedSession != null && completedSession.completed) {
            HapticHelper.playFocusComplete(view)
        }
    }

    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            val duration = if (reducedMotion) 0 else 220
            fadeIn(animationSpec = tween(duration)) togetherWith fadeOut(animationSpec = tween(duration))
        },
        label = "focusStageTransition"
    ) { targetStage ->
        when (targetStage) {
            1 -> if (activeFocus != null) {
                ActiveFocusScreen(
                    mode = activeFocus.mode,
                    timerStyle = activeFocus.timerStyle,
                    plannedMinutes = activeFocus.plannedMinutes,
                    subject = activeFocus.subject,
                    taskName = activeFocus.taskName,
                    scheduleName = activeFocus.scheduleName,
                    isPaused = activeFocus.isPaused,
                    displaySeconds = uiState.focusRemainingSeconds,
                    interruptionCount = activeFocus.interruptionCount,
                    restrictedCount = activeFocus.restrictedPackages.size,
                    onTogglePause = onTogglePauseFocus,
                    onFinishStopwatch = onFinishStopwatch,
                    onEndSession = onEndFocusEarly
                )
            }

            2 -> if (completedSession != null) {
                FocusCompleteScreen(
                    session = completedSession,
                    onSaveReflection = { reflection -> onSaveReflection(completedSession.id, reflection) },
                    onDone = onDismissCompletedFocus
                )
            }

            else -> FocusSetupContent(
                uiState = uiState,
                onStartFocus = onStartFocus
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusSetupContent(
    uiState: DashboardUiState,
    onStartFocus: (FocusMode, FocusTimerStyle, Int, String, String, Set<String>) -> Unit
) {

    var selectedStyle by rememberSaveable { mutableStateOf(FocusTimerStyle.COUNTDOWN) }
    var selectedMode by rememberSaveable { mutableStateOf(FocusMode.STUDY) }
    var selectedMinutes by rememberSaveable { mutableStateOf(25) }
    var selectedSubject by rememberSaveable { mutableStateOf("") }
    var customSubjectInput by rememberSaveable { mutableStateOf("") }
    var taskNameInput by rememberSaveable { mutableStateOf("") }
    var showCustomDurationDialog by remember { mutableStateOf(false) }
    var showCustomSubjectDialog by remember { mutableStateOf(false) }

    val availableDistracting = uiState.distractingApps.ifEmpty { uiState.topApps }
    var selectedPackages by remember(availableDistracting.size) {
        mutableStateOf(availableDistracting.map { it.packageName }.toSet())
    }

    val effectiveSubject = customSubjectInput.trim().ifBlank { selectedSubject }
    val todayProd = uiState.todayProductivity

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AnchorSpacing.lg)
    ) {
        item(key = "focus_header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Focus",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Study time today: ${todayProd.completedMinutes} min \u2022 ${todayProd.completedSessionCount} completed",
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
                        text = "TIMER MODE",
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
                        val presets = AnchorPresets.FocusDurations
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
                            text = "Counts upward until you tap Finish & Save. Sessions of 5+ min count toward time saved.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FocusMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode.title) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (selectedMode.restrictsApps && availableDistracting.isNotEmpty()) {
                        Text(
                            text = "${selectedPackages.size} distracting apps paused during session",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val ctaLabel = buildString {
                        append("Start ")
                        if (effectiveSubject.isNotBlank()) {
                            append(effectiveSubject)
                            append(" ")
                        }
                        if (selectedStyle == FocusTimerStyle.STOPWATCH) {
                            append("Stopwatch")
                        } else {
                            append("(${selectedMinutes}m)")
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

        if (uiState.focusHistory.isNotEmpty()) {
            item(key = "focus_history") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Session History",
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
                                    if (session.scheduleName.isNotBlank()) add("Planned: ${session.scheduleName}")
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
}

@Composable
private fun ActiveFocusScreen(
    mode: FocusMode,
    timerStyle: FocusTimerStyle,
    plannedMinutes: Int,
    subject: String,
    taskName: String,
    scheduleName: String,
    isPaused: Boolean,
    displaySeconds: Int,
    interruptionCount: Int,
    restrictedCount: Int,
    onTogglePause: () -> Unit,
    onFinishStopwatch: () -> Unit,
    onEndSession: () -> Unit
) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val mins = displaySeconds / 60
    val secs = displaySeconds % 60
    val clockText = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"

    val totalSecs = (plannedMinutes * 60).coerceAtLeast(1)
    val rawProgress = if (timerStyle == FocusTimerStyle.STOPWATCH) {
        ((displaySeconds % 3600).toFloat() / 3600f).coerceIn(0.05f, 1f)
    } else {
        ((totalSecs - displaySeconds).toFloat() / totalSecs.toFloat()).coerceIn(0f, 1f)
    }
    val reducedMotion = rememberReducedMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 450, easing = FastOutSlowInEasing),
        label = "focusRingProgress"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary

    FocusAmbientBackground(progress = animatedProgress, isPaused = isPaused) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (scheduleName.isNotBlank()) {
                    "PLANNED: ${scheduleName.uppercase()}"
                } else {
                    "${mode.title.uppercase()} \u2022 ${timerStyle.title.uppercase()}"
                },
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

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(vertical = 22.dp)
                    .size(224.dp)
            ) {
                Canvas(modifier = Modifier.size(224.dp)) {
                    val stroke = 10.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = primaryColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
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
                    text = if (session.completed) "Activity complete." else "Focus session ended.",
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
                        append("Completed $actualMins min study time in $modeTitle.")
                        if (session.scheduleName.isNotBlank()) {
                            append(" Marked \"${session.scheduleName}\" completed in Plan.")
                        }
                        if (reclaimedMins > 0) {
                            append(" +${reclaimedMins}m time saved.")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = reflection,
                    onValueChange = { reflection = it },
                    label = { Text("Session reflection (optional)") },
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

@Preview(showBackground = true)
@Composable
private fun FocusTabPreview() {
    AnchorTheme {
        FocusTab(
            uiState = DashboardUiState(),
            onStartFocus = { _, _, _, _, _, _ -> },
            onTogglePauseFocus = {},
            onFinishStopwatch = {},
            onEndFocusEarly = {},
            onSaveReflection = { _, _ -> },
            onDismissCompletedFocus = {}
        )
    }
}
