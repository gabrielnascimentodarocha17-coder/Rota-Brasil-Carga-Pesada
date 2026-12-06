package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivityLaunchesHomeGarageAndEntersDrivingScreen() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Rota Brasil: Carga Pesada").assertIsDisplayed()
        composeRule.onNodeWithTag("drive_now_button").assertIsDisplayed()
        composeRule.onNodeWithTag("freights_button").assertIsDisplayed()

        // Entra na tela de direção 3D
        composeRule.onNodeWithTag("drive_now_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pause_button").assertIsDisplayed()
    }
}
