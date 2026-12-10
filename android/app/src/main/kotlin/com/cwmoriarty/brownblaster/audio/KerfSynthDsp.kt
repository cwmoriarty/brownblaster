package com.cwmoriarty.brownblaster.audio

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicIntegerArray
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

enum class KerfWaveFamily(val label: String, val lcdCode: String) {
    MASK("Mask", "nAS"),
    BEND("Bend", "bEnd"),
    EIGHT_BIT("8-bit", "8bIt");

    companion object {
        fun fromOrdinal(ord: Int): KerfWaveFamily = entries.getOrElse(ord) { BEND }
    }
}

enum class KerfSculptTool(val label: String, val lcdCode: String) {
    CARVE("CARVE", "CrU"),
    PULL("PULL", "PULL"),
    PINCH("PINCH", "PnCH"),
    SMEAR("SMEAR", "SnEr"),
    TWIST("TWIST", "tUSt");
}

enum class KerfScale(val displayName: String, val lcdCode: String, val intervals12: IntArray) {
    MINOR_PENT("Minor Pentatonic", "Pnt", intArrayOf(0, 3, 5, 7, 10, 12, 15, 17, 19, 22, 24, 27)),
    DORIAN("Dorian", "dOr", intArrayOf(0, 2, 3, 5, 7, 9, 10, 12, 14, 15, 17, 19)),
    LYDIAN("Lydian", "LYd", intArrayOf(0, 2, 4, 6, 7, 9, 11, 12, 14, 16, 18, 19)),
    HIRAJOSHI("Hirajoshi", "HIr", intArrayOf(0, 2, 3, 7, 8, 12, 14, 15, 19, 20, 24, 26)),
    CHROMATIC("Chromatic", "CHr", intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11));

    val padLabels: List<String> by lazy {
        val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        val rootMidi = 50 // D3
        List(8) { deg ->
            val midi = rootMidi + intervals12[deg]
            val oct = (midi / 12) - 1
            "${names[midi % 12]}$oct"
        }
    }

    fun frequencyHz(degree: Int, rootMidi: Int = 50, octaveOffset: Int = 0): Double {
        val clamped = degree.coerceIn(0, 11)
        val midi = rootMidi + intervals12[clamped] + octaveOffset * 12
        return 440.0 * 2.0.pow((midi - 69) / 12.0)
    }

    fun next(): KerfScale = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromOrdinal(ord: Int): KerfScale = entries.getOrElse(ord) { MINOR_PENT }
    }
}

data class KerfGesturePoint(
    val u: Float,
    val v: Float,
    val tool: KerfSculptTool,
)

object KerfBlockSculptor {
    const val TABLE_SIZE = 128

    fun defaultBlock(): FloatArray = FloatArray(TABLE_SIZE) { i ->
        val phase = (i.toDouble() / TABLE_SIZE.toDouble()) * 2.0 * PI
        val base = sin(phase) * 0.76 +
            sin(2.0 * phase + 0.35) * 0.22 -
            sin(3.0 * phase) * 0.14
        base.coerceIn(-1.0, 1.0).toFloat()
    }

