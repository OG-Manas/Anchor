package com.anchor.focus.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anchor.focus.data.reclaim.ReclaimCalculator
import kotlinx.coroutines.launch

@Composable
internal fun RealityCheckFlow(
    initialGoalMinutes: Int,
    initialUnit: ReclaimCalculator.ComparisonUnit,
    initialShortFormMinutes: Int,
    canDismiss: Boolean,
    onDismiss: () -> Unit,
    onComplete: (Int, ReclaimCalculator.ComparisonUnit, Int) -> Unit
) {
    var step by remember { mutableStateOf(0) }
    var goalMinutes by remember { mutableStateOf(initialGoalMinutes) }
    var unit by remember { mutableStateOf(initialUnit) }
    var shortFormMinutes by remember { mutableStateOf(initialShortFormMinutes) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "REALITY CHECK \u2022 ${step + 1}/4",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (canDismiss) {
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (step + 1) / 4f },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            when (step) {
                0 -> {
                    Text(
                        text = "Your time belongs to you.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Anchor simply helps you notice where it goes—100% on your device, with zero accounts or cloud tracking.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                1 -> {
                    Text(
                        text = "What would you rather make room for?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Anchor compares estimated reclaimed time against your chosen activity.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ReclaimCalculator.ComparisonUnit.entries.forEach { option ->
                        val selected = unit == option
                        Surface(
                            onClick = { unit = option },
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "~${option.minutesPerUnit} min per ${option.singular}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                2 -> {
                    Text(
                        text = "Choose a daily Reclaim goal",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "How much intentional time would feel meaningful to return to your day?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 30, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = goalMinutes == mins,
                                onClick = { goalMinutes = mins },
                                label = { Text("${mins}m") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                3 -> {
                    Text(
                        text = "Set your Shorts & Reels boundary",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Choose how much short-form video time per day before NoScroll steps in.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0, 5, 10, 15).forEach { mins ->
                            FilterChip(
                                selected = shortFormMinutes == mins,
                                onClick = { shortFormMinutes = mins },
                                label = { Text(if (mins == 0) "0m" else "${mins}m") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step > 0) {
                TextButton(
                    onClick = { step-- },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                ) {
                    Text("Back")
                }
            }
            Button(
                onClick = {
                    if (step < 3) {
                        step++
                    } else {
                        onComplete(goalMinutes, unit, shortFormMinutes)
                    }
                },
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
            ) {
                Text(if (step < 3) "Continue" else "Start Anchor")
            }
        }
    }
}

@Composable
internal fun WeeklyRecapDialog(
    uiState: DashboardUiState,
    onDismiss: () -> Unit
) {
    val week = uiState.weeklyStats
    val totalWeekMillis = week.sumOf { it.actualScreenTimeMillis }
    val activeDays = week.count { it.actualScreenTimeMillis > 0L }.coerceAtLeast(1)
    val avgDailyMins = ((totalWeekMillis / activeDays) / 60_000L).toInt()
    val totalReclaimedMins = week.sumOf { it.estimatedReclaimedSeconds ?: 0 } / 60
    val bestDay = week.filter { it.actualScreenTimeMillis > 0L }.minByOrNull { it.actualScreenTimeMillis }
    val topApp = uiState.topApps.firstOrNull()

    val cards = listOf(
        "Your week in one number" to "${totalReclaimedMins} min estimated reclaimed this week.\n\n${
            ReclaimCalculator.formatComparison(totalReclaimedMins, uiState.settings.comparisonUnit)
        }",
        "Screen-time average" to if (totalWeekMillis > 0L) {
            "Average tracked screen time: ${formatDurationMinutes(avgDailyMins)} per active day."
        } else {
            "Not enough usage history yet. Grant Usage Access to build your weekly baseline."
        },
        "Most-used application" to if (topApp != null) {
            "${topApp.appName} led today with ${topApp.foregroundMinutes}m."
        } else {
            "Unavailable until Usage Access records app activity."
        },
        "Best day & reflection" to (if (bestDay != null) {
            "Lightest tracked day: ${bestDay.dateKey} (${formatDurationMinutes((bestDay.actualScreenTimeMillis / 60_000L).toInt())}).\n\n"
        } else {
            ""
        }) + "What would you like to make time for next week?"
    )

    val pagerState = rememberPagerState(pageCount = { cards.size })
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Weekly Recap (${pagerState.currentPage + 1}/${cards.size})",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val (heading, body) = cards[page]
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = heading,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Swipe or tap Next to continue",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pagerState.currentPage < cards.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(if (pagerState.currentPage < cards.lastIndex) "Next" else "Done")
            }
        },
        dismissButton = {
            if (pagerState.currentPage > 0) {
                TextButton(
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    }
                ) {
                    Text("Back")
                }
            }
        }
    )
}
