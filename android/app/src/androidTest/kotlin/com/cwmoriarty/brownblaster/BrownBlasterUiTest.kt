package com.cwmoriarty.brownblaster

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrownBlasterUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun coreHardwareControlsWorkWithoutCrashing() {
        composeRule.onNodeWithText("BrownBlaster").assertIsDisplayed()
        composeRule.onNodeWithText("POWER").assertIsDisplayed()
        composeRule.onNodeWithText("VOLUME").assertIsDisplayed()
        composeRule.onNodeWithText("SLEEP TIMER").assertIsDisplayed()
        composeRule.onNodeWithText("OUTPUT").assertIsDisplayed()

        // Start sleep timer and reset with icon-only reset control
        composeRule.onNodeWithContentDescription("Add 15 minutes to sleep timer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Reset sleep timer").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reset sleep timer").performClick()
        composeRule.waitForIdle()

        // Toggle live FFT spectrum analyzer via speaker grille and back to faders
        val grille = composeRule.onNodeWithContentDescription("Speaker grille")
        grille.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Live spectrum analyzer and 12-band equalizer")
            .assertIsDisplayed()
        grille.performClick()
        composeRule.waitForIdle()

        // Cycle appearance mode (System -> Dark -> Light -> System)
        val appearance = composeRule.onNodeWithContentDescription("Appearance")
        repeat(3) {
            appearance.performClick()
            composeRule.waitForIdle()
        }

        // Open Output picker sheet and dismiss via Done
        composeRule.onNodeWithContentDescription("Cast output").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Connect to a Device").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()

        // Toggle power ON then OFF (permission granted via test install)
        val power = composeRule.onNodeWithContentDescription("Power")
        power.assertIsDisplayed()
        power.performClick()
        composeRule.waitForIdle()
        power.performClick()
        composeRule.waitForIdle()
    }
}
