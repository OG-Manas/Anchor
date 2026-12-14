package com.anchor.focus.ui.main

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.anchor.focus.ui.theme.AnchorTheme
import com.anchor.focus.ui.theme.ThemeMode
import org.junit.Rule
import org.junit.Test

class MainScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun dashboardRendersFourDestinations() {
        composeTestRule.setContent {
            AnchorTheme(themeMode = ThemeMode.DARK) {
                MainScreenContent(
                    uiState = DashboardUiState(),
                    selectedTab = AnchorTab.TODAY,
                    onSelectTab = {},
                    onToggleMaster = {},
                    onPauseProtection = {},
                    onResumeProtection = {},
                    onSelectBudget = {},
                    onToggleBePresent = {},
                    onToggleNoScroll = {},
                    onToggleBlockWholeTikTok = {},
                    onToggleStrict = {},
                    onOpenPinSetup = {},
                    onEditAppRule = {},
                    onOpenAddApp = {},
                    onResetCircuit = {},
                    onStartFocus = { _, _, _ -> },
                    onTogglePauseFocus = {},
                    onEndFocusEarly = {},
                    onSaveReflection = { _, _ -> },
                    onDismissCompletedFocus = {},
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
        composeTestRule.onNodeWithText("Today").assertIsDisplayed()
        composeTestRule.onNodeWithText("Control").assertIsDisplayed()
        composeTestRule.onNodeWithText("Focus").assertIsDisplayed()
        composeTestRule.onNodeWithText("You").assertIsDisplayed()
    }
}
