package com.cwmoriarty.brownblaster.audio

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicIntegerArray
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

object BrownBandCurve {
    const val BAND_COUNT = 12
    const val SAMPLE_RATE = 48_000.0
    const val MUTE_THRESHOLD_DB = -11.9f
    const val MIN_GAIN_DB = -12.0f
    const val MAX_GAIN_DB = 12.0f
    const val DEFAULT_VOLUME = 0.72f

    val frequencies = doubleArrayOf(
        32.0, 45.0, 63.0, 90.0, 125.0, 180.0,
        250.0, 350.0, 500.0, 700.0, 1000.0, 2000.0,
    )

    val bandLabels = listOf(
        "32", "45", "63", "90", "125", "180",
        "250", "350", "500", "700", "1k", "2k",
    )

    val defaultBandGains = floatArrayOf(
        4.0f, 3.1f, 2.2f, 1.3f, 0.4f, -0.5f,
        -1.4f, -2.3f, -3.2f, -4.1f, -5.0f, -6.0f,
    )

    val sleepPresets = listOf(15, 30, 45, 60)

    /**
     * 13 contiguous crossover edges around the 12 band centers.
     * Adjacent bands meet at their exact geometric mean (-3 dB Butterworth power point),
     * and uncorrelated per-band noise sums to flat 0.0 dB power with zero comb filtering.
     */
    val crossoverEdges: DoubleArray = DoubleArray(BAND_COUNT + 1).also { edges ->
        edges[0] = frequencies[0] / sqrt(frequencies[1] / frequencies[0]) // ~26.99 Hz
        for (i in 0 until BAND_COUNT - 1) {
            edges[i + 1] = sqrt(frequencies[i] * frequencies[i + 1])
        }
        edges[BAND_COUNT] = 2450.0 // steep -48 dB/oct brick wall above 2 kHz band
    }

    /**
     * Maps slider gain (-12..12 dB) to linear band gain with exact 0.0 silence at the bottom stop.
     * Above -6 dB matches true dB amplitude; between -12 and -6 applies a smooth cubic taper to 0.
     */
    fun linearGain(gainDB: Float): Float {
        if (gainDB <= MUTE_THRESHOLD_DB) return 0.0f
        val clamped = gainDB.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB).toDouble()
        val base = 10.0.pow(clamped / 20.0)
        if (clamped < -6.0) {
            val t = (clamped + 12.0) / 6.0
            val smooth = t * t * (3.0 - 2.0 * t)
            return (base * smooth).toFloat()
        }
        return base.toFloat()
    }

    /** Perceptual audio-taper volume curve: fine low-volume bedtime control, full output at top. */
    fun audioTaperGain(volume: Float): Float {
        val v = volume.coerceIn(0.0f, 1.0f)
        return v * (0.28f + 0.72f * v)
    }

    /**
     * Piecewise-log mapping from normalized x (0..1 across the 12 equal-width fader columns)
     * to frequency in Hz so that each band center lines up directly over its fader label.
     */
    fun frequencyForNormalizedX(u: Double): Double {
        val count = frequencies.size.toDouble()
        val pos = u * count - 0.5 // band i sits at pos == i.toDouble()
        if (pos <= 0.0) {
            val ratio = frequencies[1] / frequencies[0]
            return frequencies[0] * ratio.pow(pos)
        }
        val last = frequencies.size - 1
        if (pos >= last.toDouble()) {
            val ratio = frequencies[last] / frequencies[last - 1]
            return frequencies[last] * ratio.pow(pos - last.toDouble())
        }
        val lo = floor(pos).toInt()
        val frac = pos - lo.toDouble()
        return frequencies[lo] * (frequencies[lo + 1] / frequencies[lo]).pow(frac)
    }

    /**
     * Strictly linear below |x| = 0.85 (0% THD for normal & solo +12 dB playback);
     * smooth soft-knee ceiling at +/-0.98 when many bands are maxed simultaneously.
     */
    fun softLimit(x: Double): Double {
        val knee = 0.85
        val headroom = 0.13
        val ax = abs(x)
        if (ax <= knee) return x
        val limited = knee + headroom * tanh((ax - knee) / headroom)
        return if (x >= 0.0) limited else -limited
    }
}

