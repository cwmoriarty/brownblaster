package com.cwmoriarty.brownblaster

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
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

    @Test
    fun simultaneous15And60HoldUnlocksHiddenKerfSynthMode() {
        val node15 = composeRule.onNodeWithContentDescription("Add 15 minutes to sleep timer")
        val node60 = composeRule.onNodeWithContentDescription("Add 60 minutes to sleep timer")
        val bounds15 = node15.fetchSemanticsNode().boundsInRoot
        val bounds60 = node60.fetchSemanticsNode().boundsInRoot

        // Press and hold 15 and 60 simultaneously with two pointers
        composeRule.onRoot().performTouchInput {
            down(0, bounds15.center)
            advanceEventTime(50L)
            down(1, bounds60.center)
        }
        composeRule.mainClock.advanceTimeBy(1400L)
        composeRule.waitForIdle()

        // Release both pointers after unlock
        composeRule.onRoot().performTouchInput {
            up(0)
            up(1)
        }
        composeRule.waitForIdle()

        // Verify hidden Braun Kerf synthesizer interface with chromatic keyboard + vertical strum
        composeRule.onNodeWithText("KRF").assertIsDisplayed()
        composeRule.onNodeWithText("KERF SYNTH").assertIsDisplayed()
        composeRule.onNodeWithText("CARVE").assertIsDisplayed()
        composeRule.onNodeWithText("STRIKE").assertIsDisplayed()
        composeRule.onNodeWithText("BORE").assertIsDisplayed()
        composeRule.onNodeWithText("DRIFT").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Chromatic keyboard with accidentals").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Vertical strum plate").assertIsDisplayed()

        // Toggle speaker grille to sequencer, load Bach fugue & IDM melody, return to block
        val grille = composeRule.onNodeWithContentDescription("Speaker grille")
        grille.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("BINARY MATRIX").assertIsDisplayed()
        composeRule.onNodeWithText("BWV 847").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AVRIL").performClick()
        composeRule.waitForIdle()
        grille.performClick()
        composeRule.waitForIdle()

        // Open FX & Output sheet via "Out" and verify FX rack + Connect to a Device
        composeRule.onNodeWithContentDescription("FX rack and audio output").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("FX & Output").assertIsDisplayed()
        composeRule.onNodeWithText("Distortion").assertIsDisplayed()
        composeRule.onNodeWithText("Reverb").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()

        // Open Bluetooth MIDI sheet and dismiss
        composeRule.onNodeWithContentDescription("Bluetooth MIDI").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bluetooth MIDI").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()

        // Cycle scale, randomize patch, select Mask wave family
        composeRule.onNodeWithContentDescription("Musical scale").performClick()
        composeRule.onNodeWithContentDescription("Randomize synth pattern and block").performClick()
        composeRule.onNodeWithContentDescription("Mask wave family").performClick()
        composeRule.waitForIdle()

        // Exit Kerf mode cleanly back to BrownBlaster without stray sleep timer minutes
        composeRule.onNodeWithContentDescription("Exit Kerf synthesizer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SLEEP TIMER").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reset sleep timer").assertDoesNotExist()
    }
}
