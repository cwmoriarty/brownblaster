package com.cwmoriarty.brownblaster.audio

import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan
import kotlin.math.tanh

// MARK: - Sequencer Pattern Presets (Binary Matrix, Bach Fugues, Classic IDM)

data class KerfMelodyStep(
    val note: Int?,
    val bassNote: Int? = null,
    val velocity: Float = 0.85f,
    val morph: Boolean = false,
    val cut: Boolean = false,
)

enum class KerfPatternPreset(
    val displayName: String,
    val shortLabel: String,
    val lcdCode: String,
    val defaultBpm: Float,
    val stepsPerBeat: Double,
) {
    BINARY_MATRIX("Binary Matrix", "MATRIX", "bIn", 112f, 2.0),
    BACH_C_MINOR_FUGUE("Bach · C Min Fugue", "BWV 847", "bCH1", 94f, 4.0),
    BACH_LITTLE_G_MINOR("Bach · Little G Min", "BWV 578", "bCH2", 102f, 4.0),
    BACH_D_MINOR_TOCCATA("Bach · D Min Fugue", "BWV 565", "bCH3", 112f, 4.0),
    BACH_INVENTION_13("Bach · Inv. 13 A Min", "BWV 784", "bCH4", 104f, 4.0),
    APHEX_AVRIL("IDM · Avril 14th", "AVRIL", "Idn1", 78f, 4.0),
    APHEX_XTAL("IDM · Xtal", "XTAL", "Idn2", 126f, 4.0),
    APHEX_ALBERTO("IDM · Alberto", "ALBERTO", "Idn3", 94f, 4.0),
    APHEX_FLIM("IDM · Flim", "FLIM", "Idn4", 136f, 4.0),
    APHEX_HELIOSPHAN("IDM · Heliosphan", "HELIOS", "Idn5", 130f, 4.0);

    val melodySteps: List<KerfMelodyStep> by lazy {
        when (this) {
            BINARY_MATRIX -> emptyList()

            BACH_C_MINOR_FUGUE -> listOf(
                KerfMelodyStep(72, 48, 0.96f), KerfMelodyStep(71, null, 0.78f), KerfMelodyStep(72, null, 0.88f), KerfMelodyStep(67, null, 0.82f),
                KerfMelodyStep(68, null, 0.92f), KerfMelodyStep(72, null, 0.86f), KerfMelodyStep(71, null, 0.78f), KerfMelodyStep(72, null, 0.88f),
                KerfMelodyStep(74, 55, 0.95f), KerfMelodyStep(67, null, 0.80f), KerfMelodyStep(72, null, 0.88f), KerfMelodyStep(71, null, 0.78f),
                KerfMelodyStep(72, null, 0.90f), KerfMelodyStep(74, null, 0.86f), KerfMelodyStep(65, 53, 0.90f), KerfMelodyStep(67, null, 0.82f),
                KerfMelodyStep(68, 56, 0.94f), KerfMelodyStep(67, null, 0.82f), KerfMelodyStep(65, null, 0.84f), KerfMelodyStep(63, null, 0.88f),
                KerfMelodyStep(65, 53, 0.90f), KerfMelodyStep(63, null, 0.80f), KerfMelodyStep(62, null, 0.84f), KerfMelodyStep(60, null, 0.88f),
                KerfMelodyStep(62, 55, 0.94f), KerfMelodyStep(60, null, 0.82f), KerfMelodyStep(59, null, 0.86f), KerfMelodyStep(60, null, 0.90f),
                KerfMelodyStep(62, null, 0.86f), KerfMelodyStep(55, 43, 0.92f), KerfMelodyStep(60, 48, 0.95f), KerfMelodyStep(63, null, 0.82f),
            )

            BACH_LITTLE_G_MINOR -> listOf(
                KerfMelodyStep(67, 43, 0.98f), KerfMelodyStep(null), KerfMelodyStep(74, null, 0.94f), KerfMelodyStep(null),
                KerfMelodyStep(70, 46, 0.96f), KerfMelodyStep(null), KerfMelodyStep(69, null, 0.84f), KerfMelodyStep(67, null, 0.84f),
                KerfMelodyStep(70, 50, 0.92f), KerfMelodyStep(69, null, 0.82f), KerfMelodyStep(67, null, 0.84f), KerfMelodyStep(66, null, 0.86f),
                KerfMelodyStep(69, 50, 0.95f), KerfMelodyStep(null), KerfMelodyStep(62, 38, 0.92f), KerfMelodyStep(null),
                KerfMelodyStep(67, 43, 0.90f), KerfMelodyStep(62, null, 0.76f), KerfMelodyStep(69, null, 0.88f), KerfMelodyStep(62, null, 0.76f),
                KerfMelodyStep(70, 46, 0.92f), KerfMelodyStep(69, null, 0.80f), KerfMelodyStep(67, null, 0.82f), KerfMelodyStep(69, null, 0.84f),
                KerfMelodyStep(62, 50, 0.88f), KerfMelodyStep(67, null, 0.86f), KerfMelodyStep(62, null, 0.76f), KerfMelodyStep(69, null, 0.90f),
                KerfMelodyStep(62, null, 0.76f), KerfMelodyStep(70, 43, 0.94f), KerfMelodyStep(69, null, 0.84f), KerfMelodyStep(67, null, 0.90f),
            )

            BACH_D_MINOR_TOCCATA -> listOf(
                KerfMelodyStep(69, 38, 0.98f), KerfMelodyStep(67, null, 0.84f), KerfMelodyStep(69, null, 0.96f), KerfMelodyStep(null),
                KerfMelodyStep(null), KerfMelodyStep(null), KerfMelodyStep(67, null, 0.88f), KerfMelodyStep(65, null, 0.86f),
                KerfMelodyStep(64, 45, 0.88f), KerfMelodyStep(62, null, 0.86f), KerfMelodyStep(61, null, 0.92f), KerfMelodyStep(null),
                KerfMelodyStep(62, 38, 0.98f), KerfMelodyStep(null), KerfMelodyStep(null), KerfMelodyStep(null),
                KerfMelodyStep(69, 50, 0.92f), KerfMelodyStep(67, null, 0.78f), KerfMelodyStep(69, null, 0.90f), KerfMelodyStep(65, null, 0.80f),
                KerfMelodyStep(69, 45, 0.92f), KerfMelodyStep(64, null, 0.78f), KerfMelodyStep(69, null, 0.90f), KerfMelodyStep(62, null, 0.82f),
                KerfMelodyStep(69, 45, 0.92f), KerfMelodyStep(61, null, 0.80f), KerfMelodyStep(69, null, 0.90f), KerfMelodyStep(62, null, 0.84f),
                KerfMelodyStep(69, 50, 0.92f), KerfMelodyStep(64, null, 0.82f), KerfMelodyStep(65, null, 0.88f), KerfMelodyStep(67, null, 0.90f),
            )

            BACH_INVENTION_13 -> listOf(
                KerfMelodyStep(null, 45, 0.88f), KerfMelodyStep(64, null, 0.84f), KerfMelodyStep(69, null, 0.90f), KerfMelodyStep(72, null, 0.94f),
                KerfMelodyStep(71, 44, 0.92f), KerfMelodyStep(64, null, 0.80f), KerfMelodyStep(71, null, 0.88f), KerfMelodyStep(74, null, 0.94f),
                KerfMelodyStep(72, 45, 0.94f), KerfMelodyStep(76, null, 0.92f), KerfMelodyStep(68, 52, 0.90f), KerfMelodyStep(76, null, 0.88f),
                KerfMelodyStep(69, 57, 0.95f), KerfMelodyStep(64, null, 0.80f), KerfMelodyStep(60, null, 0.82f), KerfMelodyStep(64, null, 0.84f),
                KerfMelodyStep(65, 50, 0.94f), KerfMelodyStep(69, null, 0.86f), KerfMelodyStep(74, null, 0.92f), KerfMelodyStep(77, null, 0.96f),
                KerfMelodyStep(76, 52, 0.92f), KerfMelodyStep(74, null, 0.86f), KerfMelodyStep(72, null, 0.88f), KerfMelodyStep(71, null, 0.84f),
                KerfMelodyStep(72, 45, 0.94f), KerfMelodyStep(69, null, 0.86f), KerfMelodyStep(68, 40, 0.90f), KerfMelodyStep(71, null, 0.88f),
                KerfMelodyStep(69, 45, 0.96f), KerfMelodyStep(64, null, 0.82f), KerfMelodyStep(60, null, 0.80f), KerfMelodyStep(57, null, 0.86f),
            )

            APHEX_AVRIL -> listOf(
                KerfMelodyStep(68, 44, 0.84f), KerfMelodyStep(null), KerfMelodyStep(75, 51, 0.90f), KerfMelodyStep(null),
                KerfMelodyStep(72, 56, 0.86f), KerfMelodyStep(null), KerfMelodyStep(70, null, 0.78f), KerfMelodyStep(68, null, 0.76f),
                KerfMelodyStep(65, 41, 0.86f), KerfMelodyStep(null), KerfMelodyStep(72, 48, 0.88f), KerfMelodyStep(null),
                KerfMelodyStep(68, 53, 0.84f), KerfMelodyStep(null), KerfMelodyStep(null), KerfMelodyStep(null),
                KerfMelodyStep(61, 37, 0.82f), KerfMelodyStep(null), KerfMelodyStep(68, 44, 0.88f), KerfMelodyStep(null),
                KerfMelodyStep(65, 49, 0.84f), KerfMelodyStep(null), KerfMelodyStep(63, null, 0.76f), KerfMelodyStep(61, null, 0.74f),
                KerfMelodyStep(63, 39, 0.86f), KerfMelodyStep(null), KerfMelodyStep(70, 46, 0.90f), KerfMelodyStep(null),
                KerfMelodyStep(67, 51, 0.84f), KerfMelodyStep(null), KerfMelodyStep(63, null, 0.78f), KerfMelodyStep(null),
            )

            APHEX_XTAL -> listOf(
                KerfMelodyStep(73, 42, 0.92f, morph = true), KerfMelodyStep(null), KerfMelodyStep(null, 54, 0.74f), KerfMelodyStep(69, null, 0.84f),
                KerfMelodyStep(null), KerfMelodyStep(71, null, 0.86f), KerfMelodyStep(null, 42, 0.76f), KerfMelodyStep(66, null, 0.88f),
                KerfMelodyStep(null, 38, 0.80f), KerfMelodyStep(null), KerfMelodyStep(69, 50, 0.88f), KerfMelodyStep(null),
                KerfMelodyStep(71, null, 0.90f, morph = true), KerfMelodyStep(null), KerfMelodyStep(73, 40, 0.92f), KerfMelodyStep(null),
                KerfMelodyStep(76, 45, 0.96f, morph = true), KerfMelodyStep(null), KerfMelodyStep(null, 57, 0.75f), KerfMelodyStep(73, null, 0.86f),
                KerfMelodyStep(null), KerfMelodyStep(71, null, 0.84f), KerfMelodyStep(null, 40, 0.76f), KerfMelodyStep(69, null, 0.86f),
                KerfMelodyStep(null, 42, 0.80f), KerfMelodyStep(null), KerfMelodyStep(66, 49, 0.88f), KerfMelodyStep(null),
                KerfMelodyStep(64, 54, 0.82f), KerfMelodyStep(null), KerfMelodyStep(66, null, 0.88f), KerfMelodyStep(null),
            )

            APHEX_ALBERTO -> listOf(
                KerfMelodyStep(72, 41, 0.94f), KerfMelodyStep(null), KerfMelodyStep(null), KerfMelodyStep(68, 41, 0.86f),
                KerfMelodyStep(null), KerfMelodyStep(null, 48, 0.78f), KerfMelodyStep(67, null, 0.88f, morph = true), KerfMelodyStep(null),
                KerfMelodyStep(65, 37, 0.90f), KerfMelodyStep(null), KerfMelodyStep(68, null, 0.84f), KerfMelodyStep(null, 37, 0.76f),
                KerfMelodyStep(67, null, 0.86f), KerfMelodyStep(null, 44, 0.78f), KerfMelodyStep(null), KerfMelodyStep(null),
                KerfMelodyStep(70, 39, 0.94f), KerfMelodyStep(null), KerfMelodyStep(null), KerfMelodyStep(67, 39, 0.86f),
                KerfMelodyStep(null), KerfMelodyStep(null, 46, 0.78f), KerfMelodyStep(65, null, 0.88f, morph = true), KerfMelodyStep(null),
                KerfMelodyStep(63, 41, 0.90f), KerfMelodyStep(null), KerfMelodyStep(67, 48, 0.84f), KerfMelodyStep(null),
                KerfMelodyStep(65, 41, 0.88f, cut = true), KerfMelodyStep(null), KerfMelodyStep(null), KerfMelodyStep(null),
            )

            APHEX_FLIM -> listOf(
                KerfMelodyStep(67, 51, 0.90f), KerfMelodyStep(70, null, 0.82f), KerfMelodyStep(75, null, 0.88f), KerfMelodyStep(77, null, 0.84f),
                KerfMelodyStep(79, null, 0.94f, morph = true), KerfMelodyStep(null), KerfMelodyStep(77, null, 0.82f), KerfMelodyStep(75, null, 0.84f),
                KerfMelodyStep(74, 46, 0.90f), KerfMelodyStep(70, null, 0.80f), KerfMelodyStep(65, null, 0.78f), KerfMelodyStep(70, null, 0.82f),
                KerfMelodyStep(74, null, 0.90f), KerfMelodyStep(null), KerfMelodyStep(72, null, 0.84f), KerfMelodyStep(70, null, 0.82f),
                KerfMelodyStep(72, 48, 0.92f), KerfMelodyStep(67, null, 0.80f), KerfMelodyStep(63, null, 0.78f), KerfMelodyStep(67, null, 0.82f),
                KerfMelodyStep(72, null, 0.88f), KerfMelodyStep(74, null, 0.86f), KerfMelodyStep(75, null, 0.92f, morph = true), KerfMelodyStep(null),
                KerfMelodyStep(70, 44, 0.88f), KerfMelodyStep(68, null, 0.82f), KerfMelodyStep(67, null, 0.84f), KerfMelodyStep(65, null, 0.80f),
                KerfMelodyStep(67, 46, 0.90f), KerfMelodyStep(null), KerfMelodyStep(63, null, 0.82f), KerfMelodyStep(null),
            )

            APHEX_HELIOSPHAN -> listOf(
                KerfMelodyStep(74, 38, 0.96f, morph = true), KerfMelodyStep(69, null, 0.78f), KerfMelodyStep(65, null, 0.80f), KerfMelodyStep(69, 50, 0.86f),
                KerfMelodyStep(72, null, 0.92f), KerfMelodyStep(69, null, 0.78f), KerfMelodyStep(65, 38, 0.84f), KerfMelodyStep(67, null, 0.82f),
                KerfMelodyStep(69, 36, 0.94f), KerfMelodyStep(65, null, 0.78f), KerfMelodyStep(62, null, 0.80f), KerfMelodyStep(65, 48, 0.86f),
                KerfMelodyStep(67, null, 0.90f, cut = true), KerfMelodyStep(65, null, 0.78f), KerfMelodyStep(64, 36, 0.84f), KerfMelodyStep(67, null, 0.82f),
                KerfMelodyStep(70, 34, 0.96f, morph = true), KerfMelodyStep(65, null, 0.78f), KerfMelodyStep(62, null, 0.80f), KerfMelodyStep(65, 46, 0.86f),
                KerfMelodyStep(69, null, 0.92f), KerfMelodyStep(65, null, 0.78f), KerfMelodyStep(60, 33, 0.84f), KerfMelodyStep(65, null, 0.82f),
                KerfMelodyStep(67, 31, 0.94f), KerfMelodyStep(64, null, 0.78f), KerfMelodyStep(60, null, 0.80f), KerfMelodyStep(64, 43, 0.86f),
                KerfMelodyStep(69, null, 0.94f, cut = true), KerfMelodyStep(67, null, 0.82f), KerfMelodyStep(64, 33, 0.84f), KerfMelodyStep(61, null, 0.88f),
            )
        }
    }

    companion object {
        fun fromOrdinal(ord: Int): KerfPatternPreset = entries.getOrElse(ord) { BINARY_MATRIX }
    }
}

