package com.anchor.focus.ui.main

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.anchor.focus.ui.theme.AnchorTheme
import org.junit.Rule
import org.junit.Test

class MainScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun dashboardRendersHeaderAndTabs() {
        composeTestRule.setContent {
            AnchorTheme {
                MainScreen()
            }
        }
        composeTestRule.onNodeWithText("Anchor").assertIsDisplayed()
        composeTestRule.onNodeWithText("Today").assertIsDisplayed()
        composeTestRule.onNodeWithText("Rules").assertIsDisplayed()
        composeTestRule.onNodeWithText("System").assertIsDisplayed()
    }
}
