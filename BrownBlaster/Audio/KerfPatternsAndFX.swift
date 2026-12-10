import Foundation
import Synchronization

// All real-time audio types opt out of the module's default MainActor isolation.

// MARK: - Sequencer Pattern Presets (Binary Matrix, Bach Fugues, Classic IDM)

nonisolated struct KerfMelodyStep: Sendable {
    let note: Int?      // Primary melodic MIDI note (nil = rest)
    let bassNote: Int?  // Optional second contrapuntal / bass MIDI note
    let velocity: Float
    let morph: Bool
    let cut: Bool

    init(
        _ note: Int?,
        bass: Int? = nil,
        vel: Float = 0.85,
        morph: Bool = false,
        cut: Bool = false
    ) {
        self.note = note
        self.bassNote = bass
        self.velocity = vel
        self.morph = morph
        self.cut = cut
    }
}

nonisolated enum KerfPatternPreset: Int, CaseIterable, Identifiable, Sendable {
    case binaryMatrix = 0
    case bachCMinorFugue = 1
    case bachLittleGMinor = 2
    case bachDMinorToccata = 3
    case bachInvention13 = 4
    case aphexAvril = 5
    case aphexXtal = 6
    case aphexAlberto = 7
    case aphexFlim = 8
    case aphexHeliosphan = 9

    var id: Int { rawValue }

    var name: String {
        switch self {
        case .binaryMatrix:      return "Binary Matrix"
        case .bachCMinorFugue:   return "Bach · C Min Fugue"
        case .bachLittleGMinor:  return "Bach · Little G Min"
        case .bachDMinorToccata: return "Bach · D Min Fugue"
        case .bachInvention13:   return "Bach · Inv. 13 A Min"
        case .aphexAvril:        return "IDM · Avril 14th"
        case .aphexXtal:         return "IDM · Xtal"
        case .aphexAlberto:      return "IDM · Alberto"
        case .aphexFlim:         return "IDM · Flim"
        case .aphexHeliosphan:   return "IDM · Heliosphan"
        }
    }

    var shortLabel: String {
        switch self {
        case .binaryMatrix:      return "MATRIX"
        case .bachCMinorFugue:   return "BWV 847"
        case .bachLittleGMinor:  return "BWV 578"
        case .bachDMinorToccata: return "BWV 565"
        case .bachInvention13:   return "BWV 784"
        case .aphexAvril:        return "AVRIL"
        case .aphexXtal:         return "XTAL"
        case .aphexAlberto:      return "ALBERTO"
        case .aphexFlim:         return "FLIM"
        case .aphexHeliosphan:   return "HELIOS"
        }
    }

    var lcdCode: String {
        switch self {
        case .binaryMatrix:      return "bIn"
        case .bachCMinorFugue:   return "bCH1"
        case .bachLittleGMinor:  return "bCH2"
        case .bachDMinorToccata: return "bCH3"
        case .bachInvention13:   return "bCH4"
        case .aphexAvril:        return "Idn1"
        case .aphexXtal:         return "Idn2"
        case .aphexAlberto:      return "Idn3"
        case .aphexFlim:         return "Idn4"
        case .aphexHeliosphan:   return "Idn5"
        }
    }

    var defaultBPM: Float {
        switch self {
        case .binaryMatrix:      return 112
        case .bachCMinorFugue:   return 94
        case .bachLittleGMinor:  return 102
        case .bachDMinorToccata: return 112
        case .bachInvention13:   return 104
        case .aphexAvril:        return 78
        case .aphexXtal:         return 126
        case .aphexAlberto:      return 94
        case .aphexFlim:         return 136
        case .aphexHeliosphan:   return 130
        }
    }

    /// Steps per quarter-note beat (2.0 = 8th notes, 4.0 = 16th notes).
    var stepsPerBeat: Double {
        switch self {
        case .binaryMatrix: return 2.0
        default:            return 4.0
        }
    }

    /// 32-step chromatic + contrapuntal melodic sequence (empty for `.binaryMatrix`).
    var melodySteps: [KerfMelodyStep] {
        switch self {
        case .binaryMatrix:
            return []

        case .bachCMinorFugue:
            // WTC Book I, Fugue No. 2 in C Minor (BWV 847) subject + answer continuation
            return [
                .init(72, bass: 48, vel: 0.96), .init(71, vel: 0.78), .init(72, vel: 0.88), .init(67, vel: 0.82),
                .init(68, vel: 0.92), .init(72, vel: 0.86), .init(71, vel: 0.78), .init(72, vel: 0.88),
                .init(74, bass: 55, vel: 0.95), .init(67, vel: 0.80), .init(72, vel: 0.88), .init(71, vel: 0.78),
                .init(72, vel: 0.90), .init(74, vel: 0.86), .init(65, bass: 53, vel: 0.90), .init(67, vel: 0.82),
                .init(68, bass: 56, vel: 0.94), .init(67, vel: 0.82), .init(65, vel: 0.84), .init(63, vel: 0.88),
                .init(65, bass: 53, vel: 0.90), .init(63, vel: 0.80), .init(62, vel: 0.84), .init(60, vel: 0.88),
                .init(62, bass: 55, vel: 0.94), .init(60, vel: 0.82), .init(59, vel: 0.86), .init(60, vel: 0.90),
                .init(62, vel: 0.86), .init(55, bass: 43, vel: 0.92), .init(60, bass: 48, vel: 0.95), .init(63, vel: 0.82),
            ]

        case .bachLittleGMinor:
            // Organ "Little" Fugue in G Minor (BWV 578) iconic subject
            return [
                .init(67, bass: 43, vel: 0.98), .init(nil), .init(74, vel: 0.94), .init(nil),
                .init(70, bass: 46, vel: 0.96), .init(nil), .init(69, vel: 0.84), .init(67, vel: 0.84),
                .init(70, bass: 50, vel: 0.92), .init(69, vel: 0.82), .init(67, vel: 0.84), .init(66, vel: 0.86),
                .init(69, bass: 50, vel: 0.95), .init(nil), .init(62, bass: 38, vel: 0.92), .init(nil),
                .init(67, bass: 43, vel: 0.90), .init(62, vel: 0.76), .init(69, vel: 0.88), .init(62, vel: 0.76),
                .init(70, bass: 46, vel: 0.92), .init(69, vel: 0.80), .init(67, vel: 0.82), .init(69, vel: 0.84),
                .init(62, bass: 50, vel: 0.88), .init(67, vel: 0.86), .init(62, vel: 0.76), .init(69, vel: 0.90),
                .init(62, vel: 0.76), .init(70, bass: 43, vel: 0.94), .init(69, vel: 0.84), .init(67, vel: 0.90),
            ]

        case .bachDMinorToccata:
            // Toccata & Fugue in D Minor (BWV 565) mordent + 16th-note fugue bariolage
            return [
                .init(69, bass: 38, vel: 0.98), .init(67, vel: 0.84), .init(69, vel: 0.96), .init(nil),
                .init(nil), .init(nil), .init(67, vel: 0.88), .init(65, vel: 0.86),
                .init(64, bass: 45, vel: 0.88), .init(62, vel: 0.86), .init(61, vel: 0.92), .init(nil),
                .init(62, bass: 38, vel: 0.98), .init(nil), .init(nil), .init(nil),
                .init(69, bass: 50, vel: 0.92), .init(67, vel: 0.78), .init(69, vel: 0.90), .init(65, vel: 0.80),
                .init(69, bass: 45, vel: 0.92), .init(64, vel: 0.78), .init(69, vel: 0.90), .init(62, vel: 0.82),
                .init(69, bass: 45, vel: 0.92), .init(61, vel: 0.80), .init(69, vel: 0.90), .init(62, vel: 0.84),
                .init(69, bass: 50, vel: 0.92), .init(64, vel: 0.82), .init(65, vel: 0.88), .init(67, vel: 0.90),
            ]

        case .bachInvention13:
            // Two-Part Invention No. 13 in A Minor (BWV 784)
            return [
                .init(nil, bass: 45, vel: 0.88), .init(64, vel: 0.84), .init(69, vel: 0.90), .init(72, vel: 0.94),
                .init(71, bass: 44, vel: 0.92), .init(64, vel: 0.80), .init(71, vel: 0.88), .init(74, vel: 0.94),
                .init(72, bass: 45, vel: 0.94), .init(76, vel: 0.92), .init(68, bass: 52, vel: 0.90), .init(76, vel: 0.88),
                .init(69, bass: 57, vel: 0.95), .init(64, vel: 0.80), .init(60, vel: 0.82), .init(64, vel: 0.84),
                .init(65, bass: 50, vel: 0.94), .init(69, vel: 0.86), .init(74, vel: 0.92), .init(77, vel: 0.96),
                .init(76, bass: 52, vel: 0.92), .init(74, vel: 0.86), .init(72, vel: 0.88), .init(71, vel: 0.84),
                .init(72, bass: 45, vel: 0.94), .init(69, vel: 0.86), .init(68, bass: 40, vel: 0.90), .init(71, vel: 0.88),
                .init(69, bass: 45, vel: 0.96), .init(64, vel: 0.82), .init(60, vel: 0.80), .init(57, vel: 0.86),
            ]

        case .aphexAvril:
            // Warm Ab-major melancholic piano arpeggio motif inspired by Avril 14th
            return [
                .init(68, bass: 44, vel: 0.84), .init(nil), .init(75, bass: 51, vel: 0.90), .init(nil),
                .init(72, bass: 56, vel: 0.86), .init(nil), .init(70, vel: 0.78), .init(68, vel: 0.76),
                .init(65, bass: 41, vel: 0.86), .init(nil), .init(72, bass: 48, vel: 0.88), .init(nil),
                .init(68, bass: 53, vel: 0.84), .init(nil), .init(nil), .init(nil),
                .init(61, bass: 37, vel: 0.82), .init(nil), .init(68, bass: 44, vel: 0.88), .init(nil),
                .init(65, bass: 49, vel: 0.84), .init(nil), .init(63, vel: 0.76), .init(61, vel: 0.74),
                .init(63, bass: 39, vel: 0.86), .init(nil), .init(70, bass: 46, vel: 0.90), .init(nil),
                .init(67, bass: 51, vel: 0.84), .init(nil), .init(63, vel: 0.78), .init(nil),
            ]

        case .aphexXtal:
            // Dreamy F# minor ambient-IDM hook inspired by Xtal
            return [
                .init(73, bass: 42, vel: 0.92, morph: true), .init(nil), .init(nil, bass: 54, vel: 0.74), .init(69, vel: 0.84),
                .init(nil), .init(71, vel: 0.86), .init(nil, bass: 42, vel: 0.76), .init(66, vel: 0.88),
                .init(nil, bass: 38, vel: 0.80), .init(nil), .init(69, bass: 50, vel: 0.88), .init(nil),
                .init(71, vel: 0.90, morph: true), .init(nil), .init(73, bass: 40, vel: 0.92), .init(nil),
                .init(76, bass: 45, vel: 0.96, morph: true), .init(nil), .init(nil, bass: 57, vel: 0.75), .init(73, vel: 0.86),
                .init(nil), .init(71, vel: 0.84), .init(nil, bass: 40, vel: 0.76), .init(69, vel: 0.86),
                .init(nil, bass: 42, vel: 0.80), .init(nil), .init(66, bass: 49, vel: 0.88), .init(nil),
                .init(64, bass: 54, vel: 0.82), .init(nil), .init(66, vel: 0.88), .init(nil),
            ]

        case .aphexAlberto:
            // Swung F-minor syncopated nostalgic hook inspired by Alberto Balsalm
            return [
                .init(72, bass: 41, vel: 0.94), .init(nil), .init(nil), .init(68, bass: 41, vel: 0.86),
                .init(nil), .init(nil, bass: 48, vel: 0.78), .init(67, vel: 0.88, morph: true), .init(nil),
                .init(65, bass: 37, vel: 0.90), .init(nil), .init(68, vel: 0.84), .init(nil, bass: 37, vel: 0.76),
                .init(67, vel: 0.86), .init(nil, bass: 44, vel: 0.78), .init(nil), .init(nil),
                .init(70, bass: 39, vel: 0.94), .init(nil), .init(nil), .init(67, bass: 39, vel: 0.86),
                .init(nil), .init(nil, bass: 46, vel: 0.78), .init(65, vel: 0.88, morph: true), .init(nil),
                .init(63, bass: 41, vel: 0.90), .init(nil), .init(67, bass: 48, vel: 0.84), .init(nil),
                .init(65, bass: 41, vel: 0.88, cut: true), .init(nil), .init(nil), .init(nil),
            ]

        case .aphexFlim:
            // Glistening Eb-major music-box arpeggio inspired by Flim
            return [
                .init(67, bass: 51, vel: 0.90), .init(70, vel: 0.82), .init(75, vel: 0.88), .init(77, vel: 0.84),
                .init(79, vel: 0.94, morph: true), .init(nil), .init(77, vel: 0.82), .init(75, vel: 0.84),
                .init(74, bass: 46, vel: 0.90), .init(70, vel: 0.80), .init(65, vel: 0.78), .init(70, vel: 0.82),
                .init(74, vel: 0.90), .init(nil), .init(72, vel: 0.84), .init(70, vel: 0.82),
                .init(72, bass: 48, vel: 0.92), .init(67, vel: 0.80), .init(63, vel: 0.78), .init(67, vel: 0.82),
                .init(72, vel: 0.88), .init(74, vel: 0.86), .init(75, vel: 0.92, morph: true), .init(nil),
                .init(70, bass: 44, vel: 0.88), .init(68, vel: 0.82), .init(67, vel: 0.84), .init(65, vel: 0.80),
                .init(67, bass: 46, vel: 0.90), .init(nil), .init(63, vel: 0.82), .init(nil),
            ]

        case .aphexHeliosphan:
            // Crystalline D-minor pulsing acid-IDM arpeggio inspired by Heliosphan
            return [
                .init(74, bass: 38, vel: 0.96, morph: true), .init(69, vel: 0.78), .init(65, vel: 0.80), .init(69, bass: 50, vel: 0.86),
                .init(72, vel: 0.92), .init(69, vel: 0.78), .init(65, bass: 38, vel: 0.84), .init(67, vel: 0.82),
                .init(69, bass: 36, vel: 0.94), .init(65, vel: 0.78), .init(62, vel: 0.80), .init(65, bass: 48, vel: 0.86),
                .init(67, vel: 0.90, cut: true), .init(65, vel: 0.78), .init(64, bass: 36, vel: 0.84), .init(67, vel: 0.82),
                .init(70, bass: 34, vel: 0.96, morph: true), .init(65, vel: 0.78), .init(62, vel: 0.80), .init(65, bass: 46, vel: 0.86),
                .init(69, vel: 0.92), .init(65, vel: 0.78), .init(60, bass: 33, vel: 0.84), .init(65, vel: 0.82),
                .init(67, bass: 31, vel: 0.94), .init(64, vel: 0.78), .init(60, vel: 0.80), .init(64, bass: 43, vel: 0.86),
                .init(69, vel: 0.94, cut: true), .init(67, vel: 0.82), .init(64, bass: 33, vel: 0.84), .init(61, vel: 0.88),
            ]
        }
    }
}