// MARK: - 8 Reorderable FX Units (3 Knobs Each)

enum class KerfFXType(
    val displayName: String,
    val shortCode: String,
    val knob1: String,
    val knob2: String,
    val knob3: String,
    val defaultEnabled: Boolean,
    val defaultP1: Float,
    val defaultP2: Float,
    val defaultP3: Float,
) {
    DISTORTION("Distortion", "DIST", "DRIVE", "TONE", "MIX", false, 0.45f, 0.62f, 0.55f),
    REVERB("Reverb", "REVB", "DECAY", "DAMP", "MIX", true, 0.52f, 0.42f, 0.28f),
    REVERSE_BLOOM("Reverse Bloom", "BLOM", "SWELL", "SIZE", "MIX", false, 0.58f, 0.64f, 0.46f),
    DELAY("Delay", "DLAY", "TIME", "FDBK", "MIX", false, 0.44f, 0.42f, 0.34f),
    PHASER("Phaser", "PHSR", "RATE", "DEPTH", "FDBK", false, 0.34f, 0.68f, 0.46f),
    FLANGER("Flanger", "FLNG", "RATE", "DEPTH", "FDBK", false, 0.28f, 0.60f, 0.42f),
    BITCRUSH("Bitcrush", "CRSH", "BITS", "RATE", "MIX", false, 0.42f, 0.36f, 0.55f),
    CHORUS("Chorus", "CHOR", "RATE", "DEPTH", "MIX", false, 0.36f, 0.58f, 0.45f);
}

