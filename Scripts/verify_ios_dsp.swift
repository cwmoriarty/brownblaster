import Foundation

// Mirror of BrownBandCurve.softLimit so KerfSynthDSP compiles standalone on macOS without UIKit.
nonisolated enum BrownBandCurve {
    static func softLimit(_ x: Double) -> Double {
        let ax = abs(x)
        if ax <= 0.85 { return x }
        let limited = 0.85 + 0.13 * tanh((ax - 0.85) / 0.13)
        return x >= 0 ? limited : -limited
    }
    static func audioTaperGain(_ volume: Float) -> Float {
        let v = min(max(volume, 0.0), 1.0)
        return v * (0.28 + 0.72 * v)
    }
}

// Standalone macOS verification harness for iOS KerfSynthDSP + KerfPatternsAndFX.
// Run via:
//   swiftc -O BrownBlaster/Audio/KerfPatternsAndFX.swift BrownBlaster/Audio/KerfSynthDSP.swift Scripts/verify_ios_dsp.swift -o /tmp/verify_ios_dsp && /tmp/verify_ios_dsp

@main
struct VerifyIOSDSP {
    static func check(_ cond: Bool, _ msg: String) {
        if !cond {
            fputs("FAIL: \(msg)\n", stderr)
            exit(1)
        }
    }

    static func main() {
        let all = KerfPatternPreset.allCases
        check(all.count == 1092, "Expected 1092 patterns, got \(all.count)")
        check(KerfPatternPreset.presets(in: .bach).count == 1024, "Expected 1024 BACH")
        check(KerfPatternPreset.presets(in: .classical).count == 16, "Expected 16 CLASS")
        check(KerfPatternPreset.presets(in: .idm).count == 16, "Expected 16 IDM·TEC")
        check(KerfPatternPreset.presets(in: .chip).count == 24, "Expected 24 CHIP")
        check(KerfPatternPreset.presets(in: .cinema).count == 12, "Expected 12 CINEMA")

        let lcdCodes = Set(all.map { $0.lcdCode })
        check(lcdCodes.count == 1092, "Expected 1092 unique LCD codes, got \(lcdCodes.count)")

        let dsp = KerfDSP(sampleRate: 48_000)

        // 1) Verify every single one of the 1,092 patterns has valid steps & pitchClasses,
        // and audio-render a broad sample across all 1,092 (every 8th + all non-Bach + edges)
        for (idx, preset) in all.enumerated() {
            check(preset.melodySteps.count == 32, "Expected 32 steps for \(preset.name)")
            check(!preset.pitchClasses.isEmpty, "Empty pitch classes for \(preset.name)")
            if idx < 32 || idx >= 1024 || idx % 8 == 0 {
                dsp.resetAudioState()
                dsp.setPattern(preset)
                dsp.setBPM(preset.defaultBPM)
                dsp.setSequencerRunning(true)
                var peak = 0.0
                for _ in 0..<16_000 {
                    let (l, r) = dsp.renderFrame()
                    check(l.isFinite && r.isFinite, "Non-finite sample in \(preset.name)")
                    peak = max(peak, abs(l), abs(r))
                }
                check(peak > 1e-4 && peak < 2.0, "Out-of-range peak \(peak) in \(preset.name)")
            }
        }

        // 2) Verify all 16 Plaits engines & 10 8-bit engines
        dsp.setSequencerRunning(false)
        dsp.setWaveFamily(.hair)
        for eng in KerfPlaitsEngine.allCases {
            dsp.resetAudioState()
            dsp.setPlaitsEngine(eng)
            dsp.enqueueMidiNoteOn(midi: 60, velocity: 0.9, sustain: true)
            var peak = 0.0
            for _ in 0..<2_400 {
                let (l, r) = dsp.renderFrame()
                check(l.isFinite && r.isFinite, "Non-finite in Plaits \(eng)")
                peak = max(peak, abs(l), abs(r))
            }
            check(peak > 1e-4, "Silent Plaits engine \(eng)")
        }

        dsp.setWaveFamily(.eightBit)
        for eng in KerfEightBitEngine.allCases {
            dsp.resetAudioState()
            dsp.setEightBitEngine(eng)
            dsp.enqueueMidiNoteOn(midi: 64, velocity: 0.9, sustain: true)
            var peak = 0.0
            for _ in 0..<2_400 {
                let (l, r) = dsp.renderFrame()
                check(l.isFinite && r.isFinite, "Non-finite in 8-bit \(eng)")
                peak = max(peak, abs(l), abs(r))
            }
            check(peak > 1e-4, "Silent 8-bit engine \(eng)")
        }

        // 3) Verify all 11 FX remain finite and bounded individually
        dsp.resetAudioState()
        dsp.setWaveFamily(.hair)
        dsp.setPlaitsEngine(.virtualAnalog)
        dsp.setPattern(.bachCMinorFugue)
        dsp.setSequencerRunning(true)
        for fx in KerfFXType.allCases {
            for f in KerfFXType.allCases { dsp.fxChain.setEnabled(f, f == fx) }
            var sumSq = 0.0
            for _ in 0..<12_000 {
                let (l, r) = dsp.renderFrame()
                check(l.isFinite && r.isFinite, "Non-finite in FX \(fx)")
                sumSq += 0.5 * (l * l + r * r)
            }
            let rms = sqrt(sumSq / 12_000.0)
            check(rms > 0.005 && rms < 1.5, "FX \(fx) RMS out of bounds: \(rms)")
        }

        print("IOS_DSP_VERIFICATION_PASSED (1,092 patterns / 1,024 Bach BWV, 16 Plaits, 10 8-bit, 11 FX)")
    }
}