private class BiquadCoeffs(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double,
) {
    companion object {
        fun lowpass(cutoff: Double, q: Double, sampleRate: Double): BiquadCoeffs {
            val w0 = 2.0 * PI * cutoff / sampleRate
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * q)
            val a0 = 1.0 + alpha
            val oneMinusCos = 1.0 - cosW0
            return BiquadCoeffs(
                b0 = (oneMinusCos * 0.5) / a0,
                b1 = oneMinusCos / a0,
                b2 = (oneMinusCos * 0.5) / a0,
                a1 = (-2.0 * cosW0) / a0,
                a2 = (1.0 - alpha) / a0,
            )
        }

        fun highpass(cutoff: Double, q: Double, sampleRate: Double): BiquadCoeffs {
            val w0 = 2.0 * PI * cutoff / sampleRate
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * q)
            val a0 = 1.0 + alpha
            val onePlusCos = 1.0 + cosW0
            return BiquadCoeffs(
                b0 = (onePlusCos * 0.5) / a0,
                b1 = -onePlusCos / a0,
                b2 = (onePlusCos * 0.5) / a0,
                a1 = (-2.0 * cosW0) / a0,
                a2 = (1.0 - alpha) / a0,
            )
        }
    }
}

private class BiquadDelay {
    var z1: Double = 0.0
    var z2: Double = 0.0

    fun process(x: Double, c: BiquadCoeffs): Double {
        val y = c.b0 * x + z1
        z1 = c.b1 * x - c.a1 * y + z2
        z2 = c.b2 * x - c.a2 * y
        return y
    }

    fun clear() {
        z1 = 0.0
        z2 = 0.0
    }
}

/**
 * 8th-order Butterworth HPF (4 biquads) + 8th-order Butterworth LPF (4 biquads) =
 * flat maximally-smooth passband with brick-wall -48 dB/oct skirts on both sides.
 */
private class SteepBandCoeffs(
    val hp0: BiquadCoeffs,
    val hp1: BiquadCoeffs,
    val hp2: BiquadCoeffs,
    val hp3: BiquadCoeffs,
    val lp0: BiquadCoeffs,
    val lp1: BiquadCoeffs,
    val lp2: BiquadCoeffs,
    val lp3: BiquadCoeffs,
    val bandScale: Double,
) {
    companion object {
        // Q_k = 1 / (2 * cos((2k + 1) * pi / 16)) for k = 0, 1, 2, 3
        private const val Q0 = 0.5097955791041592
        private const val Q1 = 0.6013448869350453
        private const val Q2 = 0.8999762231364156
        private const val Q3 = 2.5629154477415055

        fun make(
            centerFreq: Double,
            lowCutoff: Double,
            highCutoff: Double,
            sampleRate: Double,
            tiltOctaveDB: Double,
            baseScale: Double,
        ): SteepBandCoeffs {
            // Equivalent noise bandwidth of a flat-top 8th-order Butterworth band is ~1.026 * (fHi - fLo).
            // Normalize uniform white noise U(-1, 1) (variance 1/3) to equal RMS per band, then tilt.
            val bwHz = max(1.0, (highCutoff - lowCutoff) * 1.026)
            val expectedRMS = sqrt((1.0 / 3.0) * (bwHz / (sampleRate * 0.5)))
            val norm = if (expectedRMS > 0.0) 1.0 / expectedRMS else 0.0
            val tiltDB = tiltOctaveDB * log2(centerFreq / 250.0)
            val tiltLinear = 10.0.pow(tiltDB / 20.0)

            return SteepBandCoeffs(
                hp0 = BiquadCoeffs.highpass(lowCutoff, Q0, sampleRate),
                hp1 = BiquadCoeffs.highpass(lowCutoff, Q1, sampleRate),
                hp2 = BiquadCoeffs.highpass(lowCutoff, Q2, sampleRate),
                hp3 = BiquadCoeffs.highpass(lowCutoff, Q3, sampleRate),
                lp0 = BiquadCoeffs.lowpass(highCutoff, Q0, sampleRate),
                lp1 = BiquadCoeffs.lowpass(highCutoff, Q1, sampleRate),
                lp2 = BiquadCoeffs.lowpass(highCutoff, Q2, sampleRate),
                lp3 = BiquadCoeffs.lowpass(highCutoff, Q3, sampleRate),
                bandScale = norm * tiltLinear * baseScale,
            )
        }
    }
}