// MARK: - 8 Reorderable FX Units (3 Knobs Each)

nonisolated enum KerfFXType: Int, CaseIterable, Identifiable, Codable, Sendable {
    case distortion = 0
    case reverb = 1
    case reverseBloom = 2
    case delay = 3
    case phaser = 4
    case flanger = 5
    case bitcrush = 6
    case chorus = 7

    var id: Int { rawValue }

    var displayName: String {
        switch self {
        case .distortion:   return "Distortion"
        case .reverb:       return "Reverb"
        case .reverseBloom: return "Reverse Bloom"
        case .delay:        return "Delay"
        case .phaser:       return "Phaser"
        case .flanger:      return "Flanger"
        case .bitcrush:     return "Bitcrush"
        case .chorus:       return "Chorus"
        }
    }

    var shortCode: String {
        switch self {
        case .distortion:   return "DIST"
        case .reverb:       return "REVB"
        case .reverseBloom: return "BLOM"
        case .delay:        return "DLAY"
        case .phaser:       return "PHSR"
        case .flanger:      return "FLNG"
        case .bitcrush:     return "CRSH"
        case .chorus:       return "CHOR"
        }
    }

    var knobLabels: (String, String, String) {
        switch self {
        case .distortion:   return ("DRIVE", "TONE", "MIX")
        case .reverb:       return ("DECAY", "DAMP", "MIX")
        case .reverseBloom: return ("SWELL", "SIZE", "MIX")
        case .delay:        return ("TIME", "FDBK", "MIX")
        case .phaser:       return ("RATE", "DEPTH", "FDBK")
        case .flanger:      return ("RATE", "DEPTH", "FDBK")
        case .bitcrush:     return ("BITS", "RATE", "MIX")
        case .chorus:       return ("RATE", "DEPTH", "MIX")
        }
    }

    var defaultEnabled: Bool {
        switch self {
        case .reverb: return true
        default:      return false
        }
    }

    var defaultParams: (Float, Float, Float) {
        switch self {
        case .distortion:   return (0.45, 0.62, 0.55)
        case .reverb:       return (0.52, 0.42, 0.28)
        case .reverseBloom: return (0.58, 0.64, 0.46)
        case .delay:        return (0.44, 0.42, 0.34)
        case .phaser:       return (0.34, 0.68, 0.46)
        case .flanger:      return (0.28, 0.60, 0.42)
        case .bitcrush:     return (0.42, 0.36, 0.55)
        case .chorus:       return (0.36, 0.58, 0.45)
        }
    }
}