    fun apply(
        tool: KerfSculptTool,
        u: Float,
        v: Float,
        deltaX: Float = 0f,
        strength: Float = 0.38f,
        block: FloatArray,
    ) {
        if (block.size != TABLE_SIZE) return
        val center = u.coerceIn(0f, 1f).toDouble() * (TABLE_SIZE - 1).toDouble()
        val targetV = v.coerceIn(-1f, 1f).toDouble()
        val amt = strength.coerceIn(0.02f, 1.0f).toDouble()

        when (tool) {
            KerfSculptTool.CARVE -> {
                val radius = 10.0
                for (i in 0 until TABLE_SIZE) {
                    val d = abs(i.toDouble() - center)
                    if (d >= radius) continue
                    val w = 1.0 - d / radius
                    val sharp = w * w
                    val cur = block[i].toDouble()
                    val carved = cur + (targetV - cur) * sharp * (0.65 * amt + 0.25)
                    block[i] = carved.coerceIn(-1.0, 1.0).toFloat()
                }
            }
            KerfSculptTool.PULL -> {
                val sigma = 16.0
                for (i in 0 until TABLE_SIZE) {
                    val d = i.toDouble() - center
                    val w = exp(-(d * d) / (2.0 * sigma * sigma))
                    if (w <= 0.01) continue
                    val cur = block[i].toDouble()
                    val pulled = cur + (targetV - cur) * w * (0.48 * amt + 0.18)
                    block[i] = pulled.coerceIn(-1.0, 1.0).toFloat()
                }
            }
            KerfSculptTool.PINCH -> {
                val radius = 18.0
                val copy = block.copyOf()
                for (i in 0 until TABLE_SIZE) {
                    val d = i.toDouble() - center
                    if (abs(d) >= radius) continue
                    val w = 1.0 - abs(d) / radius
                    val srcPos = (center + d * (1.0 + 0.55 * w * amt)).coerceIn(0.0, (TABLE_SIZE - 1).toDouble())
                    val lo = floor(srcPos).toInt()
                    val hi = min(TABLE_SIZE - 1, lo + 1)
                    val frac = srcPos - lo.toDouble()
                    val sampled = copy[lo] * (1.0 - frac) + copy[hi] * frac
                    val folded = sin(sampled * (1.0 + 1.4 * w * amt) * PI * 0.5)
                    block[i] = folded.coerceIn(-1.0, 1.0).toFloat()
                }
            }
            KerfSculptTool.SMEAR -> {
                val radius = 16.0
                val copy = block.copyOf()
                for (i in 0 until TABLE_SIZE) {
                    val d = abs(i.toDouble() - center)
                    if (d >= radius) continue
                    val w = (1.0 - d / radius) * (0.55 * amt + 0.20)
                    val prev = copy[max(0, i - 2)]
                    val prev1 = copy[max(0, i - 1)]
                    val curr = copy[i]
                    val next1 = copy[min(TABLE_SIZE - 1, i + 1)]
                    val next = copy[min(TABLE_SIZE - 1, i + 2)]
                    val avg = (prev + prev1 * 2f + curr * 3f + next1 * 2f + next).toDouble() / 9.0
                    val blended = curr * (1.0 - w) + avg * w
                    block[i] = blended.coerceIn(-1.0, 1.0).toFloat()
                }
            }
            KerfSculptTool.TWIST -> {
                val radius = 20.0
                val copy = block.copyOf()
                val twistDir = when {
                    deltaX == 0f -> if (targetV >= 0.0) 1.0 else -1.0
                    deltaX > 0f -> 1.0
                    else -> -1.0
                }
                for (i in 0 until TABLE_SIZE) {
                    val d = i.toDouble() - center
                    if (abs(d) >= radius) continue
                    val w = cos((d / radius) * PI * 0.5)
                    val shift = sin(w * PI) * 6.5 * amt * twistDir
                    var wrapped = (i.toDouble() + shift) % TABLE_SIZE.toDouble()
                    if (wrapped < 0.0) wrapped += TABLE_SIZE.toDouble()
                    val lo = floor(wrapped).toInt() % TABLE_SIZE
                    val hi = (lo + 1) % TABLE_SIZE
                    val frac = wrapped - floor(wrapped)
                    val s = copy[lo] * (1.0 - frac) + copy[hi] * frac
                    val wavefolded = sin((s + targetV * 0.25 * w) * PI * 0.68)
                    block[i] = wavefolded.coerceIn(-1.0, 1.0).toFloat()
                }
            }
        }
    }
}

private class KerfResonatorBand {
    private var b0 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0
    private var z1L = 0.0
    private var z2L = 0.0
    private var z1R = 0.0
    private var z2R = 0.0

    fun configure(freqHz: Double, q: Double, sampleRate: Double) {
        val clampedF = freqHz.coerceIn(45.0, sampleRate * 0.42)
        val w0 = 2.0 * PI * clampedF / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * max(1.0, q))
        val a0 = 1.0 + alpha
        b0 = alpha / a0
        b2 = -alpha / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha) / a0
    }

    fun processL(x: Double): Double {
        val y = b0 * x + z1L
        z1L = -a1 * y + z2L
        z2L = b2 * x - a2 * y
        return y
    }

    fun processR(x: Double): Double {
        val y = b0 * x + z1R
        z1R = -a1 * y + z2R
        z2R = b2 * x - a2 * y
        return y
    }

    fun clear() {
        z1L = 0.0
        z2L = 0.0
        z1R = 0.0
        z2R = 0.0
    }
}

