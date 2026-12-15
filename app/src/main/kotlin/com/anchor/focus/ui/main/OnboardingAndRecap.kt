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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anchor.focus.R
import com.anchor.focus.core.permissions.PermissionHealthState
import com.anchor.focus.data.reclaim.ReclaimCalculator
import com.anchor.focus.ui.design.AnchorCard
import com.anchor.focus.ui.design.AnchorPresets
import kotlinx.coroutines.launch

@Composable
internal fun RealityCheckFlow(
    initialGoalMinutes: Int,
    initialUnit: ReclaimCalculator.ComparisonUnit,
    initialShortFormMinutes: Int,
    canDismiss: Boolean,
    permissions: PermissionHealthState = PermissionHealthState(),
    onGrantUsage: () -> Unit = {},
    onGrantAccessibility: () -> Unit = {},
    onGrantBattery: () -> Unit = {},
    onGrantNotifications: () -> Unit = {},
    onDismiss: () -> Unit,
    onComplete: (Int, ReclaimCalculator.ComparisonUnit, Int) -> Unit
) {
    var step by rememberSaveable { mutableStateOf(0) }
    var goalMinutes by rememberSaveable { mutableStateOf(initialGoalMinutes) }
    var unit by rememberSaveable { mutableStateOf(initialUnit) }
    var shortFormMinutes by rememberSaveable { mutableStateOf(initialShortFormMinutes) }
    var selectedFocusArea by rememberSaveable { mutableStateOf("Balanced screen time") }
    val totalSteps = 6

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ANCHOR SETUP \u2022 ${step + 1}/$totalSteps",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = {
                        if (canDismiss) {
                            onDismiss()
                        } else {
                            onComplete(goalMinutes, unit, shortFormMinutes)
                        }
                    }
                ) {
                    Text(if (canDismiss) "Close" else "Skip")
                }
            }

            LinearProgressIndicator(
                progress = { (step + 1) / totalSteps.toFloat() },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (step) {
                0 -> {
                    Text(
                        text = stringResource(R.string.onboarding_welcome_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.onboarding_welcome_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AnchorCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "What Anchor is & is not",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "\u2022 Offline-only: zero internet permission, zero accounts.\n\u2022 Honest metrics: estimates are labeled as estimates.\n\u2022 Casual deterrent: helps you pause, not an OS-level lock.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                1 -> {
                    Text(
                        text = stringResource(R.string.onboarding_situation_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.onboarding_situation_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val situations = listOf(
                        Triple("Study & deep focus", 45, 5),
                        Triple("Scroll reduction", 30, 5),
                        Triple("Balanced screen time", 30, 10)
                    )
                    situations.forEach { (label, suggestedGoal, suggestedShort) ->
                        val selected = selectedFocusArea == label
                        Surface(
                            onClick = {
                                selectedFocusArea = label
                                goalMinutes = suggestedGoal
                                shortFormMinutes = suggestedShort
                            },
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
                                    text = label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Suggested: ${suggestedGoal}m time-saved goal \u2022 ${suggestedShort}m short-video budget",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                2 -> {
                    Text(
                        text = stringResource(R.string.onboarding_reality_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.onboarding_reality_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AnchorCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "\u2022 Screen time: total app foreground time from Android.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "\u2022 Distracting app time: apps you marked as distracting.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "\u2022 Study time: self-started Focus timer & stopwatch sessions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                3 -> {
                    Text(
                        text = stringResource(R.string.onboarding_permissions_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.onboarding_permissions_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PermissionStep(
                        permissions = permissions,
                        onGrantUsage = onGrantUsage,
                        onGrantAccessibility = onGrantAccessibility,
                        onGrantBattery = onGrantBattery,
                        onGrantNotifications = onGrantNotifications
                    )
                }

                4 -> {
                    Text(
                        text = stringResource(R.string.onboarding_goals_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Time-saved daily goal",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnchorPresets.ReclaimGoals.forEach { mins ->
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

                    Text(
                        text = "Short-video daily budget",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnchorPresets.ShortFormBudgets.take(4).forEach { mins ->
                            FilterChip(
                                selected = shortFormMinutes == mins,
                                onClick = { shortFormMinutes = mins },
                                label = { Text("${mins}m") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            )
                        }
                    }

                    Text(
                        text = "Compare time saved with",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReclaimCalculator.ComparisonUnit.entries.forEach { option ->
                            FilterChip(
                                selected = unit == option,
                                onClick = { unit = option },
                                label = { Text(option.label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                5 -> {
                    Text(
                        text = stringResource(R.string.onboarding_tour_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val tour = listOf(
                        "Home" to "Your daily time balance, time saved, upcoming activity, and Scroll Blocking status.",
                        "Focus" to "Countdown, Pomodoro, and Stopwatch sessions with subject & reflection tracking.",
                        "Plan" to "Recurring study, break, and bedtime blocks with a 7-day calendar.",
                        "Me" to "XP, streaks, challenges, achievements, and the Settings gear in the upper-right."
                    )
                    tour.forEach { (tabName, desc) ->
                        AnchorCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = tabName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
                    if (step < totalSteps - 1) {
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
                Text(if (step < totalSteps - 1) "Continue" else "Start Anchor")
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
