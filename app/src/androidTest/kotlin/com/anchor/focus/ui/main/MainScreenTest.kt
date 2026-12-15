package com.anchor.focus.ui.main

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import com.anchor.focus.core.permissions.PermissionHealthState
import com.anchor.focus.data.local.CompletedFocusSessionEntity
import com.anchor.focus.data.local.InterventionLogEntity
import com.anchor.focus.data.local.InterventionTypes
import com.anchor.focus.data.local.UsageLogEntity
import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.data.reclaim.ReclaimCalculator
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.service.LiveMonitorState
import com.anchor.focus.ui.theme.AnchorTheme
import com.anchor.focus.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@MediumTest
@RunWith(AndroidJUnit4::class)
class MainScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun dashboardRendersFourDestinationsAndSupportsTabNavigation() {
        var currentTab by mutableStateOf(AnchorTab.HOME)

        composeTestRule.setContent {
            AnchorTheme(themeMode = ThemeMode.DARK) {
                MainScreenContent(
                    uiState = DashboardUiState(),
                    selectedTab = currentTab,
                    onSelectTab = { currentTab = it },
                    onToggleMaster = {},
                    onPauseProtection = {},
                    onResumeProtection = {},
                    onSelectBudget = {},
                    onSetDailyScreenTimeGoal = {},
                    onToggleBePresent = {},
                    onToggleNoScroll = {},
                    onToggleBlockWholeTikTok = {},
                    onToggleStrict = {},
                    onOpenPinSetup = {},
                    onEditAppRule = {},
                    onOpenAddApp = {},
                    onResetCircuit = {},
                    onStartFocus = { _, _, _, _, _, _ -> },
                    onTogglePauseFocus = {},
                    onFinishStopwatch = {},
                    onEndFocusEarly = {},
                    onSaveReflection = { _, _ -> },
                    onDismissCompletedFocus = {},
                    onSaveTimeBlock = { _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleTimeBlock = {},
                    onSkipTimeBlockToday = {},
                    onDeleteTimeBlock = {},
                    onMarkScheduleCompleted = {},
                    onOpenWeeklyRecap = {},
                    onReplayRealityCheck = {},
                    onSetReclaimGoal = {},
                    onSetComparisonUnit = {},
                    onSetThemeMode = {},
                    onGrantUsage = {},
                    onGrantAccessibility = {},
                    onGrantBattery = {},
                    onGrantNotifications = {},
                    onOpenAppSettings = {},
                    onToggleInspector = {},
                    onExportData = {},
                    onClearHistory = {},
                    onResetAnchor = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Home").assertIsDisplayed()
        composeTestRule.onNodeWithText("Focus").assertIsDisplayed()
        composeTestRule.onNodeWithText("Plan").assertIsDisplayed()
        composeTestRule.onNodeWithText("Me").assertIsDisplayed()

        composeTestRule.onNodeWithText("Plan").performClick()
        composeTestRule.runOnIdle {
            assertEquals(AnchorTab.PLAN, currentTab)
        }

        composeTestRule.onNodeWithText("Me").performClick()
        composeTestRule.runOnIdle {
            assertEquals(AnchorTab.ME, currentTab)
        }
    }

    @Test
    fun meTab_settingsGearIcon_opensSettingsCallback() {
        var settingsOpened = false
        composeTestRule.setContent {
            AnchorTheme {
                MeTab(
                    uiState = DashboardUiState(),
                    onOpenSettings = { settingsOpened = true },
                    onOpenWeeklyRecap = {}
                )
            }
        }
        composeTestRule.onNodeWithContentDescription("Settings").assertIsDisplayed().performClick()
        composeTestRule.runOnIdle {
            assertEquals(true, settingsOpened)
        }
    }

    @Test
    fun scrollBlockingSettings_displaysPlatformsAndAccessibilityExplanation() {
        composeTestRule.setContent {
            AnchorTheme {
                SettingsScreen(
                    uiState = DashboardUiState(
                        permissions = PermissionHealthState(accessibilityEnabled = false)
                    ),
                    openScrollBlockingInitially = true,
                    onBack = {},
                    onToggleMaster = {},
                    onPauseProtection = {},
                    onResumeProtection = {},
                    onSelectBudget = {},
                    onSetDailyScreenTimeGoal = {},
                    onToggleBePresent = {},
                    onToggleNoScroll = {},
                    onToggleBlockWholeTikTok = {},
                    onToggleStrict = {},
                    onOpenPinSetup = {},
                    onEditAppRule = {},
                    onOpenAddApp = {},
                    onReplayRealityCheck = {},
                    onSetReclaimGoal = {},
                    onSetComparisonUnit = {},
                    onSetThemeMode = {},
                    onGrantUsage = {},
                    onGrantAccessibility = {},
                    onGrantBattery = {},
                    onGrantNotifications = {},
                    onOpenAppSettings = {},
                    onToggleInspector = {},
                    onExportData = {},
                    onClearHistory = {},
                    onResetAnchor = {},
                    onOpenPlanTab = {},
                    onOpenFocusTab = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Scroll Blocking").assertIsDisplayed()
        composeTestRule.onNodeWithText("Accessibility permission required").assertIsDisplayed()
        composeTestRule.onNodeWithText("Instagram Reels").assertIsDisplayed()
        composeTestRule.onNodeWithText("YouTube Shorts").assertIsDisplayed()
    }

    @Test
    fun homeLightThemeShowsHonestUnavailableAndScrollBlockingStatusWhenPermissionsMissing() {
        composeTestRule.setContent {
            AnchorTheme(themeMode = ThemeMode.LIGHT) {
                HomeTab(
                    uiState = DashboardUiState(
                        permissions = PermissionHealthState(usageAccessGranted = false)
                    ),
                    onToggleMaster = {},
                    onEditAppRule = {},
                    onResetCircuit = {},
                    onStartScheduledFocus = {},
                    onOpenFocusTab = {},
                    onOpenPlanTab = {},
                    onOpenMeTab = {},
                    onOpenSettings = {}
                )
            }
        }

        composeTestRule.onNodeWithText("ESTIMATE").assertIsDisplayed()
        composeTestRule.onNodeWithText("No saved estimate yet").assertIsDisplayed()
        composeTestRule.onNode(hasScrollAction()).performScrollToKey("daily_time_balance")
        composeTestRule.onNodeWithText("TODAY'S TIME BALANCE").assertIsDisplayed()
        composeTestRule.onNodeWithText("Scroll Blocking").assertIsDisplayed()
        composeTestRule.onNodeWithText("Accessibility off").assertIsDisplayed()
    }

    @Test
    fun homeAndMeRenderRealMetricsAndScrollBlockingDeepLinkWithoutFakeData() {
        var scrollBlockingOpened = false
        val todayKey = "2026-12-14"
        val yesterdayKey = "2026-12-13"
        val uiState = DashboardUiState(
            settings = AnchorSettings(
                dailyReclaimGoalMinutes = 30,
                dailyScreenTimeGoalMinutes = 120
            ),
            permissions = PermissionHealthState(
                usageAccessGranted = true,
                accessibilityEnabled = true,
                batteryOptimizationIgnored = true
            ),
            monitorState = LiveMonitorState(foregroundServiceRunning = true),
            topApps = listOf(
                AppUsageSummary("com.instagram.android", "Instagram", 42, 42 * 60_000L, openCount = 12)
            ),
            totalOpensToday = 12,
            reclaimOverview = ReclaimCalculator.computeOverview(
                todayActualMillis = 42 * 60_000L,
                todayReclaimedSeconds = 720,
                dailyGoalMinutes = 30,
                priorDaysActualMillis = listOf(50 * 60_000L), // < 7 days -> building baseline
                dailyScreenTimeGoalMinutes = 120
            ),
            todayInterventions = listOf(
                InterventionLogEntity(
                    id = 1,
                    dateKey = todayKey,
                    timestampMillis = 1_797_170_000_000L,
                    packageName = "com.instagram.android",
                    appName = "Instagram Reels",
                    interventionType = InterventionTypes.NO_SCROLL,
                    userLeft = true,
                    estimatedSavedSeconds = 420
                )
            ),
            completedFocusToday = listOf(
                CompletedFocusSessionEntity(
                    id = 1,
                    dateKey = todayKey,
                    startMillis = 1_797_165_000_000L,
                    endMillis = 1_797_166_500_000L,
                    plannedMinutes = 25,
                    actualSeconds = 1500,
                    modeName = "DEEP_FOCUS",
                    completed = true,
                    estimatedReclaimedSeconds = 1500
                )
            ),
            weeklyStats = listOf(
                ReclaimCalculator.DailyStats(
                    dateKey = yesterdayKey,
                    actualScreenTimeMillis = 0L,
                    estimatedReclaimedSeconds = null,
                    nightScreenTimeMillis = 0L,
                    interventionCount = 0,
                    leftCount = 0,
                    dailyScreenTimeGoalMinutes = 120,
                    hasTrackedUsage = false
                ),
                ReclaimCalculator.DailyStats(
                    dateKey = todayKey,
                    actualScreenTimeMillis = 42 * 60_000L,
                    estimatedReclaimedSeconds = 720,
                    nightScreenTimeMillis = 0L,
                    interventionCount = 1,
                    leftCount = 1,
                    dailyScreenTimeGoalMinutes = 120,
                    screenTimeGoalProgress = 0.35f,
                    hasTrackedUsage = true
                )
            ),
            usageLogsByDate = mapOf(
                todayKey to listOf(
                    UsageLogEntity(1, todayKey, "com.instagram.android", 42 * 60_000L, openCount = 12)
                )
            ),
            appDisplayNames = mapOf("com.instagram.android" to "Instagram")
        )

        composeTestRule.setContent {
            AnchorTheme(themeMode = ThemeMode.DARK) {
                HomeTab(
                    uiState = uiState,
                    onToggleMaster = {},
                    onEditAppRule = {},
                    onResetCircuit = {},
                    onStartScheduledFocus = {},
                    onOpenFocusTab = {},
                    onOpenPlanTab = {},
                    onOpenMeTab = {},
                    onOpenSettings = {},
                    onOpenScrollBlocking = { scrollBlockingOpened = true }
                )
            }
        }

        composeTestRule.onNodeWithText("12 min").assertIsDisplayed()
        composeTestRule.onNode(hasScrollAction()).performScrollToKey("daily_time_balance")
        composeTestRule.onNodeWithText("Scroll Blocking").performClick()
        composeTestRule.runOnIdle {
            assertEquals(true, scrollBlockingOpened)
        }
    }

    @Test
    fun activeFocus_pauseAndResumeMaintainsDisplayedTimer() {
        var paused by mutableStateOf(false)
        composeTestRule.setContent {
            AnchorTheme {
                FocusTab(
                    uiState = DashboardUiState(
                        settings = AnchorSettings(
                            activeFocusState = com.anchor.focus.data.preferences.ActiveFocusState(
                                mode = com.anchor.focus.service.FocusMode.STUDY,
                                timerStyle = com.anchor.focus.service.FocusTimerStyle.COUNTDOWN,
                                plannedMinutes = 25,
                                startedAtMillis = 1_000L,
                                endAtMillis = 1_501_000L,
                                isPaused = paused,
                                pausedRemainingSeconds = 1200
                            )
                        ),
                        focusRemainingSeconds = 1200
                    ),
                    onStartFocus = { _, _, _, _, _, _ -> },
                    onTogglePauseFocus = { paused = !paused },
                    onFinishStopwatch = {},
                    onEndFocusEarly = {},
                    onSaveReflection = { _, _ -> },
                    onDismissCompletedFocus = {}
                )
            }
        }

        composeTestRule.onNodeWithText("20:00").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pause").performClick()
        composeTestRule.onNodeWithText("Resume").assertIsDisplayed()
        composeTestRule.onNodeWithText("20:00").assertIsDisplayed()
    }
}