data class KerfFXSlotState(
    val type: KerfFXType,
    val isEnabled: Boolean,
    val p1: Float,
    val p2: Float,
    val p3: Float,
) {
    fun withKnob(knob: Int, value: Float): KerfFXSlotState {
        val c = value.coerceIn(0f, 1f)
        return when (knob) {
            0 -> copy(p1 = c)
            1 -> copy(p2 = c)
            else -> copy(p3 = c)
        }
    }

    companion object {
        fun defaults(): List<KerfFXSlotState> = KerfFXType.entries.map { fx ->
            KerfFXSlotState(
                type = fx,
                isEnabled = fx.defaultEnabled,
                p1 = fx.defaultP1,
                p2 = fx.defaultP2,
                p3 = fx.defaultP3,
            )
        }
    }
}

// MARK: - Complete Bluetooth MIDI CC Target Map (All Synth + FX Parameters)

enum class KerfMidiTarget(
    val displayName: String,
    val defaultCC: Int,
    val isFx: Boolean = false,
) {
    VOLUME("Master Volume", 7),
    STRIKE("Strike", 74),
    BORE("Bore", 71),
    DRIFT("Drift (Mod)", 1),
    BPM("Tempo (BPM)", 20),
    WAVE_FAMILY("Wave Family", 21),
    SCALE("Scale", 22),
    PATTERN("Sequencer Pattern", 23),
    SEQUENCER_RUN("Sequencer Run", 24),
    BLOCK_SCULPT_POS("Carve Position X", 25),
    BLOCK_SCULPT_DEPTH("Carve Depth Y", 26),

    FX_DISTORTION_ON("Distortion On/Off", 30, true),
    FX_DISTORTION_P1("Distortion Drive", 31, true),
    FX_DISTORTION_P2("Distortion Tone", 32, true),
    FX_DISTORTION_P3("Distortion Mix", 33, true),
    FX_REVERB_ON("Reverb On/Off", 34, true),
    FX_REVERB_P1("Reverb Decay", 35, true),
    FX_REVERB_P2("Reverb Damp", 36, true),
    FX_REVERB_P3("Reverb Mix", 37, true),
    FX_REVERSE_BLOOM_ON("Reverse Bloom On/Off", 38, true),
    FX_REVERSE_BLOOM_P1("Reverse Bloom Swell", 39, true),
    FX_REVERSE_BLOOM_P2("Reverse Bloom Size", 40, true),
    FX_REVERSE_BLOOM_P3("Reverse Bloom Mix", 41, true),
    FX_DELAY_ON("Delay On/Off", 42, true),
    FX_DELAY_P1("Delay Time", 43, true),
    FX_DELAY_P2("Delay Feedback", 44, true),
    FX_DELAY_P3("Delay Mix", 45, true),
    FX_PHASER_ON("Phaser On/Off", 46, true),
    FX_PHASER_P1("Phaser Rate", 47, true),
    FX_PHASER_P2("Phaser Depth", 48, true),
    FX_PHASER_P3("Phaser Feedback", 49, true),
    FX_FLANGER_ON("Flanger On/Off", 50, true),
    FX_FLANGER_P1("Flanger Rate", 51, true),
    FX_FLANGER_P2("Flanger Depth", 52, true),
    FX_FLANGER_P3("Flanger Feedback", 53, true),
    FX_BITCRUSH_ON("Bitcrush On/Off", 54, true),
    FX_BITCRUSH_P1("Bitcrush Bits", 55, true),
    FX_BITCRUSH_P2("Bitcrush Rate", 56, true),
    FX_BITCRUSH_P3("Bitcrush Mix", 57, true),
    FX_CHORUS_ON("Chorus On/Off", 58, true),
    FX_CHORUS_P1("Chorus Rate", 59, true),
    FX_CHORUS_P2("Chorus Depth", 60, true),
    FX_CHORUS_P3("Chorus Mix", 61, true);
}

