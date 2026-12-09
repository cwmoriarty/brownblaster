package com.cwmoriarty.brownblaster.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class BrownNoiseDspTest {

    @Test
    fun allBandsOffProducesExactZeroSilence() {
        val allOff = FloatArray(BrownBandCurve.BAND_COUNT) { -12.0f }
        val dsp = BrownNoiseDsp(initialGainsDB = allOff)
        dsp.setTargetOutputGain(1.0f, immediate = true)

        val buf = FloatArray(4096 * 2)
        dsp.renderInterleaved(buf, 4096)

        var maxAbs = 0.0f
        for (s in buf) {
            val a = abs(s)
            if (a > maxAbs) maxAbs = a
        }
        assertEquals("Expected exact 0.0f silence when all bands are OFF", 0.0f, maxAbs, 0.0f)
    }

    @Test
    fun fadingAllBandsToOffSettlesToExactZero() {
        val dsp = BrownNoiseDsp(initialGainsDB = BrownBandCurve.defaultBandGains)
        dsp.setTargetOutputGain(1.0f, immediate = true)

        val chunk = FloatArray(1024 * 2)
        dsp.renderInterleaved(chunk, 1024)

        val allOff = FloatArray(BrownBandCurve.BAND_COUNT) { -12.0f }
        dsp.setTargetGains(allOff, immediate = false)

        // ~0.25s settle time (smoothing tau = 12 ms -> >20 time constants -> < 1e-6 snap to 0)
        repeat(16) {
            dsp.renderInterleaved(chunk, 1024)
        }

        var maxAbs = 0.0f
        for (s in chunk) {
            val a = abs(s)
            if (a > maxAbs) maxAbs = a
        }
        assertEquals("Faded-down bands must clear delays and settle to exact 0.0f", 0.0f, maxAbs, 0.0f)
    }

    @Test
    fun defaultCurveProducesCalibratedDecorrelatedBrownNoise() {
        val dsp = BrownNoiseDsp(initialGainsDB = BrownBandCurve.defaultBandGains)
        dsp.setTargetOutputGain(1.0f, immediate = true)

        val frames = 48_000 * 2 // 2 seconds
        val buf = FloatArray(frames * 2)
        dsp.renderInterleaved(buf, frames)

        var sumSqL = 0.0
        var sumSqR = 0.0
        var cross = 0.0
        var peak = 0.0
        for (i in 0 until frames) {
            val l = buf[i * 2].toDouble()
            val r = buf[i * 2 + 1].toDouble()
            assertTrue("Left sample must be finite", l.isFinite())
            assertTrue("Right sample must be finite", r.isFinite())
            sumSqL += l * l
            sumSqR += r * r
            cross += l * r
            peak = maxOf(peak, abs(l), abs(r))
        }

        val rmsL = sqrt(sumSqL / frames)
        val rmsR = sqrt(sumSqR / frames)
        val dbfs = 20.0 * log10((rmsL + rmsR) * 0.5)
        val corr = abs(cross / sqrt(sumSqL * sumSqR))

        assertTrue("Expected default RMS near -14.7 dBFS, got $dbfs dBFS", dbfs in -17.0..-12.0)
        assertTrue("Expected soft-limited peak <= 0.98, got $peak", peak <= 0.98)
        assertTrue("Expected decorrelated stereo noise (|corr| < 0.05), got $corr", corr < 0.05)
    }

    @Test
    fun solo45HzBandHasBrickWallStopbandIsolationAndZeroLimitingHarmonics() {
        val gains = FloatArray(BrownBandCurve.BAND_COUNT) { -12.0f }
        gains[1] = 12.0f // Solo 45 Hz at max (+12 dB)

        val dsp = BrownNoiseDsp(initialGainsDB = gains)
        dsp.setTargetOutputGain(1.0f, immediate = true)
        dsp.setCaptureEnabled(true)

        // Warm up filters for 0.5s, then render 1.5s to average spectral density smoothly
        val warmup = FloatArray(24_000 * 2)
        dsp.renderInterleaved(warmup, 24_000)

        val analyzer = SpectrumAnalyzer(BrownBandCurve.SAMPLE_RATE)
        val ring = FloatArray(BrownNoiseDsp.RING_SIZE)
        val avgPower = DoubleArray(BrownNoiseDsp.RING_SIZE / 2)
        val chunk = FloatArray(4096 * 2)
        var maxPeak = 0.0f
        val blocks = 12

        repeat(blocks) {
            dsp.renderInterleaved(chunk, 4096)
            for (s in chunk) {
                val a = abs(s)
                if (a > maxPeak) maxPeak = a
            }
            dsp.copyLatestRingSamples(ring)
            val bins = analyzer.computeOneSidedPowerBins(ring, 1.0f)
            for (k in bins.indices) {
                avgPower[k] += bins[k] / blocks.toDouble()
            }
        }

        val binHz = BrownBandCurve.SAMPLE_RATE / BrownNoiseDsp.RING_SIZE.toDouble()
        fun bandDensityDb(centerHz: Double): Double {
            val lo = ((centerHz * 0.92) / binHz).toInt().coerceAtLeast(1)
            val hi = ((centerHz * 1.08) / binHz).toInt().coerceAtMost(avgPower.lastIndex)
            var sum = 0.0
            for (k in lo..hi) sum += avgPower[k]
            val meanPerBin = sum / (hi - lo + 1).toDouble()
            return 10.0 * log10(meanPerBin.coerceAtLeast(1e-18))
        }

        val db45 = bandDensityDb(45.0)
        val rel63 = bandDensityDb(63.0) - db45
        val rel90 = bandDensityDb(90.0) - db45
        val rel135 = bandDensityDb(135.0) - db45
        val rel180 = bandDensityDb(180.0) - db45

        println("Solo 45 Hz +12 dB -> peak=$maxPeak, rel63=$rel63 dB, rel90=$rel90 dB, rel135=$rel135 dB, rel180=$rel180 dB")

        assertTrue("Solo 45 Hz +12 dB peak ($maxPeak) must stay well below 0.95", maxPeak < 0.95f)
        assertTrue("63 Hz bleed should be <= -7 dB rel 45 Hz, got $rel63 dB", rel63 <= -7.0)
        assertTrue("90 Hz bleed should be <= -30 dB rel 45 Hz, got $rel90 dB", rel90 <= -30.0)
        assertTrue("135 Hz 3rd harmonic should be <= -55 dB rel 45 Hz, got $rel135 dB", rel135 <= -55.0)
        assertTrue("180 Hz bleed should be <= -70 dB rel 45 Hz, got $rel180 dB", rel180 <= -70.0)
    }

    @Test
    fun spectrumAnalyzerMatchesParsevalSineCalibrationAndBandAlignment() {
        val analyzer = SpectrumAnalyzer(BrownBandCurve.SAMPLE_RATE)
        val n = SpectrumAnalyzer.FFT_SIZE
        val targetRms = 10.0.pow(-20.0 / 20.0) // -20 dBFS RMS
        val amp = targetRms * sqrt(2.0)
        val freq = 1000.0
        val sine = FloatArray(n) { i ->
            (amp * sin(2.0 * PI * freq * i / BrownBandCurve.SAMPLE_RATE)).toFloat()
        }

        val bins = analyzer.computeOneSidedPowerBins(sine, 1.0f)
        val totalPower = bins.sum()
        val measuredDbfs = 10.0 * log10(totalPower)
        assertEquals("Parseval FFT total power should equal -20 dBFS", -20.0, measuredDbfs, 0.25)

        // Peak point in 96-point display must line up with band 10 (1000 Hz)
        val levels = analyzer.computeFromSamples(sine, 1.0f)
        val peakIdx = levels.indices.maxByOrNull { levels[it] } ?: -1
        val expectedU = (10.5 / BrownBandCurve.BAND_COUNT.toDouble())
        val expectedIdx = (expectedU * (SpectrumAnalyzer.POINT_COUNT - 1)).toInt()
        assertTrue(
            "1000 Hz peak index ($peakIdx) should align near column 10 ($expectedIdx)",
            abs(peakIdx - expectedIdx) <= 2,
        )
    }
}
