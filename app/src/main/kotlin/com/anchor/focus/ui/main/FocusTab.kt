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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    var showFocusSetupSheet by remember { mutableStateOf(false) }

    val availableDistracting = uiState.distractingApps.ifEmpty { uiState.topApps }
    var selectedPackages by remember(availableDistracting.size) {
        mutableStateOf(availableDistracting.map { it.packageName }.toSet())
    }

    val effectiveSubject = customSubjectInput.trim().ifBlank { selectedSubject }
    val todayProd = uiState.todayProductivity
    val focusGoalMinutes = 120
    val rawProgress = (todayProd.completedMinutes.toFloat() / focusGoalMinutes.toFloat()).coerceIn(0f, 1f)
    val animatedGoalProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "focusGoalRingProgress"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.lg)
    ) {
        Text(
            text = "Focus",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.align(Alignment.TopStart)
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(228.dp)
            ) {
                Canvas(modifier = Modifier.size(228.dp)) {
                    val strokeWidth = 22.dp.toPx()
                    val radius = (size.minDimension - strokeWidth) / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    if (animatedGoalProgress > 0f) {
                        val sweep = (360f * animatedGoalProgress).coerceIn(14f, 360f)
                        drawArc(
                            color = primaryColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        // Moving arrow inside the tip; disappears once goal reaches 100%
                        if (rawProgress < 1f) {
                            val tipAngleRad = Math.toRadians((-90f + sweep).toDouble())
                            val tipX = center.x + radius * cos(tipAngleRad).toFloat()
                            val tipY = center.y + radius * sin(tipAngleRad).toFloat()
                            val tangentRad = tipAngleRad + Math.PI / 2.0
                            val arrowLen = strokeWidth * 0.34f
                            val arrowWing = strokeWidth * 0.24f
                            val fwdX = cos(tangentRad).toFloat()
                            val fwdY = sin(tangentRad).toFloat()
                            val perpX = -fwdY
                            val perpY = fwdX
                            val tipPt = Offset(
                                tipX + fwdX * arrowLen * 0.5f,
                                tipY + fwdY * arrowLen * 0.5f
                            )
                            val tailPt = Offset(
                                tipX - fwdX * arrowLen * 0.5f,
                                tipY - fwdY * arrowLen * 0.5f
                            )
                            val wing1 = Offset(
                                tipX - fwdX * arrowLen * 0.1f + perpX * arrowWing,
                                tipY - fwdY * arrowLen * 0.1f + perpY * arrowWing
                            )
                            val wing2 = Offset(
                                tipX - fwdX * arrowLen * 0.1f - perpX * arrowWing,
                                tipY - fwdY * arrowLen * 0.1f - perpY * arrowWing
                            )
                            val arrowColor = Color(0xFF0E1410)
                            val arrowStroke = 2.5.dp.toPx()
                            drawLine(arrowColor, tailPt, tipPt, strokeWidth = arrowStroke, cap = StrokeCap.Round)
                            drawLine(arrowColor, tipPt, wing1, strokeWidth = arrowStroke, cap = StrokeCap.Round)
                            drawLine(arrowColor, tipPt, wing2, strokeWidth = arrowStroke, cap = StrokeCap.Round)
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val hrs = todayProd.completedMinutes / 60
                    val mins = todayProd.completedMinutes % 60
                    val focusTotalLabel = if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
                    Text(
                        text = focusTotalLabel,
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Focus goal 2h",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .clickable { showFocusSetupSheet = true },
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Start focus timer",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Start Focus",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }

    if (showFocusSetupSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFocusSetupSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Timer Mode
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
                                .heightIn(min = 42.dp)
                        )
                    }
                }

                // Focus Mode (Deep Focus, Study, Rest, Custom)
                Text(
                    text = "MODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FocusMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.title) }
                        )
                    }
                }

                // Topic / Subject
                Text(
                    text = "TOPIC",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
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
                        label = { Text(if (hasCustomSubject) customSubjectInput.trim() else "+ Custom") }
                    )
                }

                if (selectedStyle != FocusTimerStyle.STOPWATCH) {
                    Text(
                        text = "DURATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val presets = AnchorPresets.FocusDurations
                        presets.forEach { mins ->
                            FilterChip(
                                selected = selectedMinutes == mins,
                                onClick = { selectedMinutes = mins },
                                label = { Text("${mins}m") }
                            )
                        }
                        val isCustom = selectedMinutes !in presets
                        FilterChip(
                            selected = isCustom,
                            onClick = { showCustomDurationDialog = true },
                            label = { Text(if (isCustom) "${selectedMinutes}m" else "+ Custom") }
                        )
                    }
                }

                Button(
                    onClick = {
                        showFocusSetupSheet = false
                        onStartFocus(
                            selectedMode,
                            selectedStyle,
                            selectedMinutes,
                            effectiveSubject,
                            taskNameInput.trim(),
                            selectedPackages
                        )
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 16.dp)
                        .heightIn(min = 52.dp)
                ) {
                    Text("Continue")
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
    var selectedBackdrop by rememberSaveable { mutableStateOf(FocusBackdrop.DEFAULT) }
    var showBackdropPicker by remember { mutableStateOf(false) }

    FocusWallpaperContainer(
        backdrop = selectedBackdrop,
        progress = animatedProgress,
        isPaused = isPaused
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 16.dp)
                    .clickable { showBackdropPicker = true },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = selectedBackdrop.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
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

    if (showBackdropPicker) {
        AlertDialog(
            onDismissRequest = { showBackdropPicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Themes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FocusBackdrop.entries.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { backdrop ->
                                val isSelected = backdrop == selectedBackdrop
                                val previewBrush = if (backdrop.gradientColors.isEmpty()) {
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            MaterialTheme.colorScheme.surface
                                        )
                                    )
                                } else {
                                    Brush.verticalGradient(backdrop.gradientColors)
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(88.dp)
                                        .clickable {
                                            selectedBackdrop = backdrop
                                            showBackdropPicker = false
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                        }
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(previewBrush)
                                            .padding(10.dp)
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = backdrop.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (backdrop == FocusBackdrop.DEFAULT) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                Color(0xFFF3EFE6)
                                            },
                                            modifier = Modifier.align(Alignment.BottomStart)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBackdropPicker = false }) {
                    Text("Close")
                }
            }
        )
    }
}

