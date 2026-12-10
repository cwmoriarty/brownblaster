package com.cwmoriarty.brownblaster.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class KerfSynthDspTest {

    @Test
    fun kerfDspProducesFiniteBalancedAudioAcrossAllWaveFamiliesAndTools() {
        val dsp = KerfDsp(BrownBandCurve.SAMPLE_RATE)

        for (family in KerfWaveFamily.entries) {
            dsp.resetAudioState()
            dsp.setWaveFamily(family)
            dsp.setSequencerRunning(true)
            dsp.setBpm(120f)
            dsp.setStrike(0.55f)
            dsp.setBore(0.60f)
            dsp.setDrift(0.45f)

            val block = KerfBlockSculptor.defaultBlock()
            for (tool in KerfSculptTool.entries) {
                KerfBlockSculptor.apply(tool, u = 0.35f, v = 0.75f, deltaX = 0.5f, strength = 0.5f, block = block)
            }
            dsp.setBlock(block)

            var sumSq = 0.0
            var peak = 0.0
            val frames = 48_000
            repeat(frames) {
                dsp.renderFrame()
                val l = dsp.lastLeft
                val r = dsp.lastRight
                assertTrue("Left sample finite ($family)", l.isFinite())
                assertTrue("Right sample finite ($family)", r.isFinite())
                sumSq += 0.5 * (l * l + r * r)
                peak = maxOf(peak, abs(l), abs(r))
            }
            val rms = sqrt(sumSq / frames)
            assertTrue("Expected audible RMS for $family, got $rms", rms in 0.02..0.95)
            assertTrue("Expected bounded peak for $family, got $peak", peak < 2.0)
            assertTrue("Expected sequencer step to advance", dsp.currentPlayingStep != 0)
        }
    }

    @Test
    fun brownNoiseDspCrossfadesIntoKerfAndBackToExactZeroWhenBandsOff() {
        val allOff = FloatArray(BrownBandCurve.BAND_COUNT) { -12.0f }
        val dsp = BrownNoiseDsp(initialGainsDB = allOff)
        dsp.setTargetOutputGain(1.0f, immediate = true)

        val buf = FloatArray(2048 * 2)
        // Enter Kerf mode -> must produce audible audio even though all 12 EQ bands are OFF
        dsp.setKerfEnabled(true)
        repeat(8) { dsp.renderInterleaved(buf, 2048) }
        val kerfPeak = buf.maxOf { abs(it) }
        assertTrue("Kerf mode must output audio when all EQ bands are OFF, peak=$kerfPeak", kerfPeak > 0.05f)

        // Exit Kerf mode -> crossfades cleanly back to exact 0.0f silence
        dsp.setKerfEnabled(false)
        repeat(16) { dsp.renderInterleaved(buf, 2048) }
        val silentPeak = buf.maxOf { abs(it) }
        assertEquals("Exiting Kerf with all bands OFF must return to exact 0.0f", 0.0f, silentPeak, 0.0f)
    }

    @Test
    fun all45PatternsDecaySweepAndReorderedEightFxProduceBalancedFiniteAudio() {
        val all = KerfPatternPreset.entries
        assertEquals("Expected 45 total patterns", 45, all.size)
        assertEquals("Expected 8 Bach fugues", 8, KerfPatternPreset.presetsIn(KerfPatternCategory.BACH).size)
        assertEquals("Expected 5 IDM patterns", 5, KerfPatternPreset.presetsIn(KerfPatternCategory.IDM).size)
        assertEquals("Expected 20 Game patterns", 20, KerfPatternPreset.presetsIn(KerfPatternCategory.GAMES).size)
        assertEquals("Expected 12 TV patterns", 12, KerfPatternPreset.presetsIn(KerfPatternCategory.TV).size)

        val dsp = KerfDsp(BrownBandCurve.SAMPLE_RATE)

        for (preset in all) {
            assertEquals("Expected 32 steps for ${preset.displayName}", 32, preset.melodySteps.size)
            assertTrue("Expected non-empty pitchClasses for ${preset.displayName}", preset.pitchClasses.isNotEmpty())

            dsp.resetAudioState()
            dsp.setPattern(preset)
            dsp.setBpm(preset.defaultBpm)
            dsp.setSequencerRunning(true)

            var sumSq = 0.0
            var peak = 0.0
            val frames = 24_000
            repeat(frames) {
                dsp.renderFrame()
                assertTrue("Left finite (${preset.displayName})", dsp.lastLeft.isFinite())
                assertTrue("Right finite (${preset.displayName})", dsp.lastRight.isFinite())
                sumSq += 0.5 * (dsp.lastLeft * dsp.lastLeft + dsp.lastRight * dsp.lastRight)
                peak = maxOf(peak, abs(dsp.lastLeft), abs(dsp.lastRight))
            }
            val rms = sqrt(sumSq / frames)
            assertTrue("Expected audible RMS for ${preset.displayName}, got $rms", rms in 0.01..1.2)
            assertTrue("Expected bounded peak for ${preset.displayName}, got $peak", peak < 4.0)
        }

        // Verify DECAY knob genuinely changes voice envelope tail length
        fun measureTailEnergy(decay: Float): Double {
            val d = KerfDsp(BrownBandCurve.SAMPLE_RATE)
            d.setSequencerRunning(false)
            d.setStrike(0.5f)
            d.setDecay(decay)
            d.enqueueMidiNoteOn(60, 0.9f, sustain = false)
            repeat(9_600) { d.renderFrame() }
            var energy = 0.0
            repeat(19_200) {
                d.renderFrame()
                assertTrue(d.lastLeft.isFinite() && d.lastRight.isFinite())
                energy += d.lastLeft * d.lastLeft + d.lastRight * d.lastRight
            }
            return energy
        }
        val shortTail = measureTailEnergy(0.05f)
        val longTail = measureTailEnergy(0.95f)
        assertTrue("Long decay must sustain more energy than short decay (short=$shortTail, long=$longTail)", longTail > shortTail * 4.0)

        // Verify MIDI CC map includes Decay (CC 72): 12 synth + 32 FX = 44 total
        val synthTargets = KerfMidiTarget.entries.filter { !it.isFx }
        val fxTargets = KerfMidiTarget.entries.filter { it.isFx }
        assertEquals(12, synthTargets.size)
        assertEquals(32, fxTargets.size)
        assertEquals(72, KerfMidiTarget.DECAY.defaultCC)

        // All 8 FX enabled in forward and reversed order + polyphonic MIDI chord & pitch bend
        val allEnabled = KerfFXType.entries.map { fx ->
            KerfFXSlotState(fx, true, fx.defaultP1, fx.defaultP2, fx.defaultP3)
        }
        for (slots in listOf(allEnabled, allEnabled.reversed())) {
            dsp.resetAudioState()
            dsp.setPattern(KerfPatternPreset.BACH_C_MINOR_FUGUE)
            dsp.fxChain.syncSlots(slots)
            dsp.enqueueMidiNoteOn(60, 0.9f, sustain = true)
            dsp.enqueueMidiNoteOn(64, 0.85f, sustain = true)
            dsp.enqueueMidiNoteOn(67, 0.85f, sustain = true)
            dsp.setPitchBend(0.5f)

            var sumSq = 0.0
            var peak = 0.0
            repeat(48_000) { f ->
                if (f == 24_000) {
                    dsp.enqueueMidiNoteOff(60)
                    dsp.enqueueMidiNoteOff(64)
                    dsp.enqueueMidiNoteOff(67)
                    dsp.setPitchBend(0.0f)
                }
                dsp.renderFrame()
                assertTrue("FX left finite", dsp.lastLeft.isFinite())
                assertTrue("FX right finite", dsp.lastRight.isFinite())
                sumSq += 0.5 * (dsp.lastLeft * dsp.lastLeft + dsp.lastRight * dsp.lastRight)
                peak = maxOf(peak, abs(dsp.lastLeft), abs(dsp.lastRight))
            }
            val rms = sqrt(sumSq / 48_000)
            assertTrue("Expected audible 8-FX RMS, got $rms", rms in 0.01..1.5)
            assertTrue("Expected bounded 8-FX peak, got $peak", peak < 6.0)
        }
    }
}
