package com.cwmoriarty.brownblaster

import android.Manifest
import android.os.Build
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrownBlasterUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun grantNotificationPermissionForTest() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
    }

    @Test
    fun coreHardwareControlsAndRotaryPowerDialWorkWithoutCrashing() {
        composeRule.onNodeWithText("BrownBlaster").assertIsDisplayed()
        composeRule.onNodeWithText("POWER").assertDoesNotExist()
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

        // Verify rotary power-volume dial starts OFF, resists tiny movement inside dead zone,
        // powers ON past dead zone, and powers OFF easily when turned back to zero.
        val powerDial = composeRule.onNodeWithContentDescription("Power and Volume")
        val isOffMatcher = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Off")
        powerDial.assertIsDisplayed()
        powerDial.assert(isOffMatcher)

        // Small nudge inside the dead zone should remain OFF
        powerDial.performTouchInput {
            swipeUp(
                startY = centerY,
                endY = centerY - 12f,
                durationMillis = 120L,
            )
        }
        composeRule.waitForIdle()
        powerDial.assert(isOffMatcher)

        // Deliberate turn past dead zone clicks power ON
        powerDial.performTouchInput {
            swipeUp(
                startY = centerY,
                endY = top - 20f,
                durationMillis = 220L,
            )
        }
        composeRule.waitForIdle()
        powerDial.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription) or !isOffMatcher)

        // Turning back down to zero powers OFF easily
        powerDial.performTouchInput {
            swipeDown(
                startY = centerY,
                endY = bottom + 80f,
                durationMillis = 220L,
            )
        }
        composeRule.waitForIdle()
        powerDial.assert(isOffMatcher)
    }

    @Test
    fun simultaneous15And60HoldUnlocksBraunPflasterWith45PatternsAndDecayKnob() {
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

        composeRule.onRoot().performTouchInput {
            up(0)
            up(1)
        }
        composeRule.waitForIdle()

        // Verify BraunPflaster header (no KRF badge, no Power button, no Strum mode)
        composeRule.onNodeWithText("BraunPflaster").assertIsDisplayed()
        composeRule.onNodeWithText("KRF").assertDoesNotExist()
        composeRule.onNodeWithText("POWER").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Vertical strum plate").assertDoesNotExist()

        // Verify 4 synth knobs (STRIKE, BORE, DRIFT, DECAY) and in-key keyboard
        composeRule.onNodeWithText("SYNTH").assertIsDisplayed()
        composeRule.onNodeWithText("CARVE").assertIsDisplayed()
        composeRule.onNodeWithText("STRIKE").assertIsDisplayed()
        composeRule.onNodeWithText("BORE").assertIsDisplayed()
        composeRule.onNodeWithText("DRIFT").assertIsDisplayed()
        composeRule.onNodeWithText("DECAY").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("In-key synthesizer keyboard").assertIsDisplayed()

        // Tap speaker grille -> verify 4 pattern categories (BACH, IDM, GAMES, TV) and one-tap preset buttons
        val grille = composeRule.onNodeWithContentDescription("Speaker grille")
        grille.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("BACH").assertIsDisplayed()
        composeRule.onNodeWithText("IDM").assertIsDisplayed()
        composeRule.onNodeWithText("GAMES").assertIsDisplayed()
        composeRule.onNodeWithText("TV").assertIsDisplayed()
        composeRule.onNodeWithText("BWV 847").assertIsDisplayed()

        // Switch to GAMES and select Mario; switch to TV and select Twin Peaks
        composeRule.onNodeWithText("GAMES").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("MARIO").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("TV").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("TWIN PKS").performClick()
        composeRule.waitForIdle()

        // Return to block view
        grille.performClick()
        composeRule.waitForIdle()

        // Open FX & Output sheet via "Out" and verify 8-FX rack + Connect to a Device
        composeRule.onNodeWithContentDescription("FX rack and audio output").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("FX & Output").assertIsDisplayed()
        composeRule.onNodeWithText("Distortion").assertIsDisplayed()
        composeRule.onNodeWithText("Reverb").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()

        // Open Bluetooth MIDI sheet and verify 12 synth CC targets (including Decay)
        composeRule.onNodeWithContentDescription("Bluetooth MIDI").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bluetooth MIDI").assertIsDisplayed()
        composeRule.onNodeWithText("SYNTH (12)").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()

        // Cycle scale, randomize patch, select Mask wave family
        composeRule.onNodeWithContentDescription("Musical scale").performClick()
        composeRule.onNodeWithContentDescription("Randomize synth pattern and block").performClick()
        composeRule.onNodeWithContentDescription("Mask wave family").performClick()
        composeRule.waitForIdle()

        // Exit BraunPflaster cleanly back to BrownBlaster without stray sleep timer minutes
        composeRule.onNodeWithContentDescription("Exit BraunPflaster synthesizer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("BrownBlaster").assertIsDisplayed()
        composeRule.onNodeWithText("SLEEP TIMER").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reset sleep timer").assertDoesNotExist()
    }
}
