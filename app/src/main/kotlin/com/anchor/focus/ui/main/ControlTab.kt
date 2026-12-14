package com.anchor.focus.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.ui.design.AnchorCard

@Composable
internal fun ControlTab(
    uiState: DashboardUiState,
    onToggleMaster: (Boolean) -> Unit,
    onPauseProtection: (Int) -> Unit,
    onResumeProtection: () -> Unit,
    onSelectBudget: (Int) -> Unit,
    onToggleBePresent: (Boolean) -> Unit,
    onToggleNoScroll: (Boolean) -> Unit,
    onToggleBlockWholeTikTok: (Boolean) -> Unit,
    onToggleStrict: (Boolean) -> Unit,
    onOpenPinSetup: () -> Unit,
    onEditAppRule: (AppUsageSummary) -> Unit,
    onOpenAddApp: () -> Unit
) {
    val guardEnabled = uiState.settings.masterProtectionEnabled
    val isPausedTemporarily = uiState.settings.isProtectionPausedNow()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item(key = "control_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Control",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "BePresent doorway & NoScroll boundaries",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                GuardStatusPill(
                    active = guardEnabled && !isPausedTemporarily,
                    onToggle = {
                        if (isPausedTemporarily) onResumeProtection() else onToggleMaster(!guardEnabled)
                    }
                )
            }
        }

        item(key = "noscroll_budget") {
            HeroBudgetModule(
                limitMins = uiState.settings.shortFormDailyLimitMinutes,
                usedSecs = uiState.settings.shortFormUsedSecondsToday,
                exhausted = uiState.settings.isShortFormBudgetExhausted,
                onSelectBudget = onSelectBudget
            )
        }

        item(key = "core_rules") {
            AnchorCard {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    RuleToggleRow(
                        title = "BePresent Doorway",
                        subtitle = "Pause calmly before opening protected apps",
                        checked = uiState.settings.bePresentEnabled,
                        onCheckedChange = onToggleBePresent
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    RuleToggleRow(
                        title = "NoScroll Feed Guard",
                        subtitle = "Progressive boundaries on Reels, Shorts & Spotlight",
                        checked = uiState.settings.noScrollEnabled,
                        onCheckedChange = onToggleNoScroll
                    )
                    if (uiState.settings.noScrollEnabled) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                        RuleToggleRow(
                            title = "TikTok Whole-App Scope",
                            subtitle = "TikTok lacks a separate feed view; blocks entire app",
                            checked = uiState.settings.blockWholeTikTokEnabled,
                            onCheckedChange = onToggleBlockWholeTikTok
                        )
                    }
                }
            }
        }

        item(key = "exceptions_pause") {
            AnchorCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Temporary Pause",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isPausedTemporarily) {
                                val minsLeft = ((uiState.settings.emergencyPauseUntilMillis - System.currentTimeMillis()) / 60_000L)
                                    .coerceAtLeast(1)
                                "Protection paused for ~$minsLeft min"
                            } else {
                                "Take a defined break without turning off your rules"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isPausedTemporarily) {
                        Button(
                            onClick = onResumeProtection,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Resume Protection Now")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15, 30, 60).forEach { mins ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onPauseProtection(mins) },
                                    label = { Text("${mins}m") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "strict_mode") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Strict Mode",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                AnchorCard {
                    Column(modifier = Modifier.padding(bottom = 16.dp)) {
                        RuleToggleRow(
                            title = "PIN Lock",
                            subtitle = if (uiState.settings.hasPinConfigured) {
                                "Require PIN to relax protection rules"
                            } else {
                                "Set a PIN first to enable"
                            },
                            checked = uiState.settings.strictModeEnabled,
                            enabled = uiState.settings.hasPinConfigured,
                            onCheckedChange = onToggleStrict
                        )

                        if (uiState.pinFeedback != null) {
                            Text(
                                text = uiState.pinFeedback,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                            )
                        }

                        Button(
                            onClick = onOpenPinSetup,
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .padding(top = 6.dp)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(if (uiState.settings.hasPinConfigured) "Change PIN" else "Set PIN")
                        }
                    }
                }
            }
        }

        item(key = "app_timebox_list") {
            val appList = uiState.distractingApps.ifEmpty { uiState.topApps }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "App Rules",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Distracting apps \u2022 Tap to set Prompt, Limit, or Block",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onOpenAddApp,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Add app", color = MaterialTheme.colorScheme.primary)
                    }
                }

                if (appList.isEmpty()) {
                    AnchorCard {
                        Text(
                            text = "No distracting apps detected yet. Tap \"Add app\" to pick one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                } else {
                    AnchorCard {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            appList.forEachIndexed { index, app ->
                                val rule = uiState.appRulesByPackage[app.packageName]
                                val ruleMode = when {
                                    rule?.isBlocked == true -> AppRuleMode.BLOCKED
                                    (rule?.dailyLimitMinutes ?: 0) > 0 -> AppRuleMode.DAILY_LIMIT
                                    (rule?.breathingDelaySeconds ?: 0) > 0 -> AppRuleMode.TIME_BOX
                                    else -> AppRuleMode.OFF
                                }
                                AppUsageRow(
                                    app = app,
                                    ruleMode = ruleMode,
                                    dailyLimitMinutes = rule?.dailyLimitMinutes ?: 0,
                                    onEditRule = { onEditAppRule(app) }
                                )
                                if (index < appList.lastIndex) {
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
}