private class KerfAllpass(length: Int) {
    private val buffer = DoubleArray(max(8, length))
    private var idx = 0

    fun clear() {
        buffer.fill(0.0)
        idx = 0
    }

    fun process(x: Double, g: Double): Double {
        val delayed = buffer[idx]
        val v = x + delayed * g
        buffer[idx] = v
        idx++
        if (idx >= buffer.size) idx = 0
        return delayed - v * g
    }
}

private class KerfVoice {
    var active = false
    var phaseA = 0.0
    var phaseB = 0.0
    var freqHz = 146.83
    var env = 0.0
    var envStage = 0 // 0=idle, 1=attack, 2=decay
    var velocity = 1.0
    var exciterEnv = 0.0
    var morphBoost = 0.0
    var cutPhase = 0.0
    var cutActive = false
    var pan = 0.0
    var age = 0L

    fun trigger(
        freqHz: Double,
        velocity: Double,
        morphBoost: Double,
        cutActive: BoolFlag,
        pan: Double,
        age: Long,
    ) {
        this.active = true
        this.freqHz = freqHz
        this.velocity = velocity
        this.envStage = 1
        this.exciterEnv = 1.0
        this.morphBoost = morphBoost
        this.cutActive = cutActive
        this.cutPhase = 0.0
        this.pan = pan
        this.age = age
    }

    fun reset() {
        active = false
        env = 0.0
        envStage = 0
        exciterEnv = 0.0
    }
}

private typealias BoolFlag = Boolean

/**
 * Pure-Kotlin real-time 48 kHz lock-free Kerf synthesizer engine (1:1 port of iOS KerfDSP).
 * Zero heap allocations on the audio render thread.
 */