// MARK: - Lock-Free Real-Time 8-FX Stereo Chain Processor

private class FXCombFilter(length: Int) {
    private val buf = DoubleArray(max(16, length))
    private var idx = 0
    private var filterStore = 0.0

    fun clear() {
        buf.fill(0.0)
        idx = 0
        filterStore = 0.0
    }

    fun process(x: Double, feedback: Double, damp: Double): Double {
        val out = buf[idx]
        filterStore = out * (1.0 - damp) + filterStore * damp
        buf[idx] = x + filterStore * feedback
        idx++
        if (idx >= buf.size) idx = 0
        return out
    }
}

private class FXAllpassDelay(length: Int) {
    private val buf = DoubleArray(max(8, length))
    private var idx = 0

    fun clear() {
        buf.fill(0.0)
        idx = 0
    }

    fun process(x: Double, coeff: Double = 0.5): Double {
        val delayed = buf[idx]
        val v = x + delayed * coeff
        buf[idx] = v
        idx++
        if (idx >= buf.size) idx = 0
        return delayed - v * coeff
    }
}

private class FXDelayLine(minSamples: Int) {
    private val size: Int
    private val mask: Int
    private val buf: DoubleArray
    private var writeIdx = 0

    init {
        var n = 64
        while (n < minSamples) n = n shl 1
        size = n
        mask = n - 1
        buf = DoubleArray(n)
    }