private class ChannelChainState {
    private val hp0 = BiquadDelay()
    private val hp1 = BiquadDelay()
    private val hp2 = BiquadDelay()
    private val hp3 = BiquadDelay()
    private val lp0 = BiquadDelay()
    private val lp1 = BiquadDelay()
    private val lp2 = BiquadDelay()
    private val lp3 = BiquadDelay()

    fun process(x: Double, c: SteepBandCoeffs): Double {
        var y = hp0.process(x, c.hp0)
        y = hp1.process(y, c.hp1)
        y = hp2.process(y, c.hp2)
        y = hp3.process(y, c.hp3)
        y = lp0.process(y, c.lp0)
        y = lp1.process(y, c.lp1)
        y = lp2.process(y, c.lp2)
        y = lp3.process(y, c.lp3)
        return y
    }

    fun clear() {
        hp0.clear()
        hp1.clear()
        hp2.clear()
        hp3.clear()
        lp0.clear()
        lp1.clear()
        lp2.clear()
        lp3.clear()
    }
}

private class BandFilterState(
    var seedL: Long,
    var seedR: Long,
    var currentGain: Double,
) {
    val left = ChannelChainState()
    val right = ChannelChainState()

    fun clearDelays() {
        left.clear()
        right.clear()
    }
}

/**
 * Pure-Kotlin real-time stereo 12-band parallel 8th-order Butterworth brown noise synthesizer
 * with lock-free 16,384-sample mono ring buffer capture for live FFT visualization.
 */