private enum class FocusBackdrop(
    val title: String,
    val gradientColors: List<Color>
) {
    DEFAULT(
        title = "Ambient",
        gradientColors = emptyList()
    ),
    AURORA(
        title = "Aurora",
        gradientColors = listOf(Color(0xFF0E4D3B), Color(0xFF091B18))
    ),
    FOREST(
        title = "Forest",
        gradientColors = listOf(Color(0xFF1B3A2C), Color(0xFF0D1712))
    ),
    STARRY_SKY(
        title = "Starry Sky",
        gradientColors = listOf(Color(0xFF162838), Color(0xFF090E14))
    ),
    OCEAN(
        title = "Ocean",
        gradientColors = listOf(Color(0xFF143546), Color(0xFF0A141B))
    ),
    WARM_DUSK(
        title = "Warm Dusk",
        gradientColors = listOf(Color(0xFF442C1E), Color(0xFF1A1310))
    )
}

@Composable
private fun FocusWallpaperContainer(
    backdrop: FocusBackdrop,
    progress: Float,
    isPaused: Boolean,
    content: @Composable () -> Unit
) {
    if (backdrop == FocusBackdrop.DEFAULT) {
        FocusAmbientBackground(progress = progress, isPaused = isPaused) {
            content()
        }
    } else {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(
                onBackground = Color(0xFFF3EFE6),
                onSurface = Color(0xFFF3EFE6),
                onSurfaceVariant = Color(0xFFC8C2B6),
                surfaceVariant = Color(0xFF2B3038),
                surface = Color(0xFF1E2229)
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(backdrop.gradientColors))
            ) {
                content()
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