nonisolated struct KerfFXSlotState: Identifiable, Equatable, Sendable {
    var type: KerfFXType
    var isEnabled: Bool
    var p1: Float
    var p2: Float
    var p3: Float

    var id: KerfFXType { type }

    static func defaults() -> [KerfFXSlotState] {
        KerfFXType.allCases.map { fx in
            let p = fx.defaultParams
            return KerfFXSlotState(type: fx, isEnabled: fx.defaultEnabled, p1: p.0, p2: p.1, p3: p.2)
        }
    }

    func knobValue(_ index: Int) -> Float {
        switch index {
        case 0: return p1
        case 1: return p2
        default: return p3
        }
    }

    mutating func setKnobValue(_ index: Int, _ value: Float) {
        let clamped = min(max(value, 0), 1)
        switch index {
        case 0: p1 = clamped
        case 1: p2 = clamped
        default: p3 = clamped
        }
    }
}

// MARK: - Complete Bluetooth MIDI CC Target Map (All Synth + FX Parameters)

nonisolated enum KerfMidiTarget: String, CaseIterable, Identifiable, Sendable {
    // Core Synth
    case volume
    case strike
    case bore
    case drift
    case bpm
    case waveFamily
    case scale
    case pattern
    case sequencerRun
    case blockSculptPos
    case blockSculptDepth

    // 8 FX x (Enable + 3 Knobs) = 32 targets
    case fxDistortionOn, fxDistortionP1, fxDistortionP2, fxDistortionP3
    case fxReverbOn, fxReverbP1, fxReverbP2, fxReverbP3
    case fxReverseBloomOn, fxReverseBloomP1, fxReverseBloomP2, fxReverseBloomP3
    case fxDelayOn, fxDelayP1, fxDelayP2, fxDelayP3
    case fxPhaserOn, fxPhaserP1, fxPhaserP2, fxPhaserP3
    case fxFlangerOn, fxFlangerP1, fxFlangerP2, fxFlangerP3
    case fxBitcrushOn, fxBitcrushP1, fxBitcrushP2, fxBitcrushP3
    case fxChorusOn, fxChorusP1, fxChorusP2, fxChorusP3

    var id: String { rawValue }

    var defaultCC: Int {
        switch self {
        case .volume:           return 7
        case .strike:           return 74
        case .bore:             return 71
        case .drift:            return 1
        case .bpm:              return 20
        case .waveFamily:       return 21
        case .scale:            return 22
        case .pattern:          return 23
        case .sequencerRun:     return 24
        case .blockSculptPos:   return 25
        case .blockSculptDepth: return 26
        case .fxDistortionOn:   return 30
        case .fxDistortionP1:   return 31
        case .fxDistortionP2:   return 32
        case .fxDistortionP3:   return 33
        case .fxReverbOn:       return 34
        case .fxReverbP1:       return 35
        case .fxReverbP2:       return 36
        case .fxReverbP3:       return 37
        case .fxReverseBloomOn: return 38
        case .fxReverseBloomP1: return 39
        case .fxReverseBloomP2: return 40
        case .fxReverseBloomP3: return 41
        case .fxDelayOn:        return 42
        case .fxDelayP1:        return 43
        case .fxDelayP2:        return 44
        case .fxDelayP3:        return 45
        case .fxPhaserOn:       return 46
        case .fxPhaserP1:       return 47
        case .fxPhaserP2:       return 48
        case .fxPhaserP3:       return 49
        case .fxFlangerOn:      return 50
        case .fxFlangerP1:      return 51
        case .fxFlangerP2:      return 52
        case .fxFlangerP3:      return 53
        case .fxBitcrushOn:     return 54
        case .fxBitcrushP1:     return 55
        case .fxBitcrushP2:     return 56
        case .fxBitcrushP3:     return 57
        case .fxChorusOn:       return 58
        case .fxChorusP1:       return 59
        case .fxChorusP2:       return 60
        case .fxChorusP3:       return 61
        }
    }

    var displayName: String {
        switch self {
        case .volume:           return "Master Volume"
        case .strike:           return "Strike"
        case .bore:             return "Bore"
        case .drift:            return "Drift (Mod)"
        case .bpm:              return "Tempo (BPM)"
        case .waveFamily:       return "Wave Family"
        case .scale:            return "Scale"
        case .pattern:          return "Sequencer Pattern"
        case .sequencerRun:     return "Sequencer Run"
        case .blockSculptPos:   return "Carve Position X"
        case .blockSculptDepth: return "Carve Depth Y"
        case .fxDistortionOn:   return "Distortion On/Off"
        case .fxDistortionP1:   return "Distortion Drive"
        case .fxDistortionP2:   return "Distortion Tone"
        case .fxDistortionP3:   return "Distortion Mix"
        case .fxReverbOn:       return "Reverb On/Off"
        case .fxReverbP1:       return "Reverb Decay"
        case .fxReverbP2:       return "Reverb Damp"
        case .fxReverbP3:       return "Reverb Mix"
        case .fxReverseBloomOn: return "Reverse Bloom On/Off"
        case .fxReverseBloomP1: return "Reverse Bloom Swell"
        case .fxReverseBloomP2: return "Reverse Bloom Size"
        case .fxReverseBloomP3: return "Reverse Bloom Mix"
        case .fxDelayOn:        return "Delay On/Off"
        case .fxDelayP1:        return "Delay Time"
        case .fxDelayP2:        return "Delay Feedback"
        case .fxDelayP3:        return "Delay Mix"
        case .fxPhaserOn:       return "Phaser On/Off"
        case .fxPhaserP1:       return "Phaser Rate"
        case .fxPhaserP2:       return "Phaser Depth"
        case .fxPhaserP3:       return "Phaser Feedback"
        case .fxFlangerOn:      return "Flanger On/Off"
        case .fxFlangerP1:      return "Flanger Rate"
        case .fxFlangerP2:      return "Flanger Depth"
        case .fxFlangerP3:      return "Flanger Feedback"
        case .fxBitcrushOn:     return "Bitcrush On/Off"
        case .fxBitcrushP1:     return "Bitcrush Bits"
        case .fxBitcrushP2:     return "Bitcrush Rate"
        case .fxBitcrushP3:     return "Bitcrush Mix"
        case .fxChorusOn:       return "Chorus On/Off"
        case .fxChorusP1:       return "Chorus Rate"
        case .fxChorusP2:       return "Chorus Depth"
        case .fxChorusP3:       return "Chorus Mix"
        }
    }

    var isFX: Bool { rawValue.hasPrefix("fx") }
}

