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

        // Verify rotary power-volume dial starts OFF, toggles ON/OFF on single tap,
        // resists small movement inside dead zone, powers ON past dead zone, and powers OFF at zero.
        val powerDial = composeRule.onNodeWithContentDescription("Power and Volume")
        val isOffMatcher = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Off")
        val isOnMatcher = SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription) or !isOffMatcher
        powerDial.assertIsDisplayed()
        powerDial.assert(isOffMatcher)

        // Single tap toggles power ON, second single tap toggles power OFF
        powerDial.performClick()
        composeRule.waitForIdle()
        powerDial.assert(isOnMatcher)

        powerDial.performClick()
        composeRule.waitForIdle()
        powerDial.assert(isOffMatcher)

        // Small nudge (> 6dp tap slop, < 0.11 dead zone) should remain OFF
        powerDial.performTouchInput {
            swipeUp(
                startY = centerY,
                endY = centerY - 22f,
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
        powerDial.assert(isOnMatcher)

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
    fun simultaneous15And60HoldUnlocksBraunPflasterWithHairPlaitsAnd53Patterns() {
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

        // Verify BraunPflaster header (no KRF badge, no Power button, no WAVE · OUTPUT caption)
        composeRule.onNodeWithText("BraunPflaster").assertIsDisplayed()
        composeRule.onNodeWithText("KRF").assertDoesNotExist()
        composeRule.onNodeWithText("POWER").assertDoesNotExist()
        composeRule.onNodeWithText("WAVE · OUTPUT").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Vertical strum plate").assertDoesNotExist()

        // Verify 4 synth knobs (STRIKE, BORE, DRIFT, DECAY) and in-key keyboard
        composeRule.onNodeWithText("SYNTH").assertIsDisplayed()
        composeRule.onNodeWithText("CARVE").assertIsDisplayed()
        composeRule.onNodeWithText("STRIKE").assertIsDisplayed()
        composeRule.onNodeWithText("BORE").assertIsDisplayed()
        composeRule.onNodeWithText("DRIFT").assertIsDisplayed()
        composeRule.onNodeWithText("DECAY").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("In-key synthesizer keyboard").assertIsDisplayed()

        // Tap Hair -> enters Plaits mode (01 · Virtual Analog) and updates the 4 rotary knob labels
        val hairBtn = composeRule.onNodeWithContentDescription("Hair Plaits synth")
        hairBtn.assertIsDisplayed()
        hairBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("01 · VIRTUAL ANALOG").assertIsDisplayed()
        composeRule.onNodeWithText("DETUNE").assertIsDisplayed()
        composeRule.onNodeWithText("PW").assertIsDisplayed()
        composeRule.onNodeWithText("SYNC").assertIsDisplayed()
        composeRule.onNodeWithText("DECAY").assertIsDisplayed()

        // Tap Hair again -> cycles to 02 · Waveshaper with SHAPE / FOLD / ASYM / DECAY knobs
        hairBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("02 · WAVESHAPER").assertIsDisplayed()
        composeRule.onNodeWithText("SHAPE").assertIsDisplayed()
        composeRule.onNodeWithText("FOLD").assertIsDisplayed()
        composeRule.onNodeWithText("ASYM").assertIsDisplayed()
        composeRule.onNodeWithText("DECAY").assertIsDisplayed()

        // Tap RND -> randomizes ONLY the melody, leaving 02 · WAVESHAPER synth engine untouched
        val rndBtn = composeRule.onNodeWithContentDescription("Randomize melody and Turing Machine")
        rndBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("02 · WAVESHAPER").assertIsDisplayed()

        // Hold SEQ and scroll up -> enables Swing (0..128) with SWG readout on LCD while staying running
        val seqBtn = composeRule.onNodeWithContentDescription("Step sequencer")
        seqBtn.performTouchInput {
            down(center)
            advanceEventTime(260L)
            moveBy(androidx.compose.ui.geometry.Offset(0f, -180f), delayMillis = 120L)
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SWG").assertIsDisplayed()

        // Hold RND and scroll up -> hits 128 pure randomness (RND); hold RND and scroll down -> locks at 0 (LCK)
        rndBtn.performTouchInput {
            down(center)
            advanceEventTime(260L)
            moveBy(androidx.compose.ui.geometry.Offset(0f, -450f), delayMillis = 120L)
            up()
        }
        composeRule.waitForIdle()
        rndBtn.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Turing pure random 128"))
        composeRule.onNodeWithText("02 · WAVESHAPER").assertIsDisplayed()
        rndBtn.performTouchInput {
            down(center)
            advanceEventTime(260L)
            moveBy(androidx.compose.ui.geometry.Offset(0f, 450f), delayMillis = 120L)
            up()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("LCK").assertIsDisplayed()

        // Tap speaker grille -> verify superfluous top bar is gone & 5 categories exist (BACH, IDM·TEC, VGM, PC, TV)
        val grille = composeRule.onNodeWithContentDescription("Speaker grille")
        grille.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Previous melody pattern").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Next melody pattern").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Decrease tempo").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Increase tempo").assertDoesNotExist()
        composeRule.onNodeWithText("BACH").assertIsDisplayed()
        composeRule.onNodeWithText("IDM·TEC").assertIsDisplayed()
        composeRule.onNodeWithText("VGM").assertIsDisplayed()
        composeRule.onNodeWithText("PC").assertIsDisplayed()
        composeRule.onNodeWithText("GAMES").assertDoesNotExist()
        composeRule.onNodeWithText("TV").assertIsDisplayed()
        composeRule.onNodeWithText("BACH").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("BWV 847").assertIsDisplayed()
        composeRule.onNodeWithText("BWV 1007").assertExists()
        composeRule.onNodeWithText("BWV 1067").assertExists()
        composeRule.onNodeWithText("BWV 114").assertExists()

        // Switch to IDM·TEC -> verify Kraftwerk & Zombie Nation 64-step melodies
        composeRule.onNodeWithText("IDM·TEC").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("MODEL").assertExists()
        composeRule.onNodeWithText("KERNKRFT").assertExists()

        // Switch to VGM -> verify Atari classics (Pitfall II, Frogger) and Mario
        composeRule.onNodeWithText("VGM").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PITFALL2").assertExists()
        composeRule.onNodeWithText("FROGGER").assertExists()
        composeRule.onNodeWithText("MARIO").performClick()
        composeRule.waitForIdle()

        // Switch to PC -> verify DOOM, Commander Keen 4, Apogee & C64 titles
        composeRule.onNodeWithText("PC").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("DOOM").assertExists()
        composeRule.onNodeWithText("KEEN 4").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("L. NINJA").assertExists()

        // Switch to TV -> verify Twin Peaks exists and Seinfeld / Thrones / Office were removed
        composeRule.onNodeWithText("TV").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("TWIN PKS").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SEINFELD").assertDoesNotExist()
        composeRule.onNodeWithText("THRONES").assertDoesNotExist()
        composeRule.onNodeWithText("OFFICE").assertDoesNotExist()

        // Return to block view
        grille.performClick()
        composeRule.waitForIdle()

        // Verify ARP / HLD latching arpeggiator button next to keyboard
        val arpBtn = composeRule.onNodeWithContentDescription("Arpeggiator mode")
        arpBtn.assertIsDisplayed()
        arpBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("UP").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Latching arpeggiator keyboard").assertIsDisplayed()
        // Cycle back to OFF (UP -> DN -> U-D -> RND -> OFF)
        repeat(4) {
            arpBtn.performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithContentDescription("In-key synthesizer keyboard").assertIsDisplayed()

        // Open FX & Output sheet via "FX/OUT" and verify 11-FX rack (with 4 knobs each) + Connect to a Device
        composeRule.onNodeWithText("FX/OUT").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("FX rack and audio output").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("FX & Output").assertIsDisplayed()
        composeRule.onNodeWithText("Distortion").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Distortion ASYM").assertIsDisplayed()
        composeRule.onNodeWithText("Reverb").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reverb PRE").assertIsDisplayed()
        composeRule.onNodeWithText("Tape").assertExists()
        composeRule.onNodeWithText("Granular Freeze").assertExists()
        composeRule.onNodeWithText("Harmonic Tremolo").assertExists()
        composeRule.onNodeWithContentDescription("Harmonic Tremolo XOVER").assertExists()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()

        // Open Bluetooth MIDI sheet and verify MIDI Out & Clock Sync + 18 synth / 55 FX CC targets
        composeRule.onNodeWithContentDescription("Bluetooth MIDI").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bluetooth MIDI").assertIsDisplayed()
        composeRule.onNodeWithText("MIDI OUT & CLOCK SYNC").assertIsDisplayed()
        composeRule.onNodeWithText("SEND").assertIsDisplayed()
        composeRule.onNodeWithText("SYNC").assertIsDisplayed()
        composeRule.onNodeWithText("SYNTH (18)").assertIsDisplayed()
        composeRule.onNodeWithText("FX RACK (55)").assertIsDisplayed()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()

        // Tap 8-bit repeatedly -> scrolls through 10 PWM / Triangle / HPF video game generators
        val eightBitBtn = composeRule.onNodeWithContentDescription("8-bit chip synth")
        eightBitBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("01 · NES PULSE").assertIsDisplayed()
        composeRule.onNodeWithText("DUTY").assertIsDisplayed()
        composeRule.onNodeWithText("HPF").assertIsDisplayed()
        eightBitBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("02 · SID PWM").assertIsDisplayed()
        repeat(2) { eightBitBtn.performClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("04 · NES 4-BIT TRI").assertIsDisplayed()
        repeat(3) { eightBitBtn.performClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("07 · HPF PULSE").assertIsDisplayed()
        composeRule.onNodeWithText("CUTOFF").assertIsDisplayed()
        composeRule.onNodeWithText("RESO").assertIsDisplayed()

        // Cycle scale, randomize melody, select Mask wave family (restores STRIKE/BORE/DRIFT/DECAY)
        composeRule.onNodeWithContentDescription("Musical scale").performClick()
        composeRule.onNodeWithContentDescription("Randomize melody and Turing Machine").performClick()
        composeRule.onNodeWithContentDescription("Mask wave family").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("STRIKE").assertIsDisplayed()

        // Exit BraunPflaster cleanly back to BrownBlaster without stray sleep timer minutes
        composeRule.onNodeWithContentDescription("Exit BraunPflaster synthesizer").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("BrownBlaster").assertIsDisplayed()
        composeRule.onNodeWithText("SLEEP TIMER").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reset sleep timer").assertDoesNotExist()
    }
}
