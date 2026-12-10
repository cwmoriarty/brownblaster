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
}