// MARK: - Lock-Free Real-Time 8-FX Stereo Chain Processor

nonisolated private struct FXCombFilter {
    private let buf: UnsafeMutablePointer<Double>
    let length: Int
    private var idx: Int = 0
    private var filterStore: Double = 0

    init(length: Int) {
        self.length = max(16, length)
        self.buf = .allocate(capacity: self.length)
        self.buf.initialize(repeating: 0, count: self.length)
    }

    func deallocate() {
        buf.deinitialize(count: length)
        buf.deallocate()
    }

    mutating func clear() {
        buf.update(repeating: 0, count: length)
        idx = 0
        filterStore = 0
    }

    @inline(__always)
    mutating func process(_ x: Double, feedback: Double, damp: Double) -> Double {
        let out = buf[idx]
        filterStore = out * (1.0 - damp) + filterStore * damp
        buf[idx] = x + filterStore * feedback
        idx += 1
        if idx >= length { idx = 0 }
        return out
    }
}

nonisolated private struct FXAllpassDelay {
    private let buf: UnsafeMutablePointer<Double>
    let length: Int
    private var idx: Int = 0

    init(length: Int) {
        self.length = max(8, length)
        self.buf = .allocate(capacity: self.length)
        self.buf.initialize(repeating: 0, count: self.length)
    }

    func deallocate() {
        buf.deinitialize(count: length)
        buf.deallocate()
    }

    mutating func clear() {
        buf.update(repeating: 0, count: length)
        idx = 0
    }

    @inline(__always)
    mutating func process(_ x: Double, coeff: Double = 0.5) -> Double {
        let delayed = buf[idx]
        let v = x + delayed * coeff
        buf[idx] = v
        idx += 1
        if idx >= length { idx = 0 }
        return delayed - v * coeff
    }
}