    fun clear() {
        buf.fill(0.0)
        writeIdx = 0
    }

    fun write(x: Double) {
        buf[writeIdx] = x
        writeIdx = (writeIdx + 1) and mask
    }

    fun read(delaySamples: Double): Double {
        val clamped = delaySamples.coerceIn(1.0, (size - 2).toDouble())
        val pos = writeIdx.toDouble() - clamped
        val i0 = floor(pos).toInt() and mask
        val i1 = (i0 + 1) and mask
        val frac = pos - floor(pos)
        return buf[i0] * (1.0 - frac) + buf[i1] * frac
    }
}

/**
 * Lock-free 8-slot reorderable stereo FX rack processed directly on the real-time audio thread.
 * Zero heap allocations per frame.
 */
class KerfFXChain(
    val sampleRate: Double = BrownBandCurve.SAMPLE_RATE,
) {
    companion object {
        val FX_COUNT = KerfFXType.entries.size
    }

    private val orderAtoms = AtomicIntegerArray(FX_COUNT)
    private val enabledAtoms = AtomicIntegerArray(FX_COUNT)
    private val paramAtoms = AtomicIntegerArray(FX_COUNT * 3)
    private val smoothParams = DoubleArray(FX_COUNT * 3)

    private var distToneL = 0.0
    private var distToneR = 0.0

    private val revCombsL: Array<FXCombFilter>
    private val revCombsR: Array<FXCombFilter>
    private val revApL: Array<FXAllpassDelay>
    private val revApR: Array<FXAllpassDelay>

    private val bloomSize: Int
    private val bloomMask: Int
    private val bloomBufL: DoubleArray
    private val bloomBufR: DoubleArray
    private var bloomWriteIdx = 0
    private var bloomGrainPhase = 0.0
    private val bloomApL: Array<FXAllpassDelay>
    private val bloomApR: Array<FXAllpassDelay>
    private var bloomFbL = 0.0
    private var bloomFbR = 0.0
    private var bloomLpL = 0.0
    private var bloomLpR = 0.0

    private val delayLineL = FXDelayLine((sampleRate * 1.1).toInt())
    private val delayLineR = FXDelayLine((sampleRate * 1.1).toInt())
    private var delayLpL = 0.0
    private var delayLpR = 0.0

    private var phaserPhase = 0.0
    private val phaserStateL = DoubleArray(6)
    private val phaserStateR = DoubleArray(6)
    private var phaserFbL = 0.0
    private var phaserFbR = 0.0

    private val flangerLineL = FXDelayLine((sampleRate * 0.03).toInt())
    private val flangerLineR = FXDelayLine((sampleRate * 0.03).toInt())
    private var flangerPhase = 0.0

    private var crushCounter = 0.0
    private var crushHoldL = 0.0
    private var crushHoldR = 0.0

    private val chorusLineL = FXDelayLine((sampleRate * 0.06).toInt())
    private val chorusLineR = FXDelayLine((sampleRate * 0.06).toInt())
    private var chorusPhase = 0.0

    @JvmField var outLeft = 0.0
    @JvmField var outRight = 0.0

    init {
        for (fx in KerfFXType.entries) {
            val idx = fx.ordinal
            orderAtoms.set(idx, idx)
            enabledAtoms.set(idx, if (fx.defaultEnabled) 1 else 0)
            paramAtoms.set(idx * 3 + 0, fx.defaultP1.toRawBits())
            paramAtoms.set(idx * 3 + 1, fx.defaultP2.toRawBits())
            paramAtoms.set(idx * 3 + 2, fx.defaultP3.toRawBits())
            smoothParams[idx * 3 + 0] = fx.defaultP1.toDouble()
            smoothParams[idx * 3 + 1] = fx.defaultP2.toDouble()
            smoothParams[idx * 3 + 2] = fx.defaultP3.toDouble()
        }

        val srScale = sampleRate / 44_100.0
        revCombsL = arrayOf(1116, 1188, 1277, 1356).map { FXCombFilter((it * srScale).toInt()) }.toTypedArray()
        revCombsR = arrayOf(1139, 1211, 1300, 1379).map { FXCombFilter((it * srScale).toInt()) }.toTypedArray()
        revApL = arrayOf(556, 441).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()
        revApR = arrayOf(579, 464).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()

        var bSize = 1024
        while (bSize < (sampleRate * 1.8).toInt()) bSize = bSize shl 1
        bloomSize = bSize
        bloomMask = bSize - 1
        bloomBufL = DoubleArray(bSize)
        bloomBufR = DoubleArray(bSize)
        bloomApL = arrayOf(313, 617, 941).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()
        bloomApR = arrayOf(337, 643, 977).map { FXAllpassDelay((it * srScale).toInt()) }.toTypedArray()
    }

    fun syncSlots(slots: List<KerfFXSlotState>) {
        val count = min(slots.size, FX_COUNT)
        for (i in 0 until count) {
            val s = slots[i]
            val idx = s.type.ordinal
            orderAtoms.set(i, idx)
            enabledAtoms.set(idx, if (s.isEnabled) 1 else 0)
            paramAtoms.set(idx * 3 + 0, s.p1.coerceIn(0f, 1f).toRawBits())
            paramAtoms.set(idx * 3 + 1, s.p2.coerceIn(0f, 1f).toRawBits())
            paramAtoms.set(idx * 3 + 2, s.p3.coerceIn(0f, 1f).toRawBits())
        }
    }

    fun setOrder(types: List<KerfFXType>) {
        val count = min(types.size, FX_COUNT)
        for (i in 0 until count) {
            orderAtoms.set(i, types[i].ordinal)
        }
    }

    fun setEnabled(type: KerfFXType, enabled: Boolean) {
        enabledAtoms.set(type.ordinal, if (enabled) 1 else 0)
    }

    fun setParam(type: KerfFXType, knob: Int, value: Float) {
        if (knob !in 0..2) return
        paramAtoms.set(type.ordinal * 3 + knob, value.coerceIn(0f, 1f).toRawBits())
    }

    fun clearAudioState() {
        distToneL = 0.0; distToneR = 0.0
        for (c in revCombsL) c.clear()
        for (c in revCombsR) c.clear()
        for (a in revApL) a.clear()
        for (a in revApR) a.clear()
        bloomBufL.fill(0.0); bloomBufR.fill(0.0)
        bloomWriteIdx = 0; bloomGrainPhase = 0.0
        bloomFbL = 0.0; bloomFbR = 0.0; bloomLpL = 0.0; bloomLpR = 0.0
        for (a in bloomApL) a.clear()
        for (a in bloomApR) a.clear()
        delayLineL.clear(); delayLineR.clear()
        delayLpL = 0.0; delayLpR = 0.0
        phaserStateL.fill(0.0); phaserStateR.fill(0.0)
        phaserFbL = 0.0; phaserFbR = 0.0
        flangerLineL.clear(); flangerLineR.clear()
        crushCounter = 0.0; crushHoldL = 0.0; crushHoldR = 0.0
        chorusLineL.clear(); chorusLineR.clear()
    }

    fun process(inL: Double, inR: Double) {
        var l = inL
        var r = inR

        for (slot in 0 until FX_COUNT) {
            val fxIdx = orderAtoms.get(slot)
            if (fxIdx !in 0 until FX_COUNT) continue
            if (enabledAtoms.get(fxIdx) == 0) continue

            val base = fxIdx * 3
            val t0 = Float.fromBits(paramAtoms.get(base + 0)).toDouble()
            val t1 = Float.fromBits(paramAtoms.get(base + 1)).toDouble()
            val t2 = Float.fromBits(paramAtoms.get(base + 2)).toDouble()
            smoothParams[base + 0] += (t0 - smoothParams[base + 0]) * 0.002
            smoothParams[base + 1] += (t1 - smoothParams[base + 1]) * 0.002
            smoothParams[base + 2] += (t2 - smoothParams[base + 2]) * 0.002
            val p1 = smoothParams[base + 0]
            val p2 = smoothParams[base + 1]
            val p3 = smoothParams[base + 2]

            when (fxIdx) {
                KerfFXType.DISTORTION.ordinal -> {
                    val drive = 1.0 + p1 * 17.0
                    val normDiv = tanh(max(1.0, drive * 0.55))
                    val shapedL = tanh(l * drive + 0.14 * l * l * drive * 0.25) / normDiv
                    val shapedR = tanh(r * drive + 0.14 * r * r * drive * 0.25) / normDiv
                    val lpCoeff = 0.05 + p2 * p2 * 0.85
                    distToneL += (shapedL - distToneL) * lpCoeff
                    distToneR += (shapedR - distToneR) * lpCoeff
                    l = l * (1.0 - p3) + distToneL * p3
                    r = r * (1.0 - p3) + distToneR * p3
                }

                KerfFXType.REVERB.ordinal -> {
                    val fb = 0.62 + p1 * 0.31
                    val damp = 0.12 + p2 * 0.68
                    val monoIn = (l + r) * 0.35
                    var sumL = 0.0
                    var sumR = 0.0
                    for (c in 0 until 4) {
                        sumL += revCombsL[c].process(monoIn, fb, damp)
                        sumR += revCombsR[c].process(monoIn, fb, damp)
                    }
                    sumL *= 0.28
                    sumR *= 0.28
                    for (a in 0 until 2) {
                        sumL = revApL[a].process(sumL, 0.5)
                        sumR = revApR[a].process(sumR, 0.5)
                    }
                    l = l * (1.0 - p3 * 0.45) + sumL * p3
                    r = r * (1.0 - p3 * 0.45) + sumR * p3
                }

                KerfFXType.REVERSE_BLOOM.ordinal -> {
                    val fbGain = 0.18 + p2 * 0.52
                    bloomBufL[bloomWriteIdx] = tanh(l * 0.72 + bloomFbR * fbGain)
                    bloomBufR[bloomWriteIdx] = tanh(r * 0.72 + bloomFbL * fbGain)

                    val grainSamples = sampleRate * (0.16 + p1 * 0.68)
                    bloomGrainPhase += 1.0 / grainSamples
                    if (bloomGrainPhase >= 1.0) bloomGrainPhase -= 1.0

                    val phaseA = bloomGrainPhase
                    val phaseB = if (phaseA >= 0.5) phaseA - 0.5 else phaseA + 0.5
                    val idxA = (bloomWriteIdx - (8.0 + phaseA * grainSamples).toInt()) and bloomMask
                    val idxB = (bloomWriteIdx - (8.0 + phaseB * grainSamples).toInt()) and bloomMask
                    val winA = 0.5 - 0.5 * cos(phaseA * 2.0 * PI)
                    val winB = 0.5 - 0.5 * cos(phaseB * 2.0 * PI)

                    var revL = bloomBufL[idxA] * winA + bloomBufL[idxB] * winB
                    var revR = bloomBufR[idxA] * winA + bloomBufR[idxB] * winB
                    val diffG = 0.42 + p2 * 0.24
                    for (a in 0 until 3) {
                        revL = bloomApL[a].process(revL, diffG)
                        revR = bloomApR[a].process(revR, diffG)
                    }
                    bloomLpL += (revL - bloomLpL) * 0.34
                    bloomLpR += (revR - bloomLpR) * 0.34
                    bloomFbL = bloomLpL
                    bloomFbR = bloomLpR
                    bloomWriteIdx = (bloomWriteIdx + 1) and bloomMask

                    l = l * (1.0 - p3 * 0.42) + bloomLpL * p3 * 1.15
                    r = r * (1.0 - p3 * 0.42) + bloomLpR * p3 * 1.15
                }

                KerfFXType.DELAY.ordinal -> {
                    val delaySecL = 0.045 + p1 * 0.775
                    val delaySecR = delaySecL * 0.75
                    val tapL = delayLineL.read(delaySecL * sampleRate)
                    val tapR = delayLineR.read(delaySecR * sampleRate)
                    delayLpL += (tapL - delayLpL) * 0.38
                    delayLpR += (tapR - delayLpR) * 0.38
                    val fb = p2 * 0.80
                    delayLineL.write(tanh(l + delayLpR * fb))
                    delayLineR.write(tanh(r + delayLpL * fb))
                    l = l * (1.0 - p3 * 0.35) + tapL * p3
                    r = r * (1.0 - p3 * 0.35) + tapR * p3
                }

                KerfFXType.PHASER.ordinal -> {
                    val rateHz = 0.08 + p1 * p1 * 5.4
                    phaserPhase += rateHz / sampleRate
                    if (phaserPhase >= 1.0) phaserPhase -= 1.0
                    val lfoL = 0.5 + 0.5 * sin(phaserPhase * 2.0 * PI)
                    val lfoR = 0.5 + 0.5 * cos(phaserPhase * 2.0 * PI)
                    val fL = 180.0 + lfoL * (2400.0 * p2 + 240.0)
                    val fR = 180.0 + lfoR * (2400.0 * p2 + 240.0)
                    val tL = tan(PI * min(fL / sampleRate, 0.42))
                    val tR = tan(PI * min(fR / sampleRate, 0.42))
                    val kL = (tL - 1.0) / (tL + 1.0)
                    val kR = (tR - 1.0) / (tR + 1.0)
                    val fb = p3 * 0.72
                    var yL = tanh(l + phaserFbL * fb)
                    var yR = tanh(r + phaserFbR * fb)
                    for (s in 0 until 6) {
                        val nextL = kL * yL + phaserStateL[s]
                        phaserStateL[s] = yL - kL * nextL
                        yL = nextL

                        val nextR = kR * yR + phaserStateR[s]
                        phaserStateR[s] = yR - kR * nextR
                        yR = nextR
                    }
                    phaserFbL = yL
                    phaserFbR = yR
                    val mix = 0.25 + p2 * 0.50
                    l = l * (1.0 - mix * 0.4) + yL * mix
                    r = r * (1.0 - mix * 0.4) + yR * mix
                }

                KerfFXType.FLANGER.ordinal -> {
                    val rateHz = 0.06 + p1 * p1 * 4.2
                    flangerPhase += rateHz / sampleRate
                    if (flangerPhase >= 1.0) flangerPhase -= 1.0
                    val lfoL = 0.5 + 0.5 * sin(flangerPhase * 2.0 * PI)
                    val lfoR = 0.5 + 0.5 * sin((flangerPhase + 0.25) * 2.0 * PI)
                    val tapL = flangerLineL.read((0.0005 + lfoL * p2 * 0.0075) * sampleRate)
                    val tapR = flangerLineR.read((0.0005 + lfoR * p2 * 0.0075) * sampleRate)
                    val fb = (p3 * 1.44) - 0.72
                    flangerLineL.write(tanh(l + tapL * fb))
                    flangerLineR.write(tanh(r + tapR * fb))
                    l = l * 0.65 + tapL * 0.55
                    r = r * 0.65 + tapR * 0.55
                }

                KerfFXType.BITCRUSH.ordinal -> {
                    val holdPeriod = 1.0 + p2 * p2 * 35.0
                    crushCounter += 1.0
                    if (crushCounter >= holdPeriod) {
                        crushCounter -= holdPeriod
                        val bits = 16.0 - p1 * 13.8
                        val levels = 2.0.pow(bits) * 0.5
                        crushHoldL = floor(l * levels + 0.5) / levels
                        crushHoldR = floor(r * levels + 0.5) / levels
                    }
                    l = l * (1.0 - p3) + crushHoldL * p3
                    r = r * (1.0 - p3) + crushHoldR * p3
                }

                KerfFXType.CHORUS.ordinal -> {
                    val rateHz = 0.15 + p1 * 3.8
                    chorusPhase += rateHz / sampleRate
                    if (chorusPhase >= 1.0) chorusPhase -= 1.0
                    val lfoL = 0.5 + 0.5 * sin(chorusPhase * 2.0 * PI)
                    val lfoR = 0.5 + 0.5 * cos(chorusPhase * 2.0 * PI)
                    val tapL = chorusLineL.read((0.008 + lfoL * p2 * 0.014) * sampleRate)
                    val tapR = chorusLineR.read((0.009 + lfoR * p2 * 0.014) * sampleRate)
                    chorusLineL.write(l)
                    chorusLineR.write(r)
                    l = l * (1.0 - p3 * 0.45) + tapL * p3
                    r = r * (1.0 - p3 * 0.45) + tapR * p3
                }
            }
        }

        outLeft = if (l.isFinite()) l else 0.0
        outRight = if (r.isFinite()) r else 0.0
    }
}
