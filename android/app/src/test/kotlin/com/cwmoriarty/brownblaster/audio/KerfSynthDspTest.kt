package com.cwmoriarty.brownblaster.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin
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
    fun all100PatternsAll16PlaitsEnginesDecaySweepAndReorderedEightFxProduceBalancedFiniteAudio() {
        val all = KerfPatternPreset.entries
        val bach = KerfPatternPreset.presetsIn(KerfPatternCategory.BACH)
        assertEquals("Expected 100 total patterns", 100, all.size)
        assertEquals("Expected 32 BWV melodies", 32, bach.size)
        assertEquals("Expected 32 unique BWV labels", 32, bach.map { it.shortLabel }.toSet().size)
        for (b in bach) {
            assertTrue("Expected BWV label in BACH, got ${b.shortLabel}", b.shortLabel.startsWith("BWV "))
        }
        assertEquals("Expected 16 IDM·TEC patterns", 16, KerfPatternPreset.presetsIn(KerfPatternCategory.IDM).size)
        assertEquals("Expected 27 VGM/Atari patterns", 27, KerfPatternPreset.presetsIn(KerfPatternCategory.GAMES).size)
        assertEquals("Expected 16 PC patterns", 16, KerfPatternPreset.presetsIn(KerfPatternCategory.PC).size)
        assertEquals("Expected 9 TV patterns", 9, KerfPatternPreset.presetsIn(KerfPatternCategory.TV).size)
        assertEquals("VGM", KerfPatternCategory.GAMES.label)
        assertEquals("IDM·TEC", KerfPatternCategory.IDM.label)
        assertEquals("PC", KerfPatternCategory.PC.label)

        val vgmLabels = KerfPatternPreset.presetsIn(KerfPatternCategory.GAMES).map { it.shortLabel }.toSet()
        for (atari in listOf("PITFALL2", "FROGGER", "MOON PTR", "DIG DUG", "PAPERBOY", "MARBLE M", "GAUNTLET", "POLE POS")) {
            assertTrue("Missing Atari VGM melody: $atari", atari in vgmLabels)
        }
        assertTrue("DOOM should live in PC, not VGM", "DOOM" !in vgmLabels)

        val pcLabels = KerfPatternPreset.presetsIn(KerfPatternCategory.PC).map { it.shortLabel }.toSet()
        for (pc in listOf("DOOM", "KEEN 4", "DUKE 3D", "WOLF 3D", "ROTT", "RAPTOR", "COSMO", "CRYSTAL", "L. NINJA", "COMMANDO", "MONTY64", "GIANA64", "TURRICAN", "INTL KAR")) {
            assertTrue("Missing PC/Apogee/C64 melody: $pc", pc in pcLabels)
        }
        assertEquals("All 100 LCD codes must be unique", all.size, all.map { it.lcdCode }.toSet().size)

        val forbidden = listOf("Seinfeld", "Thrones", "Office")
        for (preset in all) {
            for (bad in forbidden) {
                assertTrue("Forbidden pattern present: ${preset.displayName}", !preset.displayName.contains(bad, ignoreCase = true))
            }
        }

        val dsp = KerfDsp(BrownBandCurve.SAMPLE_RATE)

        for (preset in all) {
            val len = preset.melodySteps.size
            assertTrue("Expected 32 or 64 steps for ${preset.displayName}, got $len", len == 32 || len == 64)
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

        // Verify all 16 Mutable Instruments Plaits engines in Hair mode
        assertEquals(16, KerfPlaitsEngine.entries.size)
        dsp.setSequencerRunning(false)
        dsp.setWaveFamily(KerfWaveFamily.HAIR)
        dsp.setStrike(0.55f)
        dsp.setBore(0.62f)
        dsp.setDrift(0.48f)
        dsp.setDecay(0.55f)

        for (eng in KerfPlaitsEngine.entries) {
            assertEquals(4, eng.knobLabels.size)
            assertEquals("DECAY", eng.knobLabels[3])
            val preview = eng.previewWaveform(0.5f, 0.6f, 0.4f)
            assertEquals(128, preview.size)
            val minP = preview.min()
            val maxP = preview.max()
            assertTrue("Preview waveform flat for ${eng.displayName}", maxP - minP > 0.05f)

            dsp.resetAudioState()
            dsp.setPlaitsEngine(eng)
            dsp.enqueueMidiNoteOn(60, 0.95f, sustain = false)
            var sumSq = 0.0
            var peak = 0.0
            val frames = 6_000
            repeat(frames) {
                dsp.renderFrame()
                assertTrue("Plaits left finite (${eng.displayName})", dsp.lastLeft.isFinite())
                assertTrue("Plaits right finite (${eng.displayName})", dsp.lastRight.isFinite())
                sumSq += 0.5 * (dsp.lastLeft * dsp.lastLeft + dsp.lastRight * dsp.lastRight)
                peak = maxOf(peak, abs(dsp.lastLeft), abs(dsp.lastRight))
            }
            val rms = sqrt(sumSq / frames)
            assertTrue("Expected audible Plaits RMS for ${eng.displayName}, got $rms", rms > 0.002)
            assertTrue("Expected bounded Plaits peak for ${eng.displayName}, got $peak", peak < 4.0)
        }

        // Verify DECAY knob genuinely changes voice envelope tail length (both Bend and Hair modes)
        fun measureTailEnergy(family: KerfWaveFamily, decay: Float): Double {
            val d = KerfDsp(BrownBandCurve.SAMPLE_RATE)
            d.setSequencerRunning(false)
            d.setWaveFamily(family)
            d.setPlaitsEngine(KerfPlaitsEngine.VIRTUAL_ANALOG)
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
        val shortTail = measureTailEnergy(KerfWaveFamily.BEND, 0.05f)
        val longTail = measureTailEnergy(KerfWaveFamily.BEND, 0.95f)
        assertTrue("Long decay must sustain more energy than short decay (short=$shortTail, long=$longTail)", longTail > shortTail * 4.0)
        val shortHairTail = measureTailEnergy(KerfWaveFamily.HAIR, 0.05f)
        val longHairTail = measureTailEnergy(KerfWaveFamily.HAIR, 0.95f)
        assertTrue("Hair long decay must sustain more energy than short decay", longHairTail > shortHairTail * 4.0)

        // Verify all 10 retro 8-bit PWM / Triangle / HPF video game generators
        assertEquals(10, KerfEightBitEngine.entries.size)
        assertEquals(setOf("PWM", "TRI", "HPF"), KerfEightBitEngine.entries.map { it.bankLabel }.toSet())
        assertEquals(10, KerfEightBitEngine.entries.map { it.lcdCode }.toSet().size)
        dsp.setSequencerRunning(false)
        dsp.setWaveFamily(KerfWaveFamily.EIGHT_BIT)
        dsp.setStrike(0.55f)
        dsp.setBore(0.65f)
        dsp.setDrift(0.35f)
        dsp.setDecay(0.55f)
        for (chip in KerfEightBitEngine.entries) {
            assertEquals(4, chip.knobLabels.size)
            assertEquals("DECAY", chip.knobLabels[3])
            val preview = chip.previewWaveform(0.45f, 0.55f, 0.35f)
            assertEquals(128, preview.size)
            assertTrue("8-bit preview flat for ${chip.displayName}", preview.max() - preview.min() > 0.08f)

            dsp.resetAudioState()
            dsp.setEightBitEngine(chip)
            dsp.enqueueMidiNoteOn(57, 0.92f, sustain = false)
            var sumSq = 0.0
            var peak = 0.0
            repeat(8_000) {
                dsp.renderFrame()
                assertTrue("8-bit left finite (${chip.displayName})", dsp.lastLeft.isFinite())
                assertTrue("8-bit right finite (${chip.displayName})", dsp.lastRight.isFinite())
                sumSq += 0.5 * (dsp.lastLeft * dsp.lastLeft + dsp.lastRight * dsp.lastRight)
                peak = maxOf(peak, abs(dsp.lastLeft), abs(dsp.lastRight))
            }
            val rms = sqrt(sumSq / 8_000)
            assertTrue("Expected audible 8-bit RMS for ${chip.displayName}, got $rms", rms in 0.01..1.2)
            assertTrue("Expected bounded 8-bit peak for ${chip.displayName}, got $peak", peak < 1.5)
        }

        // Verify resonant HPF_PULSE attenuates A2 bass fundamental as cutoff rises
        fun measureChipHpfEnergy(cutoffNorm: Float): Double {
            val d = KerfDsp(BrownBandCurve.SAMPLE_RATE)
            d.setSequencerRunning(false)
            d.setWaveFamily(KerfWaveFamily.EIGHT_BIT)
            d.setEightBitEngine(KerfEightBitEngine.HPF_PULSE)
            for (fx in KerfFXType.entries) d.fxChain.setEnabled(fx, false)
            d.setStrike(cutoffNorm)
            d.setBore(0.85f)
            d.setDrift(0.50f)
            d.setDecay(0.65f)
            d.enqueueMidiNoteOn(45, 0.95f, sustain = true)
            var e = 0.0
            repeat(12_000) {
                d.renderFrame()
                assertTrue(d.lastLeft.isFinite() && d.lastRight.isFinite())
                e += 0.5 * (d.lastLeft * d.lastLeft + d.lastRight * d.lastRight)
            }
            return e / 12_000.0
        }
        assertTrue(
            "High HPF cutoff must attenuate low bass fundamental",
            measureChipHpfEnergy(0.02f) > measureChipHpfEnergy(0.92f) * 2.0,
        )

        // Verify MIDI CC map includes Decay (72), Plaits (27), Swing (28), Turing (29), 8-Bit (62): 16 synth + 32 FX = 48 total
        val synthTargets = KerfMidiTarget.entries.filter { !it.isFx }
        val fxTargets = KerfMidiTarget.entries.filter { it.isFx }
        assertEquals(16, synthTargets.size)
        assertEquals(32, fxTargets.size)
        assertEquals(72, KerfMidiTarget.DECAY.defaultCC)
        assertEquals(27, KerfMidiTarget.PLAITS_ENGINE.defaultCC)
        assertEquals(28, KerfMidiTarget.SWING.defaultCC)
        assertEquals(29, KerfMidiTarget.TURING_MACHINE.defaultCC)
        assertEquals(62, KerfMidiTarget.EIGHT_BIT_ENGINE.defaultCC)
        assertEquals(48, KerfMidiTarget.entries.map { it.defaultCC }.toSet().size)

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
            assertTrue("Expected bounded 8-FX peak, got $peak", peak < 1.05)
        }
    }

    @Test
    fun allEightFxPreserveUnityGainAndReverseBloomSwellsLikeMidiVerb() {
        fun measureRms(configure: (KerfDsp) -> Unit): Pair<Double, Double> {
            val d = KerfDsp(BrownBandCurve.SAMPLE_RATE)
            d.setPattern(KerfPatternPreset.KRAFTWERK_MODEL)
            d.setBpm(122f)
            d.setSequencerRunning(true)
            d.setWaveFamily(KerfWaveFamily.HAIR)
            d.setPlaitsEngine(KerfPlaitsEngine.VIRTUAL_ANALOG)
            d.setStrike(0.48f)
            d.setBore(0.55f)
            d.setDrift(0.40f)
            d.setDecay(0.45f)
            for (fx in KerfFXType.entries) d.fxChain.setEnabled(fx, false)
            configure(d)

            var sumSq = 0.0
            var peak = 0.0
            val skip = 24_000
            val frames = 72_000
            for (i in 0 until (skip + frames)) {
                d.renderFrame()
                assertTrue(d.lastLeft.isFinite() && d.lastRight.isFinite())
                if (i >= skip) {
                    sumSq += 0.5 * (d.lastLeft * d.lastLeft + d.lastRight * d.lastRight)
                    peak = maxOf(peak, abs(d.lastLeft), abs(d.lastRight))
                }
            }
            return sqrt(sumSq / frames) to peak
        }

        val (dryRms, _) = measureRms {}
        for (fx in KerfFXType.entries) {
            val (fxRms, _) = measureRms { it.fxChain.setEnabled(fx, true) }
            val db = 20.0 * log10(max(1e-9, fxRms) / max(1e-9, dryRms))
            assertTrue("${fx.displayName} suffered volume drop or spike: $db dB", db in -0.4..3.8)
        }

        // Verify 100% wet MidiVerb-style Reverse Bloom swells strongly after onset
        val chain = KerfFXChain(BrownBandCurve.SAMPLE_RATE)
        for (fx in KerfFXType.entries) chain.setEnabled(fx, false)
        chain.setEnabled(KerfFXType.REVERSE_BLOOM, true)
        chain.setParam(KerfFXType.REVERSE_BLOOM, 0, 0.65f)
        chain.setParam(KerfFXType.REVERSE_BLOOM, 1, 0.78f)
        chain.setParam(KerfFXType.REVERSE_BLOOM, 2, 1.00f)
        repeat(4_000) { chain.process(0.0, 0.0) }

        var inEnergy = 0.0
        var earlyEnergy = 0.0
        var peakBloomEnergy = 0.0
        var totalWetEnergy = 0.0
        val sr = BrownBandCurve.SAMPLE_RATE
        for (i in 0 until 48_000) {
            val sig = if (i < 2_400) {
                sin(2.0 * PI * 220.0 * i / sr) * 0.35 + sin(2.0 * PI * 330.0 * i / sr) * 0.20
            } else {
                0.0
            }
            inEnergy += sig * sig
            chain.process(sig, sig)
            val e = 0.5 * (chain.outLeft * chain.outLeft + chain.outRight * chain.outRight)
            totalWetEnergy += e
            if (i < 5_760) earlyEnergy += e
            if (i in 14_400 until 31_200) peakBloomEnergy += e
        }
        val bloomRatio = sqrt(totalWetEnergy / max(1e-9, inEnergy))
        val swellRatio = peakBloomEnergy / max(1e-9, earlyEnergy)
        assertTrue("Reverse Bloom 100% wet energy too weak: $bloomRatio", bloomRatio >= 1.40)
        assertTrue("Reverse Bloom must swell strongly after onset: $swellRatio", swellRatio >= 2.0)

        // Stacked all 8 FX stay safely limited
        val (_, stackedPeak) = measureRms { dsp ->
            for (fx in KerfFXType.entries) dsp.fxChain.setEnabled(fx, true)
        }
        assertTrue("Stacked 8-FX peak exceeded limiter ceiling: $stackedPeak", stackedPeak <= 0.98)
    }

    @Test
    fun sequencerSwing0To128AndTuringMachineLockAndRandomWorkAccurately() {
        fun measureStepDurations(swing: Int): Pair<Int, Int> {
            val dsp = KerfDsp(BrownBandCurve.SAMPLE_RATE)
            dsp.setPattern(KerfPatternPreset.BACH_C_MINOR_FUGUE)
            dsp.setBpm(120f)
            dsp.setSwing(swing)
            dsp.setSequencerRunning(true)

            val transitions = mutableListOf<Pair<Int, Int>>()
            var prev = -1
            for (frame in 0 until 60_000) {
                dsp.renderFrame()
                assertTrue(dsp.lastLeft.isFinite() && dsp.lastRight.isFinite())
                val cur = dsp.currentPlayingStep
                if (cur != prev) {
                    transitions.add(cur to frame)
                    prev = cur
                    if (transitions.size >= 6) break
                }
            }
            assertTrue("Expected >= 5 step transitions", transitions.size >= 5)
            val evenDur = transitions[1].second - transitions[0].second
            val oddDur = transitions[2].second - transitions[1].second
            return evenDur to oddDur
        }

        val (straightEven, straightOdd) = measureStepDurations(0)
        val (swungEven, swungOdd) = measureStepDurations(128)
        val straightRatio = straightEven.toDouble() / straightOdd.toDouble()
        val swungRatio = swungEven.toDouble() / swungOdd.toDouble()
        assertEquals("Swing 0 must keep equal step lengths", 1.0, straightRatio, 0.01)
        assertEquals("Swing 128 ratio should be 1.42/0.58", 1.42 / 0.58, swungRatio, 0.04)
        assertTrue("Swing must preserve average BPM", abs((straightEven + straightOdd) - (swungEven + swungOdd)) <= 2)

        // Turing Machine: 0 = locked loop, 128 = pure in-key randomness, reset restores clean pattern
        val dsp = KerfDsp(BrownBandCurve.SAMPLE_RATE)
        val preset = KerfPatternPreset.BACH_C_MINOR_FUGUE
        val stepCount = preset.melodySteps.size
        dsp.setPattern(preset)
        dsp.setBpm(180f)
        dsp.setSequencerRunning(true)

        fun runFullLoop(): List<Pair<Int?, Int?>> {
            var visited = 0
            var prev = dsp.currentPlayingStep
            for (f in 0 until 220_000) {
                dsp.renderFrame()
                val cur = dsp.currentPlayingStep
                if (cur != prev) {
                    prev = cur
                    visited++
                    if (visited >= stepCount) break
                }
            }
            return dsp.snapshotTuringSteps(stepCount)
        }

        dsp.setTuringAmount(0)
        val cleanSnap = runFullLoop()
        assertTrue("Turing 0 before mutation must not mutate", !dsp.isTuringSequenceMutated)
        for (i in 0 until stepCount) {
            assertEquals("Clean step $i mismatch", preset.melodySteps[i].note, cleanSnap[i].first)
        }

        dsp.setTuringAmount(128)
        val randLoop1 = runFullLoop()
        assertTrue("Turing 128 must mark sequence mutated", dsp.isTuringSequenceMutated)
        val randLoop2 = runFullLoop()
        val diffClean = (0 until stepCount).count { randLoop1[it].first != cleanSnap[it].first }
        val diffLoops = (0 until stepCount).count { randLoop1[it].first != randLoop2[it].first }
        assertTrue("Turing 128 should mutate most notes vs clean (got $diffClean)", diffClean >= stepCount / 2)
        assertTrue("Turing 128 should produce fresh notes each loop (got $diffLoops)", diffLoops >= stepCount / 2)

        val allowedPCs = preset.pitchClasses
        for ((i, step) in randLoop2.withIndex()) {
            val note = step.first
            if (note != null) {
                assertTrue("Turing note $note at step $i out of key", allowedPCs.contains(((note % 12) + 12) % 12))
            }
        }

        // Dial back to 0 -> locks the mutated melody identically across consecutive loops
        dsp.setTuringAmount(0)
        val lockedBefore = dsp.snapshotTuringSteps(stepCount)
        val lockedAfter1 = runFullLoop()
        val lockedAfter2 = runFullLoop()
        assertTrue("Locked loop must remain flagged as mutated", dsp.isTuringSequenceMutated)
        for (i in 0 until stepCount) {
            assertEquals("Locked note drifted cycle 1 at step $i", lockedBefore[i].first, lockedAfter1[i].first)
            assertEquals("Locked note drifted cycle 2 at step $i", lockedAfter1[i].first, lockedAfter2[i].first)
            assertEquals("Locked bass drifted at step $i", lockedBefore[i].second, lockedAfter2[i].second)
        }

        // Reset restores clean pattern
        dsp.resetTuringToPattern()
        dsp.renderFrame()
        assertTrue("resetTuringToPattern must clear mutated flag", !dsp.isTuringSequenceMutated)
        val restored = dsp.snapshotTuringSteps(stepCount)
        for (i in 0 until stepCount) {
            assertEquals("Restored step $i mismatch", preset.melodySteps[i].note, restored[i].first)
        }
    }
}
