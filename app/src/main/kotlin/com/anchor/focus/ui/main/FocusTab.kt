package com.anchor.focus.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.anchor.focus.service.FocusMode
import com.anchor.focus.ui.design.AnchorCard

@Composable
internal fun FocusTab(
    uiState: DashboardUiState,
    onStartFocus: (FocusMode, Int, Set<String>) -> Unit,
    onTogglePauseFocus: () -> Unit,
    onEndFocusEarly: () -> Unit,
    onSaveReflection: (Long, String) -> Unit,
    onDismissCompletedFocus: () -> Unit
) {
    val activeFocus = uiState.settings.activeFocusState
    val completedSession = uiState.lastCompletedFocus

    if (activeFocus != null) {
        ActiveFocusScreen(
            mode = activeFocus.mode,
            isPaused = activeFocus.isPaused,
            remainingSeconds = uiState.focusRemainingSeconds,
            restrictedCount = activeFocus.restrictedPackages.size,
            onTogglePause = onTogglePauseFocus,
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

    var selectedMode by rememberSaveable { mutableStateOf(FocusMode.DEEP_FOCUS) }
    var selectedMinutes by rememberSaveable { mutableStateOf(25) }
    var showCustomDurationDialog by remember { mutableStateOf(false) }

    val availableDistracting = uiState.distractingApps.ifEmpty { uiState.topApps }
    var selectedPackages by remember(availableDistracting.size) {
        mutableStateOf(availableDistracting.map { it.packageName }.toSet())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "focus_header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Focus",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Put reclaimed time somewhere meaningful",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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

                    Button(
                        onClick = { onStartFocus(selectedMode, selectedMinutes, selectedPackages) },
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text("Start ${selectedMode.title} (${selectedMinutes}m)")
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
                            val recent = uiState.focusHistory.take(6)
                            recent.forEachIndexed { idx, session ->
                                val mins = (session.actualSeconds / 60).coerceAtLeast(1)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = FocusMode.entries.firstOrNull { it.name == session.modeName }?.title
                                                ?: session.modeName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (session.reflection.isNotBlank()) {
                                                "${session.dateKey} \u2022 ${session.reflection}"
                                            } else {
                                                session.dateKey
                                            },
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
}

@Composable
private fun ActiveFocusScreen(
    mode: FocusMode,
    isPaused: Boolean,
    remainingSeconds: Int,
    restrictedCount: Int,
    onTogglePause: () -> Unit,
    onEndSession: () -> Unit
) {
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val clockText = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = mode.title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = clockText,
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(vertical = 18.dp)
        )
        Text(
            text = if (isPaused) {
                "Session paused"
            } else if (mode.restrictsApps && restrictedCount > 0) {
                "$restrictedCount distracting apps paused"
            } else {
                mode.subtitle
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                Text(
                    text = "Completed $actualMins min in ${
                        FocusMode.entries.firstOrNull { it.name == session.modeName }?.title ?: session.modeName
                    }." + if (reclaimedMins > 0) " +${reclaimedMins}m counted toward today's reclaimed time." else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = reflection,
                    onValueChange = { reflection = it },
                    label = { Text("Optional reflection (what did you work on?)") },
                    singleLine = true,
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