class BrownNoiseDsp(
    initialGainsDB: FloatArray = BrownBandCurve.defaultBandGains,
    val sampleRate: Double = BrownBandCurve.SAMPLE_RATE,
) {
    companion object {
        const val BAND_COUNT = BrownBandCurve.BAND_COUNT
        const val RING_SIZE = 16_384 // power of 2 (~0.34 s at 48 kHz -> 2.93 Hz FFT bin spacing)
        const val RING_MASK = RING_SIZE - 1

        private fun nextSeed(stateBox: LongArray): Long {
            var x = stateBox[0] + -0x61c8864680b583ebL // 0x9E3779B97F4A7C15UL
            stateBox[0] = x
            var z = x
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L // 0xBF58476D1CE4E5B9UL
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L // 0x94D049BB133111EBUL
            val out = z xor (z ushr 31)
            return if (out == 0L) 1L else out
        }

        private fun nextWhiteLeft(state: BandFilterState): Double {
            var s = state.seedL
            s = s xor (s ushr 12)
            s = s xor (s shl 25)
            s = s xor (s ushr 27)
            state.seedL = s
            val bits = (s * 0x2545F4914F6CDD1DL) ushr 40
            return (bits.toDouble() * (2.0 / 16_777_216.0)) - 1.0
        }

        private fun nextWhiteRight(state: BandFilterState): Double {
            var s = state.seedR
            s = s xor (s ushr 12)
            s = s xor (s shl 25)
            s = s xor (s ushr 27)
            state.seedR = s
            val bits = (s * 0x2545F4914F6CDD1DL) ushr 40
            return (bits.toDouble() * (2.0 / 16_777_216.0)) - 1.0
        }
    }

    private val smoothingAlpha = 1.0 - exp(-1.0 / (0.012 * sampleRate))
    private val kerfCrossfadeAlpha = 1.0 - exp(-1.0 / (0.015 * sampleRate))
    private val coeffs: Array<SteepBandCoeffs>
    private val states: Array<BandFilterState>
    private val targetGainBits = AtomicIntegerArray(BAND_COUNT)
    private val ringBuffer = FloatArray(RING_SIZE)
    private val ringWriteIndex = AtomicLong(0L)
    private val captureEnabled = AtomicBoolean(false)

    // Hidden Kerf synthesizer DSP + smooth 15 ms crossfade state
    val kerfDsp = KerfDsp(sampleRate = sampleRate)
    private val kerfEnabled = AtomicBoolean(false)
    private var kerfMix = 0.0

    // Smoothed master output gain (volume * fadeMultiplier, or 0 when casting)
    private val targetOutputGainBits = AtomicIntegerArray(1)
    private var currentOutputGain = 0.0

    init {
        val edges = BrownBandCurve.crossoverEdges
        val splitMix = longArrayOf(-0x2e4ab5cd2e6d12fdL) // 0xD1B54A32D192ED03UL

        coeffs = Array(BAND_COUNT) { i ->
            SteepBandCoeffs.make(
                centerFreq = BrownBandCurve.frequencies[i],
                lowCutoff = edges[i],
                highCutoff = edges[i + 1],
                sampleRate = sampleRate,
                tiltOctaveDB = -1.8,
                baseScale = 0.036,
            )
        }

        states = Array(BAND_COUNT) { i ->
            val gainDB = if (i < initialGainsDB.size) initialGainsDB[i] else 0.0f
            val linear = BrownBandCurve.linearGain(gainDB)
            targetGainBits.set(i, linear.toRawBits())
            BandFilterState(
                seedL = nextSeed(splitMix),
                seedR = nextSeed(splitMix),
                currentGain = linear.toDouble(),
            )
        }

        targetOutputGainBits.set(0, 0.0f.toRawBits())
    }

    fun setCaptureEnabled(enabled: Boolean) {
        captureEnabled.set(enabled)
    }

    fun setKerfEnabled(enabled: Boolean) {
        kerfEnabled.set(enabled)
    }

    fun setTargetOutputGain(gain: Float, immediate: Boolean = false) {
        val clamped = gain.coerceIn(0.0f, 1.0f)
        targetOutputGainBits.set(0, clamped.toRawBits())
        if (immediate) {
            currentOutputGain = clamped.toDouble()
        }
    }

    fun setTargetGains(gainsDB: FloatArray, immediate: Boolean = false) {
        val count = min(gainsDB.size, BAND_COUNT)
        for (i in 0 until count) {
            val linear = BrownBandCurve.linearGain(gainsDB[i])
            targetGainBits.set(i, linear.toRawBits())
            if (immediate) {
                states[i].currentGain = linear.toDouble()
                if (linear == 0.0f) {
                    states[i].clearDelays()
                }
            }
        }
    }

    fun copyLatestRingSamples(destination: FloatArray) {
        require(destination.size == RING_SIZE)
        val writePos = ringWriteIndex.get()
        val start = (writePos and RING_MASK.toLong()).toInt()
        val firstCount = RING_SIZE - start
        System.arraycopy(ringBuffer, start, destination, 0, firstCount)
        if (start > 0) {
            System.arraycopy(ringBuffer, 0, destination, firstCount, start)
        }
    }

    fun clearRingBuffer() {
        ringBuffer.fill(0.0f)
    }

    /**
     * Renders [frameCount] interleaved stereo float frames into [out] (length >= frameCount * 2).
     * Zero heap allocations on the audio render thread.
     */
    fun renderInterleaved(out: FloatArray, frameCount: Int) {
        val alpha = smoothingAlpha
        val shouldCapture = captureEnabled.get()
        var writePos = ringWriteIndex.get()
        val targetMaster = Float.fromBits(targetOutputGainBits.get(0)).toDouble()
        val isKerf = kerfEnabled.get()

        var allSilent = !isKerf && kerfMix <= 1e-5
        if (allSilent) {
            for (i in 0 until BAND_COUNT) {
                val target = Float.fromBits(targetGainBits.get(i)).toDouble()
                if (target > 0.0 || states[i].currentGain > 0.0) {
                    allSilent = false
                    break
                }
            }
        }

        if (allSilent) {
            val sampleCount = frameCount * 2
            for (s in 0 until sampleCount) {
                out[s] = 0.0f
            }
            currentOutputGain = targetMaster
            kerfMix = 0.0
            if (shouldCapture) {
                for (f in 0 until frameCount) {
                    ringBuffer[(writePos and RING_MASK.toLong()).toInt()] = 0.0f
                    writePos++
                }
                ringWriteIndex.set(writePos)
            }
            return
        }

        var masterGain = currentOutputGain
        var curKerfMix = kerfMix
        val kerfTarget = if (isKerf) 1.0 else 0.0
        val kAlpha = kerfCrossfadeAlpha

        for (frame in 0 until frameCount) {
            masterGain += (targetMaster - masterGain) * alpha
            if (targetMaster == 0.0 && masterGain < 1e-6) {
                masterGain = 0.0
            }

            curKerfMix += (kerfTarget - curKerfMix) * kAlpha
            if (!isKerf && curKerfMix < 1e-5) {
                curKerfMix = 0.0
            } else if (isKerf && curKerfMix > 0.99999) {
                curKerfMix = 1.0
            }

            var sumL = 0.0
            var sumR = 0.0

            if (curKerfMix < 0.99999) {
                for (i in 0 until BAND_COUNT) {
                    val target = Float.fromBits(targetGainBits.get(i)).toDouble()
                    val st = states[i]
                    var g = st.currentGain
                    if (target == 0.0 && g == 0.0) {
                        continue
                    }
                    g += (target - g) * alpha
                    if (target == 0.0 && g < 1e-6) {
                        st.currentGain = 0.0
                        st.clearDelays()
                        continue
                    }
                    st.currentGain = g

                    // Independent per-band stereo white noise prevents comb filtering at crossovers.
                    val xL = nextWhiteLeft(st)
                    val xR = nextWhiteRight(st)
                    val c = coeffs[i]
                    val yL = st.left.process(xL, c)
                    val yR = st.right.process(xR, c)
                    val weight = g * c.bandScale
                    sumL += yL * weight
                    sumR += yR * weight
                }
            }

            var kerfL = 0.0
            var kerfR = 0.0
            if (curKerfMix > 0.0) {
                kerfDsp.renderFrame()
                kerfL = kerfDsp.lastLeft
                kerfR = kerfDsp.lastRight
            }

            val brownWeight = 1.0 - curKerfMix
            val mixedL = sumL * brownWeight + kerfL * curKerfMix
            val mixedR = sumR * brownWeight + kerfR * curKerfMix

            // Linear up to +/-0.85 (0% THD); smooth knee above 0.85 into (-0.98, 0.98).
            val preMasterL = BrownBandCurve.softLimit(mixedL)
            val preMasterR = BrownBandCurve.softLimit(mixedR)

            val base = frame * 2
            out[base] = (preMasterL * masterGain).toFloat()
            out[base + 1] = (preMasterR * masterGain).toFloat()

            if (shouldCapture) {
                // Equal-power sum preserves true band RMS for uncorrelated stereo noise.
                ringBuffer[(writePos and RING_MASK.toLong()).toInt()] =
                    ((preMasterL + preMasterR) * 0.70710678).toFloat()
                writePos++
            }
        }
        currentOutputGain = masterGain
        kerfMix = curKerfMix

        if (shouldCapture) {
            ringWriteIndex.set(writePos)
        }
    }
}

