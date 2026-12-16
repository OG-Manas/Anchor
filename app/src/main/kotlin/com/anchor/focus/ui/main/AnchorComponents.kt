package com.anchor.focus.ui.main

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.data.local.InterventionLogEntity
import com.anchor.focus.data.local.InterventionTypes
import com.anchor.focus.data.local.UsageLogEntity
import com.anchor.focus.data.reclaim.ReclaimCalculator
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.service.FocusMode
import com.anchor.focus.ui.design.AnchorButton
import com.anchor.focus.ui.design.AnchorButtonVariant
import com.anchor.focus.ui.design.AnchorCard
import com.anchor.focus.ui.design.AnchorChart
import com.anchor.focus.ui.design.AnchorChartDayEntry
import com.anchor.focus.ui.design.AnchorDialog
import com.anchor.focus.ui.design.AnchorEmptyState
import com.anchor.focus.ui.design.AnchorProgressIndicator
import com.anchor.focus.ui.design.AnchorStatCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun ReclaimedTimeOrbCard(
    overview: ReclaimCalculator.ReclaimOverview,
    comparisonUnit: ReclaimCalculator.ComparisonUnit,
    onShowMethodology: () -> Unit
) {
    val reclaimedSeconds = overview.estimatedReclaimedSeconds
    val reclaimedMinutes = (reclaimedSeconds ?: 0) / 60
    val hasReliableEstimate = reclaimedSeconds != null && reclaimedSeconds > 0
    val animatedMinutes by androidx.compose.animation.core.animateIntAsState(
        targetValue = if (hasReliableEstimate) reclaimedMinutes else 0,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "reclaimMinutesCountUp"
    )
    val targetProgress = if (hasReliableEstimate) overview.reclaimGoalProgress else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "reclaimOrbProgress"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val orbFillColor = if (hasReliableEstimate) {
        primaryColor.copy(alpha = 0.12f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }

    AnchorCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = CircleShape
            ) {
                Text(
                    text = "ESTIMATE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(196.dp)
                    .semantics {
                        contentDescription = if (hasReliableEstimate) {
                            "$reclaimedMinutes minutes estimated reclaimed today out of ${overview.dailyReclaimGoalMinutes} minute reclaim target"
                        } else {
                            "No estimated reclaimed time recorded yet today"
                        }
                    }
            ) {
                Canvas(modifier = Modifier.size(196.dp)) {
                    val strokeWidth = 20.dp.toPx()
                    val radius = (size.minDimension - strokeWidth) / 2f
                    val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        color = orbFillColor,
                        radius = radius - strokeWidth * 0.5f
                    )
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    if (animatedProgress > 0f) {
                        val sweep = (360f * animatedProgress).coerceIn(18f, 360f)
                        drawArc(
                            color = primaryColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        // Directional arrow inside the rounded tip of the progress arc
                        val tipAngleRad = Math.toRadians((-90f + sweep).toDouble())
                        val tipX = center.x + radius * kotlin.math.cos(tipAngleRad).toFloat()
                        val tipY = center.y + radius * kotlin.math.sin(tipAngleRad).toFloat()
                        val tangentRad = tipAngleRad + Math.PI / 2.0
                        val arrowLen = strokeWidth * 0.34f
                        val arrowWing = strokeWidth * 0.24f
                        val fwdX = kotlin.math.cos(tangentRad).toFloat()
                        val fwdY = kotlin.math.sin(tangentRad).toFloat()
                        val perpX = -fwdY
                        val perpY = fwdX
                        val tipPt = androidx.compose.ui.geometry.Offset(
                            tipX + fwdX * arrowLen * 0.5f,
                            tipY + fwdY * arrowLen * 0.5f
                        )
                        val tailPt = androidx.compose.ui.geometry.Offset(
                            tipX - fwdX * arrowLen * 0.5f,
                            tipY - fwdY * arrowLen * 0.5f
                        )
                        val wing1 = androidx.compose.ui.geometry.Offset(
                            tipX - fwdX * arrowLen * 0.1f + perpX * arrowWing,
                            tipY - fwdY * arrowLen * 0.1f + perpY * arrowWing
                        )
                        val wing2 = androidx.compose.ui.geometry.Offset(
                            tipX - fwdX * arrowLen * 0.1f - perpX * arrowWing,
                            tipY - fwdY * arrowLen * 0.1f - perpY * arrowWing
                        )
                        val arrowColor = androidx.compose.ui.graphics.Color(0xFF0E1410)
                        val arrowStroke = 2.4.dp.toPx()
                        drawLine(arrowColor, tailPt, tipPt, strokeWidth = arrowStroke, cap = StrokeCap.Round)
                        drawLine(arrowColor, tipPt, wing1, strokeWidth = arrowStroke, cap = StrokeCap.Round)
                        drawLine(arrowColor, tipPt, wing2, strokeWidth = arrowStroke, cap = StrokeCap.Round)
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (hasReliableEstimate) {
                        Text(
                            text = "$animatedMinutes min",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "reclaimed today",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Not yet",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "No saved estimate yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = if (hasReliableEstimate) {
                    ReclaimCalculator.formatComparison(reclaimedMinutes, comparisonUnit)
                } else {
                    "Estimates appear when you step back from a prompt or complete a 5m+ Focus session."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = if (hasReliableEstimate) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = onShowMethodology)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (hasReliableEstimate) {
                        "Target ${reclaimedMinutes}/${overview.dailyReclaimGoalMinutes}m \u2022 How estimates work"
                    } else {
                        "How reclaimed time is estimated"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun ScreenTimeSummaryCard(
    usageAccessGranted: Boolean,
    overview: ReclaimCalculator.ReclaimOverview,
    nightMillis: Long,
    totalOpensToday: Int = 0,
    onOpenSystemTab: () -> Unit
) {
    if (!usageAccessGranted) {
        AnchorEmptyState(
            title = "Screen time unavailable",
            message = "Enable Usage Access to measure actual daily screen time and build your 7-day baseline.",
            icon = Icons.Rounded.QueryStats,
            actionLabel = "Enable",
            onAction = onOpenSystemTab
        )
        return
    }

    val totalMins = (overview.actualScreenTimeMillis / 60_000L).toInt()
    val nightMins = (nightMillis / 60_000L).toInt()
    val avgLabel = if (overview.hasFullSevenDayBaseline && overview.sevenDayAverageMillis != null) {
        val avgMins = (overview.sevenDayAverageMillis / 60_000L).toInt()
        val deltaText = when (val pct = overview.changeVsAveragePercent) {
            null -> ""
            0 -> " \u2022 Matching average"
            else -> if (pct > 0) " \u2022 +$pct% vs avg" else " \u2022 $pct% vs avg"
        }
        "7-day avg: ${formatDurationMinutes(avgMins)}$deltaText"
    } else {
        "Building your 7-day baseline (${overview.baselineDaysCount}/7 days)."
    }

    AnchorStatCard(
        eyebrow = "SCREEN TIME TODAY",
        primaryValue = formatDurationMinutes(totalMins),
        supportingText = avgLabel,
        trailingContent = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = if (totalOpensToday > 0) "$totalOpensToday opens" else "Opens unavailable",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "Night ${formatDurationMinutes(nightMins)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    )
}

@Composable
internal fun DailyScreenTimeGoalCard(
    usageAccessGranted: Boolean,
    actualScreenTimeMillis: Long,
    goalMinutes: Int,
    progress: Float,
    isOverGoal: Boolean,
    onSelectGoalMinutes: (Int) -> Unit
) {
    var showCustomDialog by remember { mutableStateOf(false) }
    val presets = listOf(60, 120)
    val isCustom = goalMinutes !in presets
    val actualMins = (actualScreenTimeMillis / 60_000L).toInt()
    val progressColor = if (isOverGoal) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }

    AnchorCard {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DAILY SCREEN-TIME GOAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDurationMinutes(goalMinutes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (usageAccessGranted) {
                val statusText = if (isOverGoal) {
                    val overMins = (actualMins - goalMinutes).coerceAtLeast(1)
                    "${formatDurationMinutes(actualMins)} used \u2022 ${formatDurationMinutes(overMins)} over daily goal"
                } else {
                    val remaining = (goalMinutes - actualMins).coerceAtLeast(0)
                    "${formatDurationMinutes(actualMins)} of ${formatDurationMinutes(goalMinutes)} \u2022 ${formatDurationMinutes(remaining)} remaining"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isOverGoal) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                AnchorProgressIndicator(
                    progress = progress,
                    color = progressColor,
                    semanticsLabel = "Daily screen time goal progress: $actualMins of $goalMinutes minutes"
                )
            } else {
                Text(
                    text = "Goal tracking starts once Usage Access is enabled.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GoalPresetChip(
                    label = "1 hour",
                    selected = goalMinutes == 60,
                    onClick = { onSelectGoalMinutes(60) },
                    modifier = Modifier.weight(1f)
                )
                GoalPresetChip(
                    label = "2 hours",
                    selected = goalMinutes == 120,
                    onClick = { onSelectGoalMinutes(120) },
                    modifier = Modifier.weight(1f)
                )
                GoalPresetChip(
                    label = if (isCustom) "${formatDurationMinutes(goalMinutes)}" else "Custom",
                    selected = isCustom,
                    onClick = { showCustomDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showCustomDialog) {
        var customInput by remember { mutableStateOf(goalMinutes.toString()) }
        val parsed = customInput.toIntOrNull()
        val isValid = parsed != null && parsed in 15..720
        AnchorDialog(
            title = "Custom Screen-Time Goal",
            onDismissRequest = { showCustomDialog = false },
            confirmLabel = "Save",
            confirmEnabled = isValid,
            onConfirm = {
                if (parsed != null && isValid) {
                    onSelectGoalMinutes(parsed)
                }
                showCustomDialog = false
            }
        ) {
            OutlinedTextField(
                value = customInput,
                onValueChange = { input ->
                    if (input.length <= 3 && input.all { it.isDigit() }) {
                        customInput = input
                    }
                },
                label = { Text("Daily limit in minutes (15–720)") },
                singleLine = true,
                isError = customInput.isNotEmpty() && !isValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun GoalPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        label = {
            Text(
                text = label,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(
            1.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            selectedLabelColor = MaterialTheme.colorScheme.primary
        )
    )
}

@Composable
internal fun WeeklyReclaimInsightsCard(
    weeklyStats: List<ReclaimCalculator.DailyStats>,
    usageLogsByDate: Map<String, List<UsageLogEntity>>,
    appDisplayNames: Map<String, String>
) {
    if (weeklyStats.isEmpty()) {
        AnchorEmptyState(
            title = "Weekly insights",
            message = "Weekly data will appear once Anchor records daily activity.",
            icon = Icons.Rounded.QueryStats
        )
        return
    }
    var selectedIndex by remember(weeklyStats.size) { mutableStateOf(weeklyStats.lastIndex) }
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEE", Locale.getDefault()) }
    val chartEntries = remember(weeklyStats) {
        weeklyStats.map { day ->
            val label = try {
                LocalDate.parse(day.dateKey).format(dayFmt)
            } catch (_: Exception) {
                day.dateKey.takeLast(2)
            }
            AnchorChartDayEntry(
                dateKey = day.dateKey,
                dayLabel = label,
                actualScreenMinutes = (day.actualScreenTimeMillis / 60_000L).toInt(),
                estimatedReclaimedMinutes = day.estimatedReclaimedSeconds?.let { (it / 60).coerceAtLeast(0) },
                goalMinutes = day.dailyScreenTimeGoalMinutes,
                hasData = day.hasTrackedUsage || day.interventionCount > 0 || (day.estimatedReclaimedSeconds ?: 0) > 0
            )
        }
    }

    val selectedDay = weeklyStats.getOrNull(selectedIndex) ?: weeklyStats.last()
    val selectedDayApps = remember(selectedDay.dateKey, usageLogsByDate) {
        usageLogsByDate[selectedDay.dateKey]
            .orEmpty()
            .filter { it.foregroundMillis > 0L }
            .sortedByDescending { it.foregroundMillis }
            .take(4)
    }

    AnchorCard {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "7-DAY INSIGHTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = selectedDay.dateKey,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            AnchorChart(
                entries = chartEntries,
                selectedIndex = selectedIndex,
                onSelectDay = { selectedIndex = it }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Selected Day Breakdown
            val dayActualMins = (selectedDay.actualScreenTimeMillis / 60_000L).toInt()
            val reclaimedText = selectedDay.estimatedReclaimedSeconds?.let { "${it / 60}m est." } ?: "Unavailable"
            val goalText = when (selectedDay.metScreenTimeGoal) {
                null -> "No goal comparison"
                true -> "Within ${formatDurationMinutes(selectedDay.dailyScreenTimeGoalMinutes)} goal"
                false -> {
                    val over = (dayActualMins - selectedDay.dailyScreenTimeGoalMinutes).coerceAtLeast(1)
                    "Over goal by ${formatDurationMinutes(over)}"
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedDay.hasTrackedUsage) {
                            "Screen time: ${formatDurationMinutes(dayActualMins)}"
                        } else {
                            "Screen time: No data recorded"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = goalText,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (selectedDay.metScreenTimeGoal) {
                            true -> MaterialTheme.colorScheme.primary
                            false -> MaterialTheme.colorScheme.error
                            null -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Text(
                    text = "Interventions: ${selectedDay.interventionCount} (${selectedDay.leftCount} left) \u2022 Reclaimed: $reclaimedText",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (selectedDayApps.isNotEmpty()) {
                    Column(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectedDayApps.forEach { usage ->
                            val displayName = appDisplayNames[usage.packageName]
                                ?: usage.packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                            val appMins = (usage.foregroundMillis / 60_000L).toInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (appMins > 0) formatDurationMinutes(appMins) else "<1m",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else if (selectedDay.hasTrackedUsage) {
                    Text(
                        text = "Per-app breakdown unavailable for this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private sealed interface AnchorActivityEvent {
    val sortTimestampMillis: Long
    val title: String
    val subtitle: String
    val outcomeText: String
    val positiveOutcome: Boolean

    data class Intervention(
        override val sortTimestampMillis: Long,
        override val title: String,
        override val subtitle: String,
        override val outcomeText: String,
        override val positiveOutcome: Boolean
    ) : AnchorActivityEvent

    data class Focus(
        override val sortTimestampMillis: Long,
        override val title: String,
        override val subtitle: String,
        override val outcomeText: String,
        override val positiveOutcome: Boolean
    ) : AnchorActivityEvent
}

@Composable
internal fun AnchorActivityCard(
    interventions: List<InterventionLogEntity>,
    focusSessions: List<CompletedFocusSessionEntity> = emptyList()
) {
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()) }
    val zone = remember { ZoneId.systemDefault() }

    val timeline = remember(interventions, focusSessions) {
        val items = ArrayList<AnchorActivityEvent>(interventions.size + focusSessions.size)
        interventions.forEach { item ->
            val timeLabel = Instant.ofEpochMilli(item.timestampMillis).atZone(zone).format(timeFormatter)
            val kindLabel = when (item.interventionType) {
                InterventionTypes.NO_SCROLL -> "NoScroll intervention"
                else -> "BePresent prompt"
            }
            val savedSecs = item.estimatedSavedSeconds
            val outcome = if (item.userLeft) {
                if (savedSecs != null && savedSecs > 0) "Stepped back (~${savedSecs / 60}m est.)" else "Stepped back"
            } else {
                "Continued"
            }
            items.add(
                AnchorActivityEvent.Intervention(
                    sortTimestampMillis = item.timestampMillis,
                    title = item.appName,
                    subtitle = "$timeLabel \u2022 $kindLabel",
                    outcomeText = outcome,
                    positiveOutcome = item.userLeft
                )
            )
        }
        focusSessions.forEach { session ->
            val timeLabel = Instant.ofEpochMilli(session.endMillis).atZone(zone).format(timeFormatter)
            val modeTitle = FocusMode.entries.firstOrNull { it.name == session.modeName }?.title ?: session.modeName
            val mins = (session.actualSeconds / 60).coerceAtLeast(1)
            val outcome = if (session.completed) "Completed (${mins}m)" else "Ended early (${mins}m)"
            items.add(
                AnchorActivityEvent.Focus(
                    sortTimestampMillis = session.endMillis,
                    title = modeTitle,
                    subtitle = "$timeLabel \u2022 Focus session",
                    outcomeText = outcome,
                    positiveOutcome = session.completed
                )
            )
        }
        items.sortedByDescending { it.sortTimestampMillis }.take(8)
    }

    if (timeline.isEmpty()) {
        AnchorEmptyState(
            title = "Quiet timeline today",
            message = "BePresent prompts, NoScroll boundaries, and Focus sessions will appear here as they happen.",
            icon = Icons.Rounded.HourglassEmpty
        )
        return
    }

    AnchorCard {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            timeline.forEachIndexed { idx, entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = entry.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = entry.outcomeText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (entry.positiveOutcome) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                if (idx < timeline.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun AppIconBadge(
    packageName: String,
    appName: String,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val isPreview = LocalInspectionMode.current
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = packageName, key2 = isPreview) {
        if (!isPreview && packageName.isNotBlank()) {
            value = withContext(Dispatchers.IO) {
                try {
                    val drawable = context.packageManager.getApplicationIcon(packageName)
                    drawableToBitmap(drawable, sizePx = 96).asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(MaterialTheme.shapes.small)
        )
    } else {
        val initial = appName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
    }
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

internal fun formatDurationMinutes(totalMinutes: Int): String {
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
}

@Composable
internal fun HeroBudgetModule(
    limitMins: Int,
    usedSecs: Int,
    exhausted: Boolean,
    onSelectBudget: (Int) -> Unit
) {
    val limitSecs = limitMins * 60
    val remainingSecs = (limitSecs - usedSecs).coerceAtLeast(0)
    val rawProgress = if (limitSecs <= 0) 1f else (usedSecs.toFloat() / limitSecs.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "budgetProgress"
    )

    val isNearLimit = !exhausted && limitSecs > 0 && rawProgress >= 0.8f
    val accentColor by animateColorAsState(
        targetValue = when {
            exhausted -> MaterialTheme.colorScheme.error
            isNearLimit -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(durationMillis = 250),
        label = "budgetAccent"
    )

    val heroText = when {
        limitMins == 0 -> "Blocked"
        remainingSecs == 0 -> "0m 00s left"
        else -> "${formatSeconds(remainingSecs)} left"
    }

    AnchorCard {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "SHORTS & REELS BUDGET",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = heroText,
                style = MaterialTheme.typography.displayLarge,
                color = if (exhausted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = if (limitMins > 0) {
                    "${formatSeconds(usedSecs)} of ${limitMins}m used today"
                } else {
                    "Reels, Shorts & TikTok blocked immediately"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(MaterialTheme.shapes.small)
                    .semantics {
                        contentDescription = "Daily short-form budget used"
                        stateDescription = if (limitMins > 0) {
                            "${(rawProgress * 100).toInt()} percent used"
                        } else {
                            "Blocked immediately"
                        }
                    },
                color = accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            var showCustomBudgetDialog by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf(0, 5, 10, 15)
                presets.forEach { mins ->
                    val selected = limitMins == mins
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectBudget(mins) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = if (mins == 0) {
                                    "Block short-form feeds immediately"
                                } else {
                                    "$mins minutes daily short-form budget"
                                }
                            },
                        label = {
                            Text(
                                text = "${mins}m",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        },
                        shape = MaterialTheme.shapes.small,
                        border = if (selected) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                        } else {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
                val isCustom = limitMins !in presets
                FilterChip(
                    selected = isCustom,
                    onClick = { showCustomBudgetDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    label = {
                        Text(
                            text = if (isCustom) "${limitMins}m" else "Custom",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    },
                    shape = MaterialTheme.shapes.small,
                    border = if (isCustom) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            if (showCustomBudgetDialog) {
                var customInput by remember { mutableStateOf(limitMins.toString()) }
                val parsed = customInput.toIntOrNull()
                AlertDialog(
                    onDismissRequest = { showCustomBudgetDialog = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                    title = { Text("Custom Short-Form Budget") },
                    text = {
                        OutlinedTextField(
                            value = customInput,
                            onValueChange = { v ->
                                if (v.length <= 3 && v.all { it.isDigit() }) customInput = v
                            },
                            label = { Text("Minutes per day (0\u2013180)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (parsed != null) onSelectBudget(parsed.coerceIn(0, 180))
                                showCustomBudgetDialog = false
                            },
                            enabled = parsed != null && parsed in 0..180
                        ) {
                            Text("Save")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCustomBudgetDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}

@Composable
internal fun WarningBanner(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
internal fun WeeklySparklineCard(
    weeklyStats: List<ReclaimCalculator.DailyStats>,
    onClick: () -> Unit
) {
    if (weeklyStats.isEmpty()) return
    val maxMillis = weeklyStats.maxOfOrNull { it.actualScreenTimeMillis }?.coerceAtLeast(60_000L) ?: 60_000L
    val totalMinutes = (weeklyStats.sumOf { it.actualScreenTimeMillis } / 60_000L).toInt()
    val savedMinutes = weeklyStats.sumOf { it.estimatedReclaimedSeconds ?: 0 } / 60
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    AnchorCard(modifier = Modifier.clickable(onClick = onClick)) {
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
                    text = "7-DAY TREND",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${totalMinutes / 60}h ${totalMinutes % 60}m \u2022 +${savedMinutes}m saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = primaryColor
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                weeklyStats.takeLast(7).forEach { day ->
                    val fraction = (day.actualScreenTimeMillis.toFloat() / maxMillis.toFloat()).coerceIn(0.08f, 1f)
                    val barColor = if (day.hasTrackedUsage) primaryColor else trackColor
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(fraction)
                            .background(barColor, shape = MaterialTheme.shapes.extraSmall)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ProtectionStatusPill(
    status: ProtectionStatus,
    onClick: () -> Unit
) {
    val targetColor = when (status) {
        ProtectionStatus.ACTIVE -> MaterialTheme.colorScheme.primary
        ProtectionStatus.NEEDS_ATTENTION -> MaterialTheme.colorScheme.secondary
        ProtectionStatus.INACTIVE -> MaterialTheme.colorScheme.error
    }
    val accentColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 250),
        label = "protectionPillColor"
    )
    val label = when (status) {
        ProtectionStatus.ACTIVE -> "Active"
        ProtectionStatus.NEEDS_ATTENTION -> "Needs attention"
        ProtectionStatus.INACTIVE -> "Inactive"
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .heightIn(min = 44.dp)
            .semantics {
                contentDescription = "Protection status: $label"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = accentColor
            )
        }
    }
}

@Composable
internal fun MonthlyHeatmapCard(
    monthlyHeatmapMillis: Map<String, Long>
) {
    if (monthlyHeatmapMillis.isEmpty()) return
    val entries = remember(monthlyHeatmapMillis) { monthlyHeatmapMillis.entries.toList() }
    var selectedKey by remember(entries.size) { mutableStateOf(entries.last().key) }
    val maxMillis = entries.maxOfOrNull { it.value }?.coerceAtLeast(60_000L) ?: 60_000L
    val selectedMillis = monthlyHeatmapMillis[selectedKey] ?: 0L

    AnchorCard {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "30-DAY HEATMAP",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$selectedKey \u2022 ${formatDurationMinutes((selectedMillis / 60_000L).toInt())}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                entries.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        week.forEach { (dateKey, millis) ->
                            val intensity = if (millis <= 0L) 0f else (millis.toFloat() / maxMillis.toFloat()).coerceIn(0.18f, 1f)
                            val isSelected = dateKey == selectedKey
                            val cellColor = if (millis <= 0L) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = intensity)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(cellColor)
                                    .clickable { selectedKey = dateKey }
                                    .semantics {
                                        contentDescription = "$dateKey: ${(millis / 60_000L)} minutes"
                                    }
                            ) {
                                if (isSelected) {
                                    Surface(
                                        color = androidx.compose.ui.graphics.Color.Transparent,
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface),
                                        shape = MaterialTheme.shapes.extraSmall,
                                        modifier = Modifier.matchParentSize()
                                    ) {}
                                }
                            }
                        }
                        repeat(7 - week.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GuardStatusPill(
    active: Boolean,
    onToggle: () -> Unit
) {
    val accentColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
        animationSpec = tween(durationMillis = 250),
        label = "guardPillColor"
    )
    val bgColor = accentColor.copy(alpha = 0.14f)

    Surface(
        onClick = onToggle,
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics {
                contentDescription = "Master protection guard"
                stateDescription = if (active) "Active" else "Paused"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = if (active) "Guard Active" else "Guard Paused",
                style = MaterialTheme.typography.labelLarge,
                color = accentColor
            )
        }
    }
}

@Composable
internal fun AppUsageInsightRow(
    app: AppUsageSummary,
    maxMinutes: Int,
    totalTrackedMillis: Long,
    ruleMode: AppRuleMode,
    dailyLimitMinutes: Int = 0,
    onClick: () -> Unit = {}
) {
    val ratio = if (maxMinutes <= 0) 0.08f else (app.foregroundMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0.06f, 1f)
    val sharePct = if (totalTrackedMillis > 0L) {
        ((app.foregroundMillis.toDouble() / totalTrackedMillis.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    } else {
        0
    }
    val barColor = if (app.foregroundMinutes >= 60) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val timeText = if (app.foregroundMinutes > 0) formatDurationMinutes(app.foregroundMinutes) else "<1m"
    val opensText = when {
        !app.openCountAvailable -> "Opens unavailable"
        app.openCount == 1 -> "1 open"
        app.openCount > 1 -> "${app.openCount} opens"
        else -> "0 opens"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconBadge(packageName = app.packageName, appName = app.appName)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (ruleMode != AppRuleMode.OFF) {
                        val tagColor = when (ruleMode) {
                            AppRuleMode.BLOCKED -> MaterialTheme.colorScheme.error
                            AppRuleMode.DAILY_LIMIT -> MaterialTheme.colorScheme.secondary
                            AppRuleMode.TIME_BOX -> MaterialTheme.colorScheme.primary
                            AppRuleMode.OFF -> MaterialTheme.colorScheme.primary
                        }
                        val tagText = when (ruleMode) {
                            AppRuleMode.BLOCKED -> "Blocked"
                            AppRuleMode.DAILY_LIMIT -> "${dailyLimitMinutes}m limit"
                            AppRuleMode.TIME_BOX -> "Prompted"
                            AppRuleMode.OFF -> ""
                        }
                        Surface(
                            color = tagColor.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = tagText,
                                style = MaterialTheme.typography.labelSmall,
                                color = tagColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (sharePct > 0) "$timeText \u2022 $sharePct%" else timeText,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (app.foregroundMinutes >= 60) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnchorProgressIndicator(
                    progress = ratio,
                    color = barColor.copy(alpha = 0.78f),
                    height = 4.dp,
                    modifier = Modifier.weight(1f).padding(end = 10.dp)
                )
                Text(
                    text = opensText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun AppUsageRow(
    app: AppUsageSummary,
    ruleMode: AppRuleMode,
    dailyLimitMinutes: Int = 0,
    onEditRule: () -> Unit
) {
    val targetBg = when (ruleMode) {
        AppRuleMode.OFF -> MaterialTheme.colorScheme.surfaceVariant
        AppRuleMode.TIME_BOX -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        AppRuleMode.DAILY_LIMIT -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
        AppRuleMode.BLOCKED -> MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
    }
    val pillBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 200),
        label = "appRuleBg"
    )
    val pillText = when (ruleMode) {
        AppRuleMode.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
        AppRuleMode.TIME_BOX -> MaterialTheme.colorScheme.primary
        AppRuleMode.DAILY_LIMIT -> MaterialTheme.colorScheme.secondary
        AppRuleMode.BLOCKED -> MaterialTheme.colorScheme.error
    }
    val pillLabel = when (ruleMode) {
        AppRuleMode.OFF -> "Off"
        AppRuleMode.TIME_BOX -> "Prompted"
        AppRuleMode.DAILY_LIMIT -> "${dailyLimitMinutes}m limit"
        AppRuleMode.BLOCKED -> "Blocked"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(
                role = Role.Button,
                onClickLabel = "Edit ${app.appName} rule",
                onClick = onEditRule
            )
            .semantics(mergeDescendants = true) {
                stateDescription = pillLabel
            }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = app.appName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (app.foregroundMinutes > 0) "${app.foregroundMinutes}m today" else "Not opened today",
                style = MaterialTheme.typography.labelSmall,
                color = if (app.foregroundMinutes >= 60) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Surface(
            color = pillBg,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(
                1.dp,
                when (ruleMode) {
                    AppRuleMode.OFF -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    AppRuleMode.TIME_BOX -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    AppRuleMode.DAILY_LIMIT -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                    AppRuleMode.BLOCKED -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                }
            )
        ) {
            Text(
                text = pillLabel,
                style = MaterialTheme.typography.labelLarge,
                color = pillText,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppRuleEditorSheet(
    app: AppUsageSummary,
    currentMode: AppRuleMode,
    currentDailyLimitMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (AppRuleMode, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMode by remember(app.packageName) { mutableStateOf(currentMode) }
    var selectedLimit by remember(app.packageName) {
        mutableStateOf(if (currentDailyLimitMinutes > 0) currentDailyLimitMinutes else 30)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (app.foregroundMinutes > 0) "${app.foregroundMinutes}m used today" else "No usage recorded today",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            listOf(
                Triple(AppRuleMode.OFF, "Off", "No prompt or daily limit"),
                Triple(AppRuleMode.TIME_BOX, "Time-Boxed Prompt", "Ask 2m, 5m, or 10m before opening"),
                Triple(AppRuleMode.DAILY_LIMIT, "Daily Limit", "Block automatically once daily allowance runs out"),
                Triple(AppRuleMode.BLOCKED, "Always Blocked", "Block opening this app immediately")
            ).forEach { (mode, title, desc) ->
                val isSelected = selectedMode == mode
                Surface(
                    onClick = { selectedMode = mode },
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (selectedMode == AppRuleMode.DAILY_LIMIT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15, 30, 45, 60).forEach { mins ->
                        val chipSelected = selectedLimit == mins
                        FilterChip(
                            selected = chipSelected,
                            onClick = { selectedLimit = mins },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            label = {
                                Text(
                                    text = "${mins}m",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            },
                            shape = MaterialTheme.shapes.small,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                    }
                }
            }

            Button(
                onClick = { onSave(selectedMode, selectedLimit) },
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Save Rule")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddDistractingAppSheet(
    distractingApps: List<AppUsageSummary>,
    allLaunchableApps: List<AppUsageSummary>,
    onDismiss: () -> Unit,
    onSelectApp: (AppUsageSummary) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var showAllApps by remember { mutableStateOf(false) }

    val sourceList = if (showAllApps) allLaunchableApps else distractingApps
    val filtered = remember(sourceList, query) {
        val q = query.trim()
        if (q.isEmpty()) sourceList else sourceList.filter { it.appName.contains(q, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add App Rule",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showAllApps,
                    onClick = { showAllApps = false },
                    label = { Text("Distracting") },
                    modifier = Modifier.heightIn(min = 44.dp)
                )
                FilterChip(
                    selected = showAllApps,
                    onClick = { showAllApps = true },
                    label = { Text("All apps") },
                    modifier = Modifier.heightIn(min = 44.dp)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { onSelectApp(app) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (app.foregroundMinutes > 0) {
                            Text(
                                text = "${app.foregroundMinutes}m today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }
}

@Composable
internal fun RuleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
internal fun PermissionRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(
                role = Role.Button,
                onClickLabel = if (granted) "Manage $title" else "Enable $title",
                onClick = onClick
            )
            .semantics(mergeDescendants = true) {
                stateDescription = if (granted) "Granted" else "Not granted"
            }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                text = "Enable",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

internal fun formatSeconds(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return "${mins}m ${secs.toString().padStart(2, '0')}s"
}

@Composable
internal fun PinSetupDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    val isValid = pin.length >= 4
    val showTooShort = pin.isNotEmpty() && !isValid

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Text(
                text = "Set Strict Mode PIN",
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter a 4–8 digit PIN to lock protection settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { input ->
                        if (input.length <= 8 && input.all { it.isDigit() }) {
                            pin = input
                        }
                    },
                    label = { Text("PIN (4–8 digits)") },
                    supportingText = if (showTooShort) {
                        { Text("Enter at least 4 digits") }
                    } else null,
                    isError = showTooShort,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (isValid) onSave(pin) }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(pin) },
                enabled = isValid,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save PIN")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
internal fun VerifyPinDialog(
    errorMessage: String?,
    onDismiss: () -> Unit,
    onVerify: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    val isValid = pin.length >= 4

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Text(
                text = "Enter Strict Mode PIN",
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Strict Mode is active. Enter your PIN to continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { input ->
                        if (input.length <= 8 && input.all { it.isDigit() }) {
                            pin = input
                        }
                    },
                    label = { Text("PIN") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (isValid) onVerify(pin) }
                    ),
                    isError = errorMessage != null,
                    supportingText = if (errorMessage != null) {
                        { Text(errorMessage, color = MaterialTheme.colorScheme.error) }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onVerify(pin) },
                enabled = isValid,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Verify")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