class KerfDsp(
    val sampleRate: Double = BrownBandCurve.SAMPLE_RATE,
) {
    companion object {
        const val BLOCK_SIZE = KerfBlockSculptor.TABLE_SIZE
        const val STEP_COUNT = 8
        const val VOICE_COUNT = 4
        const val RESONATOR_COUNT = 12

        // Default musical 8-byte binary sequence (rich rhythmic pattern on unlock)
        val defaultSequenceBytes = intArrayOf(
            0b0011_0000, // Step 0: D3 accent + gate
            0b0010_0010, // Step 1: G3 gate
            0b0110_0100, // Step 2: C4 morph + gate
            0b0000_0000, // Step 3: rest
            0b0011_0011, // Step 4: A3 accent + gate
            0b0010_1000, // Step 5: D4 oct + gate
            0b1010_0101, // Step 6: D4 cut + gate
            0b0110_0001, // Step 7: F3 morph + gate
        )
    }

    private val blockBits = AtomicIntegerArray(BLOCK_SIZE)
    private val seqBytes = AtomicIntegerArray(STEP_COUNT)
    private val waveFamilyRaw = AtomicInteger(KerfWaveFamily.BEND.ordinal)
    private val scaleRaw = AtomicInteger(KerfScale.MINOR_PENT.ordinal)
    private val strikeBits = AtomicInteger(0.48f.toRawBits())
    private val boreBits = AtomicInteger(0.58f.toRawBits())
    private val driftBits = AtomicInteger(0.42f.toRawBits())
    private val bpmBits = AtomicInteger(112.0f.toRawBits())
    private val seqRunning = AtomicBoolean(true)
    private val currentStepAtom = AtomicInteger(0)

    private val noteTriggerDegree = AtomicInteger(-1)
    private val noteTriggerSeq = AtomicLong(0L)
    private var lastConsumedTriggerSeq = 0L

    private val voices = Array(VOICE_COUNT) { KerfVoice() }
    private val resonators = Array(RESONATOR_COUNT) { KerfResonatorBand() }
    private var lastResonatorScale = -1
    private var lastResonatorBore = -1.0

    private val dispL: Array<KerfAllpass>
    private val dispR: Array<KerfAllpass>
    private val plateL: Array<KerfAllpass>
    private val plateR: Array<KerfAllpass>
    private val delayL: DoubleArray
    private val delayR: DoubleArray
    private var delayIdxL = 0
    private var delayIdxR = 0

    private var tubeFbL = 0.0
    private var tubeFbR = 0.0
    private var lpToneL = 0.0
    private var lpToneR = 0.0
    private var dcX1L = 0.0
    private var dcY1L = 0.0
    private var dcX1R = 0.0
    private var dcY1R = 0.0

    private var smoothStrike = 0.48
    private var smoothBore = 0.58
    private var smoothDrift = 0.42
    private var lfoPhase = 0.0
    private var seqSampleAccum = 0.0
    private var seqStepIndex = 0
    private var voiceAgeCounter = 1L
    private var noiseSeed = -0x61c8864680b583ebL // 0x9E3779B97F4A7C15UL
    private val localBlock = DoubleArray(BLOCK_SIZE)
    private var blockRefreshCounter = 0

    // Reusable output stereo sample box (zero alloc)
    @JvmField var lastLeft = 0.0
    @JvmField var lastRight = 0.0

    init {
        val initBlock = KerfBlockSculptor.defaultBlock()
        for (i in 0 until BLOCK_SIZE) {
            blockBits.set(i, initBlock[i].toRawBits())
            localBlock[i] = initBlock[i].toDouble()
        }
        for (i in 0 until STEP_COUNT) {
            seqBytes.set(i, defaultSequenceBytes[i])
        }

        val scaleSR = sampleRate / 48_000.0
        dispL = arrayOf(43, 79, 131, 197).map { KerfAllpass((it * scaleSR).toInt()) }.toTypedArray()
        dispR = arrayOf(47, 83, 137, 211).map { KerfAllpass((it * scaleSR).toInt()) }.toTypedArray()
        plateL = arrayOf(541, 787, 1129, 1559).map { KerfAllpass((it * scaleSR).toInt()) }.toTypedArray()
        plateR = arrayOf(577, 823, 1181, 1613).map { KerfAllpass((it * scaleSR).toInt()) }.toTypedArray()

        delayL = DoubleArray(max(64, (0.187 * sampleRate).toInt()))
        delayR = DoubleArray(max(64, (0.251 * sampleRate).toInt()))

        updateResonatorsIfNeeded(KerfScale.MINOR_PENT, 0.58)
    }

    fun setBlock(samples: FloatArray) {
        val count = min(samples.size, BLOCK_SIZE)
        for (i in 0 until count) {
            blockBits.set(i, samples[i].toRawBits())
        }
    }

    fun setSequenceBytes(bytes: IntArray) {
        val count = min(bytes.size, STEP_COUNT)
        for (i in 0 until count) {
            seqBytes.set(i, bytes[i] and 0xFF)
        }
    }

    fun setWaveFamily(family: KerfWaveFamily) = waveFamilyRaw.set(family.ordinal)
    fun setScale(scale: KerfScale) = scaleRaw.set(scale.ordinal)
    fun setStrike(value: Float) = strikeBits.set(value.coerceIn(0f, 1f).toRawBits())
    fun setBore(value: Float) = boreBits.set(value.coerceIn(0f, 1f).toRawBits())
    fun setDrift(value: Float) = driftBits.set(value.coerceIn(0f, 1f).toRawBits())
    fun setBpm(bpm: Float) = bpmBits.set(bpm.coerceIn(56f, 184f).toRawBits())
    fun setSequencerRunning(running: Boolean) = seqRunning.set(running)

    fun triggerPadNote(degree: Int) {
        noteTriggerDegree.set(degree.coerceIn(0, 11))
        noteTriggerSeq.incrementAndGet()
    }

    val currentPlayingStep: Int
        get() = currentStepAtom.get()

    fun resetAudioState() {
        for (v in voices) v.reset()
        for (r in resonators) r.clear()
        for (ap in dispL) ap.clear()
        for (ap in dispR) ap.clear()
        for (ap in plateL) ap.clear()
        for (ap in plateR) ap.clear()
        delayL.fill(0.0)
        delayR.fill(0.0)
        tubeFbL = 0.0
        tubeFbR = 0.0
        lpToneL = 0.0
        lpToneR = 0.0
        dcX1L = 0.0
        dcY1L = 0.0
        dcX1R = 0.0
        dcY1R = 0.0
        seqSampleAccum = 0.0
        seqStepIndex = 0
        currentStepAtom.set(0)
    }

    private fun nextNoise(): Double {
        var s = noiseSeed
        s = s xor (s ushr 12)
        s = s xor (s shl 25)
        s = s xor (s ushr 27)
        noiseSeed = s
        val bits = (s * 0x2545F4914F6CDD1DL) ushr 40
        return (bits.toDouble() * (2.0 / 16_777_216.0)) - 1.0
    }

    private fun sampleBlock(phase: Double): Double {
        val p = phase - floor(phase)
        val scaled = p * BLOCK_SIZE.toDouble()
        val i0 = scaled.toInt() and (BLOCK_SIZE - 1)
        val i1 = (i0 + 1) and (BLOCK_SIZE - 1)
        val frac = scaled - floor(scaled)
        return localBlock[i0] * (1.0 - frac) + localBlock[i1] * frac
    }

    private fun evalWave(phase: Double, family: KerfWaveFamily, bite: Double, morph: Double): Double {
        val p = phase - floor(phase)
        val blockVal = sampleBlock(p)

        return when (family) {
            KerfWaveFamily.MASK -> {
                val seg = (p * 8.0).toInt() and 7
                val segFrac = (p * 8.0) - floor(p * 8.0)
                val gateSample = localBlock[(seg * 16 + 8) and (BLOCK_SIZE - 1)]
                val threshold = 0.08 + bite * 0.28
                if (abs(gateSample) < threshold) {
                    blockVal * 0.12
                } else {
                    val effectivePhase = when {
                        gateSample < 0.0 -> 1.0 - p
                        morph > 0.35 && (seg and 1) == 1 -> segFrac
                        else -> p
                    }
                    sin(effectivePhase * 2.0 * PI) * 0.62 + blockVal * 0.38
                }
            }
            KerfWaveFamily.BEND -> {
                val warpAmount = 0.22 + bite * 0.42 + morph * 0.18
                val warped = p + blockVal * warpAmount
                sin(warped * 2.0 * PI) * 0.70 + blockVal * 0.30
            }
            KerfWaveFamily.EIGHT_BIT -> {
                val ramp = (p * 255.0).toInt() and 0xFF
                val curveVal = sampleBlock(ramp.toDouble() / 256.0)
                val q = ((curveVal * 0.5 + 0.5) * 255.0).coerceIn(0.0, 255.0).toInt()
                val invertMask = (bite * 96.0 + morph * 64.0).toInt() and 0x5A
                val bitClear = if (bite > 0.65) 0xFE else 0xFF
                val mangled = (q xor invertMask) and bitClear
                val out = (mangled.toDouble() / 127.5) - 1.0
                out * 0.72 + curveVal * 0.28
            }
        }
    }

    private fun updateResonatorsIfNeeded(scale: KerfScale, bore: Double) {
        if (scale.ordinal == lastResonatorScale && abs(bore - lastResonatorBore) < 0.025) return
        lastResonatorScale = scale.ordinal
        lastResonatorBore = bore
        val q = 8.0 + bore * 34.0
        for (i in 0 until RESONATOR_COUNT) {
            val hz = scale.frequencyHz(degree = i, rootMidi = 45, octaveOffset = 0)
            resonators[i].configure(freqHz = hz, q = q, sampleRate = sampleRate)
        }
    }

    private fun allocateVoice(): Int {
        var oldestIdx = 0
        var oldestAge = Long.MAX_VALUE
        for (i in 0 until VOICE_COUNT) {
            val v = voices[i]
            if (!v.active || v.env < 0.002) return i
            if (v.age < oldestAge) {
                oldestAge = v.age
                oldestIdx = i
            }
        }
        return oldestIdx
    }

    private fun triggerNote(
        scale: KerfScale,
        degree: Int,
        octaveOffset: Int,
        velocity: Double,
        morphBoost: Double,
        cutActive: Boolean,
    ) {
        val idx = allocateVoice()
        voiceAgeCounter++
        val freq = scale.frequencyHz(degree = degree, rootMidi = 50, octaveOffset = octaveOffset)
        val panSpread = (idx.toDouble() - 1.5) * 0.28
        voices[idx].trigger(
            freqHz = freq,
            velocity = velocity,
            morphBoost = morphBoost,
            cutActive = cutActive,
            pan = panSpread,
            age = voiceAgeCounter,
        )
    }

    /**
     * Renders one stereo frame into [lastLeft] and [lastRight] (zero heap allocations).
     */
    fun renderFrame() {
        blockRefreshCounter++
        if (blockRefreshCounter >= 64) {
            blockRefreshCounter = 0
            for (i in 0 until BLOCK_SIZE) {
                localBlock[i] = Float.fromBits(blockBits.get(i)).toDouble()
            }
            updateResonatorsIfNeeded(KerfScale.fromOrdinal(scaleRaw.get()), smoothBore)
        }

        val targetStrike = Float.fromBits(strikeBits.get()).toDouble()
        val targetBore = Float.fromBits(boreBits.get()).toDouble()
        val targetDrift = Float.fromBits(driftBits.get()).toDouble()
        smoothStrike += (targetStrike - smoothStrike) * 0.0015
        smoothBore += (targetBore - smoothBore) * 0.0015
        smoothDrift += (targetDrift - smoothDrift) * 0.0015

        val scale = KerfScale.fromOrdinal(scaleRaw.get())
        val family = KerfWaveFamily.fromOrdinal(waveFamilyRaw.get())

        val trigSeq = noteTriggerSeq.get()
        if (trigSeq != lastConsumedTriggerSeq) {
            lastConsumedTriggerSeq = trigSeq
            val deg = noteTriggerDegree.get()
            if (deg >= 0) {
                triggerNote(
                    scale = scale,
                    degree = deg,
                    octaveOffset = 0,
                    velocity = 0.95,
                    morphBoost = 0.25,
                    cutActive = false,
                )
            }
        }

        if (seqRunning.get()) {
            val bpm = Float.fromBits(bpmBits.get()).toDouble()
            val samplesPerStep = (sampleRate * 60.0) / (max(40.0, bpm) * 2.0)
            if (seqSampleAccum <= 0.0) {
                val byte = seqBytes.get(seqStepIndex) and 0xFF
                currentStepAtom.set(seqStepIndex)
                if (byte != 0) {
                    val deg = byte and 0b0000_0111
                    val oct = if ((byte and 0b0000_1000) != 0) 1 else 0
                    val accent = (byte and 0b0001_0000) != 0
                    val gate = (byte and 0b0010_0000) != 0
                    val morph = (byte and 0b0100_0000) != 0
                    val cut = (byte and 0b1000_0000) != 0
                    val vel = if (accent) 1.0 else if (gate) 0.76 else 0.45
                    triggerNote(
                        scale = scale,
                        degree = deg,
                        octaveOffset = oct,
                        velocity = vel,
                        morphBoost = if (morph) 0.65 else 0.0,
                        cutActive = cut,
                    )
                }
                seqStepIndex = (seqStepIndex + 1) % STEP_COUNT
                seqSampleAccum += samplesPerStep
            }
            seqSampleAccum -= 1.0
        }

        lfoPhase += (0.18 + smoothDrift * 0.55) / sampleRate
        if (lfoPhase >= 1.0) lfoPhase -= 1.0
        val driftDetune = 1.0 + (0.002 + smoothDrift * 0.011) * sin(lfoPhase * 2.0 * PI)

        val attackRate = 1.0 / ((0.065 - smoothStrike * 0.062) * sampleRate)
        val decayTau = (1.65 - smoothStrike * 1.32) * sampleRate
        val decayCoeff = exp(-1.0 / max(200.0, decayTau))
        val exciterDecay = exp(-1.0 / (0.006 * sampleRate))

        var dryL = 0.0
        var dryR = 0.0

        for (i in 0 until VOICE_COUNT) {
            val v = voices[i]
            if (!v.active) continue

            if (v.envStage == 1) {
                v.env += attackRate
                if (v.env >= 1.0) {
                    v.env = 1.0
                    v.envStage = 2
                }
            } else {
                v.env *= decayCoeff
                if (v.env < 0.0005) {
                    v.active = false
                    v.env = 0.0
                    continue
                }
            }

            val ex = v.exciterEnv * nextNoise() * (0.18 + smoothStrike * 0.42)
            v.exciterEnv *= exciterDecay

            val fA = v.freqHz * driftDetune
            val fB = v.freqHz * (0.5015 + smoothDrift * 0.004)
            v.phaseA += fA / sampleRate
            if (v.phaseA >= 1.0) v.phaseA -= 1.0
            v.phaseB += fB / sampleRate
            if (v.phaseB >= 1.0) v.phaseB -= 1.0

            val wA = evalWave(v.phaseA, family, smoothStrike, v.morphBoost)
            val wB = evalWave(v.phaseB, family, smoothStrike * 0.7, 0.2)
            var sig = (wA * 0.68 + wB * 0.32 + ex) * v.env * v.velocity

            if (v.cutActive) {
                v.cutPhase += 14.0 / sampleRate
                if (v.cutPhase >= 1.0) v.cutPhase -= 1.0
                if (v.cutPhase > 0.62) sig *= 0.12
            }

            dryL += sig * (0.5 - v.pan * 0.45)
            dryR += sig * (0.5 + v.pan * 0.45)
        }

        val toneCut = 0.14 + smoothStrike * 0.48
        lpToneL += (dryL - lpToneL) * toneCut
        lpToneR += (dryR - lpToneR) * toneCut
        val shapedL = dryL * 0.45 + lpToneL * 0.55
        val shapedR = dryR * 0.45 + lpToneR * 0.55

        var resL = 0.0
        var resR = 0.0
        if (smoothBore > 0.01) {
            val fbAmt = smoothBore * 0.36
            val resInL = shapedL + BrownBandCurve.softLimit(tubeFbR * fbAmt)
            val resInR = shapedR + BrownBandCurve.softLimit(tubeFbL * fbAmt)
            for (b in 0 until RESONATOR_COUNT) {
                resL += resonators[b].processL(resInL)
                resR += resonators[b].processR(resInR)
            }
            resL *= 0.32
            resR *= 0.32
            tubeFbL = resL
            tubeFbR = resR
        } else {
            tubeFbL = 0.0
            tubeFbR = 0.0
        }

        val boreMix = smoothBore * 0.72
        var mixL = shapedL * (1.0 - boreMix * 0.42) + resL * boreMix
        var mixR = shapedR * (1.0 - boreMix * 0.42) + resR * boreMix

        if (smoothDrift > 0.01) {
            var dL = mixL
            var dR = mixR
            val dispG = 0.35 + smoothDrift * 0.35
            for (i in dispL.indices) {
                dL = dispL[i].process(dL, dispG)
                dR = dispR[i].process(dR, dispG)
            }

            val tapL = delayL[delayIdxL]
            val tapR = delayR[delayIdxR]
            val delayFb = 0.20 + smoothDrift * 0.34
            delayL[delayIdxL] = dL + tapR * delayFb
            delayR[delayIdxR] = dR + tapL * delayFb
            delayIdxL++; if (delayIdxL >= delayL.size) delayIdxL = 0
            delayIdxR++; if (delayIdxR >= delayR.size) delayIdxR = 0

            var revL = (mixL + tapL * 0.55) * 0.5
            var revR = (mixR + tapR * 0.55) * 0.5
            val plateG = 0.46 + smoothDrift * 0.18
            for (i in plateL.indices) {
                revL = plateL[i].process(revL, plateG)
                revR = plateR[i].process(revR, plateG)
            }

            val wet = smoothDrift * 0.56
            mixL = mixL * (1.0 - wet * 0.25) + (tapL * 0.36 + revL * 0.64) * wet
            mixR = mixR * (1.0 - wet * 0.25) + (tapR * 0.36 + revR * 0.64) * wet
        }

        val outL = mixL - dcX1L + 0.9985 * dcY1L
        dcX1L = mixL
        dcY1L = outL
        val outR = mixR - dcX1R + 0.9985 * dcY1R
        dcX1R = mixR
        dcY1R = outR

        lastLeft = outL * 0.92
        lastRight = outR * 0.92
    }
}
