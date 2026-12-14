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
import kotlin.math.sqrt
import kotlin.math.tanh

enum class KerfArpMode(val shortLabel: String, val displayName: String, val lcdCode: String) {
    OFF("ARP", "Off", "OFF"),
    UP("UP", "Up", "UP"),
    DOWN("DN", "Down", "dn"),
    UP_DOWN("U-D", "Up-Down", "U-d"),
    RANDOM("RND", "Random", "rnd");

    fun next(): KerfArpMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromOrdinal(ord: Int): KerfArpMode = entries.getOrElse(ord) { OFF }
    }
}

enum class KerfMidiClockMode(val label: String, val summary: String) {
    OFF("OFF", "Internal clock only"),
    SEND("SEND", "Sending 24 PPQN clock + Start/Stop"),
    SYNC("SYNC", "Syncing to external MIDI clock");

    companion object {
        fun fromOrdinal(ord: Int): KerfMidiClockMode = entries.getOrElse(ord) { SEND }
    }
}

enum class KerfWaveFamily(val label: String, val lcdCode: String) {
    MASK("Mask", "nAS"),
    BEND("Bend", "bEnd"),
    EIGHT_BIT("8-bit", "8bIt"),
    HAIR("Hair", "HAir");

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

    val pitchClasses: Set<Int> by lazy {
        intervals12.map { ((2 + it) % 12 + 12) % 12 }.toSet()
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
    var midiNote = -1
    var heldByMidi = false
    var phaseA = 0.0
    var phaseB = 0.0
    var phaseC = 0.0
    var phaseD = 0.0
    var phaseE = 0.0
    var phaseF = 0.0
    var freqHz = 146.83
    var env = 0.0
    var envStage = 0 // 0=idle, 1=attack, 2=decay
    var velocity = 1.0
    var exciterEnv = 0.0
    var pitchEnv = 0.0
    var auxA = 0.0
    var auxB = 0.0
    var svfLp = 0.0
    var svfBp = 0.0
    var svfLp2 = 0.0
    var svfBp2 = 0.0
    var sampleHold = 0.0
    var sampleHoldPhase = 0.0
    var morphBoost = 0.0
    var cutPhase = 0.0
    var cutActive = false
    var lfsr = 0x5A3D
    var pan = 0.0
    var age = 0L

    fun trigger(
        midiNote: Int,
        freqHz: Double,
        velocity: Double,
        morphBoost: Double,
        cutActive: BoolFlag,
        heldByMidi: Boolean,
        pan: Double,
        age: Long,
    ) {
        this.active = true
        this.midiNote = midiNote
        this.heldByMidi = heldByMidi
        this.freqHz = freqHz
        this.velocity = velocity
        this.envStage = 1
        this.exciterEnv = 1.0
        this.pitchEnv = 1.0
        this.auxA = 0.0
        this.auxB = 0.0
        this.svfLp = 0.0
        this.svfBp = 0.0
        this.svfLp2 = 0.0
        this.svfBp2 = 0.0
        this.sampleHoldPhase = 0.0
        this.lfsr = 0x5A3D
        this.phaseA = 0.0
        this.phaseB = 0.0
        this.phaseC = 0.0
        this.phaseD = 0.0
        this.phaseE = 0.0
        this.phaseF = 0.0
        this.morphBoost = morphBoost
        this.cutActive = cutActive
        this.cutPhase = 0.0
        this.pan = pan
        this.age = age
    }

    fun reset() {
        active = false
        midiNote = -1
        heldByMidi = false
        env = 0.0
        envStage = 0
        exciterEnv = 0.0
        pitchEnv = 0.0
        auxA = 0.0
        auxB = 0.0
        svfLp = 0.0
        svfBp = 0.0
        svfLp2 = 0.0
        svfBp2 = 0.0
        sampleHold = 0.0
        sampleHoldPhase = 0.0
        lfsr = 0x5A3D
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
        const val VOICE_COUNT = 8
        const val RESONATOR_COUNT = 12
        private const val MIDI_QUEUE_CAPACITY = 64
        private const val MIDI_QUEUE_MASK = MIDI_QUEUE_CAPACITY - 1
        private const val MIDI_OUT_QUEUE_CAPACITY = 256
        private const val MIDI_OUT_QUEUE_MASK = MIDI_OUT_QUEUE_CAPACITY - 1
        private const val EXT_CLOCK_QUEUE_CAPACITY = 64
        private const val EXT_CLOCK_QUEUE_MASK = EXT_CLOCK_QUEUE_CAPACITY - 1
        private const val MAX_OUT_GATES = 16
        const val MAX_SEQUENCE_STEPS = 64

        const val MIDI_OUT_KIND_NOTE_ON = 1
        const val MIDI_OUT_KIND_NOTE_OFF = 2
        const val MIDI_OUT_KIND_CLOCK = 3
        const val MIDI_OUT_KIND_START = 4
        const val MIDI_OUT_KIND_STOP = 5

        const val EXT_CLOCK_CMD_TICK = 1
        const val EXT_CLOCK_CMD_START = 2
        const val EXT_CLOCK_CMD_CONTINUE = 3
        const val EXT_CLOCK_CMD_STOP = 4

        private val cachedPatternSteps: Array<Array<KerfMelodyStep>> =
            KerfPatternPreset.entries.map { it.melodySteps.toTypedArray() }.toTypedArray()
        private val cachedPatternDivisions: DoubleArray =
            KerfPatternPreset.entries.map { it.stepsPerBeat }.toDoubleArray()
        private val cachedPatternScalePools: Array<IntArray> = KerfPatternPreset.entries.map { preset ->
            val pcs = preset.pitchClasses
            val notes = (50..79).filter { pcs.contains(it % 12) }
            if (notes.size >= 4) notes.toIntArray() else intArrayOf(50, 53, 55, 57, 60, 62, 65, 67, 69, 72, 74)
        }.toTypedArray()
        private val cachedPatternBassPools: Array<IntArray> = KerfPatternPreset.entries.map { preset ->
            val pcs = preset.pitchClasses
            val notes = (36..52).filter { pcs.contains(it % 12) }
            if (notes.size >= 2) notes.toIntArray() else intArrayOf(38, 41, 43, 45, 48, 50)
        }.toTypedArray()
    }

    val fxChain = KerfFXChain(sampleRate = sampleRate)

    private val blockBits = AtomicIntegerArray(BLOCK_SIZE)
    private val waveFamilyRaw = AtomicInteger(KerfWaveFamily.BEND.ordinal)
    private val plaitsEngineRaw = AtomicInteger(KerfPlaitsEngine.VIRTUAL_ANALOG.ordinal)
    private val eightBitEngineRaw = AtomicInteger(KerfEightBitEngine.NES_PULSE.ordinal)
    private val scaleRaw = AtomicInteger(KerfScale.MINOR_PENT.ordinal)
    private val patternRaw = AtomicInteger(KerfPatternPreset.BACH_C_MINOR_FUGUE.ordinal)
    private val strikeBits = AtomicInteger(0.48f.toRawBits())
    private val boreBits = AtomicInteger(0.58f.toRawBits())
    private val driftBits = AtomicInteger(0.42f.toRawBits())
    private val decayBits = AtomicInteger(0.52f.toRawBits())
    private val bpmBits = AtomicInteger(94.0f.toRawBits())
    private val pitchBendBits = AtomicInteger(0.0f.toRawBits())
    private val seqRunning = AtomicBoolean(true)
    private val currentStepAtom = AtomicInteger(0)
    private val swingAtom = AtomicInteger(0) // 0..128
    private val turingAmountAtom = AtomicInteger(0) // 0 (locked) .. 128 (pure randomness)
    private val turingReseedAtom = AtomicLong(0L)
    private val turingMutatedAtom = AtomicBoolean(false)
    private val turingSnapNotes = AtomicIntegerArray(MAX_SEQUENCE_STEPS)
    private val turingSnapBass = AtomicIntegerArray(MAX_SEQUENCE_STEPS)

    // Lock-free Arpeggiator + MIDI Out + Clock Sync controls
    private val arpModeRaw = AtomicInteger(KerfArpMode.OFF.ordinal)
    private val arpLatchAtom = AtomicBoolean(true)
    private val arpNotesLowAtom = AtomicLong(0L)
    private val arpNotesHighAtom = AtomicLong(0L)
    private val arpPlayingNoteAtom = AtomicInteger(-1)
    private val midiOutNotesEnabledAtom = AtomicBoolean(true)
    private val midiClockModeRaw = AtomicInteger(KerfMidiClockMode.SEND.ordinal)
    private val extClockLockedAtom = AtomicBoolean(false)
    private val extClockBpmBits = AtomicInteger(120.0f.toRawBits())
    private val midiOutFlushGenAtom = AtomicLong(0L)

    // Lock-free 64-slot incoming MIDI / keyboard / Arp ring queue
    private val midiQueue = AtomicIntegerArray(MIDI_QUEUE_CAPACITY)
    private val midiWriteHead = AtomicLong(0L)
    private var midiReadHead = 0L

    // Lock-free 256-slot SPSC outbound MIDI ring queue (audio thread -> MIDI Out sender)
    private val midiOutQueue = AtomicIntegerArray(MIDI_OUT_QUEUE_CAPACITY)
    private val midiOutWriteHead = AtomicLong(0L)
    private val midiOutReadHead = AtomicLong(0L)

    // Lock-free 64-slot incoming external MIDI clock ring queue
    private val extClockQueue = AtomicIntegerArray(EXT_CLOCK_QUEUE_CAPACITY)
    private val extClockWriteHead = AtomicLong(0L)
    private var extClockReadHead = 0L

    private var lastPatternRaw = -1
    private var lastTuringReseed = 0L
    private var turingShiftReg = 0xACE1
    private val turingNotes = IntArray(MAX_SEQUENCE_STEPS) { -1 }
    private val turingBass = IntArray(MAX_SEQUENCE_STEPS) { -1 }

    // Audio-thread-only Arpeggiator, MIDI Out gates & Clock Sync state
    private var arpNotesLow = 0L
    private var arpNotesHigh = 0L
    private var extHeldLow = 0L
    private var extHeldHigh = 0L
    private val arpSortedBuf = IntArray(128)
    private var arpStepIndex = 0
    private var arpSampleAccum = 0.0
    private var arpLastRandomIdx = -1
    private var lastArpModeRaw = 0

    private val outGateMidi = IntArray(MAX_OUT_GATES) { -1 }
    private val outGateSamples = IntArray(MAX_OUT_GATES)
    private var lastMidiOutFlushGen = 0L
    private var clockOutAccum = 0.0
    private var clockOutWasRunning = false

    private var extClockWatchdog = 0
    private var extSeqTickAccum = 0.0
    private var extArpTickAccum = 0.0
    private var extSeqPendingDelay = -1
    private var extArpPendingDelay = -1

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
    private var smoothDecay = 0.52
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
        for (i in 0 until MAX_SEQUENCE_STEPS) {
            turingSnapNotes.set(i, -1)
            turingSnapBass.set(i, -1)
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

    fun setWaveFamily(family: KerfWaveFamily) = waveFamilyRaw.set(family.ordinal)
    fun setPlaitsEngine(engine: KerfPlaitsEngine) = plaitsEngineRaw.set(engine.ordinal)
    fun setEightBitEngine(engine: KerfEightBitEngine) = eightBitEngineRaw.set(engine.ordinal)
    fun setScale(scale: KerfScale) = scaleRaw.set(scale.ordinal)
    fun setPattern(pattern: KerfPatternPreset) = patternRaw.set(pattern.ordinal)
    fun setStrike(value: Float) = strikeBits.set(value.coerceIn(0f, 1f).toRawBits())
    fun setBore(value: Float) = boreBits.set(value.coerceIn(0f, 1f).toRawBits())
    fun setDrift(value: Float) = driftBits.set(value.coerceIn(0f, 1f).toRawBits())
    fun setDecay(value: Float) = decayBits.set(value.coerceIn(0f, 1f).toRawBits())
    fun setBpm(bpm: Float) = bpmBits.set(bpm.coerceIn(56f, 184f).toRawBits())
    fun setPitchBend(semitones: Float) = pitchBendBits.set(semitones.coerceIn(-2f, 2f).toRawBits())
    fun setSequencerRunning(running: Boolean) = seqRunning.set(running)
    fun setSwing(value: Int) = swingAtom.set(value.coerceIn(0, 128))
    fun setTuringAmount(value: Int) = turingAmountAtom.set(value.coerceIn(0, 128))
    fun setArpMode(mode: KerfArpMode) = arpModeRaw.set(mode.ordinal)
    fun setArpLatch(latch: Boolean) = arpLatchAtom.set(latch)
    fun setMidiOutNotesEnabled(enabled: Boolean) {
        midiOutNotesEnabledAtom.set(enabled)
        if (!enabled) requestMidiOutFlush()
    }

    fun setMidiClockMode(mode: KerfMidiClockMode) {
        midiClockModeRaw.set(mode.ordinal)
        if (mode != KerfMidiClockMode.SYNC) extClockLockedAtom.set(false)
    }

    fun requestMidiOutFlush() {
        midiOutFlushGenAtom.incrementAndGet()
    }

    val isExternalClockLocked: Boolean
        get() = extClockLockedAtom.get()

    val externalClockBpm: Float
        get() = Float.fromBits(extClockBpmBits.get())

    val currentArpPlayingNote: Int
        get() = arpPlayingNoteAtom.get()

    fun snapshotArpLatchedNotes(): Set<Int> {
        val lo = arpNotesLowAtom.get()
        val hi = arpNotesHighAtom.get()
        if (lo == 0L && hi == 0L) return emptySet()
        val out = mutableSetOf<Int>()
        var mLo = lo
        while (mLo != 0L) {
            val bit = java.lang.Long.numberOfTrailingZeros(mLo)
            out.add(bit)
            mLo = mLo and (mLo - 1L)
        }
        var mHi = hi
        while (mHi != 0L) {
            val bit = java.lang.Long.numberOfTrailingZeros(mHi)
            out.add(64 + bit)
            mHi = mHi and (mHi - 1L)
        }
        return out
    }

    fun resetTuringToPattern() {
        turingReseedAtom.incrementAndGet()
    }

    val isTuringSequenceMutated: Boolean
        get() = turingMutatedAtom.get()

    fun snapshotTuringSteps(count: Int): List<Pair<Int?, Int?>> {
        val n = count.coerceIn(0, MAX_SEQUENCE_STEPS)
        return List(n) { i ->
            val noteVal = turingSnapNotes.get(i)
            val bassVal = turingSnapBass.get(i)
            (if (noteVal >= 0) noteVal else null) to (if (bassVal >= 0) bassVal else null)
        }
    }

    fun triggerPadNote(degree: Int) {
        val scale = KerfScale.fromOrdinal(scaleRaw.get())
        val midi = 50 + scale.intervals12[degree.coerceIn(0, 11)]
        enqueueMidiNoteOn(midi = midi, velocity = 0.92f, sustain = false, fromExternalMidi = false)
    }

    fun enqueueMidiNoteOn(
        midi: Int,
        velocity: Float = 0.90f,
        sustain: Boolean = false,
        fromExternalMidi: Boolean = false,
    ) {
        val m = midi.coerceIn(12, 115)
        val v = (velocity * 127f).toInt().coerceIn(1, 127)
        val sustainBit = if (sustain) (1 shl 17) else 0
        val extBit = if (fromExternalMidi) (1 shl 18) else 0
        val packed = (1 shl 16) or sustainBit or extBit or (m shl 8) or v
        val idx = midiWriteHead.getAndIncrement()
        midiQueue.set((idx and MIDI_QUEUE_MASK.toLong()).toInt(), packed)
    }

    fun enqueueMidiNoteOff(midi: Int, fromExternalMidi: Boolean = false) {
        val m = midi.coerceIn(12, 115)
        val extBit = if (fromExternalMidi) (1 shl 18) else 0
        val packed = extBit or (m shl 8)
        val idx = midiWriteHead.getAndIncrement()
        midiQueue.set((idx and MIDI_QUEUE_MASK.toLong()).toInt(), packed)
    }

    fun enqueueArpToggleNote(midi: Int) {
        val m = midi.coerceIn(12, 115)
        val packed = (1 shl 19) or (m shl 8)
        val idx = midiWriteHead.getAndIncrement()
        midiQueue.set((idx and MIDI_QUEUE_MASK.toLong()).toInt(), packed)
    }

    fun enqueueArpClear() {
        val packed = 1 shl 20
        val idx = midiWriteHead.getAndIncrement()
        midiQueue.set((idx and MIDI_QUEUE_MASK.toLong()).toInt(), packed)
    }

    fun enqueueExternalClock(command: Int, measuredBpm: Float? = null) {
        if (measuredBpm != null) {
            extClockBpmBits.set(measuredBpm.coerceIn(56f, 184f).toRawBits())
        }
        val idx = extClockWriteHead.getAndIncrement()
        extClockQueue.set((idx and EXT_CLOCK_QUEUE_MASK.toLong()).toInt(), command)
    }

    fun drainMidiOutEvents(buffer: IntArray): Int {
        val writeH = midiOutWriteHead.get()
        var readH = midiOutReadHead.get()
        if (readH >= writeH) return 0
        if (writeH - readH > MIDI_OUT_QUEUE_CAPACITY.toLong()) {
            readH = writeH - MIDI_OUT_QUEUE_CAPACITY.toLong()
        }
        var count = 0
        val maxCount = buffer.size
        while (readH < writeH && count < maxCount) {
            buffer[count] = midiOutQueue.get((readH and MIDI_OUT_QUEUE_MASK.toLong()).toInt())
            readH++
            count++
        }
        midiOutReadHead.set(readH)
        return count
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
        fxChain.clearAudioState()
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
        arpSampleAccum = 0.0
        arpStepIndex = 0
        arpNotesLow = 0L
        arpNotesHigh = 0L
        extHeldLow = 0L
        extHeldHigh = 0L
        arpNotesLowAtom.set(0L)
        arpNotesHighAtom.set(0L)
        arpPlayingNoteAtom.set(-1)
        outGateMidi.fill(-1)
        outGateSamples.fill(0)
        clockOutAccum = 0.0
        clockOutWasRunning = false
        extClockWatchdog = 0
        extSeqTickAccum = 0.0
        extArpTickAccum = 0.0
        extSeqPendingDelay = -1
        extArpPendingDelay = -1
        extClockLockedAtom.set(false)
        currentStepAtom.set(0)
        midiReadHead = midiWriteHead.get()
        extClockReadHead = extClockWriteHead.get()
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
            KerfWaveFamily.HAIR -> 0.0
        }
    }

    private val chipRingRatios = doubleArrayOf(0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 4.0)
    private val chipArpSecond = doubleArrayOf(3.0, 4.0, 5.0, 3.0, 4.0, 7.0)
    private val chipArpThird = doubleArrayOf(7.0, 7.0, 7.0, 10.0, 11.0, 12.0)

    private fun evalEightBitVoice(
        v: KerfVoice,
        engine: KerfEightBitEngine,
        freq: Double,
        p1: Double,
        p2: Double,
        p3: Double,
    ): Double {
        val twoPi = 2.0 * PI
        val sr = sampleRate
        val invSR = 1.0 / sr
        val f = freq.coerceIn(24.0, sr * 0.42)
        val dt = f * invSR

        fun wrapPhase(p: Double): Double = if (p >= 1.0) p - floor(p) else p

        fun applySVFHighPass(x: Double, cutoffHz: Double, reso: Double): Double {
            val fc = cutoffHz.coerceIn(28.0, sr * 0.24)
            val coeff = min(0.76, 2.0 * sin(PI * fc * invSR))
            val damp = max(0.24, 1.45 - reso.coerceIn(0.0, 0.96) * 1.18)
            val hp = x - v.svfLp - damp * v.svfBp
            v.svfBp += coeff * hp
            v.svfLp += coeff * v.svfBp
            if (!v.svfBp.isFinite() || abs(v.svfBp) > 8.0 || !v.svfLp.isFinite()) {
                v.svfBp = 0.0
                v.svfLp = 0.0
                return x * 0.6
            }
            return tanh(hp * 0.92)
        }

        return when (engine) {
            KerfEightBitEngine.NES_PULSE -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                val pw = 0.08 + p1 * 0.44
                var sig = if (v.phaseA < pw) 0.78 else -0.78
                if (p2 > 0.05) {
                    val lv = max(2.0, 14.0 - p2 * 11.0)
                    sig = floor((sig + sin(v.phaseA * twoPi) * 0.18 * p2) * lv + 0.5) / lv
                }
                applySVFHighPass(sig, cutoffHz = 32.0 * 125.0.pow(p3), reso = 0.16)
            }
            KerfEightBitEngine.SID_PWM -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                v.phaseB = wrapPhase(v.phaseB + (0.45 + p2 * 5.2) * invSR)
                val lfo = sin(v.phaseB * twoPi)
                val pw = (0.10 + p1 * 0.78 + lfo * (0.04 + p2 * 0.34)).coerceIn(0.06, 0.94)
                val sig = if (v.phaseA < pw) 0.78 else -0.78
                applySVFHighPass(sig, cutoffHz = 32.0 * 125.0.pow(p3), reso = 0.24)
            }
            KerfEightBitEngine.DUAL_PWM -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                val detRatio = 2.0.pow(0.006 + p2 * 0.048)
                v.phaseB = wrapPhase(v.phaseB + min(0.45, dt * detRatio))
                v.phaseC = wrapPhase(v.phaseC + 0.85 * invSR)
                val mod = sin(v.phaseC * twoPi) * 0.16
                val pwA = (0.14 + p1 * 0.68 + mod).coerceIn(0.07, 0.93)
                val pwB = (0.14 + p1 * 0.68 - mod).coerceIn(0.07, 0.93)
                val sqA = if (v.phaseA < pwA) 0.54 else -0.54
                val sqB = if (v.phaseB < pwB) 0.54 else -0.54
                applySVFHighPass(sqA + sqB, cutoffHz = 32.0 * 125.0.pow(p3), reso = 0.20)
            }
            KerfEightBitEngine.NES_TRIANGLE -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                v.phaseB = wrapPhase(v.phaseB + dt * 0.5)
                val rawTri = 1.0 - 4.0 * abs(v.phaseA - 0.5)
                val levels = max(3.0, 16.0 - p1 * 12.0)
                val stepped = floor(rawTri * levels + 0.5) / levels
                val subTri = 1.0 - 4.0 * abs(v.phaseB - 0.5)
                val sig = (stepped * 0.88 + subTri * p2 * 0.52) / (1.0 + p2 * 0.35)
                applySVFHighPass(sig, cutoffHz = 30.0 * 110.0.pow(p3), reso = 0.14)
            }
            KerfEightBitEngine.GB_WAVE_TRI -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                val knee = 0.08 + p1 * 0.84
                val ph = v.phaseA
                val wave = if (ph < knee) (2.0 * (ph / knee) - 1.0) else (1.0 - 2.0 * ((ph - knee) / (1.0 - knee)))
                val levels = max(2.0, 15.0 - p2 * 12.0)
                val q = floor(wave * levels + 0.5) / levels
                applySVFHighPass(q * 0.88, cutoffHz = 42.0 * 100.0.pow(p3), reso = 0.18)
            }
            KerfEightBitEngine.SID_TRI_RING -> {
                val rIdx = (p1 * chipRingRatios.size).toInt().coerceIn(0, chipRingRatios.lastIndex)
                v.phaseA = wrapPhase(v.phaseA + dt)
                v.phaseB = wrapPhase(v.phaseB + min(0.46, dt * chipRingRatios[rIdx]))
                val triA = 1.0 - 4.0 * abs(v.phaseA - 0.5)
                val triB = 1.0 - 4.0 * abs(v.phaseB - 0.5)
                val sig = triA * (1.0 - p2 * 0.68) + (triA * triB) * (0.28 + p2 * 0.92)
                applySVFHighPass(sig * 0.88, cutoffHz = 35.0 * 115.0.pow(p3), reso = 0.22)
            }
            KerfEightBitEngine.HPF_PULSE -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                val pw = 0.08 + p3 * 0.44
                val sq = if (v.phaseA < pw) 0.82 else -0.82
                applySVFHighPass(sq, cutoffHz = 65.0 * 82.0.pow(p1), reso = 0.15 + p2 * 0.80)
            }
            KerfEightBitEngine.HPF_TRIANGLE -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                val rawTri = 1.0 - 4.0 * abs(v.phaseA - 0.5)
                val folded = sin(rawTri * (1.0 + p3 * 3.8) * PI * 0.5)
                val q = floor(folded * 12.0 + 0.5) / 12.0
                applySVFHighPass(q * 0.90, cutoffHz = 65.0 * 82.0.pow(p1), reso = 0.15 + p2 * 0.80)
            }
            KerfEightBitEngine.ATARI_POLY_HPF -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                val polyRate = dt * (1.0 + floor(p1 * 6.0) * 0.5)
                val nextB = v.phaseB + min(0.48, polyRate)
                val wrappedB = nextB >= 1.0
                v.phaseB = wrapPhase(nextB)
                if (wrappedB) {
                    val bit = (v.lfsr xor (v.lfsr ushr 2) xor (v.lfsr ushr 5)) and 1
                    v.lfsr = ((v.lfsr ushr 1) or (bit shl 14)) and 0x7FFF
                    if (v.lfsr == 0) v.lfsr = 0x5A3D
                    v.sampleHold = if ((v.lfsr and 1) == 0) 0.78 else -0.78
                }
                val pw = 0.12 + p3 * 0.40
                val sq = if (v.phaseA < pw) 0.72 else -0.72
                val sig = sq * (1.0 - p1 * 0.62) + v.sampleHold * (0.22 + p1 * 0.68)
                applySVFHighPass(sig, cutoffHz = 45.0 * 105.0.pow(p2), reso = 0.34)
            }
            KerfEightBitEngine.CHIP_ARP_PWM -> {
                val cIdx = (p1 * chipArpSecond.size).toInt().coerceIn(0, chipArpSecond.lastIndex)
                v.phaseC = wrapPhase(v.phaseC + 21.0 * invSR)
                val arpStep = (v.phaseC * 3.0).toInt() % 3
                val semi = when (arpStep) {
                    0 -> 0.0
                    1 -> chipArpSecond[cIdx]
                    else -> chipArpThird[cIdx]
                }
                val arpDt = min(0.46, dt * 2.0.pow(semi / 12.0))
                v.phaseA = wrapPhase(v.phaseA + arpDt)
                val pw = 0.08 + p2 * 0.44
                val sq = if (v.phaseA < pw) 0.80 else -0.80
                applySVFHighPass(sq, cutoffHz = 35.0 * 120.0.pow(p3), reso = 0.22)
            }
        }
    }

    private val fmRatios = doubleArrayOf(0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 7.0)
    private val vowelF1 = doubleArrayOf(730.0, 530.0, 270.0, 570.0, 300.0)
    private val vowelF2 = doubleArrayOf(1090.0, 1840.0, 2290.0, 840.0, 870.0)
    private val chord0 = doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
    private val chord1 = doubleArrayOf(7.0, 5.0, 3.0, 3.0, 4.0, 4.0, 3.0, 4.0)
    private val chord2 = doubleArrayOf(12.0, 7.0, 7.0, 10.0, 7.0, 11.0, 6.0, 8.0)

    private fun evalPlaitsVoice(
        v: KerfVoice,
        engine: KerfPlaitsEngine,
        freq: Double,
        h: Double,
        t: Double,
        m: Double,
    ): Double {
        val twoPi = 2.0 * PI
        val sr = sampleRate
        val invSR = 1.0 / sr
        val f = freq.coerceIn(24.0, sr * 0.42)
        val dt = f * invSR

        fun wrapPhase(p: Double): Double = if (p >= 1.0) p - floor(p) else p

        return when (engine) {
            KerfPlaitsEngine.VIRTUAL_ANALOG -> {
                val nextA = v.phaseA + dt
                val wrappedA = nextA >= 1.0
                v.phaseA = wrapPhase(nextA)
                val detuneRatio = 2.0.pow((h - 0.5) * 0.14 + m * 1.5)
                v.phaseB = wrapPhase(v.phaseB + min(0.45, dt * detuneRatio))
                if (wrappedA && m > 0.18) {
                    v.phaseB = wrapPhase(v.phaseA * detuneRatio * (1.0 - m * 0.85))
                }
                val pw = 0.08 + t * 0.84
                val pulse = if (v.phaseA < pw) 0.65 else -0.65
                val saw = (2.0 * v.phaseB - 1.0) * 0.65
                tanh((pulse * 0.55 + saw * 0.55) * 1.15)
            }
            KerfPlaitsEngine.WAVESHAPING -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                val p = v.phaseA
                val knee = 0.08 + h * 0.84
                val core = if (p < knee) (2.0 * (p / knee) - 1.0) else (1.0 - 2.0 * ((p - knee) / (1.0 - knee)))
                val asym = (m - 0.5) * 0.65
                val drive = 1.0 + t * 5.2
                val folded = sin((core + asym) * drive * PI * 0.5)
                tanh(folded * 0.92 + core * 0.18)
            }
            KerfPlaitsEngine.TWO_OP_FM -> {
                val rIdx = (h * fmRatios.size).toInt().coerceIn(0, fmRatios.lastIndex)
                val ratio = fmRatios[rIdx]
                v.phaseA = wrapPhase(v.phaseA + dt)
                v.phaseB = wrapPhase(v.phaseB + min(0.46, dt * ratio))
                val mod = sin(v.phaseB * twoPi + v.auxA * (m * 2.2))
                v.auxA = mod
                val index = (t * 4.8) * (0.35 + 0.65 * v.env)
                sin(v.phaseA * twoPi + mod * index) * 0.88
            }
            KerfPlaitsEngine.GRAIN_FORMANT -> {
                val nextA = v.phaseA + dt
                val reset = nextA >= 1.0
                v.phaseA = wrapPhase(nextA)
                val f1Mult = 1.5 + t * 9.5
                val f2Mult = f1Mult * (1.0 + h * 1.8)
                if (reset) {
                    v.phaseB = 0.0
                    v.phaseC = 0.0
                }
                v.phaseB = wrapPhase(v.phaseB + min(0.46, dt * f1Mult))
                v.phaseC = wrapPhase(v.phaseC + min(0.46, dt * f2Mult))
                val win = 0.5 * (1.0 - cos(v.phaseA * twoPi))
                val sharpWin = max(0.0, win).pow(0.45 + m * 2.8)
                (sin(v.phaseB * twoPi) * 0.65 + sin(v.phaseC * twoPi) * 0.35) * sharpWin * 0.96
            }
            KerfPlaitsEngine.HARMONIC_ADDITIVE -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                val baseAngle = v.phaseA * twoPi
                val center = 1.0 + h * 6.5
                val slope = 0.25 + t * 1.15
                var sum = 0.0
                for (k in 1..8) {
                    val kf = k.toDouble()
                    if (f * kf >= sr * 0.44) break
                    val dist = abs(kf - center)
                    val evenWeight = if ((k and 1) == 0) (0.2 + m * 0.9) else (1.0 - m * 0.25)
                    val amp = exp(-dist * slope) * evenWeight / sqrt(kf)
                    sum += sin(baseAngle * kf) * amp
                }
                tanh(sum * 0.72)
            }
            KerfPlaitsEngine.WAVETABLE -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                val a = v.phaseA * twoPi
                val bank0 = sin(a) * 0.65 + sin(a * 2.0) * 0.35 * (1.0 - m) + sin(a * 3.0) * 0.35 * m
                val bank1 = sin(a + sin(a * 2.0) * (0.5 + t * 2.2))
                val bank2 = tanh((2.0 * v.phaseA - 1.0) * (1.4 + t * 2.4)) * 0.7 + sin(a * (3.0 + floor(m * 4.0))) * 0.3
                val bank3 = sin(a) * cos(a * (2.0 + t * 5.0)) * (0.7 + m * 0.5)
                val bPos = h * 3.0
                val sig = when {
                    bPos < 1.0 -> bank0 * (1.0 - bPos) + bank1 * bPos
                    bPos < 2.0 -> {
                        val u = bPos - 1.0
                        bank1 * (1.0 - u) + bank2 * u
                    }
                    else -> {
                        val u = bPos - 2.0
                        bank2 * (1.0 - u) + bank3 * u
                    }
                }
                tanh(sig * (0.85 + m * 0.35))
            }
            KerfPlaitsEngine.CHORD -> {
                val cIdx = (h * chord0.size).toInt().coerceIn(0, chord0.lastIndex)
                val inv = (t * 3.99).toInt()
                val n0 = chord0[cIdx] + if (inv >= 1) 12.0 else 0.0
                val n1 = chord1[cIdx] + if (inv >= 2) 12.0 else 0.0
                val n2 = chord2[cIdx] + if (inv >= 3) 12.0 else 0.0
                val n3 = chord0[cIdx] + 12.0
                v.phaseA = wrapPhase(v.phaseA + min(0.45, dt * 2.0.pow(n0 / 12.0)))
                v.phaseB = wrapPhase(v.phaseB + min(0.45, dt * 2.0.pow(n1 / 12.0)))
                v.phaseC = wrapPhase(v.phaseC + min(0.45, dt * 2.0.pow(n2 / 12.0)))
                v.phaseD = wrapPhase(v.phaseD + min(0.45, dt * 2.0.pow(n3 / 12.0)))
                fun morphWave(p: Double): Double {
                    val sine = sin(p * twoPi)
                    val saw = 2.0 * p - 1.0
                    val sq = if (p < 0.5) 0.85 else -0.85
                    return if (m < 0.5) {
                        val u = m * 2.0
                        sine * (1.0 - u) + saw * u
                    } else {
                        val u = (m - 0.5) * 2.0
                        saw * (1.0 - u) + sq * u
                    }
                }
                (morphWave(v.phaseA) + morphWave(v.phaseB) + morphWave(v.phaseC) + morphWave(v.phaseD) * 0.7) * 0.28
            }
            KerfPlaitsEngine.SPEECH -> {
                v.phaseA = wrapPhase(v.phaseA + dt)
                val glottal = (2.0 * v.phaseA - 1.0) * (0.65 + h * 0.35) + if (v.phaseA < 0.22) 0.45 else -0.15
                val vPos = t * 4.0
                val i0 = vPos.toInt().coerceIn(0, 3)
                val frac = vPos - i0.toDouble()
                val shift = 2.0.pow((m - 0.5) * 1.1)
                val f1 = ((vowelF1[i0] * (1.0 - frac) + vowelF1[i0 + 1] * frac) * shift).coerceIn(160.0, sr * 0.34)
                val f2 = ((vowelF2[i0] * (1.0 - frac) + vowelF2[i0 + 1] * frac) * shift).coerceIn(320.0, sr * 0.38)
                val g1 = min(0.70, 2.0 * sin(PI * f1 * invSR))
                val g2 = min(0.70, 2.0 * sin(PI * f2 * invSR))
                val damp = 0.22 + (1.0 - h) * 0.16
                val hp1 = glottal - v.svfLp - damp * v.svfBp
                v.svfBp += g1 * hp1
                v.svfLp += g1 * v.svfBp
                val hp2 = glottal - v.svfLp2 - damp * v.svfBp2
                v.svfBp2 += g2 * hp2
                v.svfLp2 += g2 * v.svfBp2
                tanh((v.svfBp * 0.72 + v.svfBp2 * 0.52) * 0.95)
            }
            KerfPlaitsEngine.SWARM -> {
                val sp = 0.004 + h * 0.045
                v.phaseA = wrapPhase(v.phaseA + dt)
                v.phaseB = wrapPhase(v.phaseB + min(0.46, dt * (1.0 + sp)))
                v.phaseC = wrapPhase(v.phaseC + min(0.46, dt * (1.0 - sp * 0.97)))
                v.phaseD = wrapPhase(v.phaseD + min(0.46, dt * (1.0 + sp * 2.03)))
                v.phaseE = wrapPhase(v.phaseE + min(0.46, dt * (1.0 - sp * 1.93)))
                val s0 = 2.0 * v.phaseA - 1.0
                val s1 = 2.0 * v.phaseB - 1.0
                val s2 = 2.0 * v.phaseC - 1.0
                val s3 = 2.0 * v.phaseD - 1.0
                val s4 = 2.0 * v.phaseE - 1.0
                val raw = (s0 + (s1 + s2) * (0.45 + t * 0.55) + (s3 + s4) * (0.2 + t * 0.7)) * 0.24
                val cut = min(0.68, 2.0 * sin(PI * min(sr * 0.36, f * (2.0 + t * 10.0)) * invSR))
                v.svfLp += (raw - v.svfLp) * cut
                tanh(v.svfLp * (1.1 + m * 1.6))
            }
            KerfPlaitsEngine.FILTERED_NOISE -> {
                val clockHz = min(sr * 0.45, f * (0.5 + t * t * 18.0))
                v.sampleHoldPhase += clockHz * invSR
                if (v.sampleHoldPhase >= 1.0) {
                    v.sampleHoldPhase -= floor(v.sampleHoldPhase)
                    v.sampleHold = nextNoise()
                }
                val fc = (f * (1.2 + m * 4.5)).coerceIn(70.0, sr * 0.36)
                val g = min(0.70, 2.0 * sin(PI * fc * invSR))
                val damp = max(0.16, 0.92 - m * 0.72)
                val hp = v.sampleHold - v.svfLp - damp * v.svfBp
                v.svfBp += g * hp
                v.svfLp += g * v.svfBp
                val sig = if (h < 0.5) {
                    val u = h * 2.0
                    v.svfLp * (1.0 - u) + v.svfBp * u
                } else {
                    val u = (h - 0.5) * 2.0
                    v.svfBp * (1.0 - u) + hp * u
                }
                tanh(sig * 0.85)
            }
            KerfPlaitsEngine.PARTICLE -> {
                val rate = 18.0 + t * t * 240.0
                v.sampleHoldPhase += rate * invSR
                var impulse = 0.0
                if (v.sampleHoldPhase >= 1.0) {
                    v.sampleHoldPhase -= 1.0
                    val rnd = nextNoise()
                    if (abs(rnd) < (0.35 + t * 0.65)) {
                        impulse = rnd * 2.4
                        v.auxA = 2.0.pow(nextNoise() * h * 1.4)
                    }
                }
                val mult = max(0.25, if (v.auxA == 0.0) 1.0 else v.auxA)
                val grainF = (f * (1.5 + m * 3.0) * mult).coerceIn(90.0, sr * 0.36)
                val g = min(0.70, 2.0 * sin(PI * grainF * invSR))
                val damp = max(0.12, 0.48 - m * 0.32)
                val hp = (impulse + v.exciterEnv * nextNoise() * 0.8) - v.svfLp - damp * v.svfBp
                v.svfBp += g * hp
                v.svfLp += g * v.svfBp
                tanh(v.svfBp * 1.15)
            }
            KerfPlaitsEngine.STRING -> {
                val stiffness = h * 0.06
                v.phaseA = wrapPhase(v.phaseA + dt)
                v.phaseB = wrapPhase(v.phaseB + min(0.46, dt * (2.0 + stiffness * 4.0)))
                v.phaseC = wrapPhase(v.phaseC + min(0.46, dt * (3.0 + stiffness * 9.0)))
                v.phaseD = wrapPhase(v.phaseD + min(0.46, dt * (4.0 + stiffness * 16.0)))
                val dampPow = 0.7 + m * 2.4
                val env2 = max(0.0, v.env).pow(1.0 + dampPow * 0.4)
                val env3 = max(0.0, v.env).pow(1.0 + dampPow * 0.9)
                val env4 = max(0.0, v.env).pow(1.0 + dampPow * 1.4)
                val pluck = v.exciterEnv * nextNoise() * (0.28 + t * 0.55)
                val body = sin(v.phaseA * twoPi) * 0.58 +
                    sin(v.phaseB * twoPi) * (0.22 + t * 0.32) * env2 +
                    sin(v.phaseC * twoPi) * (0.10 + t * 0.26) * env3 +
                    sin(v.phaseD * twoPi) * (0.04 + t * 0.20) * env4
                tanh((body + pluck) * 1.05)
            }
            KerfPlaitsEngine.MODAL -> {
                val r2 = 2.0 + h * 1.756
                val r3 = 3.0 + h * 2.404
                val r4 = 4.0 + h * 4.933
                v.phaseA = wrapPhase(v.phaseA + dt)
                v.phaseB = wrapPhase(v.phaseB + min(0.46, dt * r2))
                v.phaseC = wrapPhase(v.phaseC + min(0.46, dt * r3))
                v.phaseD = wrapPhase(v.phaseD + min(0.46, dt * r4))
                val dPow = 0.5 + m * 2.2
                val e2 = max(0.0, v.env).pow(1.0 + dPow * 0.45)
                val e3 = max(0.0, v.env).pow(1.0 + dPow * 1.0)
                val e4 = max(0.0, v.env).pow(1.0 + dPow * 1.6)
                val mallet = v.exciterEnv * nextNoise() * (0.32 + t * 0.48)
                val bell = sin(v.phaseA * twoPi) * 0.54 +
                    sin(v.phaseB * twoPi) * (0.26 + t * 0.28) * e2 +
                    sin(v.phaseC * twoPi) * (0.12 + t * 0.24) * e3 +
                    sin(v.phaseD * twoPi) * (0.06 + t * 0.18) * e4
                tanh((bell + mallet) * 1.08)
            }
            KerfPlaitsEngine.BASS_DRUM -> {
                v.pitchEnv *= exp(-1.0 / ((0.008 + (1.0 - h) * 0.042) * sr))
                val kickBase = (f * 0.36).coerceIn(36.0, 140.0)
                val kickF = kickBase * (1.0 + v.pitchEnv * (1.8 + h * 5.2))
                v.phaseA = wrapPhase(v.phaseA + min(0.42, kickF * invSR))
                val body = sin(v.phaseA * twoPi)
                val click = v.exciterEnv * (sin(v.phaseA * twoPi * 5.5) * 0.45 + nextNoise() * 0.55) * (0.15 + t * 0.85)
                val drive = 1.0 + m * 3.4
                tanh((body * 0.92 + click * 0.65) * drive) / tanh(max(1.0, drive * 0.72))
            }
            KerfPlaitsEngine.SNARE_DRUM -> {
                v.pitchEnv *= exp(-1.0 / (0.016 * sr))
                val shellF = (f * (0.65 + t * 0.65)).coerceIn(120.0, 380.0)
                v.phaseA = wrapPhase(v.phaseA + min(0.42, shellF * (1.0 + v.pitchEnv * (0.6 + h * 1.4)) * invSR))
                v.phaseB = wrapPhase(v.phaseB + min(0.44, shellF * 1.618 * invSR))
                val shell = (sin(v.phaseA * twoPi) * 0.65 + sin(v.phaseB * twoPi) * 0.35) * max(0.0, v.env).pow(1.4)
                val rawN = nextNoise()
                val hpN = rawN - v.auxA
                v.auxA = rawN * 0.62 + v.auxA * 0.38
                val wires = hpN * (0.28 + m * 0.85)
                val snap = v.exciterEnv * hpN * (0.4 + h * 0.9)
                tanh((shell * (1.0 - m * 0.35) + wires + snap) * 1.15)
            }
            KerfPlaitsEngine.HI_HAT -> {
                val baseF = (f * (1.2 + t * 2.2)).coerceIn(240.0, 1800.0)
                v.phaseA = wrapPhase(v.phaseA + min(0.46, baseF * 1.0000 * invSR))
                v.phaseB = wrapPhase(v.phaseB + min(0.46, baseF * 1.4471 * invSR))
                v.phaseC = wrapPhase(v.phaseC + min(0.46, baseF * 1.6170 * invSR))
                v.phaseD = wrapPhase(v.phaseD + min(0.46, baseF * 1.9265 * invSR))
                v.phaseE = wrapPhase(v.phaseE + min(0.46, baseF * 2.5028 * invSR))
                v.phaseF = wrapPhase(v.phaseF + min(0.46, baseF * 2.6637 * invSR))
                val metal = ((if (v.phaseA < 0.5) 1.0 else -1.0) +
                    (if (v.phaseB < 0.5) 1.0 else -1.0) +
                    (if (v.phaseC < 0.5) 1.0 else -1.0) +
                    (if (v.phaseD < 0.5) 1.0 else -1.0) +
                    (if (v.phaseE < 0.5) 1.0 else -1.0) +
                    (if (v.phaseF < 0.5) 1.0 else -1.0)) * (1.0 / 6.0)
                val mixed = metal * (0.28 + h * 0.72) + nextNoise() * (0.72 - h * 0.45)
                val hpAlpha = 0.25 + m * 0.62
                val hpOut = mixed - v.auxA
                v.auxA = mixed * (1.0 - hpAlpha) + v.auxA * hpAlpha
                tanh(hpOut * 1.35)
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

    private fun triggerMidiNote(
        midi: Int,
        velocity: Double,
        morphBoost: Double,
        cutActive: Boolean,
        heldByMidi: Boolean,
    ) {
        val idx = allocateVoice()
        voiceAgeCounter++
        val freq = 440.0 * 2.0.pow((midi - 69) / 12.0)
        val panSpread = ((idx % 4).toDouble() - 1.5) * 0.24
        voices[idx].trigger(
            midiNote = midi,
            freqHz = freq,
            velocity = velocity,
            morphBoost = morphBoost,
            cutActive = cutActive,
            heldByMidi = heldByMidi,
            pan = panSpread,
            age = voiceAgeCounter,
        )
    }

    private fun triggerNote(
        scale: KerfScale,
        degree: Int,
        octaveOffset: Int,
        velocity: Double,
        morphBoost: Double,
        cutActive: Boolean,
    ) {
        val midi = 50 + scale.intervals12[degree.coerceIn(0, 11)] + octaveOffset * 12
        triggerMidiNote(
            midi = midi,
            velocity = velocity,
            morphBoost = morphBoost,
            cutActive = cutActive,
            heldByMidi = false,
        )
    }

    private fun emitMidiOut(packed: Int) {
        val idx = midiOutWriteHead.getAndIncrement()
        midiOutQueue.set((idx and MIDI_OUT_QUEUE_MASK.toLong()).toInt(), packed)
    }

    private fun emitMidiOutNoteOn(midi: Int, velocity: Double, gateSamples: Int) {
        if (!midiOutNotesEnabledAtom.get()) return
        val m = midi.coerceIn(0, 127)
        val v = (velocity * 127.0).toInt().coerceIn(1, 127)
        if (gateSamples > 0) {
            var freeSlot = -1
            for (i in 0 until MAX_OUT_GATES) {
                if (outGateMidi[i] == midi) {
                    emitMidiOut((MIDI_OUT_KIND_NOTE_OFF shl 24) or (m shl 8))
                    outGateSamples[i] = gateSamples
                    emitMidiOut((MIDI_OUT_KIND_NOTE_ON shl 24) or (m shl 8) or v)
                    return
                }
                if (freeSlot < 0 && outGateMidi[i] < 0) freeSlot = i
            }
            if (freeSlot >= 0) {
                outGateMidi[freeSlot] = midi
                outGateSamples[freeSlot] = gateSamples
            }
        }
        emitMidiOut((MIDI_OUT_KIND_NOTE_ON shl 24) or (m shl 8) or v)
    }

    private fun emitMidiOutNoteOff(midi: Int) {
        if (!midiOutNotesEnabledAtom.get()) return
        val m = midi.coerceIn(0, 127)
        for (i in 0 until MAX_OUT_GATES) {
            if (outGateMidi[i] == midi) {
                outGateMidi[i] = -1
                outGateSamples[i] = 0
            }
        }
        emitMidiOut((MIDI_OUT_KIND_NOTE_OFF shl 24) or (m shl 8))
    }

    private fun flushActiveMidiOutGates() {
        for (i in 0 until MAX_OUT_GATES) {
            val note = outGateMidi[i]
            if (note >= 0) {
                val m = note.coerceIn(0, 127)
                emitMidiOut((MIDI_OUT_KIND_NOTE_OFF shl 24) or (m shl 8))
                outGateMidi[i] = -1
                outGateSamples[i] = 0
            }
        }
    }

    private fun advanceMidiOutGates() {
        for (i in 0 until MAX_OUT_GATES) {
            val note = outGateMidi[i]
            if (note >= 0) {
                outGateSamples[i]--
                if (outGateSamples[i] <= 0) {
                    val m = note.coerceIn(0, 127)
                    emitMidiOut((MIDI_OUT_KIND_NOTE_OFF shl 24) or (m shl 8))
                    outGateMidi[i] = -1
                    outGateSamples[i] = 0
                }
            }
        }
    }

    private fun mirrorArpNotesToAtoms() {
        arpNotesLowAtom.set(arpNotesLow)
        arpNotesHighAtom.set(arpNotesHigh)
    }

    private fun setArpBit(midi: Int, on: Boolean) {
        if (midi !in 0 until 128) return
        if (midi < 64) {
            val mask = 1L shl midi
            arpNotesLow = if (on) (arpNotesLow or mask) else (arpNotesLow and mask.inv())
        } else {
            val mask = 1L shl (midi - 64)
            arpNotesHigh = if (on) (arpNotesHigh or mask) else (arpNotesHigh and mask.inv())
        }
    }

    private fun setExtHeldBit(midi: Int, on: Boolean) {
        if (midi !in 0 until 128) return
        if (midi < 64) {
            val mask = 1L shl midi
            extHeldLow = if (on) (extHeldLow or mask) else (extHeldLow and mask.inv())
        } else {
            val mask = 1L shl (midi - 64)
            extHeldHigh = if (on) (extHeldHigh or mask) else (extHeldHigh and mask.inv())
        }
    }

    private fun extractSortedArpNotes(): Int {
        var count = 0
        var lo = arpNotesLow
        while (lo != 0L) {
            val bit = java.lang.Long.numberOfTrailingZeros(lo)
            arpSortedBuf[count++] = bit
            lo = lo and (lo - 1L)
        }
        var hi = arpNotesHigh
        while (hi != 0L) {
            val bit = java.lang.Long.numberOfTrailingZeros(hi)
            arpSortedBuf[count++] = 64 + bit
            hi = hi and (hi - 1L)
        }
        return count
    }

    private fun fireSequencerStep(pIdx: Int, samplesPerStep: Double, swingFrac: Double): Double {
        val steps = cachedPatternSteps[pIdx]
        val stepCount = max(1, min(steps.size, MAX_SEQUENCE_STEPS))
        val step = seqStepIndex % stepCount
        currentStepAtom.set(step)
        val ev = steps[step]

        val turingAmt = turingAmountAtom.get()
        var mutated = turingMutatedAtom.get()
        if (turingAmt > 0) {
            if (!mutated) {
                mutated = true
                turingMutatedAtom.set(true)
            }
            val u = turingAmt.toDouble() / 128.0
            val flipProb = if (turingAmt >= 128) 1.0 else (0.015 + u * u * 0.88)
            val rnd01 = (nextNoise() + 1.0) * 0.5
            val oldLsb = turingShiftReg and 1
            val shouldFlip = rnd01 < flipProb
            if (turingAmt >= 128) {
                val r16 = ((nextNoise() + 1.0) * 32767.5).toInt() and 0xFFFF
                turingShiftReg = if (r16 == 0) 0xACE1 else r16
            } else {
                val feedBit = if (shouldFlip) (oldLsb xor 1) else oldLsb
                turingShiftReg = ((turingShiftReg ushr 1) or (feedBit shl 15)) and 0xFFFF
            }
            if (shouldFlip) {
                val scalePool = cachedPatternScalePools[pIdx]
                val isRest = ((turingShiftReg ushr 8) and 0x07) == 0
                val dac = turingShiftReg and 0xFF
                val nextNote = if (isRest) -1 else scalePool[dac % scalePool.size]
                turingNotes[step] = nextNote
                turingSnapNotes.set(step, nextNote)

                if ((step and 3) == 0 && rnd01 < flipProb * 0.65) {
                    val bassPool = cachedPatternBassPools[pIdx]
                    val nextBass = if (((turingShiftReg ushr 11) and 0x03) == 0) {
                        -1
                    } else {
                        bassPool[((turingShiftReg ushr 4) and 0xFF) % bassPool.size]
                    }
                    turingBass[step] = nextBass
                    turingSnapBass.set(step, nextBass)
                }
            }
        }

        val stepDur = if ((step and 1) == 0) {
            samplesPerStep * (1.0 + swingFrac)
        } else {
            samplesPerStep * (1.0 - swingFrac)
        }
        val gateLen = max(480, (stepDur * 0.68).toInt())

        val playNote: Int? = if (mutated) {
            val n = turingNotes[step]
            if (n >= 0) n else null
        } else {
            ev.note
        }
        val playBass: Int? = if (mutated) {
            val b = turingBass[step]
            if (b >= 0) b else null
        } else {
            ev.bassNote
        }

        if (playNote != null) {
            triggerMidiNote(
                midi = playNote,
                velocity = ev.velocity.toDouble(),
                morphBoost = if (ev.morph) 0.55 else 0.0,
                cutActive = ev.cut,
                heldByMidi = false,
            )
            emitMidiOutNoteOn(playNote, ev.velocity.toDouble(), gateLen)
        }
        if (playBass != null) {
            triggerMidiNote(
                midi = playBass,
                velocity = ev.velocity.toDouble() * 0.78,
                morphBoost = 0.0,
                cutActive = false,
                heldByMidi = false,
            )
            emitMidiOutNoteOn(playBass, ev.velocity.toDouble() * 0.78, gateLen)
        }

        seqStepIndex = (step + 1) % stepCount
        return stepDur
    }

    private fun fireArpStep(
        mode: KerfArpMode,
        noteCount: Int,
        samplesPerStep: Double,
        swingFrac: Double,
    ): Double {
        val step = arpStepIndex
        val chosenIdx = when (mode) {
            KerfArpMode.OFF -> 0
            KerfArpMode.UP -> step % noteCount
            KerfArpMode.DOWN -> (noteCount - 1) - (step % noteCount)
            KerfArpMode.UP_DOWN -> when {
                noteCount <= 1 -> 0
                noteCount == 2 -> step and 1
                else -> {
                    val cycle = 2 * (noteCount - 1)
                    val pos = step % cycle
                    if (pos < noteCount) pos else (cycle - pos)
                }
            }
            KerfArpMode.RANDOM -> {
                if (noteCount <= 1) {
                    0
                } else {
                    var r = (((nextNoise() + 1.0) * 0.5) * noteCount.toDouble()).toInt()
                    if (r >= noteCount) r = noteCount - 1
                    if (r == arpLastRandomIdx) r = (r + 1) % noteCount
                    arpLastRandomIdx = r
                    r
                }
            }
        }

        val midi = arpSortedBuf[chosenIdx]
        val stepDur = if ((step and 1) == 0) {
            samplesPerStep * (1.0 + swingFrac)
        } else {
            samplesPerStep * (1.0 - swingFrac)
        }
        val gateLen = max(480, (stepDur * 0.65).toInt())
        val vel = if ((step and 3) == 0) 0.94 else 0.84

        arpPlayingNoteAtom.set(midi)
        triggerMidiNote(
            midi = midi,
            velocity = vel,
            morphBoost = if ((step and 3) == 0) 0.25 else 0.0,
            cutActive = false,
            heldByMidi = false,
        )
        emitMidiOutNoteOn(midi, vel, gateLen)

        arpStepIndex = (step + 1) and 0xFFFF
        return stepDur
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

        val flushGen = midiOutFlushGenAtom.get()
        if (flushGen != lastMidiOutFlushGen) {
            lastMidiOutFlushGen = flushGen
            flushActiveMidiOutGates()
        }
        advanceMidiOutGates()

        val targetStrike = Float.fromBits(strikeBits.get()).toDouble()
        val targetBore = Float.fromBits(boreBits.get()).toDouble()
        val targetDrift = Float.fromBits(driftBits.get()).toDouble()
        val targetDecay = Float.fromBits(decayBits.get()).toDouble()
        smoothStrike += (targetStrike - smoothStrike) * 0.0015
        smoothBore += (targetBore - smoothBore) * 0.0015
        smoothDrift += (targetDrift - smoothDrift) * 0.0015
        smoothDecay += (targetDecay - smoothDecay) * 0.0015

        val family = KerfWaveFamily.fromOrdinal(waveFamilyRaw.get())
        val plaitsEngine = KerfPlaitsEngine.fromOrdinal(plaitsEngineRaw.get())
        val eightBitEngine = KerfEightBitEngine.fromOrdinal(eightBitEngineRaw.get())
        val arpMode = KerfArpMode.fromOrdinal(arpModeRaw.get())
        val arpLatch = arpLatchAtom.get()

        if (arpMode.ordinal != lastArpModeRaw) {
            lastArpModeRaw = arpMode.ordinal
            arpStepIndex = 0
            arpSampleAccum = 0.0
            if (arpMode == KerfArpMode.OFF) {
                arpPlayingNoteAtom.set(-1)
            }
        }

        // Drain lock-free MIDI / keyboard / Arpeggiator command ring
        val writeHead = midiWriteHead.get()
        while (midiReadHead < writeHead) {
            val packed = midiQueue.get((midiReadHead and MIDI_QUEUE_MASK.toLong()).toInt())
            midiReadHead++

            if ((packed and (1 shl 20)) != 0) {
                arpNotesLow = 0L
                arpNotesHigh = 0L
                extHeldLow = 0L
                extHeldHigh = 0L
                mirrorArpNotesToAtoms()
                arpPlayingNoteAtom.set(-1)
                arpStepIndex = 0
                arpSampleAccum = 0.0
                flushActiveMidiOutGates()
                continue
            }

            val midi = (packed ushr 8) and 0xFF
            if ((packed and (1 shl 19)) != 0) {
                val wasEmpty = (arpNotesLow == 0L && arpNotesHigh == 0L)
                if (midi < 64) {
                    arpNotesLow = arpNotesLow xor (1L shl midi)
                } else if (midi < 128) {
                    arpNotesHigh = arpNotesHigh xor (1L shl (midi - 64))
                }
                mirrorArpNotesToAtoms()
                if (wasEmpty && (arpNotesLow != 0L || arpNotesHigh != 0L)) {
                    arpStepIndex = 0
                    arpSampleAccum = 0.0
                } else if (arpNotesLow == 0L && arpNotesHigh == 0L) {
                    arpPlayingNoteAtom.set(-1)
                }
                continue
            }

            val isNoteOn = (packed and (1 shl 16)) != 0
            val sustain = (packed and (1 shl 17)) != 0
            val fromExternal = (packed and (1 shl 18)) != 0
            val vel = (packed and 0xFF).toDouble() / 127.0

            if (arpMode != KerfArpMode.OFF) {
                if (isNoteOn) {
                    val wasEmpty = (arpNotesLow == 0L && arpNotesHigh == 0L)
                    if (fromExternal) {
                        if (extHeldLow == 0L && extHeldHigh == 0L) {
                            arpNotesLow = 0L
                            arpNotesHigh = 0L
                            arpStepIndex = 0
                            arpSampleAccum = 0.0
                        }
                        setExtHeldBit(midi, true)
                        setArpBit(midi, true)
                    } else {
                        setArpBit(midi, true)
                        if (wasEmpty) {
                            arpStepIndex = 0
                            arpSampleAccum = 0.0
                        }
                    }
                    mirrorArpNotesToAtoms()
                } else {
                    if (fromExternal) {
                        setExtHeldBit(midi, false)
                    }
                    if (!arpLatch) {
                        setArpBit(midi, false)
                        mirrorArpNotesToAtoms()
                        if (arpNotesLow == 0L && arpNotesHigh == 0L) {
                            arpPlayingNoteAtom.set(-1)
                        }
                    }
                }
            } else {
                if (isNoteOn) {
                    triggerMidiNote(
                        midi = midi,
                        velocity = max(0.15, vel),
                        morphBoost = 0.22,
                        cutActive = false,
                        heldByMidi = sustain,
                    )
                    if (!fromExternal) {
                        emitMidiOutNoteOn(
                            midi = midi,
                            velocity = max(0.15, vel),
                            gateSamples = if (sustain) 0 else (sampleRate * 0.22).toInt(),
                        )
                    }
                } else {
                    for (i in 0 until VOICE_COUNT) {
                        val v = voices[i]
                        if (v.active && v.midiNote == midi) {
                            v.heldByMidi = false
                        }
                    }
                    if (!fromExternal) {
                        emitMidiOutNoteOff(midi)
                    }
                }
            }
        }

        // Pattern & Turing Machine reseed sync
        val rawPattern = patternRaw.get()
        val pIdx = if (rawPattern in cachedPatternSteps.indices) rawPattern else 0
        val reseedGen = turingReseedAtom.get()
        if (pIdx != lastPatternRaw || reseedGen != lastTuringReseed) {
            lastPatternRaw = pIdx
            lastTuringReseed = reseedGen
            seqStepIndex = 0
            seqSampleAccum = 0.0
            val steps = cachedPatternSteps[pIdx]
            val len = min(steps.size, MAX_SEQUENCE_STEPS)
            for (s in 0 until len) {
                val n = steps[s].note ?: -1
                val b = steps[s].bassNote ?: -1
                turingNotes[s] = n
                turingBass[s] = b
                turingSnapNotes.set(s, n)
                turingSnapBass.set(s, b)
            }
            for (s in len until MAX_SEQUENCE_STEPS) {
                turingNotes[s] = -1
                turingBass[s] = -1
                turingSnapNotes.set(s, -1)
                turingSnapBass.set(s, -1)
            }
            turingMutatedAtom.set(false)
        }

        val clockMode = KerfMidiClockMode.fromOrdinal(midiClockModeRaw.get())
        val swingFrac = (swingAtom.get().toDouble() / 128.0) * 0.42
        val div = cachedPatternDivisions[pIdx]
        val arpNoteCount = if (arpMode != KerfArpMode.OFF && (arpNotesLow != 0L || arpNotesHigh != 0L)) {
            extractSortedArpNotes()
        } else {
            0
        }

        // Drain incoming external MIDI Clock Sync commands (0xF8 / 0xFA / 0xFB / 0xFC)
        val extW = extClockWriteHead.get()
        while (extClockReadHead < extW) {
            val cmd = extClockQueue.get((extClockReadHead and EXT_CLOCK_QUEUE_MASK.toLong()).toInt())
            extClockReadHead++
            if (clockMode != KerfMidiClockMode.SYNC) continue
            val extBpm = Float.fromBits(extClockBpmBits.get()).toDouble()
            val extSeqSpS = (sampleRate * 60.0) / (max(40.0, extBpm) * div)
            val extArpSpS = (sampleRate * 60.0) / (max(40.0, extBpm) * 4.0)

            when (cmd) {
                EXT_CLOCK_CMD_START -> {
                    seqStepIndex = 0
                    arpStepIndex = 0
                    extSeqTickAccum = 0.0
                    extArpTickAccum = 0.0
                    extClockWatchdog = (sampleRate * 1.5).toInt()
                    extClockLockedAtom.set(true)
                    seqRunning.set(true)
                    extSeqPendingDelay = 0
                    if (arpNoteCount > 0) extArpPendingDelay = 0
                }
                EXT_CLOCK_CMD_CONTINUE -> {
                    extClockWatchdog = (sampleRate * 1.5).toInt()
                    extClockLockedAtom.set(true)
                    seqRunning.set(true)
                }
                EXT_CLOCK_CMD_STOP -> {
                    seqRunning.set(false)
                    extSeqPendingDelay = -1
                    extArpPendingDelay = -1
                    flushActiveMidiOutGates()
                }
                EXT_CLOCK_CMD_TICK -> {
                    extClockWatchdog = (sampleRate * 1.5).toInt()
                    extClockLockedAtom.set(true)
                    if (seqRunning.get()) {
                        extSeqTickAccum += div / 24.0
                        if (extSeqTickAccum >= 1.0 - 1e-9) {
                            extSeqTickAccum = max(0.0, extSeqTickAccum - 1.0)
                            extSeqPendingDelay = if ((seqStepIndex and 1) == 1) max(0, (extSeqSpS * swingFrac).toInt()) else 0
                        }
                    }
                    if (arpNoteCount > 0) {
                        extArpTickAccum += 4.0 / 24.0
                        if (extArpTickAccum >= 1.0 - 1e-9) {
                            extArpTickAccum = max(0.0, extArpTickAccum - 1.0)
                            extArpPendingDelay = if ((arpStepIndex and 1) == 1) max(0, (extArpSpS * swingFrac).toInt()) else 0
                        }
                    }
                }
            }
        }

        if (clockMode != KerfMidiClockMode.SYNC) {
            extClockWatchdog = 0
            extSeqPendingDelay = -1
            extArpPendingDelay = -1
        } else if (extClockWatchdog > 0) {
            extClockWatchdog--
            if (extClockWatchdog == 0) {
                extClockLockedAtom.set(false)
            }
        }

        val isExtSynced = (clockMode == KerfMidiClockMode.SYNC && extClockWatchdog > 0)
        val activeBpm = if (isExtSynced) {
            Float.fromBits(extClockBpmBits.get()).toDouble()
        } else {
            Float.fromBits(bpmBits.get()).toDouble()
        }
        val seqIsRunning = seqRunning.get()
        val samplesPerSeqStep = (sampleRate * 60.0) / (max(40.0, activeBpm) * div)
        val samplesPerArpStep = (sampleRate * 60.0) / (max(40.0, activeBpm) * 4.0)

        if (isExtSynced) {
            if (seqIsRunning && extSeqPendingDelay >= 0) {
                if (extSeqPendingDelay == 0) {
                    fireSequencerStep(pIdx, samplesPerSeqStep, swingFrac)
                }
                extSeqPendingDelay--
            }
            if (arpNoteCount > 0 && extArpPendingDelay >= 0) {
                if (extArpPendingDelay == 0) {
                    fireArpStep(arpMode, arpNoteCount, samplesPerArpStep, swingFrac)
                }
                extArpPendingDelay--
            }
        } else {
            if (seqIsRunning) {
                if (seqSampleAccum <= 0.0) {
                    val stepDur = fireSequencerStep(pIdx, samplesPerSeqStep, swingFrac)
                    seqSampleAccum += stepDur
                }
                seqSampleAccum -= 1.0
            }
            if (arpNoteCount > 0) {
                if (arpSampleAccum <= 0.0) {
                    val stepDur = fireArpStep(arpMode, arpNoteCount, samplesPerArpStep, swingFrac)
                    arpSampleAccum += stepDur
                }
                arpSampleAccum -= 1.0
            }
        }

        // Outbound 24 PPQN MIDI Clock + Start/Stop transport when Clock Mode == SEND
        val transportActive = seqIsRunning || arpNoteCount > 0
        if (clockMode == KerfMidiClockMode.SEND) {
            if (transportActive && !clockOutWasRunning) {
                clockOutWasRunning = true
                clockOutAccum = 0.0
                emitMidiOut(MIDI_OUT_KIND_START shl 24)
            }
            if (transportActive) {
                if (clockOutAccum <= 0.0) {
                    emitMidiOut(MIDI_OUT_KIND_CLOCK shl 24)
                    clockOutAccum += (sampleRate * 60.0) / (max(40.0, activeBpm) * 24.0)
                }
                clockOutAccum -= 1.0
            } else if (clockOutWasRunning) {
                clockOutWasRunning = false
                flushActiveMidiOutGates()
                emitMidiOut(MIDI_OUT_KIND_STOP shl 24)
            }
        } else if (clockOutWasRunning) {
            clockOutWasRunning = false
            emitMidiOut(MIDI_OUT_KIND_STOP shl 24)
        }

        lfoPhase += (0.18 + smoothDrift * 0.55) / sampleRate
        if (lfoPhase >= 1.0) lfoPhase -= 1.0
        val bendSemi = Float.fromBits(pitchBendBits.get()).toDouble()
        val bendMult = if (bendSemi == 0.0) 1.0 else 2.0.pow(bendSemi / 12.0)
        val driftDetune = (1.0 + (0.002 + smoothDrift * 0.011) * sin(lfoPhase * 2.0 * PI)) * bendMult

        // STRIKE controls attack punch & brightness; DECAY independently controls note tail length (60ms .. 3.2s)
        val isHairMode = family == KerfWaveFamily.HAIR
        val isEightBitMode = family == KerfWaveFamily.EIGHT_BIT
        val isDirectEngine = isHairMode || isEightBitMode
        val attackSec = if (isDirectEngine) 0.003 else (0.060 - smoothStrike * 0.057)
        val attackRate = 1.0 / max(1.0, attackSec * sampleRate)
        val decaySec = 0.06 + (smoothDecay * smoothDecay) * 3.14
        val decayCoeff = exp(-1.0 / max(200.0, decaySec * sampleRate))
        val holdDecayCoeff = exp(-1.0 / max(400.0, (0.45 + smoothDecay * 3.8) * sampleRate))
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
                v.env *= if (v.heldByMidi) holdDecayCoeff else decayCoeff
                if (v.env < 0.0005) {
                    v.active = false
                    v.env = 0.0
                    continue
                }
            }

            var sig: Double
            if (isHairMode) {
                val fNote = v.freqHz * bendMult
                val sample = evalPlaitsVoice(
                    v = v,
                    engine = plaitsEngine,
                    freq = fNote,
                    h = smoothStrike,
                    t = smoothBore,
                    m = smoothDrift,
                )
                v.exciterEnv *= exciterDecay
                sig = sample * v.env * v.velocity
            } else if (isEightBitMode) {
                val fNote = v.freqHz * bendMult
                val sample = evalEightBitVoice(
                    v = v,
                    engine = eightBitEngine,
                    freq = fNote,
                    p1 = smoothStrike,
                    p2 = smoothBore,
                    p3 = smoothDrift,
                )
                v.exciterEnv *= exciterDecay
                sig = sample * v.env * v.velocity
            } else {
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
                sig = (wA * 0.68 + wB * 0.32 + ex) * v.env * v.velocity
            }

            if (v.cutActive) {
                v.cutPhase += 14.0 / sampleRate
                if (v.cutPhase >= 1.0) v.cutPhase -= 1.0
                if (v.cutPhase > 0.62) sig *= 0.12
            }

            dryL += sig * (0.5 - v.pan * 0.45)
            dryR += sig * (0.5 + v.pan * 0.45)
        }

        var mixL: Double
        var mixR: Double
        if (isDirectEngine) {
            mixL = dryL
            mixR = dryR
        } else {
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
            mixL = shapedL * (1.0 - boreMix * 0.42) + resL * boreMix
            mixR = shapedR * (1.0 - boreMix * 0.42) + resR * boreMix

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
        }

        // Reorderable 8-FX stereo rack
        fxChain.process(mixL, mixR)
        val fxL = fxChain.outLeft
        val fxR = fxChain.outRight

        val outL = BrownBandCurve.softLimit(fxL - dcX1L + 0.9985 * dcY1L)
        dcX1L = fxL
        dcY1L = outL
        val outR = BrownBandCurve.softLimit(fxR - dcX1R + 0.9985 * dcY1R)
        dcX1R = fxR
        dcY1R = outR

        lastLeft = outL * 0.92
        lastRight = outR * 0.92
    }
}