private class BinRange(
    val lo: Int,
    val hi: Int,
    val bwRef: Double,
)

/**
 * Real-time 16,384-point Blackman-windowed radix-2 FFT spectrum analyzer
 * (2.93 Hz resolution, -58 dB sidelobes, 96 frequency-aligned display points).
 */
class SpectrumAnalyzer(
    sampleRate: Double = BrownBandCurve.SAMPLE_RATE,
) {
    companion object {
        const val POINT_COUNT = 96
        const val FFT_SIZE = BrownNoiseDsp.RING_SIZE
        private const val HALF_SIZE = FFT_SIZE / 2
    }

    private val window = DoubleArray(FFT_SIZE)
    private val windowPowerSum: Double
    private val bitReverse = IntArray(FFT_SIZE)
    private val twiddleCos: DoubleArray
    private val twiddleSin: DoubleArray

    private val timeBuffer = FloatArray(FFT_SIZE)
    private val re = DoubleArray(FFT_SIZE)
    private val im = DoubleArray(FFT_SIZE)
    private val powerBins = DoubleArray(HALF_SIZE)
    private val smoothed = FloatArray(POINT_COUNT)
    private val binRanges: Array<BinRange>

    init {
        var wSqSum = 0.0
        val twoPiOverN = 2.0 * PI / FFT_SIZE.toDouble()
        for (n in 0 until FFT_SIZE) {
            // Exact periodic Blackman window matching vDSP_blkman_window(..., 0)
            val angle = twoPiOverN * n
            val w = 0.42 - 0.5 * cos(angle) + 0.08 * cos(2.0 * angle)
            window[n] = w
            wSqSum += w * w
        }
        windowPowerSum = wSqSum

        // Precompute bit-reversal table
        val bits = Integer.numberOfTrailingZeros(FFT_SIZE)
        for (i in 0 until FFT_SIZE) {
            bitReverse[i] = Integer.reverse(i) ushr (32 - bits)
        }

        // Precompute radix-2 twiddle factors for each stage
        twiddleCos = DoubleArray(HALF_SIZE)
        twiddleSin = DoubleArray(HALF_SIZE)
        for (k in 0 until HALF_SIZE) {
            val angle = -2.0 * PI * k / FFT_SIZE.toDouble()
            twiddleCos[k] = cos(angle)
            twiddleSin[k] = sin(angle)
        }

        val binHz = sampleRate / FFT_SIZE.toDouble()
        val halfOct = 0.055 // tight fractional-octave integration tracks -48 dB/oct skirts cleanly
        binRanges = Array(POINT_COUNT) { i ->
            val u = i.toDouble() / (POINT_COUNT - 1).toDouble()
            val f = BrownBandCurve.frequencyForNormalizedX(u)
            val fLo = f * 2.0.pow(-halfOct)
            val fHi = f * 2.0.pow(halfOct)
            val lo = floor(fLo / binHz).toInt().coerceIn(1, HALF_SIZE - 2)
            val hi = ceil(fHi / binHz).toInt().coerceIn(lo, HALF_SIZE - 1)
            val halfOctRatio = f * (2.0.pow(0.25) - 2.0.pow(-0.25))
            val actualSpanHz = (hi - lo + 1).toDouble() * binHz
            BinRange(lo = lo, hi = hi, bwRef = halfOctRatio / max(binHz, actualSpanHz))
        }
    }

    fun compute(dsp: BrownNoiseDsp, outputGain: Float): List<Float> {
        if (outputGain <= 1e-4f) {
            return decayToZero()
        }
        dsp.copyLatestRingSamples(timeBuffer)
        return computeFromSamples(timeBuffer, outputGain)
    }

    /**
     * Computes one-sided power bins (dBFS-calibrated) directly from a time-domain buffer of length [FFT_SIZE].
     * Exposed for deterministic DSP unit tests as well as real-time UI rendering.
     */
    fun computeFromSamples(samples: FloatArray, outputGain: Float): List<Float> {
        require(samples.size == FFT_SIZE)
        if (outputGain <= 1e-4f) {
            return decayToZero()
        }

        var peak = 0.0f
        for (i in 0 until FFT_SIZE) {
            val a = abs(samples[i])
            if (a > peak) peak = a
        }
        if (peak <= 1e-7f) {
            return decayToZero()
        }

        computeOneSidedPowerBins(samples, outputGain)

        // Vertical display range: -56 dBFS (OFF floor) to -6 dBFS (+12 dB ceiling)
        // so a 0 dB band centers naturally near the 0 dB handle line.
        val minDB = -56.0
        val maxDB = -6.0
        val spanDB = maxDB - minDB

        for (i in 0 until POINT_COUNT) {
            val r = binRanges[i]
            var sumP = 0.0
            for (b in r.lo..r.hi) {
                sumP += powerBins[b]
            }
            val bandPower = sumP * r.bwRef
            val targetNorm = if (bandPower <= 1e-12) {
                0.0f
            } else {
                val db = 10.0 * log10(bandPower)
                ((db - minDB) / spanDB).coerceIn(0.0, 1.0).toFloat()
            }

            val prev = smoothed[i]
            val coeff = if (targetNorm > prev) 0.42f else 0.20f
            val next = prev + (targetNorm - prev) * coeff
            smoothed[i] = if (next < 0.002f) 0.0f else next
        }

        return smoothed.toList()
    }

    /**
     * Populates one-sided mean-square power per bin in [powerBins] (Parseval calibrated:
     * a unit-RMS sine wave at bin k produces sum over mainlobe == 1.0).
     */
    internal fun computeOneSidedPowerBins(samples: FloatArray, outputGain: Float): DoubleArray {
        require(samples.size == FFT_SIZE)
        for (i in 0 until FFT_SIZE) {
            val rev = bitReverse[i]
            re[rev] = samples[i].toDouble() * window[i]
            im[rev] = 0.0
        }

        // Iterative in-place Cooley-Tukey radix-2 DIT FFT
        var len = 2
        while (len <= FFT_SIZE) {
            val halfLen = len ushr 1
            val step = FFT_SIZE / len
            var i = 0
            while (i < FFT_SIZE) {
                var twIdx = 0
                for (j in 0 until halfLen) {
                    val wr = twiddleCos[twIdx]
                    val wi = twiddleSin[twIdx]
                    val uIdx = i + j
                    val vIdx = uIdx + halfLen
                    val vr = re[vIdx]
                    val vi = im[vIdx]
                    val tr = wr * vr - wi * vi
                    val ti = wr * vi + wi * vr
                    val ur = re[uIdx]
                    val ui = im[uIdx]
                    re[uIdx] = ur + tr
                    im[uIdx] = ui + ti
                    re[vIdx] = ur - tr
                    im[vIdx] = ui - ti
                    twIdx += step
                }
                i += len
            }
            len = len shl 1
        }

        val gainSq = outputGain.toDouble() * outputGain.toDouble()
        val normFactor = (2.0 * gainSq) / (FFT_SIZE.toDouble() * windowPowerSum)
        powerBins[0] = (re[0] * re[0] + im[0] * im[0]) * (normFactor * 0.5)
        for (k in 1 until HALF_SIZE) {
            val rk = re[k]
            val ik = im[k]
            powerBins[k] = (rk * rk + ik * ik) * normFactor
        }
        return powerBins
    }

    fun decayToZero(): List<Float> {
        var anyNonZero = false
        for (i in 0 until POINT_COUNT) {
            val v = smoothed[i] * 0.72f
            if (v < 0.002f) {
                smoothed[i] = 0.0f
            } else {
                smoothed[i] = v
                anyNonZero = true
            }
        }
        return if (anyNonZero) smoothed.toList() else List(POINT_COUNT) { 0.0f }
    }

    fun reset() {
        smoothed.fill(0.0f)
    }
}