nonisolated private struct FXDelayLine {
    private let buf: UnsafeMutablePointer<Double>
    let mask: Int
    let size: Int
    private var writeIdx: Int = 0

    init(minSamples: Int) {
        var n = 64
        while n < minSamples { n <<= 1 }
        self.size = n
        self.mask = n - 1
        self.buf = .allocate(capacity: n)
        self.buf.initialize(repeating: 0, count: n)
    }

    func deallocate() {
        buf.deinitialize(count: size)
        buf.deallocate()
    }

    mutating func clear() {
        buf.update(repeating: 0, count: size)
        writeIdx = 0
    }

    @inline(__always)
    mutating func write(_ x: Double) {
        buf[writeIdx] = x
        writeIdx = (writeIdx + 1) & mask
    }

    @inline(__always)
    func read(delaySamples: Double) -> Double {
        let clamped = min(max(delaySamples, 1.0), Double(size - 2))
        let pos = Double(writeIdx) - clamped
        let i0 = Int(floor(pos)) & mask
        let i1 = (i0 + 1) & mask
        let frac = pos - floor(pos)
        return buf[i0] * (1.0 - frac) + buf[i1] * frac
    }
}

/// Lock-free 8-slot reorderable stereo FX rack processed directly on the real-time audio thread.
nonisolated final class KerfFXChain: @unchecked Sendable {
    static let fxCount = KerfFXType.allCases.count

    let sampleRate: Double

    // Lock-free atomic state written from MainActor, read on audio thread
    private let orderAtoms: UnsafeMutablePointer<Atomic<Int>>
    private let enabledAtoms: UnsafeMutablePointer<Atomic<Bool>>
    private let paramAtoms: UnsafeMutablePointer<Atomic<UInt32>> // 8 * 3

    // Audio-thread smoothed parameters
    private var smoothParams: [Double]

    // 0. Distortion state
    private var distToneL: Double = 0
    private var distToneR: Double = 0

    // 1. Reverb tank (4 stereo combs + 2 stereo allpasses)
    private var revCombsL: [FXCombFilter]
    private var revCombsR: [FXCombFilter]
    private var revApL: [FXAllpassDelay]
    private var revApR: [FXAllpassDelay]

    // 2. Reverse Bloom Reverb (overlapping reverse-grain reverb buffer + diffuser)
    private let bloomBufL: UnsafeMutablePointer<Double>
    private let bloomBufR: UnsafeMutablePointer<Double>
    private let bloomSize: Int
    private let bloomMask: Int
    private var bloomWriteIdx: Int = 0
    private var bloomGrainPhase: Double = 0
    private var bloomApL: [FXAllpassDelay]
    private var bloomApR: [FXAllpassDelay]
    private var bloomFbL: Double = 0
    private var bloomFbR: Double = 0
    private var bloomLpL: Double = 0
    private var bloomLpR: Double = 0

    // 3. Stereo Ping-Pong Delay
    private var delayLineL: FXDelayLine
    private var delayLineR: FXDelayLine
    private var delayLpL: Double = 0
    private var delayLpR: Double = 0

    // 4. 6-Stage Stereo Phaser
    private var phaserPhase: Double = 0
    private var phaserStateL: [Double] = [0, 0, 0, 0, 0, 0]
    private var phaserStateR: [Double] = [0, 0, 0, 0, 0, 0]
    private var phaserFbL: Double = 0
    private var phaserFbR: Double = 0

    // 5. Stereo Flanger
    private var flangerLineL: FXDelayLine
    private var flangerLineR: FXDelayLine
    private var flangerPhase: Double = 0
    private var flangerFbL: Double = 0
    private var flangerFbR: Double = 0

    // 6. Bitcrush
    private var crushCounter: Double = 0
    private var crushHoldL: Double = 0
    private var crushHoldR: Double = 0

    // 7. Stereo Chorus
    private var chorusLineL: FXDelayLine
    private var chorusLineR: FXDelayLine
    private var chorusPhase: Double = 0

    init(sampleRate: Double = 48_000.0) {
        self.sampleRate = sampleRate
        self.orderAtoms = .allocate(capacity: Self.fxCount)
        self.enabledAtoms = .allocate(capacity: Self.fxCount)
        self.paramAtoms = .allocate(capacity: Self.fxCount * 3)
        self.smoothParams = [Double](repeating: 0.5, count: Self.fxCount * 3)

        for (idx, fx) in KerfFXType.allCases.enumerated() {
            orderAtoms.advanced(by: idx).initialize(to: Atomic<Int>(fx.rawValue))
            enabledAtoms.advanced(by: idx).initialize(to: Atomic<Bool>(fx.defaultEnabled))
            let p = fx.defaultParams
            paramAtoms.advanced(by: idx * 3 + 0).initialize(to: Atomic<UInt32>(p.0.bitPattern))
            paramAtoms.advanced(by: idx * 3 + 1).initialize(to: Atomic<UInt32>(p.1.bitPattern))
            paramAtoms.advanced(by: idx * 3 + 2).initialize(to: Atomic<UInt32>(p.2.bitPattern))
            smoothParams[idx * 3 + 0] = Double(p.0)
            smoothParams[idx * 3 + 1] = Double(p.1)
            smoothParams[idx * 3 + 2] = Double(p.2)
        }

        let srScale = sampleRate / 44_100.0
        self.revCombsL = [1116, 1188, 1277, 1356].map { FXCombFilter(length: Int(Double($0) * srScale)) }
        self.revCombsR = [1139, 1211, 1300, 1379].map { FXCombFilter(length: Int(Double($0) * srScale)) }
        self.revApL = [556, 441].map { FXAllpassDelay(length: Int(Double($0) * srScale)) }
        self.revApR = [579, 464].map { FXAllpassDelay(length: Int(Double($0) * srScale)) }

        var bSize = 1024
        while bSize < Int(sampleRate * 1.8) { bSize <<= 1 }
        self.bloomSize = bSize
        self.bloomMask = bSize - 1
        self.bloomBufL = .allocate(capacity: bSize)
        self.bloomBufR = .allocate(capacity: bSize)
        self.bloomBufL.initialize(repeating: 0, count: bSize)
        self.bloomBufR.initialize(repeating: 0, count: bSize)
        self.bloomApL = [313, 617, 941].map { FXAllpassDelay(length: Int(Double($0) * srScale)) }
        self.bloomApR = [337, 643, 977].map { FXAllpassDelay(length: Int(Double($0) * srScale)) }

        self.delayLineL = FXDelayLine(minSamples: Int(sampleRate * 1.1))
        self.delayLineR = FXDelayLine(minSamples: Int(sampleRate * 1.1))
        self.flangerLineL = FXDelayLine(minSamples: Int(sampleRate * 0.03))
        self.flangerLineR = FXDelayLine(minSamples: Int(sampleRate * 0.03))
        self.chorusLineL = FXDelayLine(minSamples: Int(sampleRate * 0.06))
        self.chorusLineR = FXDelayLine(minSamples: Int(sampleRate * 0.06))
    }

    deinit {
        orderAtoms.deinitialize(count: Self.fxCount)
        orderAtoms.deallocate()
        enabledAtoms.deinitialize(count: Self.fxCount)
        enabledAtoms.deallocate()
        paramAtoms.deinitialize(count: Self.fxCount * 3)
        paramAtoms.deallocate()
        for c in revCombsL { c.deallocate() }
        for c in revCombsR { c.deallocate() }
        for a in revApL { a.deallocate() }
        for a in revApR { a.deallocate() }
        bloomBufL.deinitialize(count: bloomSize)
        bloomBufL.deallocate()
        bloomBufR.deinitialize(count: bloomSize)
        bloomBufR.deallocate()
        for a in bloomApL { a.deallocate() }
        for a in bloomApR { a.deallocate() }
        delayLineL.deallocate()
        delayLineR.deallocate()
        flangerLineL.deallocate()
        flangerLineR.deallocate()
        chorusLineL.deallocate()
        chorusLineR.deallocate()
    }

    func syncSlots(_ slots: [KerfFXSlotState]) {
        let count = min(slots.count, Self.fxCount)
        for i in 0..<count {
            let slot = slots[i]
            let idx = slot.type.rawValue
            orderAtoms[i].store(idx, ordering: .relaxed)
            enabledAtoms[idx].store(slot.isEnabled, ordering: .relaxed)
            paramAtoms[idx * 3 + 0].store(min(max(slot.p1, 0), 1).bitPattern, ordering: .relaxed)
            paramAtoms[idx * 3 + 1].store(min(max(slot.p2, 0), 1).bitPattern, ordering: .relaxed)
            paramAtoms[idx * 3 + 2].store(min(max(slot.p3, 0), 1).bitPattern, ordering: .relaxed)
        }
    }

    func setOrder(_ types: [KerfFXType]) {
        let count = min(types.count, Self.fxCount)
        for i in 0..<count {
            orderAtoms[i].store(types[i].rawValue, ordering: .relaxed)
        }
    }

    func setEnabled(_ type: KerfFXType, _ enabled: Bool) {
        enabledAtoms[type.rawValue].store(enabled, ordering: .relaxed)
    }

    func setParam(_ type: KerfFXType, knob: Int, value: Float) {
        guard (0..<3).contains(knob) else { return }
        paramAtoms[type.rawValue * 3 + knob].store(min(max(value, 0), 1).bitPattern, ordering: .relaxed)
    }

    func clearAudioState() {
        distToneL = 0; distToneR = 0
        for i in 0..<revCombsL.count { revCombsL[i].clear() }
        for i in 0..<revCombsR.count { revCombsR[i].clear() }
        for i in 0..<revApL.count { revApL[i].clear() }
        for i in 0..<revApR.count { revApR[i].clear() }
        bloomBufL.update(repeating: 0, count: bloomSize)
        bloomBufR.update(repeating: 0, count: bloomSize)
        bloomWriteIdx = 0; bloomGrainPhase = 0
        bloomFbL = 0; bloomFbR = 0; bloomLpL = 0; bloomLpR = 0
        for i in 0..<bloomApL.count { bloomApL[i].clear() }
        for i in 0..<bloomApR.count { bloomApR[i].clear() }
        delayLineL.clear(); delayLineR.clear()
        delayLpL = 0; delayLpR = 0
        phaserStateL = [0, 0, 0, 0, 0, 0]
        phaserStateR = [0, 0, 0, 0, 0, 0]
        phaserFbL = 0; phaserFbR = 0
        flangerLineL.clear(); flangerLineR.clear()
        flangerFbL = 0; flangerFbR = 0
        crushCounter = 0; crushHoldL = 0; crushHoldR = 0
        chorusLineL.clear(); chorusLineR.clear()
    }

    @inline(__always)
    func process(left inL: Double, right inR: Double) -> (Double, Double) {
        var l = inL
        var r = inR

        for slot in 0..<Self.fxCount {
            let fxIdx = orderAtoms[slot].load(ordering: .relaxed)
            guard fxIdx >= 0 && fxIdx < Self.fxCount else { continue }
            guard enabledAtoms[fxIdx].load(ordering: .relaxed) else { continue }

            let base = fxIdx * 3
            let t0 = Double(Float(bitPattern: paramAtoms[base + 0].load(ordering: .relaxed)))
            let t1 = Double(Float(bitPattern: paramAtoms[base + 1].load(ordering: .relaxed)))
            let t2 = Double(Float(bitPattern: paramAtoms[base + 2].load(ordering: .relaxed)))
            smoothParams[base + 0] += (t0 - smoothParams[base + 0]) * 0.002
            smoothParams[base + 1] += (t1 - smoothParams[base + 1]) * 0.002
            smoothParams[base + 2] += (t2 - smoothParams[base + 2]) * 0.002
            let p1 = smoothParams[base + 0]
            let p2 = smoothParams[base + 1]
            let p3 = smoothParams[base + 2]

            switch fxIdx {
            case KerfFXType.distortion.rawValue:
                // DRIVE (1x..18x), TONE (LP filter), MIX
                let drive = 1.0 + p1 * 17.0
                let shapedL = tanh(l * drive + 0.14 * l * l * drive * 0.25) / tanh(max(1.0, drive * 0.55))
                let shapedR = tanh(r * drive + 0.14 * r * r * drive * 0.25) / tanh(max(1.0, drive * 0.55))
                let lpCoeff = 0.05 + p2 * p2 * 0.85
                distToneL += (shapedL - distToneL) * lpCoeff
                distToneR += (shapedR - distToneR) * lpCoeff
                l = l * (1.0 - p3) + distToneL * p3
                r = r * (1.0 - p3) + distToneR * p3

            case KerfFXType.reverb.rawValue:
                // DECAY, DAMP, MIX
                let fb = 0.62 + p1 * 0.31
                let damp = 0.12 + p2 * 0.68
                let monoIn = (l + r) * 0.35
                var sumL = 0.0
                var sumR = 0.0
                for c in 0..<4 {
                    sumL += revCombsL[c].process(monoIn, feedback: fb, damp: damp)
                    sumR += revCombsR[c].process(monoIn, feedback: fb, damp: damp)
                }
                sumL *= 0.28
                sumR *= 0.28
                for a in 0..<2 {
                    sumL = revApL[a].process(sumL, coeff: 0.5)
                    sumR = revApR[a].process(sumR, coeff: 0.5)
                }
                l = l * (1.0 - p3 * 0.45) + sumL * p3
                r = r * (1.0 - p3 * 0.45) + sumR * p3

            case KerfFXType.reverseBloom.rawValue:
                // SWELL (reverse grain length), SIZE (diffusion feedback), MIX
                let fbGain = 0.18 + p2 * 0.52
                let feedL = tanh(l * 0.72 + bloomFbR * fbGain)
                let feedR = tanh(r * 0.72 + bloomFbL * fbGain)
                bloomBufL[bloomWriteIdx] = feedL
                bloomBufR[bloomWriteIdx] = feedR

                let grainSamples = sampleRate * (0.16 + p1 * 0.68)
                bloomGrainPhase += 1.0 / grainSamples
                if bloomGrainPhase >= 1.0 { bloomGrainPhase -= 1.0 }

                let phaseA = bloomGrainPhase
                let phaseB = phaseA >= 0.5 ? (phaseA - 0.5) : (phaseA + 0.5)

                // Backwards read pointer moves twice as fast behind write head inside each Hann window
                let offsetA = 8.0 + phaseA * grainSamples
                let offsetB = 8.0 + phaseB * grainSamples
                let idxA = (bloomWriteIdx - Int(offsetA)) & bloomMask
                let idxB = (bloomWriteIdx - Int(offsetB)) & bloomMask
                let winA = 0.5 - 0.5 * cos(phaseA * 2.0 * Double.pi)
                let winB = 0.5 - 0.5 * cos(phaseB * 2.0 * Double.pi)

                var revL = bloomBufL[idxA] * winA + bloomBufL[idxB] * winB
                var revR = bloomBufR[idxA] * winA + bloomBufR[idxB] * winB

                let diffG = 0.42 + p2 * 0.24
                for a in 0..<3 {
                    revL = bloomApL[a].process(revL, coeff: diffG)
                    revR = bloomApR[a].process(revR, coeff: diffG)
                }
                bloomLpL += (revL - bloomLpL) * 0.34
                bloomLpR += (revR - bloomLpR) * 0.34
                bloomFbL = bloomLpL
                bloomFbR = bloomLpR
                bloomWriteIdx = (bloomWriteIdx + 1) & bloomMask

                l = l * (1.0 - p3 * 0.42) + bloomLpL * p3 * 1.15
                r = r * (1.0 - p3 * 0.42) + bloomLpR * p3 * 1.15

            case KerfFXType.delay.rawValue:
                // TIME (45ms..820ms stereo ping-pong), FDBK, MIX
                let delaySecL = 0.045 + p1 * 0.775
                let delaySecR = delaySecL * 0.75
                let tapL = delayLineL.read(delaySamples: delaySecL * sampleRate)
                let tapR = delayLineR.read(delaySamples: delaySecR * sampleRate)
                delayLpL += (tapL - delayLpL) * 0.38
                delayLpR += (tapR - delayLpR) * 0.38
                let fb = p2 * 0.80
                delayLineL.write(tanh(l + delayLpR * fb))
                delayLineR.write(tanh(r + delayLpL * fb))
                l = l * (1.0 - p3 * 0.35) + tapL * p3
                r = r * (1.0 - p3 * 0.35) + tapR * p3

            case KerfFXType.phaser.rawValue:
                // RATE (0.08..5.5 Hz), DEPTH, FDBK
                let rateHz = 0.08 + p1 * p1 * 5.4
                phaserPhase += rateHz / sampleRate
                if phaserPhase >= 1.0 { phaserPhase -= 1.0 }
                let lfoL = 0.5 + 0.5 * sin(phaserPhase * 2.0 * Double.pi)
                let lfoR = 0.5 + 0.5 * cos(phaserPhase * 2.0 * Double.pi)
                let fL = 180.0 + lfoL * (2400.0 * p2 + 240.0)
                let fR = 180.0 + lfoR * (2400.0 * p2 + 240.0)
                let kL = (tan(Double.pi * min(fL / sampleRate, 0.42)) - 1.0) / (tan(Double.pi * min(fL / sampleRate, 0.42)) + 1.0)
                let kR = (tan(Double.pi * min(fR / sampleRate, 0.42)) - 1.0) / (tan(Double.pi * min(fR / sampleRate, 0.42)) + 1.0)
                let fb = p3 * 0.72
                var yL = tanh(l + phaserFbL * fb)
                var yR = tanh(r + phaserFbR * fb)
                for s in 0..<6 {
                    let nextL = kL * yL + phaserStateL[s]
                    phaserStateL[s] = yL - kL * nextL
                    yL = nextL

                    let nextR = kR * yR + phaserStateR[s]
                    phaserStateR[s] = yR - kR * nextR
                    yR = nextR
                }
                phaserFbL = yL
                phaserFbR = yR
                let mix = 0.25 + p2 * 0.50
                l = l * (1.0 - mix * 0.4) + yL * mix
                r = r * (1.0 - mix * 0.4) + yR * mix

            case KerfFXType.flanger.rawValue:
                // RATE, DEPTH, FDBK
                let rateHz = 0.06 + p1 * p1 * 4.2
                flangerPhase += rateHz / sampleRate
                if flangerPhase >= 1.0 { flangerPhase -= 1.0 }
                let lfoL = 0.5 + 0.5 * sin(flangerPhase * 2.0 * Double.pi)
                let lfoR = 0.5 + 0.5 * sin((flangerPhase + 0.25) * 2.0 * Double.pi)
                let dL = (0.0005 + lfoL * p2 * 0.0075) * sampleRate
                let dR = (0.0005 + lfoR * p2 * 0.0075) * sampleRate
                let tapL = flangerLineL.read(delaySamples: dL)
                let tapR = flangerLineR.read(delaySamples: dR)
                let fb = (p3 * 1.44) - 0.72 // bipolar metallic/hollow sweep
                flangerLineL.write(tanh(l + tapL * fb))
                flangerLineR.write(tanh(r + tapR * fb))
                l = l * 0.65 + tapL * 0.55
                r = r * 0.65 + tapR * 0.55

            case KerfFXType.bitcrush.rawValue:
                // BITS (16 down to 2 bits), RATE (downsample 1..36x), MIX
                let holdPeriod = 1.0 + p2 * p2 * 35.0
                crushCounter += 1.0
                if crushCounter >= holdPeriod {
                    crushCounter -= holdPeriod
                    let bits = 16.0 - p1 * 13.8 // 16 -> 2.2 bits
                    let levels = pow(2.0, bits) * 0.5
                    crushHoldL = floor(l * levels + 0.5) / levels
                    crushHoldR = floor(r * levels + 0.5) / levels
                }
                l = l * (1.0 - p3) + crushHoldL * p3
                r = r * (1.0 - p3) + crushHoldR * p3

            case KerfFXType.chorus.rawValue:
                // RATE, DEPTH, MIX
                let rateHz = 0.15 + p1 * 3.8
                chorusPhase += rateHz / sampleRate
                if chorusPhase >= 1.0 { chorusPhase -= 1.0 }
                let lfoL = 0.5 + 0.5 * sin(chorusPhase * 2.0 * Double.pi)
                let lfoR = 0.5 + 0.5 * cos(chorusPhase * 2.0 * Double.pi)
                let dL = (0.008 + lfoL * p2 * 0.014) * sampleRate
                let dR = (0.009 + lfoR * p2 * 0.014) * sampleRate
                let tapL = chorusLineL.read(delaySamples: dL)
                let tapR = chorusLineR.read(delaySamples: dR)
                chorusLineL.write(l)
                chorusLineR.write(r)
                l = l * (1.0 - p3 * 0.45) + tapL * p3
                r = r * (1.0 - p3 * 0.45) + tapR * p3

            default:
                break
            }
        }

        // Guard against numerical instability from chained high-feedback FX
        if !l.isFinite { l = 0 }
        if !r.isFinite { r = 0 }
        return (l, r)
    }
}
