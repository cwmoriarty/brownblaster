import Foundation
import Synchronization

// All real-time audio types opt out of the module's default MainActor isolation.

nonisolated enum KerfArpMode: Int, CaseIterable, Identifiable, Sendable {
    case off = 0
    case up = 1
    case down = 2
    case upDown = 3
    case random = 4

    var id: Int { rawValue }

    var shortLabel: String {
        switch self {
        case .off:    return "ARP"
        case .up:     return "UP"
        case .down:   return "DN"
        case .upDown: return "U-D"
        case .random: return "RND"
        }
    }

    var displayName: String {
        switch self {
        case .off:    return "Off"
        case .up:     return "Up"
        case .down:   return "Down"
        case .upDown: return "Up-Down"
        case .random: return "Random"
        }
    }

    var lcdCode: String {
        switch self {
        case .off:    return "OFF"
        case .up:     return "UP"
        case .down:   return "dn"
        case .upDown: return "U-d"
        case .random: return "rnd"
        }
    }

    func next() -> KerfArpMode {
        let all = Self.allCases
        return all[(rawValue + 1) % all.count]
    }
}

nonisolated enum KerfMidiClockMode: Int, CaseIterable, Identifiable, Sendable {
    case off = 0
    case send = 1
    case sync = 2

    var id: Int { rawValue }

    var label: String {
        switch self {
        case .off:  return "OFF"
        case .send: return "SEND"
        case .sync: return "SYNC"
        }
    }

    var summary: String {
        switch self {
        case .off:  return "Internal clock only"
        case .send: return "Sending 24 PPQN clock + Start/Stop"
        case .sync: return "Syncing to external MIDI clock"
        }
    }
}

nonisolated enum KerfWaveFamily: Int, CaseIterable, Identifiable, Sendable {
    case mask = 0
    case bend = 1
    case eightBit = 2
    case hair = 3

    var id: Int { rawValue }

    var label: String {
        switch self {
        case .mask: return "Mask"
        case .bend: return "Bend"
        case .eightBit: return "8-bit"
        case .hair: return "Hair"
        }
    }

    var lcdCode: String {
        switch self {
        case .mask: return "nAS"
        case .bend: return "bEnd"
        case .eightBit: return "8bIt"
        case .hair: return "HAir"
        }
    }
}

nonisolated enum KerfSculptTool: Int, CaseIterable, Identifiable, Sendable {
    case carve = 0
    case pull = 1
    case pinch = 2
    case smear = 3
    case twist = 4

    var id: Int { rawValue }

    var label: String {
        switch self {
        case .carve: return "CARVE"
        case .pull: return "PULL"
        case .pinch: return "PINCH"
        case .smear: return "SMEAR"
        case .twist: return "TWIST"
        }
    }

    var lcdCode: String {
        switch self {
        case .carve: return "CrU"
        case .pull: return "PULL"
        case .pinch: return "PnCH"
        case .smear: return "SnEr"
        case .twist: return "tUSt"
        }
    }
}

nonisolated enum KerfScale: Int, CaseIterable, Identifiable, Sendable {
    case minorPent = 0
    case dorian = 1
    case lydian = 2
    case hirajoshi = 3
    case chromatic = 4

    var id: Int { rawValue }

    var name: String {
        switch self {
        case .minorPent: return "Minor Pentatonic"
        case .dorian: return "Dorian"
        case .lydian: return "Lydian"
        case .hirajoshi: return "Hirajoshi"
        case .chromatic: return "Chromatic"
        }
    }

    var lcdCode: String {
        switch self {
        case .minorPent: return "Pnt"
        case .dorian: return "dOr"
        case .lydian: return "LYd"
        case .hirajoshi: return "HIr"
        case .chromatic: return "CHr"
        }
    }

    /// 12 semitone offsets from root D2 (MIDI 38) spanning 12 musical scale degrees.
    var intervals12: [Int] {
        switch self {
        case .minorPent: return [0, 3, 5, 7, 10, 12, 15, 17, 19, 22, 24, 27]
        case .dorian:    return [0, 2, 3, 5, 7, 9, 10, 12, 14, 15, 17, 19]
        case .lydian:    return [0, 2, 4, 6, 7, 9, 11, 12, 14, 16, 18, 19]
        case .hirajoshi: return [0, 2, 3, 7, 8, 12, 14, 15, 19, 20, 24, 26]
        case .chromatic: return [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11]
        }
    }

    /// 8 playable pad note names (root D3 = MIDI 50).
    var padLabels: [String] {
        let names = ["C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"]
        let rootMidi = 50 // D3
        return (0..<8).map { deg in
            let midi = rootMidi + intervals12[deg]
            let oct = (midi / 12) - 1
            return "\(names[midi % 12])\(oct)"
        }
    }

    /// Unique pitch classes (`0..11`, root D = 2) belonging to this musical scale.
    var pitchClasses: Set<Int> {
        Set(intervals12.map { ((2 + $0) % 12 + 12) % 12 })
    }

    func frequencyHz(degree: Int, rootMidi: Int = 50, octaveOffset: Int = 0) -> Double {
        let clamped = min(max(degree, 0), 11)
        let midi = rootMidi + intervals12[clamped] + octaveOffset * 12
        return 440.0 * pow(2.0, Double(midi - 69) / 12.0)
    }
}

nonisolated struct KerfGesturePoint: Sendable {
    var u: Float // 0...1 horizontal across block
    var v: Float // -1...1 vertical displacement target
    var tool: KerfSculptTool
}

nonisolated enum KerfBlockSculptor {
    static let tableSize = 128

    /// Musical warm initial carved block profile so Kerf sounds rich immediately on unlock.
    static func defaultBlock() -> [Float] {
        var pts = [Float](repeating: 0, count: tableSize)
        for i in 0..<tableSize {
            let phase = (Double(i) / Double(tableSize)) * 2.0 * Double.pi
            // Gently notched fundamental + 2nd/3rd partial character
            let base = sin(phase) * 0.76
                + sin(2.0 * phase + 0.35) * 0.22
                - sin(3.0 * phase) * 0.14
            pts[i] = Float(min(max(base, -1.0), 1.0))
        }
        return pts
    }

    /// Applies one of Kerf's 5 physical sculpting tools at normalized position (u: 0...1, v: -1...1).
    static func apply(
        tool: KerfSculptTool,
        u: Float,
        v: Float,
        deltaX: Float = 0,
        strength: Float = 0.38,
        to block: inout [Float]
    ) {
        guard block.count == tableSize else { return }
        let center = Double(min(max(u, 0), 1)) * Double(tableSize - 1)
        let targetV = Double(min(max(v, -1), 1))
        let amt = Double(min(max(strength, 0.02), 1.0))

        switch tool {
        case .carve:
            // Sharp V-notch gouge carved toward the pointer Y (introduces biting harmonics)
            let radius = 10.0
            for i in 0..<tableSize {
                let d = abs(Double(i) - center)
                guard d < radius else { continue }
                let w = (1.0 - d / radius)
                let sharp = w * w
                let cur = Double(block[i])
                let carved = cur + (targetV - cur) * sharp * (0.65 * amt + 0.25)
                block[i] = Float(min(max(carved, -1.0), 1.0))
            }

        case .pull:
            // Broad smooth clay pull with wide Gaussian bell
            let sigma = 16.0
            for i in 0..<tableSize {
                let d = Double(i) - center
                let w = exp(-(d * d) / (2.0 * sigma * sigma))
                guard w > 0.01 else { continue }
                let cur = Double(block[i])
                let pulled = cur + (targetV - cur) * w * (0.48 * amt + 0.18)
                block[i] = Float(min(max(pulled, -1.0), 1.0))
            }

        case .pinch:
            // Compresses nearby vertices toward a sharp folded ridge / zero-crossing cusp
            let radius = 18.0
            let copy = block
            for i in 0..<tableSize {
                let d = Double(i) - center
                guard abs(d) < radius else { continue }
                let w = 1.0 - abs(d) / radius
                let srcPos = center + d * (1.0 + 0.55 * w * amt)
                let clampedPos = min(max(srcPos, 0.0), Double(tableSize - 1))
                let lo = Int(floor(clampedPos))
                let hi = min(tableSize - 1, lo + 1)
                let frac = clampedPos - Double(lo)
                let sampled = Double(copy[lo]) * (1.0 - frac) + Double(copy[hi]) * frac
                let folded = sin(sampled * (1.0 + 1.4 * w * amt) * Double.pi * 0.5)
                block[i] = Float(min(max(folded, -1.0), 1.0))
            }

        case .smear:
            // Smooths / blurs local jagged edges while gently drifting toward pointer height
            let radius = 16.0
            let copy = block
            for i in 0..<tableSize {
                let d = abs(Double(i) - center)
                guard d < radius else { continue }
                let w = (1.0 - d / radius) * (0.55 * amt + 0.20)
                let prev = copy[max(0, i - 2)]
                let prev1 = copy[max(0, i - 1)]
                let curr = copy[i]
                let next1 = copy[min(tableSize - 1, i + 1)]
                let next = copy[min(tableSize - 1, i + 2)]
                let avg = Double(prev + prev1 * 2 + curr * 3 + next1 * 2 + next) / 9.0
                let blended = Double(curr) * (1.0 - w) + avg * w
                block[i] = Float(min(max(blended, -1.0), 1.0))
            }

        case .twist:
            // Local phase-rotation / wavefold twist around the cursor (metallic FM shimmer)
            let radius = 20.0
            let copy = block
            let twistDir = deltaX == 0 ? (targetV >= 0 ? 1.0 : -1.0) : (deltaX > 0 ? 1.0 : -1.0)
            for i in 0..<tableSize {
                let d = Double(i) - center
                guard abs(d) < radius else { continue }
                let w = cos((d / radius) * Double.pi * 0.5)
                let shift = sin(w * Double.pi) * 6.5 * amt * twistDir
                let wrapped = (Double(i) + shift).truncatingRemainder(dividingBy: Double(tableSize))
                let idxPos = wrapped < 0 ? wrapped + Double(tableSize) : wrapped
                let lo = Int(floor(idxPos)) % tableSize
                let hi = (lo + 1) % tableSize
                let frac = idxPos - floor(idxPos)
                let s = Double(copy[lo]) * (1.0 - frac) + Double(copy[hi]) * frac
                let wavefolded = sin((s + targetV * 0.25 * w) * Double.pi * 0.68)
                block[i] = Float(min(max(wavefolded, -1.0), 1.0))
            }
        }
    }
}

// MARK: - Lock-Free Real-Time Kerf DSP Engine

nonisolated private struct KerfResonatorBand {
    var b0: Double = 0
    var b2: Double = 0
    var a1: Double = 0
    var a2: Double = 0
    var z1L: Double = 0
    var z2L: Double = 0
    var z1R: Double = 0
    var z2R: Double = 0

    mutating func configure(freqHz: Double, q: Double, sampleRate: Double) {
        let clampedF = min(max(freqHz, 45.0), sampleRate * 0.42)
        let w0 = 2.0 * Double.pi * clampedF / sampleRate
        let cosW0 = cos(w0)
        let sinW0 = sin(w0)
        let alpha = sinW0 / (2.0 * max(1.0, q))
        let a0 = 1.0 + alpha
        // Constant-0-dB-peak bandpass so all 12 resonators stay balanced without exploding
        b0 = alpha / a0
        b2 = -alpha / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha) / a0
    }

    @inline(__always)
    mutating func processL(_ x: Double) -> Double {
        let y = b0 * x + z1L
        z1L = -a1 * y + z2L
        z2L = b2 * x - a2 * y
        return y
    }

    @inline(__always)
    mutating func processR(_ x: Double) -> Double {
        let y = b0 * x + z1R
        z1R = -a1 * y + z2R
        z2R = b2 * x - a2 * y
        return y
    }

    mutating func clear() {
        z1L = 0; z2L = 0; z1R = 0; z2R = 0
    }
}

nonisolated private struct KerfAllpass {
    private let buffer: UnsafeMutablePointer<Double>
    let length: Int
    private var idx: Int = 0

    init(length: Int) {
        self.length = max(8, length)
        self.buffer = .allocate(capacity: self.length)
        self.buffer.initialize(repeating: 0, count: self.length)
    }

    func deallocate() {
        buffer.deinitialize(count: length)
        buffer.deallocate()
    }

    mutating func clear() {
        buffer.update(repeating: 0, count: length)
        idx = 0
    }

    @inline(__always)
    mutating func process(_ x: Double, coeff g: Double) -> Double {
        let delayed = buffer[idx]
        let v = x + delayed * g
        buffer[idx] = v
        idx += 1
        if idx >= length { idx = 0 }
        return delayed - v * g
    }
}

nonisolated private struct KerfVoice {
    var active: Bool = false
    var midiNote: Int = -1
    var heldByMidi: Bool = false
    var phaseA: Double = 0
    var phaseB: Double = 0
    var phaseC: Double = 0
    var phaseD: Double = 0
    var phaseE: Double = 0
    var phaseF: Double = 0
    var freqHz: Double = 146.83
    var env: Double = 0
    var envStage: Int = 0 // 0=idle, 1=attack, 2=decay/sustain
    var velocity: Double = 1.0
    var exciterEnv: Double = 0
    var pitchEnv: Double = 0
    var auxA: Double = 0
    var auxB: Double = 0
    var svfLp: Double = 0
    var svfBp: Double = 0
    var svfLp2: Double = 0
    var svfBp2: Double = 0
    var sampleHold: Double = 0
    var sampleHoldPhase: Double = 0
    var lfsr: UInt32 = 0x5A3D
    var morphBoost: Double = 0
    var cutPhase: Double = 0
    var cutActive: Bool = false
    var pan: Double = 0
    var age: UInt64 = 0

    mutating func trigger(
        midiNote: Int,
        freqHz: Double,
        velocity: Double,
        morphBoost: Double,
        cutActive: Bool,
        heldByMidi: Bool,
        pan: Double,
        age: UInt64
    ) {
        self.active = true
        self.midiNote = midiNote
        self.heldByMidi = heldByMidi
        self.freqHz = freqHz
        self.velocity = velocity
        self.envStage = 1
        self.exciterEnv = 1.0
        self.pitchEnv = 1.0
        self.auxA = 0
        self.auxB = 0
        self.svfLp = 0
        self.svfBp = 0
        self.svfLp2 = 0
        self.svfBp2 = 0
        self.sampleHoldPhase = 0
        self.lfsr = 0x5A3D
        self.phaseA = 0
        self.phaseB = 0
        self.phaseC = 0
        self.phaseD = 0
        self.phaseE = 0
        self.phaseF = 0
        self.morphBoost = morphBoost
        self.cutActive = cutActive
        self.cutPhase = 0
        self.pan = pan
        self.age = age
    }

    mutating func reset() {
        active = false
        midiNote = -1
        heldByMidi = false
        env = 0
        envStage = 0
        exciterEnv = 0
        pitchEnv = 0
        auxA = 0
        auxB = 0
        svfLp = 0
        svfBp = 0
        svfLp2 = 0
        svfBp2 = 0
        sampleHold = 0
        sampleHoldPhase = 0
        lfsr = 0x5A3D
    }
}

nonisolated final class KerfDSP: @unchecked Sendable {
    static let blockSize = KerfBlockSculptor.tableSize
    static let voiceCount = 8
    static let resonatorCount = 12
    private static let midiQueueCapacity = 64
    private static let midiQueueMask = midiQueueCapacity - 1
    private static let midiOutQueueCapacity = 256
    private static let midiOutQueueMask = midiOutQueueCapacity - 1
    private static let extClockQueueCapacity = 64
    private static let extClockQueueMask = extClockQueueCapacity - 1
    private static let maxOutGates = 16

    // Outbound MIDI event kinds packed into bits 24..27 of UInt32
    static let midiOutKindNoteOn: UInt32 = 1
    static let midiOutKindNoteOff: UInt32 = 2
    static let midiOutKindClock: UInt32 = 3
    static let midiOutKindStart: UInt32 = 4
    static let midiOutKindStop: UInt32 = 5

    // Incoming external clock commands
    static let extClockCmdTick: UInt32 = 1
    static let extClockCmdStart: UInt32 = 2
    static let extClockCmdContinue: UInt32 = 3
    static let extClockCmdStop: UInt32 = 4

    // Pre-cached immutable step arrays & in-key Turing Machine note pools for zero-allocation audio thread reads
    private static let cachedPatternSteps: [[KerfMelodyStep]] = KerfPatternPreset.allCases.map { $0.melodySteps }
    private static let cachedPatternDivisions: [Double] = KerfPatternPreset.allCases.map { $0.stepsPerBeat }
    private static let cachedPatternScalePools: [[Int]] = KerfPatternPreset.allCases.map { preset in
        let pcs = preset.pitchClasses
        let notes = (50...79).filter { pcs.contains($0 % 12) }
        return notes.count >= 4 ? notes : [50, 53, 55, 57, 60, 62, 65, 67, 69, 72, 74]
    }
    private static let cachedPatternBassPools: [[Int]] = KerfPatternPreset.allCases.map { preset in
        let pcs = preset.pitchClasses
        let notes = (36...52).filter { pcs.contains($0 % 12) }
        return notes.count >= 2 ? notes : [38, 41, 43, 45, 48, 50]
    }
    static let maxSequenceSteps = 64

    let sampleRate: Double
    let fxChain: KerfFXChain

    // Lock-free parameters written from MainActor, read on audio render thread
    private let blockBits: UnsafeMutablePointer<Atomic<UInt32>>
    private let waveFamilyRaw = Atomic<Int>(KerfWaveFamily.bend.rawValue)
    private let plaitsEngineRaw = Atomic<Int>(KerfPlaitsEngine.virtualAnalog.rawValue)
    private let eightBitEngineRaw = Atomic<Int>(KerfEightBitEngine.nesPulse.rawValue)
    private let scaleRaw = Atomic<Int>(KerfScale.minorPent.rawValue)
    private let patternRaw = Atomic<Int>(KerfPatternPreset.bachCMinorFugue.rawValue)
    private let strikeBits = Atomic<UInt32>(Float(0.48).bitPattern)
    private let boreBits = Atomic<UInt32>(Float(0.58).bitPattern)
    private let driftBits = Atomic<UInt32>(Float(0.42).bitPattern)
    private let decayBits = Atomic<UInt32>(Float(0.52).bitPattern)
    private let bpmBits = Atomic<UInt32>(Float(94.0).bitPattern)
    private let pitchBendBits = Atomic<UInt32>(Float(0.0).bitPattern)
    private let seqRunning = Atomic<Bool>(true)
    private let currentStepAtom = Atomic<Int>(0)
    private let swingAtom = Atomic<Int>(0) // 0...128
    private let turingAmountAtom = Atomic<Int>(0) // 0 (locked) ... 128 (pure randomness)
    private let turingReseedAtom = Atomic<UInt64>(0)
    private let turingMutatedAtom = Atomic<Bool>(false)
    private let turingSnapNotes: UnsafeMutablePointer<Atomic<Int>>
    private let turingSnapBass: UnsafeMutablePointer<Atomic<Int>>

    // Lock-free Arpeggiator + MIDI Out + Clock Sync controls
    private let arpModeRaw = Atomic<Int>(KerfArpMode.off.rawValue)
    private let arpLatchAtom = Atomic<Bool>(true)
    private let arpNotesLowAtom = Atomic<UInt64>(0)
    private let arpNotesHighAtom = Atomic<UInt64>(0)
    private let arpPlayingNoteAtom = Atomic<Int>(-1)
    private let midiOutNotesEnabledAtom = Atomic<Bool>(true)
    private let midiClockModeRaw = Atomic<Int>(KerfMidiClockMode.send.rawValue)
    private let extClockLockedAtom = Atomic<Bool>(false)
    private let extClockBpmBits = Atomic<UInt32>(Float(120.0).bitPattern)
    private let midiOutFlushGenAtom = Atomic<UInt64>(0)

    // Lock-free 64-event incoming MIDI / keyboard / Arp command queue
    // Packed UInt32:
    //   bit 20 = clearArp, bit 19 = arpToggleNote, bit 18 = fromExternalMidi,
    //   bit 17 = sustain, bit 16 = isNoteOn, bits 8..15 = midiNote, bits 0..7 = velocity 0..127
    private let midiQueue: UnsafeMutablePointer<Atomic<UInt32>>
    private let midiWriteHead = Atomic<UInt64>(0)
    private var midiReadHead: UInt64 = 0

    // Lock-free 256-event SPSC outbound MIDI queue (audio thread producer -> MIDI Out consumer)
    private let midiOutQueue: UnsafeMutablePointer<Atomic<UInt32>>
    private let midiOutWriteHead = Atomic<UInt64>(0)
    private let midiOutReadHead = Atomic<UInt64>(0)

    // Lock-free 64-event external MIDI clock queue (CoreMIDI thread producer -> audio thread consumer)
    private let extClockQueue: UnsafeMutablePointer<Atomic<UInt32>>
    private let extClockWriteHead = Atomic<UInt64>(0)
    private var extClockReadHead: UInt64 = 0

    private var lastPatternRaw: Int = -1
    private var lastTuringReseed: UInt64 = 0
    private var turingShiftReg: UInt16 = 0xACE1
    private var turingNotes: [Int]
    private var turingBass: [Int]

    // Audio-thread-only Arpeggiator, MIDI Out gate & Clock Sync state
    private var arpNotesLow: UInt64 = 0
    private var arpNotesHigh: UInt64 = 0
    private var extHeldLow: UInt64 = 0
    private var extHeldHigh: UInt64 = 0
    private var arpSortedBuf: [Int]
    private var arpStepIndex: Int = 0
    private var arpSampleAccum: Double = 0
    private var arpLastRandomIdx: Int = -1
    private var lastArpModeRaw: Int = 0

    private var outGateMidi: [Int]
    private var outGateSamples: [Int]
    private var lastMidiOutFlushGen: UInt64 = 0
    private var clockOutAccum: Double = 0
    private var clockOutWasRunning: Bool = false

    private var extClockWatchdog: Int = 0
    private var extSeqTickAccum: Double = 0
    private var extArpTickAccum: Double = 0
    private var extSeqPendingDelay: Int = -1
    private var extArpPendingDelay: Int = -1

    // Audio-thread-only DSP state
    private var voices: [KerfVoice]
    private var resonators: [KerfResonatorBand]
    private var lastResonatorScale: Int = -1
    private var lastResonatorBore: Double = -1
    private var dispL: [KerfAllpass]
    private var dispR: [KerfAllpass]
    private let delayL: UnsafeMutablePointer<Double>
    private let delayR: UnsafeMutablePointer<Double>
    private let delayLenL: Int
    private let delayLenR: Int
    private var delayIdxL: Int = 0
    private var delayIdxR: Int = 0
    private var plateL: [KerfAllpass]
    private var plateR: [KerfAllpass]
    private var tubeFbL: Double = 0
    private var tubeFbR: Double = 0
    private var lpToneL: Double = 0
    private var lpToneR: Double = 0
    private var dcX1L: Double = 0
    private var dcY1L: Double = 0
    private var dcX1R: Double = 0
    private var dcY1R: Double = 0

    private var smoothStrike: Double = 0.48
    private var smoothBore: Double = 0.58
    private var smoothDrift: Double = 0.42
    private var smoothDecay: Double = 0.52
    private var lfoPhase: Double = 0
    private var seqSampleAccum: Double = 0
    private var seqStepIndex: Int = 0
    private var voiceAgeCounter: UInt64 = 1
    private var noiseSeed: UInt64 = 0x9E37_79B9_7F4A_7C15
    private var localBlock: [Double]
    private var blockRefreshCounter: Int = 0

    init(sampleRate: Double = 48_000.0) {
        self.sampleRate = sampleRate
        self.fxChain = KerfFXChain(sampleRate: sampleRate)
        self.blockBits = .allocate(capacity: Self.blockSize)
        let initBlock = KerfBlockSculptor.defaultBlock()
        self.localBlock = [Double](repeating: 0, count: Self.blockSize)
        for i in 0..<Self.blockSize {
            blockBits.advanced(by: i).initialize(to: Atomic<UInt32>(initBlock[i].bitPattern))
            localBlock[i] = Double(initBlock[i])
        }

        self.midiQueue = .allocate(capacity: Self.midiQueueCapacity)
        for i in 0..<Self.midiQueueCapacity {
            midiQueue.advanced(by: i).initialize(to: Atomic<UInt32>(0))
        }

        self.midiOutQueue = .allocate(capacity: Self.midiOutQueueCapacity)
        for i in 0..<Self.midiOutQueueCapacity {
            midiOutQueue.advanced(by: i).initialize(to: Atomic<UInt32>(0))
        }

        self.extClockQueue = .allocate(capacity: Self.extClockQueueCapacity)
        for i in 0..<Self.extClockQueueCapacity {
            extClockQueue.advanced(by: i).initialize(to: Atomic<UInt32>(0))
        }

        self.arpSortedBuf = [Int](repeating: 0, count: 128)
        self.outGateMidi = [Int](repeating: -1, count: Self.maxOutGates)
        self.outGateSamples = [Int](repeating: 0, count: Self.maxOutGates)

        self.turingSnapNotes = .allocate(capacity: Self.maxSequenceSteps)
        self.turingSnapBass = .allocate(capacity: Self.maxSequenceSteps)
        self.turingNotes = [Int](repeating: -1, count: Self.maxSequenceSteps)
        self.turingBass = [Int](repeating: -1, count: Self.maxSequenceSteps)
        for i in 0..<Self.maxSequenceSteps {
            turingSnapNotes.advanced(by: i).initialize(to: Atomic<Int>(-1))
            turingSnapBass.advanced(by: i).initialize(to: Atomic<Int>(-1))
        }

        self.voices = [KerfVoice](repeating: KerfVoice(), count: Self.voiceCount)
        self.resonators = [KerfResonatorBand](repeating: KerfResonatorBand(), count: Self.resonatorCount)

        // Prime-length allpass diffusers for dispersion & stereo plate reverb
        let scaleSR = sampleRate / 48_000.0
        self.dispL = [43, 79, 131, 197].map { KerfAllpass(length: Int(Double($0) * scaleSR)) }
        self.dispR = [47, 83, 137, 211].map { KerfAllpass(length: Int(Double($0) * scaleSR)) }

        self.plateL = [541, 787, 1129, 1559].map { KerfAllpass(length: Int(Double($0) * scaleSR)) }
        self.plateR = [577, 823, 1181, 1613].map { KerfAllpass(length: Int(Double($0) * scaleSR)) }

        self.delayLenL = max(64, Int(0.187 * sampleRate))
        self.delayLenR = max(64, Int(0.251 * sampleRate))
        self.delayL = .allocate(capacity: delayLenL)
        self.delayR = .allocate(capacity: delayLenR)
        self.delayL.initialize(repeating: 0, count: delayLenL)
        self.delayR.initialize(repeating: 0, count: delayLenR)

        updateResonatorsIfNeeded(scale: .minorPent, bore: 0.58)
    }

    deinit {
        blockBits.deinitialize(count: Self.blockSize)
        blockBits.deallocate()
        midiQueue.deinitialize(count: Self.midiQueueCapacity)
        midiQueue.deallocate()
        midiOutQueue.deinitialize(count: Self.midiOutQueueCapacity)
        midiOutQueue.deallocate()
        extClockQueue.deinitialize(count: Self.extClockQueueCapacity)
        extClockQueue.deallocate()
        turingSnapNotes.deinitialize(count: Self.maxSequenceSteps)
        turingSnapNotes.deallocate()
        turingSnapBass.deinitialize(count: Self.maxSequenceSteps)
        turingSnapBass.deallocate()
        for ap in dispL { ap.deallocate() }
        for ap in dispR { ap.deallocate() }
        for ap in plateL { ap.deallocate() }
        for ap in plateR { ap.deallocate() }
        delayL.deinitialize(count: delayLenL)
        delayL.deallocate()
        delayR.deinitialize(count: delayLenR)
        delayR.deallocate()
    }

    // MARK: - MainActor Parameter Setters

    func setBlock(_ samples: [Float]) {
        let count = min(samples.count, Self.blockSize)
        for i in 0..<count {
            blockBits[i].store(samples[i].bitPattern, ordering: .relaxed)
        }
    }

    func setWaveFamily(_ family: KerfWaveFamily) {
        waveFamilyRaw.store(family.rawValue, ordering: .relaxed)
    }

    func setPlaitsEngine(_ engine: KerfPlaitsEngine) {
        plaitsEngineRaw.store(engine.rawValue, ordering: .relaxed)
    }

    func setEightBitEngine(_ engine: KerfEightBitEngine) {
        eightBitEngineRaw.store(engine.rawValue, ordering: .relaxed)
    }

    func setScale(_ scale: KerfScale) {
        scaleRaw.store(scale.rawValue, ordering: .relaxed)
    }

    func setPattern(_ pattern: KerfPatternPreset) {
        patternRaw.store(pattern.rawValue, ordering: .relaxed)
    }

    func setStrike(_ value: Float) {
        strikeBits.store(min(max(value, 0), 1).bitPattern, ordering: .relaxed)
    }

    func setBore(_ value: Float) {
        boreBits.store(min(max(value, 0), 1).bitPattern, ordering: .relaxed)
    }

    func setDrift(_ value: Float) {
        driftBits.store(min(max(value, 0), 1).bitPattern, ordering: .relaxed)
    }

    func setDecay(_ value: Float) {
        decayBits.store(min(max(value, 0), 1).bitPattern, ordering: .relaxed)
    }

    func setBPM(_ bpm: Float) {
        bpmBits.store(min(max(bpm, 56), 184).bitPattern, ordering: .relaxed)
    }

    func setPitchBend(semitones: Float) {
        pitchBendBits.store(min(max(semitones, -2.0), 2.0).bitPattern, ordering: .relaxed)
    }

    func setSequencerRunning(_ running: Bool) {
        seqRunning.store(running, ordering: .relaxed)
    }

    func setSwing(_ value: Int) {
        swingAtom.store(min(max(value, 0), 128), ordering: .relaxed)
    }

    func setTuringAmount(_ value: Int) {
        turingAmountAtom.store(min(max(value, 0), 128), ordering: .relaxed)
    }

    func setArpMode(_ mode: KerfArpMode) {
        arpModeRaw.store(mode.rawValue, ordering: .relaxed)
    }

    func setArpLatch(_ latch: Bool) {
        arpLatchAtom.store(latch, ordering: .relaxed)
    }

    func setMidiOutNotesEnabled(_ enabled: Bool) {
        midiOutNotesEnabledAtom.store(enabled, ordering: .relaxed)
        if !enabled {
            requestMidiOutFlush()
        }
    }

    func setMidiClockMode(_ mode: KerfMidiClockMode) {
        midiClockModeRaw.store(mode.rawValue, ordering: .relaxed)
        if mode != .sync {
            extClockLockedAtom.store(false, ordering: .relaxed)
        }
    }

    func requestMidiOutFlush() {
        _ = midiOutFlushGenAtom.wrappingAdd(1, ordering: .releasing)
    }

    var isExternalClockLocked: Bool {
        extClockLockedAtom.load(ordering: .relaxed)
    }

    var externalClockBPM: Float {
        Float(bitPattern: extClockBpmBits.load(ordering: .relaxed))
    }

    var currentArpPlayingNote: Int {
        arpPlayingNoteAtom.load(ordering: .relaxed)
    }

    func snapshotArpLatchedNotes() -> Set<Int> {
        let lo = arpNotesLowAtom.load(ordering: .relaxed)
        let hi = arpNotesHighAtom.load(ordering: .relaxed)
        if lo == 0 && hi == 0 { return [] }
        var out = Set<Int>()
        var mLo = lo
        while mLo != 0 {
            let bit = mLo.trailingZeroBitCount
            out.insert(bit)
            mLo &= mLo - 1
        }
        var mHi = hi
        while mHi != 0 {
            let bit = mHi.trailingZeroBitCount
            out.insert(64 + bit)
            mHi &= mHi - 1
        }
        return out
    }

    func resetTuringToPattern() {
        _ = turingReseedAtom.wrappingAdd(1, ordering: .releasing)
    }

    var isTuringSequenceMutated: Bool {
        turingMutatedAtom.load(ordering: .relaxed)
    }

    func snapshotTuringSteps(count: Int) -> [(note: Int?, bass: Int?)] {
        let n = min(max(count, 0), Self.maxSequenceSteps)
        var out: [(note: Int?, bass: Int?)] = []
        out.reserveCapacity(n)
        for i in 0..<n {
            let noteVal = turingSnapNotes[i].load(ordering: .relaxed)
            let bassVal = turingSnapBass[i].load(ordering: .relaxed)
            out.append((note: noteVal >= 0 ? noteVal : nil, bass: bassVal >= 0 ? bassVal : nil))
        }
        return out
    }

    func triggerPadNote(degree: Int) {
        let scale = KerfScale(rawValue: scaleRaw.load(ordering: .relaxed)) ?? .minorPent
        let clamped = min(max(degree, 0), 11)
        let midi = 50 + scale.intervals12[clamped]
        enqueueMidiNoteOn(midi: midi, velocity: 0.92, sustain: false, fromExternalMidi: false)
    }

    /// Thread-safe lock-free MIDI Note On (safe from UI or CoreMIDI thread).
    func enqueueMidiNoteOn(midi: Int, velocity: Float = 0.90, sustain: Bool = false, fromExternalMidi: Bool = false) {
        let m = UInt32(min(max(midi, 12), 115))
        let v = UInt32(min(max(Int((velocity * 127.0).rounded()), 1), 127))
        let sustainBit: UInt32 = sustain ? (1 << 17) : 0
        let extBit: UInt32 = fromExternalMidi ? (1 << 18) : 0
        let packed: UInt32 = (1 << 16) | sustainBit | extBit | (m << 8) | v
        let idx = midiWriteHead.wrappingAdd(1, ordering: .acquiringAndReleasing).oldValue
        midiQueue[Int(idx) & Self.midiQueueMask].store(packed, ordering: .releasing)
    }

    /// Thread-safe lock-free MIDI Note Off.
    func enqueueMidiNoteOff(midi: Int, fromExternalMidi: Bool = false) {
        let m = UInt32(min(max(midi, 12), 115))
        let extBit: UInt32 = fromExternalMidi ? (1 << 18) : 0
        let packed: UInt32 = extBit | (m << 8)
        let idx = midiWriteHead.wrappingAdd(1, ordering: .acquiringAndReleasing).oldValue
        midiQueue[Int(idx) & Self.midiQueueMask].store(packed, ordering: .releasing)
    }

    /// Toggles a MIDI note in/out of the latched arpeggiator chord (lock-free, touchscreen ergonomics).
    func enqueueArpToggleNote(midi: Int) {
        let m = UInt32(min(max(midi, 12), 115))
        let packed: UInt32 = (1 << 19) | (m << 8)
        let idx = midiWriteHead.wrappingAdd(1, ordering: .acquiringAndReleasing).oldValue
        midiQueue[Int(idx) & Self.midiQueueMask].store(packed, ordering: .releasing)
    }

    /// Clears all latched and held arpeggiator notes cleanly.
    func enqueueArpClear() {
        let packed: UInt32 = (1 << 20)
        let idx = midiWriteHead.wrappingAdd(1, ordering: .acquiringAndReleasing).oldValue
        midiQueue[Int(idx) & Self.midiQueueMask].store(packed, ordering: .releasing)
    }

    /// Enqueues an incoming external MIDI Real-Time clock command (0xF8/0xFA/0xFB/0xFC) from CoreMIDI thread.
    func enqueueExternalClock(command: UInt32, measuredBPM: Float? = nil) {
        if let bpm = measuredBPM {
            let clamped = min(max(bpm, 56.0), 184.0)
            extClockBpmBits.store(clamped.bitPattern, ordering: .relaxed)
        }
        let idx = extClockWriteHead.wrappingAdd(1, ordering: .acquiringAndReleasing).oldValue
        extClockQueue[Int(idx) & Self.extClockQueueMask].store(command, ordering: .releasing)
    }

    /// Lock-free consumer drain for outbound MIDI notes & 24 PPQN clock events.
    func drainMidiOutEvents(into buffer: inout [UInt32]) -> Int {
        let writeH = midiOutWriteHead.load(ordering: .acquiring)
        var readH = midiOutReadHead.load(ordering: .relaxed)
        if readH >= writeH { return 0 }
        // If consumer fell far behind, jump to latest window
        if writeH &- readH > UInt64(Self.midiOutQueueCapacity) {
            readH = writeH &- UInt64(Self.midiOutQueueCapacity)
        }
        var count = 0
        let maxCount = buffer.count
        while readH < writeH && count < maxCount {
            buffer[count] = midiOutQueue[Int(readH) & Self.midiOutQueueMask].load(ordering: .acquiring)
            readH &+= 1
            count += 1
        }
        midiOutReadHead.store(readH, ordering: .releasing)
        return count
    }

    var currentPlayingStep: Int {
        currentStepAtom.load(ordering: .relaxed)
    }

    func resetAudioState() {
        for i in 0..<Self.voiceCount { voices[i].reset() }
        for i in 0..<Self.resonatorCount { resonators[i].clear() }
        for i in 0..<dispL.count { dispL[i].clear() }
        for i in 0..<dispR.count { dispR[i].clear() }
        for i in 0..<plateL.count { plateL[i].clear() }
        for i in 0..<plateR.count { plateR[i].clear() }
        delayL.update(repeating: 0, count: delayLenL)
        delayR.update(repeating: 0, count: delayLenR)
        fxChain.clearAudioState()
        tubeFbL = 0; tubeFbR = 0
        lpToneL = 0; lpToneR = 0
        dcX1L = 0; dcY1L = 0; dcX1R = 0; dcY1R = 0
        seqSampleAccum = 0
        seqStepIndex = 0
        arpSampleAccum = 0
        arpStepIndex = 0
        arpNotesLow = 0
        arpNotesHigh = 0
        extHeldLow = 0
        extHeldHigh = 0
        arpNotesLowAtom.store(0, ordering: .relaxed)
        arpNotesHighAtom.store(0, ordering: .relaxed)
        arpPlayingNoteAtom.store(-1, ordering: .relaxed)
        for i in 0..<Self.maxOutGates {
            outGateMidi[i] = -1
            outGateSamples[i] = 0
        }
        clockOutAccum = 0
        clockOutWasRunning = false
        extClockWatchdog = 0
        extSeqTickAccum = 0
        extArpTickAccum = 0
        extSeqPendingDelay = -1
        extArpPendingDelay = -1
        extClockLockedAtom.store(false, ordering: .relaxed)
        currentStepAtom.store(0, ordering: .relaxed)
        midiReadHead = midiWriteHead.load(ordering: .acquiring)
        extClockReadHead = extClockWriteHead.load(ordering: .acquiring)
    }

    // MARK: - Audio Render Thread

    @inline(__always)
    private func nextNoise() -> Double {
        noiseSeed ^= noiseSeed >> 12
        noiseSeed ^= noiseSeed << 25
        noiseSeed ^= noiseSeed >> 27
        let bits = (noiseSeed &* 0x2545_F491_4F6C_DD1D) >> 40
        return (Double(bits) * (2.0 / 16_777_216.0)) - 1.0
    }

    @inline(__always)
    private func sampleBlock(phase: Double) -> Double {
        let p = phase - floor(phase)
        let scaled = p * Double(Self.blockSize)
        let i0 = Int(scaled) & (Self.blockSize - 1)
        let i1 = (i0 + 1) & (Self.blockSize - 1)
        let frac = scaled - floor(scaled)
        return localBlock[i0] * (1.0 - frac) + localBlock[i1] * frac
    }

    @inline(__always)
    private func evalWave(phase: Double, family: KerfWaveFamily, bite: Double, morph: Double) -> Double {
        let p = phase - floor(phase)
        let blockVal = sampleBlock(phase: p)

        switch family {
        case .mask:
            // Kerf MASK: sine cut into 8 segments flipped, repeated, or silenced by carved block
            let seg = Int(p * 8.0) & 7
            let segFrac = (p * 8.0) - floor(p * 8.0)
            let gateSample = localBlock[(seg * 16 + 8) & (Self.blockSize - 1)]
            let threshold = 0.08 + bite * 0.28
            if abs(gateSample) < threshold {
                return blockVal * 0.12 // silenced segment kerf cut
            }
            let effectivePhase: Double
            if gateSample < 0 {
                effectivePhase = 1.0 - p // flipped segment
            } else if morph > 0.35 && (seg & 1) == 1 {
                effectivePhase = segFrac // repeated micro-segment
            } else {
                effectivePhase = p
            }
            let s = sin(effectivePhase * 2.0 * Double.pi)
            return s * 0.62 + blockVal * 0.38

        case .bend:
            // Kerf BEND: phase distortion guided directly by the carved block curvature
            let warpAmount = 0.22 + bite * 0.42 + morph * 0.18
            let warped = p + blockVal * warpAmount
            let s = sin(warped * 2.0 * Double.pi)
            return s * 0.70 + blockVal * 0.30

        case .eightBit:
            // Kerf 8-BIT: 256-step ramp through carved transfer curve with bit invert & mask
            let ramp = Int(p * 255.0) & 0xFF
            let curveVal = sampleBlock(phase: Double(ramp) / 256.0)
            let q = Int(min(max((curveVal * 0.5 + 0.5) * 255.0, 0.0), 255.0))
            let invertMask = Int(bite * 96.0 + morph * 64.0) & 0x5A
            let bitClear = (bite > 0.65) ? 0xFE : 0xFF
            let mangled = (q ^ invertMask) & bitClear
            let out = (Double(mangled) / 127.5) - 1.0
            return out * 0.72 + curveVal * 0.28

        case .hair:
            return 0.0
        }
    }

    /// Evaluates one audio sample for a single voice using one of the 10 retro 8-bit video game
    /// sound generators (PWM, 4-bit Triangle, SID Ring, Atari Poly, and resonant SVF HPF).
    @inline(__always)
    private func evalEightBitVoice(
        _ v: inout KerfVoice,
        engine: KerfEightBitEngine,
        freq: Double,
        p1: Double,
        p2: Double,
        p3: Double
    ) -> Double {
        let twoPi = 2.0 * Double.pi
        let sr = sampleRate
        let invSR = 1.0 / sr
        let f = min(max(freq, 24.0), sr * 0.42)
        let dt = f * invSR

        @inline(__always) func advance(_ ph: inout Double, _ inc: Double) -> Bool {
            ph += inc
            if ph >= 1.0 {
                ph -= floor(ph)
                return true
            }
            return false
        }

        @inline(__always) func applySVFHighPass(_ x: Double, cutoffHz: Double, reso: Double) -> Double {
            let fc = min(max(cutoffHz, 28.0), sr * 0.24)
            let coeff = min(0.76, 2.0 * sin(Double.pi * fc * invSR))
            let damp = max(0.24, 1.45 - min(max(reso, 0.0), 0.96) * 1.18)
            let hp = x - v.svfLp - damp * v.svfBp
            v.svfBp += coeff * hp
            v.svfLp += coeff * v.svfBp
            if !v.svfBp.isFinite || abs(v.svfBp) > 8.0 || !v.svfLp.isFinite {
                v.svfBp = 0
                v.svfLp = 0
                return x * 0.6
            }
            return tanh(hp * 0.92)
        }

        switch engine {
        case .nesPulse:
            // 01: NES 2A03 Pulse with classic duty ratios (12.5%..50%), 4-bit DAC grit & console HPF
            _ = advance(&v.phaseA, dt)
            let pw = 0.08 + p1 * 0.44
            var sig = v.phaseA < pw ? 0.78 : -0.78
            if p2 > 0.05 {
                let lv = max(2.0, 14.0 - p2 * 11.0)
                sig = floor((sig + sin(v.phaseA * twoPi) * 0.18 * p2) * lv + 0.5) / lv
            }
            let hpfHz = 32.0 * pow(125.0, p3)
            return applySVFHighPass(sig, cutoffHz: hpfHz, reso: 0.16)

        case .sidPwm:
            // 02: Commodore 64 SID animated LFO pulse-width modulation + crisp HPF
            _ = advance(&v.phaseA, dt)
            _ = advance(&v.phaseB, (0.45 + p2 * 5.2) * invSR)
            let lfo = sin(v.phaseB * twoPi)
            let pw = min(max(0.10 + p1 * 0.78 + lfo * (0.04 + p2 * 0.34), 0.06), 0.94)
            let sig = v.phaseA < pw ? 0.78 : -0.78
            let hpfHz = 32.0 * pow(125.0, p3)
            return applySVFHighPass(sig, cutoffHz: hpfHz, reso: 0.24)

        case .dualPwm:
            // 03: Twin detuned arcade / C64 PWM stack with opposing modulation + HPF
            _ = advance(&v.phaseA, dt)
            let detRatio = pow(2.0, 0.006 + p2 * 0.048)
            _ = advance(&v.phaseB, min(0.45, dt * detRatio))
            _ = advance(&v.phaseC, 0.85 * invSR)
            let mod = sin(v.phaseC * twoPi) * 0.16
            let pwA = min(max(0.14 + p1 * 0.68 + mod, 0.07), 0.93)
            let pwB = min(max(0.14 + p1 * 0.68 - mod, 0.07), 0.93)
            let sqA = v.phaseA < pwA ? 0.54 : -0.54
            let sqB = v.phaseB < pwB ? 0.54 : -0.54
            let hpfHz = 32.0 * pow(125.0, p3)
            return applySVFHighPass(sqA + sqB, cutoffHz: hpfHz, reso: 0.20)

        case .nesTriangle:
            // 04: NES 2A03 32-step (4-bit quantized) staircase triangle + sub-octave + HPF
            _ = advance(&v.phaseA, dt)
            _ = advance(&v.phaseB, dt * 0.5)
            let rawTri = 1.0 - 4.0 * abs(v.phaseA - 0.5)
            let levels = max(3.0, 16.0 - p1 * 12.0)
            let stepped = floor(rawTri * levels + 0.5) / levels
            let subTri = 1.0 - 4.0 * abs(v.phaseB - 0.5)
            let sig = (stepped * 0.88 + subTri * p2 * 0.52) / (1.0 + p2 * 0.35)
            let hpfHz = 30.0 * pow(110.0, p3)
            return applySVFHighPass(sig, cutoffHz: hpfHz, reso: 0.14)

        case .gbWaveTri:
            // 05: Game Boy DMG 4-bit programmable wave channel (triangle -> sharkfin -> saw) + HPF
            _ = advance(&v.phaseA, dt)
            let knee = 0.08 + p1 * 0.84
            let ph = v.phaseA
            let wave = ph < knee ? (2.0 * (ph / knee) - 1.0) : (1.0 - 2.0 * ((ph - knee) / (1.0 - knee)))
            let levels = max(2.0, 15.0 - p2 * 12.0)
            let q = floor(wave * levels + 0.5) / levels
            let hpfHz = 42.0 * pow(100.0, p3)
            return applySVFHighPass(q * 0.88, cutoffHz: hpfHz, reso: 0.18)

        case .sidTriRing:
            // 06: C64 SID triangle with harmonic ring modulation + HPF
            let ratios: [Double] = [0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 4.0]
            let rIdx = min(ratios.count - 1, Int(p1 * Double(ratios.count)))
            _ = advance(&v.phaseA, dt)
            _ = advance(&v.phaseB, min(0.46, dt * ratios[rIdx]))
            let triA = 1.0 - 4.0 * abs(v.phaseA - 0.5)
            let triB = 1.0 - 4.0 * abs(v.phaseB - 0.5)
            let sig = triA * (1.0 - p2 * 0.68) + (triA * triB) * (0.28 + p2 * 0.92)
            let hpfHz = 35.0 * pow(115.0, p3)
            return applySVFHighPass(sig * 0.88, cutoffHz: hpfHz, reso: 0.22)

        case .hpfPulse:
            // 07: Dedicated Resonant SVF High-Pass Pulse (glassy arcade / thin Game Boy / acid chip)
            _ = advance(&v.phaseA, dt)
            let pw = 0.08 + p3 * 0.44
            let sq = v.phaseA < pw ? 0.82 : -0.82
            let hpfHz = 65.0 * pow(82.0, p1)
            let reso = 0.15 + p2 * 0.80
            return applySVFHighPass(sq, cutoffHz: hpfHz, reso: reso)

        case .hpfTriangle:
            // 08: Resonant SVF High-Pass 4-bit Triangle Chime with wavefold overtones
            _ = advance(&v.phaseA, dt)
            let rawTri = 1.0 - 4.0 * abs(v.phaseA - 0.5)
            let folded = sin(rawTri * (1.0 + p3 * 3.8) * Double.pi * 0.5)
            let q = floor(folded * 12.0 + 0.5) / 12.0
            let hpfHz = 65.0 * pow(82.0, p1)
            let reso = 0.15 + p2 * 0.80
            return applySVFHighPass(q * 0.90, cutoffHz: hpfHz, reso: reso)

        case .atariPolyHpf:
            // 09: Atari 2600 TIA / POKEY LFSR poly-counter buzz & pulse + resonant HPF
            _ = advance(&v.phaseA, dt)
            let polyRate = dt * (1.0 + floor(p1 * 6.0) * 0.5)
            if advance(&v.phaseB, min(0.48, polyRate)) {
                let bit = ((v.lfsr ^ (v.lfsr >> 2) ^ (v.lfsr >> 5)) & 1)
                v.lfsr = (v.lfsr >> 1) | (bit << 14)
                if v.lfsr == 0 { v.lfsr = 0x5A3D }
                v.sampleHold = (v.lfsr & 1) == 0 ? 0.78 : -0.78
            }
            let pw = 0.12 + p3 * 0.40
            let sq = v.phaseA < pw ? 0.72 : -0.72
            let sig = sq * (1.0 - p1 * 0.62) + v.sampleHold * (0.22 + p1 * 0.68)
            let hpfHz = 45.0 * pow(105.0, p2)
            return applySVFHighPass(sig, cutoffHz: hpfHz, reso: 0.34)

        case .chipArpPwm:
            // 10: Classic C64 / NES fast 3-note chord arpeggio PWM + HPF
            let arpChords: [(Double, Double)] = [
                (3.0, 7.0),   // Minor
                (4.0, 7.0),   // Major
                (5.0, 7.0),   // Sus4
                (3.0, 10.0),  // Min7
                (4.0, 11.0),  // Maj7
                (7.0, 12.0),  // Power / Oct
            ]
            let cIdx = min(arpChords.count - 1, Int(p1 * Double(arpChords.count)))
            _ = advance(&v.phaseC, 21.0 * invSR)
            let arpStep = Int(v.phaseC * 3.0) % 3
            let semi: Double = arpStep == 0 ? 0.0 : (arpStep == 1 ? arpChords[cIdx].0 : arpChords[cIdx].1)
            let arpDt = min(0.46, dt * pow(2.0, semi / 12.0))
            _ = advance(&v.phaseA, arpDt)
            let pw = 0.08 + p2 * 0.44
            let sq = v.phaseA < pw ? 0.80 : -0.80
            let hpfHz = 35.0 * pow(120.0, p3)
            return applySVFHighPass(sq, cutoffHz: hpfHz, reso: 0.22)
        }
    }

    /// Evaluates one audio sample for a single voice using one of the 16 open-source Mutable Instruments Plaits engines.
    /// Knobs map cleanly to `(harmonics, timbre, morph)` with independent note envelope (`DECAY`).
    @inline(__always)
    private func evalPlaitsVoice(
        _ v: inout KerfVoice,
        engine: KerfPlaitsEngine,
        freq: Double,
        h: Double,
        t: Double,
        m: Double
    ) -> Double {
        let twoPi = 2.0 * Double.pi
        let sr = sampleRate
        let invSR = 1.0 / sr
        let f = min(max(freq, 24.0), sr * 0.42)
        let dt = f * invSR

        @inline(__always) func advance(_ p: inout Double, _ inc: Double) -> Bool {
            p += inc
            if p >= 1.0 {
                p -= floor(p)
                return true
            }
            return false
        }

        switch engine {
        case .virtualAnalog:
            // 01: Detuned Virtual Analog pair (DETUNE, PW, SYNC)
            let wrappedA = advance(&v.phaseA, dt)
            let detuneRatio = pow(2.0, (h - 0.5) * 0.14 + (m * 1.5))
            _ = advance(&v.phaseB, min(0.45, dt * detuneRatio))
            if wrappedA && m > 0.18 {
                v.phaseB = v.phaseA * detuneRatio * (1.0 - m * 0.85)
                if v.phaseB >= 1.0 { v.phaseB -= floor(v.phaseB) }
            }
            let pw = 0.08 + t * 0.84
            let pulse = v.phaseA < pw ? 0.65 : -0.65
            let saw = (2.0 * v.phaseB - 1.0) * 0.65
            return tanh((pulse * 0.55 + saw * 0.55) * 1.15)

        case .waveshaping:
            // 02: Waveshaper & Buchla wavefolder (SHAPE, FOLD, ASYM)
            _ = advance(&v.phaseA, dt)
            let p = v.phaseA
            let knee = 0.08 + h * 0.84
            let core = p < knee ? (2.0 * (p / knee) - 1.0) : (1.0 - 2.0 * ((p - knee) / (1.0 - knee)))
            let asym = (m - 0.5) * 0.65
            let drive = 1.0 + t * 5.2
            let folded = sin((core + asym) * drive * Double.pi * 0.5)
            return tanh(folded * 0.92 + core * 0.18)

        case .twoOpFM:
            // 03: 2-Operator FM (RATIO, INDEX, FDBK)
            let ratios: [Double] = [0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 7.0]
            let rIdx = min(ratios.count - 1, Int(h * Double(ratios.count)))
            let ratio = ratios[rIdx]
            _ = advance(&v.phaseA, dt)
            _ = advance(&v.phaseB, min(0.46, dt * ratio))
            let mod = sin(v.phaseB * twoPi + v.auxA * (m * 2.2))
            v.auxA = mod
            let index = (t * 4.8) * (0.35 + 0.65 * v.env)
            return sin(v.phaseA * twoPi + mod * index) * 0.88

        case .grainFormant:
            // 04: Grain Formant / VOSIM (F-RAT, FORMNT, WIDTH)
            let reset = advance(&v.phaseA, dt)
            let f1Mult = 1.5 + t * 9.5
            let f2Mult = f1Mult * (1.0 + h * 1.8)
            if reset {
                v.phaseB = 0
                v.phaseC = 0
            }
            _ = advance(&v.phaseB, min(0.46, dt * f1Mult))
            _ = advance(&v.phaseC, min(0.46, dt * f2Mult))
            let win = 0.5 * (1.0 - cos(v.phaseA * twoPi))
            let sharpWin = pow(max(0.0, win), 0.45 + m * 2.8)
            let g1 = sin(v.phaseB * twoPi)
            let g2 = sin(v.phaseC * twoPi)
            return (g1 * 0.65 + g2 * 0.35) * sharpWin * 0.96

        case .harmonicAdditive:
            // 05: 8-Partial Additive (BUMP, PEAK, SHAPE)
            _ = advance(&v.phaseA, dt)
            let baseAngle = v.phaseA * twoPi
            let center = 1.0 + h * 6.5
            let slope = 0.25 + t * 1.15
            var sum = 0.0
            for k in 1...8 {
                let kf = Double(k)
                guard f * kf < sr * 0.44 else { break }
                let dist = abs(kf - center)
                let evenWeight = (k & 1 == 0) ? (0.2 + m * 0.9) : (1.0 - m * 0.25)
                let amp = exp(-dist * slope) * evenWeight / sqrt(kf)
                sum += sin(baseAngle * kf) * amp
            }
            return tanh(sum * 0.72)

        case .wavetable:
            // 06: Procedural 2D Wavetable (BANK, ROW, COL)
            _ = advance(&v.phaseA, dt)
            let a = v.phaseA * twoPi
            let bank0 = sin(a) * 0.65 + sin(a * 2.0) * 0.35 * (1.0 - m) + sin(a * 3.0) * 0.35 * m
            let bank1 = sin(a + sin(a * 2.0) * (0.5 + t * 2.2))
            let bank2 = tanh((2.0 * v.phaseA - 1.0) * (1.4 + t * 2.4)) * 0.7 + sin(a * (3.0 + floor(m * 4.0))) * 0.3
            let bank3 = sin(a) * cos(a * (2.0 + t * 5.0)) * (0.7 + m * 0.5)
            let bPos = h * 3.0
            let sig: Double
            if bPos < 1.0 {
                sig = bank0 * (1.0 - bPos) + bank1 * bPos
            } else if bPos < 2.0 {
                let u = bPos - 1.0
                sig = bank1 * (1.0 - u) + bank2 * u
            } else {
                let u = bPos - 2.0
                sig = bank2 * (1.0 - u) + bank3 * u
            }
            return tanh(sig * (0.85 + m * 0.35))

        case .chord:
            // 07: 4-Voice Polyphonic Chord (CHORD, INVERT, SHAPE)
            let chordTable: [(Double, Double, Double)] = [
                (0, 7, 12),   // Power / Oct
                (0, 5, 7),    // Sus4
                (0, 3, 7),    // Minor
                (0, 3, 10),   // Min7
                (0, 4, 7),    // Major
                (0, 4, 11),   // Maj7
                (0, 3, 6),    // Dim
                (0, 4, 8),    // Aug
            ]
            let cIdx = min(chordTable.count - 1, Int(h * Double(chordTable.count)))
            let tri = chordTable[cIdx]
            let inv = Int(t * 3.99)
            let n0 = tri.0 + (inv >= 1 ? 12.0 : 0.0)
            let n1 = tri.1 + (inv >= 2 ? 12.0 : 0.0)
            let n2 = tri.2 + (inv >= 3 ? 12.0 : 0.0)
            let n3 = tri.0 + 12.0
            _ = advance(&v.phaseA, min(0.45, dt * pow(2.0, n0 / 12.0)))
            _ = advance(&v.phaseB, min(0.45, dt * pow(2.0, n1 / 12.0)))
            _ = advance(&v.phaseC, min(0.45, dt * pow(2.0, n2 / 12.0)))
            _ = advance(&v.phaseD, min(0.45, dt * pow(2.0, n3 / 12.0)))
            @inline(__always) func morphWave(_ p: Double) -> Double {
                let sine = sin(p * twoPi)
                let saw = 2.0 * p - 1.0
                let sq = p < 0.5 ? 0.85 : -0.85
                if m < 0.5 {
                    let u = m * 2.0
                    return sine * (1.0 - u) + saw * u
                } else {
                    let u = (m - 0.5) * 2.0
                    return saw * (1.0 - u) + sq * u
                }
            }
            return (morphWave(v.phaseA) + morphWave(v.phaseB) + morphWave(v.phaseC) + morphWave(v.phaseD) * 0.7) * 0.28

        case .speech:
            // 08: Dual-Formant Speech Synthesizer (VOICE, VOWEL, FORMNT)
            _ = advance(&v.phaseA, dt)
            // Glottal buzz exciter (rich saw + soft pulse)
            let glottal = (2.0 * v.phaseA - 1.0) * (0.65 + h * 0.35) + (v.phaseA < 0.22 ? 0.45 : -0.15)
            // 5 vowels (A, E, I, O, U) formant pairs in Hz
            let f1Tab: [Double] = [730, 530, 270, 570, 300]
            let f2Tab: [Double] = [1090, 1840, 2290, 840, 870]
            let vPos = t * 4.0
            let i0 = min(3, Int(vPos))
            let frac = vPos - Double(i0)
            let shift = pow(2.0, (m - 0.5) * 1.1)
            let f1 = min(sr * 0.34, max(160.0, (f1Tab[i0] * (1.0 - frac) + f1Tab[i0 + 1] * frac) * shift))
            let f2 = min(sr * 0.38, max(320.0, (f2Tab[i0] * (1.0 - frac) + f2Tab[i0 + 1] * frac) * shift))
            let g1 = min(0.70, 2.0 * sin(Double.pi * f1 * invSR))
            let g2 = min(0.70, 2.0 * sin(Double.pi * f2 * invSR))
            let damp = 0.22 + (1.0 - h) * 0.16
            let hp1 = glottal - v.svfLp - damp * v.svfBp
            v.svfBp += g1 * hp1
            v.svfLp += g1 * v.svfBp
            let hp2 = glottal - v.svfLp2 - damp * v.svfBp2
            v.svfBp2 += g2 * hp2
            v.svfLp2 += g2 * v.svfBp2
            return tanh((v.svfBp * 0.72 + v.svfBp2 * 0.52) * 0.95)

        case .swarm:
            // 09: 5-Oscillator Swarm Saw (SPREAD, DENSE, GAIN)
            let sp = 0.004 + h * 0.045
            _ = advance(&v.phaseA, dt)
            _ = advance(&v.phaseB, min(0.46, dt * (1.0 + sp)))
            _ = advance(&v.phaseC, min(0.46, dt * (1.0 - sp * 0.97)))
            _ = advance(&v.phaseD, min(0.46, dt * (1.0 + sp * 2.03)))
            _ = advance(&v.phaseE, min(0.46, dt * (1.0 - sp * 1.93)))
            let s0 = 2.0 * v.phaseA - 1.0
            let s1 = 2.0 * v.phaseB - 1.0
            let s2 = 2.0 * v.phaseC - 1.0
            let s3 = 2.0 * v.phaseD - 1.0
            let s4 = 2.0 * v.phaseE - 1.0
            let raw = (s0 + (s1 + s2) * (0.45 + t * 0.55) + (s3 + s4) * (0.2 + t * 0.7)) * 0.24
            // Gentle pitch-tracked LP smoothing controlled by DENSE + GAIN
            let cut = min(0.68, 2.0 * sin(Double.pi * min(sr * 0.36, f * (2.0 + t * 10.0)) * invSR))
            v.svfLp += (raw - v.svfLp) * cut
            return tanh(v.svfLp * (1.1 + m * 1.6))

        case .filteredNoise:
            // 10: Clocked Filtered Noise (TYPE, CLOCK, RESO)
            let clockHz = min(sr * 0.45, f * (0.5 + t * t * 18.0))
            v.sampleHoldPhase += clockHz * invSR
            if v.sampleHoldPhase >= 1.0 {
                v.sampleHoldPhase -= floor(v.sampleHoldPhase)
                v.sampleHold = nextNoise()
            }
            let fc = min(sr * 0.36, max(70.0, f * (1.2 + m * 4.5)))
            let g = min(0.70, 2.0 * sin(Double.pi * fc * invSR))
            let damp = max(0.16, 0.92 - m * 0.72)
            let hp = v.sampleHold - v.svfLp - damp * v.svfBp
            v.svfBp += g * hp
            v.svfLp += g * v.svfBp
            let sig: Double
            if h < 0.5 {
                let u = h * 2.0
                sig = v.svfLp * (1.0 - u) + v.svfBp * u
            } else {
                let u = (h - 0.5) * 2.0
                sig = v.svfBp * (1.0 - u) + hp * u
            }
            return tanh(sig * 0.85)

        case .particle:
            // 11: Particle Dust Grains (FREQ-R, DENSE, FILTER)
            let rate = 18.0 + t * t * 240.0
            v.sampleHoldPhase += rate * invSR
            var impulse = 0.0
            if v.sampleHoldPhase >= 1.0 {
                v.sampleHoldPhase -= 1.0
                let rnd = nextNoise()
                if abs(rnd) < (0.35 + t * 0.65) {
                    impulse = rnd * 2.4
                    v.auxA = pow(2.0, nextNoise() * h * 1.4)
                }
            }
            let grainF = min(sr * 0.36, max(90.0, f * (1.5 + m * 3.0) * max(0.25, v.auxA == 0 ? 1.0 : v.auxA)))
            let g = min(0.70, 2.0 * sin(Double.pi * grainF * invSR))
            let damp = max(0.12, 0.48 - m * 0.32)
            let hp = (impulse + v.exciterEnv * nextNoise() * 0.8) - v.svfLp - damp * v.svfBp
            v.svfBp += g * hp
            v.svfLp += g * v.svfBp
            return tanh(v.svfBp * 1.15)

        case .string:
            // 12: Plucked Inharmonic String (INHARM, BRIGHT, DAMP)
            let stiffness = h * 0.06
            _ = advance(&v.phaseA, dt)
            _ = advance(&v.phaseB, min(0.46, dt * (2.0 + stiffness * 4.0)))
            _ = advance(&v.phaseC, min(0.46, dt * (3.0 + stiffness * 9.0)))
            _ = advance(&v.phaseD, min(0.46, dt * (4.0 + stiffness * 16.0)))
            let dampPow = 0.7 + m * 2.4
            let env2 = pow(max(0.0, v.env), 1.0 + dampPow * 0.4)
            let env3 = pow(max(0.0, v.env), 1.0 + dampPow * 0.9)
            let env4 = pow(max(0.0, v.env), 1.0 + dampPow * 1.4)
            let pluck = v.exciterEnv * nextNoise() * (0.28 + t * 0.55)
            let body = sin(v.phaseA * twoPi) * 0.58
                + sin(v.phaseB * twoPi) * (0.22 + t * 0.32) * env2
                + sin(v.phaseC * twoPi) * (0.10 + t * 0.26) * env3
                + sin(v.phaseD * twoPi) * (0.04 + t * 0.20) * env4
            return tanh((body + pluck) * 1.05)

        case .modal:
            // 13: Modal Bell / Bar Resonator (INHARM, BRIGHT, DAMP)
            let r2 = 2.0 + h * 1.756 // 2.0 (harmonic) -> 3.756 (bar/bell)
            let r3 = 3.0 + h * 2.404
            let r4 = 4.0 + h * 4.933
            _ = advance(&v.phaseA, dt)
            _ = advance(&v.phaseB, min(0.46, dt * r2))
            _ = advance(&v.phaseC, min(0.46, dt * r3))
            _ = advance(&v.phaseD, min(0.46, dt * r4))
            let dPow = 0.5 + m * 2.2
            let e2 = pow(max(0.0, v.env), 1.0 + dPow * 0.45)
            let e3 = pow(max(0.0, v.env), 1.0 + dPow * 1.0)
            let e4 = pow(max(0.0, v.env), 1.0 + dPow * 1.6)
            let mallet = v.exciterEnv * nextNoise() * (0.32 + t * 0.48)
            let bell = sin(v.phaseA * twoPi) * 0.54
                + sin(v.phaseB * twoPi) * (0.26 + t * 0.28) * e2
                + sin(v.phaseC * twoPi) * (0.12 + t * 0.24) * e3
                + sin(v.phaseD * twoPi) * (0.06 + t * 0.18) * e4
            return tanh((bell + mallet) * 1.08)

        case .bassDrum:
            // 14: Analog Kick (PUNCH, TONE, DRIVE)
            v.pitchEnv *= exp(-1.0 / ((0.008 + (1.0 - h) * 0.042) * sr))
            let kickBase = min(140.0, max(36.0, f * 0.36))
            let kickF = kickBase * (1.0 + v.pitchEnv * (1.8 + h * 5.2))
            _ = advance(&v.phaseA, min(0.42, kickF * invSR))
            let body = sin(v.phaseA * twoPi)
            let click = v.exciterEnv * (sin(v.phaseA * twoPi * 5.5) * 0.45 + nextNoise() * 0.55) * (0.15 + t * 0.85)
            let drive = 1.0 + m * 3.4
            return tanh((body * 0.92 + click * 0.65) * drive) / tanh(max(1.0, drive * 0.72))

        case .snareDrum:
            // 15: Analog Snare (SNAP, TONE, NOISE)
            v.pitchEnv *= exp(-1.0 / (0.016 * sr))
            let shellF = min(380.0, max(120.0, f * (0.65 + t * 0.65)))
            _ = advance(&v.phaseA, min(0.42, shellF * (1.0 + v.pitchEnv * (0.6 + h * 1.4)) * invSR))
            _ = advance(&v.phaseB, min(0.44, shellF * 1.618 * invSR))
            let shell = (sin(v.phaseA * twoPi) * 0.65 + sin(v.phaseB * twoPi) * 0.35) * pow(max(0.0, v.env), 1.4)
            let rawN = nextNoise()
            let hpN = rawN - v.auxA
            v.auxA = rawN * 0.62 + v.auxA * 0.38
            let wires = hpN * (0.28 + m * 0.85)
            let snap = v.exciterEnv * hpN * (0.4 + h * 0.9)
            return tanh((shell * (1.0 - m * 0.35) + wires + snap) * 1.15)

        case .hiHat:
            // 16: Metallic 6-Oscillator Hat (METAL, TONE, HPF)
            let baseF = min(1800.0, max(240.0, f * (1.2 + t * 2.2)))
            _ = advance(&v.phaseA, min(0.46, baseF * 1.0000 * invSR))
            _ = advance(&v.phaseB, min(0.46, baseF * 1.4471 * invSR))
            _ = advance(&v.phaseC, min(0.46, baseF * 1.6170 * invSR))
            _ = advance(&v.phaseD, min(0.46, baseF * 1.9265 * invSR))
            _ = advance(&v.phaseE, min(0.46, baseF * 2.5028 * invSR))
            _ = advance(&v.phaseF, min(0.46, baseF * 2.6637 * invSR))
            let metal = ((v.phaseA < 0.5 ? 1.0 : -1.0)
                + (v.phaseB < 0.5 ? 1.0 : -1.0)
                + (v.phaseC < 0.5 ? 1.0 : -1.0)
                + (v.phaseD < 0.5 ? 1.0 : -1.0)
                + (v.phaseE < 0.5 ? 1.0 : -1.0)
                + (v.phaseF < 0.5 ? 1.0 : -1.0)) * (1.0 / 6.0)
            let mixed = metal * (0.28 + h * 0.72) + nextNoise() * (0.72 - h * 0.45)
            // High-pass crisp filter (HPF)
            let hpAlpha = 0.25 + m * 0.62
            let hpOut = mixed - v.auxA
            v.auxA = mixed * (1.0 - hpAlpha) + v.auxA * hpAlpha
            return tanh(hpOut * 1.35)
        }
    }

    private func updateResonatorsIfNeeded(scale: KerfScale, bore: Double) {
        let raw = scale.rawValue
        if raw == lastResonatorScale && abs(bore - lastResonatorBore) < 0.025 {
            return
        }
        lastResonatorScale = raw
        lastResonatorBore = bore
        let q = 8.0 + bore * 34.0
        for i in 0..<Self.resonatorCount {
            let hz = scale.frequencyHz(degree: i, rootMidi: 45, octaveOffset: 0) // A2-based 2+ octaves
            resonators[i].configure(freqHz: hz, q: q, sampleRate: sampleRate)
        }
    }

    private func allocateVoice() -> Int {
        var oldestIdx = 0
        var oldestAge = UInt64.max
        for i in 0..<Self.voiceCount {
            if !voices[i].active || voices[i].env < 0.002 {
                return i
            }
            if voices[i].age < oldestAge {
                oldestAge = voices[i].age
                oldestIdx = i
            }
        }
        return oldestIdx
    }

    private func triggerMidiNote(
        midi: Int,
        velocity: Double,
        morphBoost: Double,
        cutActive: Bool,
        heldByMidi: Bool
    ) {
        let idx = allocateVoice()
        voiceAgeCounter &+= 1
        let freq = 440.0 * pow(2.0, Double(midi - 69) / 12.0)
        let panSpread = ((Double(idx % 4) - 1.5) * 0.24)
        voices[idx].trigger(
            midiNote: midi,
            freqHz: freq,
            velocity: velocity,
            morphBoost: morphBoost,
            cutActive: cutActive,
            heldByMidi: heldByMidi,
            pan: panSpread,
            age: voiceAgeCounter
        )
    }

    private func triggerNote(
        scale: KerfScale,
        degree: Int,
        octaveOffset: Int,
        velocity: Double,
        morphBoost: Double,
        cutActive: Bool
    ) {
        let clamped = min(max(degree, 0), 11)
        let midi = 50 + scale.intervals12[clamped] + octaveOffset * 12
        triggerMidiNote(
            midi: midi,
            velocity: velocity,
            morphBoost: morphBoost,
            cutActive: cutActive,
            heldByMidi: false
        )
    }

    @inline(__always)
    private func emitMidiOut(_ packed: UInt32) {
        let idx = midiOutWriteHead.wrappingAdd(1, ordering: .acquiringAndReleasing).oldValue
        midiOutQueue[Int(idx) & Self.midiOutQueueMask].store(packed, ordering: .releasing)
    }

    @inline(__always)
    private func emitMidiOutNoteOn(midi: Int, velocity: Double, gateSamples: Int) {
        guard midiOutNotesEnabledAtom.load(ordering: .relaxed) else { return }
        let m = UInt32(min(max(midi, 0), 127))
        let v = UInt32(min(max(Int((velocity * 127.0).rounded()), 1), 127))
        if gateSamples > 0 {
            // If this note already has an active outgoing gate, retrigger cleanly with Note Off first
            var freeSlot = -1
            for i in 0..<Self.maxOutGates {
                if outGateMidi[i] == midi {
                    emitMidiOut((Self.midiOutKindNoteOff << 24) | (m << 8))
                    outGateSamples[i] = gateSamples
                    emitMidiOut((Self.midiOutKindNoteOn << 24) | (m << 8) | v)
                    return
                }
                if freeSlot < 0 && outGateMidi[i] < 0 {
                    freeSlot = i
                }
            }
            if freeSlot >= 0 {
                outGateMidi[freeSlot] = midi
                outGateSamples[freeSlot] = gateSamples
            }
        }
        emitMidiOut((Self.midiOutKindNoteOn << 24) | (m << 8) | v)
    }

    @inline(__always)
    private func emitMidiOutNoteOff(midi: Int) {
        guard midiOutNotesEnabledAtom.load(ordering: .relaxed) else { return }
        let m = UInt32(min(max(midi, 0), 127))
        for i in 0..<Self.maxOutGates where outGateMidi[i] == midi {
            outGateMidi[i] = -1
            outGateSamples[i] = 0
        }
        emitMidiOut((Self.midiOutKindNoteOff << 24) | (m << 8))
    }

    @inline(__always)
    private func flushActiveMidiOutGates() {
        for i in 0..<Self.maxOutGates where outGateMidi[i] >= 0 {
            let m = UInt32(min(max(outGateMidi[i], 0), 127))
            emitMidiOut((Self.midiOutKindNoteOff << 24) | (m << 8))
            outGateMidi[i] = -1
            outGateSamples[i] = 0
        }
    }

    @inline(__always)
    private func advanceMidiOutGates() {
        for i in 0..<Self.maxOutGates where outGateMidi[i] >= 0 {
            outGateSamples[i] -= 1
            if outGateSamples[i] <= 0 {
                let m = UInt32(min(max(outGateMidi[i], 0), 127))
                emitMidiOut((Self.midiOutKindNoteOff << 24) | (m << 8))
                outGateMidi[i] = -1
                outGateSamples[i] = 0
            }
        }
    }

    @inline(__always)
    private func mirrorArpNotesToAtoms() {
        arpNotesLowAtom.store(arpNotesLow, ordering: .relaxed)
        arpNotesHighAtom.store(arpNotesHigh, ordering: .relaxed)
    }

    @inline(__always)
    private func setBit(_ midi: Int, low: inout UInt64, high: inout UInt64, on: Bool) {
        guard (0..<128).contains(midi) else { return }
        if midi < 64 {
            let mask: UInt64 = 1 << UInt64(midi)
            if on { low |= mask } else { low &= ~mask }
        } else {
            let mask: UInt64 = 1 << UInt64(midi - 64)
            if on { high |= mask } else { high &= ~mask }
        }
    }

    @inline(__always)
    private func extractSortedArpNotes() -> Int {
        var count = 0
        var lo = arpNotesLow
        while lo != 0 {
            let bit = lo.trailingZeroBitCount
            arpSortedBuf[count] = bit
            count += 1
            lo &= lo - 1
        }
        var hi = arpNotesHigh
        while hi != 0 {
            let bit = hi.trailingZeroBitCount
            arpSortedBuf[count] = 64 + bit
            count += 1
            hi &= hi - 1
        }
        return count
    }

    @inline(__always)
    private func fireSequencerStep(pIdx: Int, samplesPerStep: Double, swingFrac: Double) -> Double {
        let steps = Self.cachedPatternSteps[pIdx]
        let stepCount = max(1, min(steps.count, Self.maxSequenceSteps))
        let step = seqStepIndex % stepCount
        currentStepAtom.store(step, ordering: .relaxed)
        let ev = steps[step]

        // Music Thing Modular Turing Machine: 0 = locked loop, 1..127 = bit-slip probability, 128 = pure random
        let turingAmt = turingAmountAtom.load(ordering: .relaxed)
        var mutated = turingMutatedAtom.load(ordering: .relaxed)
        if turingAmt > 0 {
            if !mutated {
                mutated = true
                turingMutatedAtom.store(true, ordering: .relaxed)
            }
            let u = Double(turingAmt) / 128.0
            let flipProb = turingAmt >= 128 ? 1.0 : (0.015 + u * u * 0.88)
            let rnd01 = (nextNoise() + 1.0) * 0.5
            let oldLsb = turingShiftReg & 1
            let shouldFlip = rnd01 < flipProb
            if turingAmt >= 128 {
                let r16 = UInt16(truncatingIfNeeded: Int((nextNoise() + 1.0) * 32767.5))
                turingShiftReg = r16 == 0 ? 0xACE1 : r16
            } else {
                let feedBit: UInt16 = shouldFlip ? (oldLsb ^ 1) : oldLsb
                turingShiftReg = (turingShiftReg >> 1) | (feedBit << 15)
            }
            if shouldFlip {
                let scalePool = Self.cachedPatternScalePools[pIdx]
                let isRest = ((turingShiftReg >> 8) & 0x07) == 0
                let dac = Int(turingShiftReg & 0xFF)
                let nextNote = isRest ? -1 : scalePool[dac % scalePool.count]
                turingNotes[step] = nextNote
                turingSnapNotes[step].store(nextNote, ordering: .relaxed)

                if (step & 3) == 0 && rnd01 < flipProb * 0.65 {
                    let bassPool = Self.cachedPatternBassPools[pIdx]
                    let nextBass = ((turingShiftReg >> 11) & 0x03) == 0
                        ? -1
                        : bassPool[Int((turingShiftReg >> 4) & 0xFF) % bassPool.count]
                    turingBass[step] = nextBass
                    turingSnapBass[step].store(nextBass, ordering: .relaxed)
                }
            }
        }

        let stepDur = (step & 1 == 0)
            ? samplesPerStep * (1.0 + swingFrac)
            : samplesPerStep * (1.0 - swingFrac)
        let gateLen = max(480, Int(stepDur * 0.68))

        let playNote: Int? = mutated ? (turingNotes[step] >= 0 ? turingNotes[step] : nil) : ev.note
        let playBass: Int? = mutated ? (turingBass[step] >= 0 ? turingBass[step] : nil) : ev.bassNote

        if let note = playNote {
            triggerMidiNote(
                midi: note,
                velocity: Double(ev.velocity),
                morphBoost: ev.morph ? 0.55 : 0.0,
                cutActive: ev.cut,
                heldByMidi: false
            )
            emitMidiOutNoteOn(midi: note, velocity: Double(ev.velocity), gateSamples: gateLen)
        }
        if let bass = playBass {
            triggerMidiNote(
                midi: bass,
                velocity: Double(ev.velocity) * 0.78,
                morphBoost: 0.0,
                cutActive: false,
                heldByMidi: false
            )
            emitMidiOutNoteOn(midi: bass, velocity: Double(ev.velocity) * 0.78, gateSamples: gateLen)
        }

        seqStepIndex = (step + 1) % stepCount
        return stepDur
    }

    @inline(__always)
    private func fireArpStep(mode: KerfArpMode, noteCount: Int, samplesPerStep: Double, swingFrac: Double) -> Double {
        let step = arpStepIndex
        let chosenIdx: Int
        switch mode {
        case .off:
            chosenIdx = 0
        case .up:
            chosenIdx = step % noteCount
        case .down:
            chosenIdx = (noteCount - 1) - (step % noteCount)
        case .upDown:
            if noteCount <= 1 {
                chosenIdx = 0
            } else if noteCount == 2 {
                chosenIdx = step & 1
            } else {
                let cycle = 2 * (noteCount - 1)
                let pos = step % cycle
                chosenIdx = pos < noteCount ? pos : (cycle - pos)
            }
        case .random:
            if noteCount <= 1 {
                chosenIdx = 0
            } else {
                var r = Int(((nextNoise() + 1.0) * 0.5) * Double(noteCount))
                if r >= noteCount { r = noteCount - 1 }
                if r == arpLastRandomIdx {
                    r = (r + 1) % noteCount
                }
                arpLastRandomIdx = r
                chosenIdx = r
            }
        }

        let midi = arpSortedBuf[chosenIdx]
        let stepDur = (step & 1 == 0)
            ? samplesPerStep * (1.0 + swingFrac)
            : samplesPerStep * (1.0 - swingFrac)
        let gateLen = max(480, Int(stepDur * 0.65))
        let vel = (step & 3 == 0) ? 0.94 : 0.84

        arpPlayingNoteAtom.store(midi, ordering: .relaxed)
        triggerMidiNote(
            midi: midi,
            velocity: vel,
            morphBoost: (step & 3 == 0) ? 0.25 : 0.0,
            cutActive: false,
            heldByMidi: false
        )
        emitMidiOutNoteOn(midi: midi, velocity: vel, gateSamples: gateLen)

        arpStepIndex = (step + 1) & 0xFFFF
        return stepDur
    }

    /// Renders one stereo sample frame `(left, right)` in `Double` precision (pre-master volume).
    @inline(__always)
    func renderFrame() -> (Double, Double) {
        // Refresh local copy of carved block every 64 frames (~1.3 ms) for zero-tear lock-free updates
        blockRefreshCounter += 1
        if blockRefreshCounter >= 64 {
            blockRefreshCounter = 0
            for i in 0..<Self.blockSize {
                localBlock[i] = Double(Float(bitPattern: blockBits[i].load(ordering: .relaxed)))
            }
            let scale = KerfScale(rawValue: scaleRaw.load(ordering: .relaxed)) ?? .minorPent
            updateResonatorsIfNeeded(scale: scale, bore: smoothBore)
        }

        // Handle explicit MIDI Out flush requests & step outgoing note-off gates
        let flushGen = midiOutFlushGenAtom.load(ordering: .acquiring)
        if flushGen != lastMidiOutFlushGen {
            lastMidiOutFlushGen = flushGen
            flushActiveMidiOutGates()
        }
        advanceMidiOutGates()

        let targetStrike = Double(Float(bitPattern: strikeBits.load(ordering: .relaxed)))
        let targetBore = Double(Float(bitPattern: boreBits.load(ordering: .relaxed)))
        let targetDrift = Double(Float(bitPattern: driftBits.load(ordering: .relaxed)))
        let targetDecay = Double(Float(bitPattern: decayBits.load(ordering: .relaxed)))
        smoothStrike += (targetStrike - smoothStrike) * 0.0015
        smoothBore += (targetBore - smoothBore) * 0.0015
        smoothDrift += (targetDrift - smoothDrift) * 0.0015
        smoothDecay += (targetDecay - smoothDecay) * 0.0015

        let family = KerfWaveFamily(rawValue: waveFamilyRaw.load(ordering: .relaxed)) ?? .bend
        let plaitsEngine = KerfPlaitsEngine(rawValue: plaitsEngineRaw.load(ordering: .relaxed)) ?? .virtualAnalog
        let eightBitEngine = KerfEightBitEngine(rawValue: eightBitEngineRaw.load(ordering: .relaxed)) ?? .nesPulse
        let arpMode = KerfArpMode(rawValue: arpModeRaw.load(ordering: .relaxed)) ?? .off
        let arpLatch = arpLatchAtom.load(ordering: .relaxed)

        if arpMode.rawValue != lastArpModeRaw {
            lastArpModeRaw = arpMode.rawValue
            arpStepIndex = 0
            arpSampleAccum = 0
            if arpMode == .off {
                arpPlayingNoteAtom.store(-1, ordering: .relaxed)
            }
        }

        // Drain lock-free MIDI / keyboard / Arpeggiator command ring
        let writeHead = midiWriteHead.load(ordering: .acquiring)
        while midiReadHead < writeHead {
            let packed = midiQueue[Int(midiReadHead) & Self.midiQueueMask].load(ordering: .acquiring)
            midiReadHead &+= 1
            let isClearArp = (packed & (1 << 20)) != 0
            if isClearArp {
                arpNotesLow = 0
                arpNotesHigh = 0
                extHeldLow = 0
                extHeldHigh = 0
                mirrorArpNotesToAtoms()
                arpPlayingNoteAtom.store(-1, ordering: .relaxed)
                arpStepIndex = 0
                arpSampleAccum = 0
                flushActiveMidiOutGates()
                continue
            }
            let isArpToggle = (packed & (1 << 19)) != 0
            let midi = Int((packed >> 8) & 0xFF)
            if isArpToggle {
                let wasEmpty = (arpNotesLow == 0 && arpNotesHigh == 0)
                if midi < 64 {
                    arpNotesLow ^= (1 << UInt64(midi))
                } else if midi < 128 {
                    arpNotesHigh ^= (1 << UInt64(midi - 64))
                }
                mirrorArpNotesToAtoms()
                if wasEmpty && (arpNotesLow != 0 || arpNotesHigh != 0) {
                    arpStepIndex = 0
                    arpSampleAccum = 0
                } else if arpNotesLow == 0 && arpNotesHigh == 0 {
                    arpPlayingNoteAtom.store(-1, ordering: .relaxed)
                }
                continue
            }

            let isNoteOn = (packed & (1 << 16)) != 0
            let sustain = (packed & (1 << 17)) != 0
            let fromExternal = (packed & (1 << 18)) != 0
            let vel = Double(packed & 0xFF) / 127.0

            if arpMode != .off {
                if isNoteOn {
                    let wasEmpty = (arpNotesLow == 0 && arpNotesHigh == 0)
                    if fromExternal {
                        // Juno-style Smart Latch: pressing a new note after releasing all keys replaces latched chord
                        if extHeldLow == 0 && extHeldHigh == 0 {
                            arpNotesLow = 0
                            arpNotesHigh = 0
                            arpStepIndex = 0
                            arpSampleAccum = 0
                        }
                        setBit(midi, low: &extHeldLow, high: &extHeldHigh, on: true)
                        setBit(midi, low: &arpNotesLow, high: &arpNotesHigh, on: true)
                    } else {
                        setBit(midi, low: &arpNotesLow, high: &arpNotesHigh, on: true)
                        if wasEmpty {
                            arpStepIndex = 0
                            arpSampleAccum = 0
                        }
                    }
                    mirrorArpNotesToAtoms()
                } else {
                    if fromExternal {
                        setBit(midi, low: &extHeldLow, high: &extHeldHigh, on: false)
                    }
                    if !arpLatch {
                        setBit(midi, low: &arpNotesLow, high: &arpNotesHigh, on: false)
                        mirrorArpNotesToAtoms()
                        if arpNotesLow == 0 && arpNotesHigh == 0 {
                            arpPlayingNoteAtom.store(-1, ordering: .relaxed)
                        }
                    }
                }
            } else {
                if isNoteOn {
                    triggerMidiNote(
                        midi: midi,
                        velocity: max(0.15, vel),
                        morphBoost: 0.22,
                        cutActive: false,
                        heldByMidi: sustain
                    )
                    if !fromExternal {
                        emitMidiOutNoteOn(midi: midi, velocity: max(0.15, vel), gateSamples: sustain ? 0 : Int(sampleRate * 0.22))
                    }
                } else {
                    for i in 0..<Self.voiceCount {
                        if voices[i].active && voices[i].midiNote == midi {
                            voices[i].heldByMidi = false
                        }
                    }
                    if !fromExternal {
                        emitMidiOutNoteOff(midi: midi)
                    }
                }
            }
        }

        // Pattern & Turing Machine reseed synchronization
        let rawPattern = patternRaw.load(ordering: .relaxed)
        let pIdx = (rawPattern >= 0 && rawPattern < Self.cachedPatternSteps.count) ? rawPattern : 0
        let reseedGen = turingReseedAtom.load(ordering: .acquiring)
        if pIdx != lastPatternRaw || reseedGen != lastTuringReseed {
            lastPatternRaw = pIdx
            lastTuringReseed = reseedGen
            seqStepIndex = 0
            seqSampleAccum = 0
            let steps = Self.cachedPatternSteps[pIdx]
            let len = min(steps.count, Self.maxSequenceSteps)
            for s in 0..<len {
                let n = steps[s].note ?? -1
                let b = steps[s].bassNote ?? -1
                turingNotes[s] = n
                turingBass[s] = b
                turingSnapNotes[s].store(n, ordering: .relaxed)
                turingSnapBass[s].store(b, ordering: .relaxed)
            }
            for s in len..<Self.maxSequenceSteps {
                turingNotes[s] = -1
                turingBass[s] = -1
                turingSnapNotes[s].store(-1, ordering: .relaxed)
                turingSnapBass[s].store(-1, ordering: .relaxed)
            }
            turingMutatedAtom.store(false, ordering: .relaxed)
        }

        let clockMode = KerfMidiClockMode(rawValue: midiClockModeRaw.load(ordering: .relaxed)) ?? .send
        let swingFrac = (Double(swingAtom.load(ordering: .relaxed)) / 128.0) * 0.42
        let div = Self.cachedPatternDivisions[pIdx]
        let arpNoteCount = (arpMode != .off && (arpNotesLow != 0 || arpNotesHigh != 0)) ? extractSortedArpNotes() : 0

        // Drain incoming external MIDI Clock Sync commands (0xF8 / 0xFA / 0xFB / 0xFC)
        let extW = extClockWriteHead.load(ordering: .acquiring)
        while extClockReadHead < extW {
            let cmd = extClockQueue[Int(extClockReadHead) & Self.extClockQueueMask].load(ordering: .acquiring)
            extClockReadHead &+= 1
            guard clockMode == .sync else { continue }
            let extBpm = Double(Float(bitPattern: extClockBpmBits.load(ordering: .relaxed)))
            let extSeqSpS = (sampleRate * 60.0) / (max(40.0, extBpm) * div)
            let extArpSpS = (sampleRate * 60.0) / (max(40.0, extBpm) * 4.0)

            switch cmd {
            case Self.extClockCmdStart:
                seqStepIndex = 0
                arpStepIndex = 0
                extSeqTickAccum = 0
                extArpTickAccum = 0
                extClockWatchdog = Int(sampleRate * 1.5)
                extClockLockedAtom.store(true, ordering: .relaxed)
                seqRunning.store(true, ordering: .relaxed)
                extSeqPendingDelay = 0
                if arpNoteCount > 0 { extArpPendingDelay = 0 }

            case Self.extClockCmdContinue:
                extClockWatchdog = Int(sampleRate * 1.5)
                extClockLockedAtom.store(true, ordering: .relaxed)
                seqRunning.store(true, ordering: .relaxed)

            case Self.extClockCmdStop:
                seqRunning.store(false, ordering: .relaxed)
                extSeqPendingDelay = -1
                extArpPendingDelay = -1
                flushActiveMidiOutGates()

            case Self.extClockCmdTick:
                extClockWatchdog = Int(sampleRate * 1.5)
                extClockLockedAtom.store(true, ordering: .relaxed)
                if seqRunning.load(ordering: .relaxed) {
                    extSeqTickAccum += div / 24.0
                    if extSeqTickAccum >= 1.0 - 1e-9 {
                        extSeqTickAccum = max(0.0, extSeqTickAccum - 1.0)
                        extSeqPendingDelay = (seqStepIndex & 1 == 1) ? max(0, Int(extSeqSpS * swingFrac)) : 0
                    }
                }
                if arpNoteCount > 0 {
                    extArpTickAccum += 4.0 / 24.0
                    if extArpTickAccum >= 1.0 - 1e-9 {
                        extArpTickAccum = max(0.0, extArpTickAccum - 1.0)
                        extArpPendingDelay = (arpStepIndex & 1 == 1) ? max(0, Int(extArpSpS * swingFrac)) : 0
                    }
                }
            default:
                break
            }
        }

        if clockMode != .sync {
            extClockWatchdog = 0
            extSeqPendingDelay = -1
            extArpPendingDelay = -1
        } else if extClockWatchdog > 0 {
            extClockWatchdog -= 1
            if extClockWatchdog == 0 {
                extClockLockedAtom.store(false, ordering: .relaxed)
            }
        }

        let isExtSynced = (clockMode == .sync && extClockWatchdog > 0)
        let activeBpm = isExtSynced
            ? Double(Float(bitPattern: extClockBpmBits.load(ordering: .relaxed)))
            : Double(Float(bitPattern: bpmBits.load(ordering: .relaxed)))
        let seqIsRunning = seqRunning.load(ordering: .relaxed)
        let samplesPerSeqStep = (sampleRate * 60.0) / (max(40.0, activeBpm) * div)
        let samplesPerArpStep = (sampleRate * 60.0) / (max(40.0, activeBpm) * 4.0)

        if isExtSynced {
            if seqIsRunning && extSeqPendingDelay >= 0 {
                if extSeqPendingDelay == 0 {
                    _ = fireSequencerStep(pIdx: pIdx, samplesPerStep: samplesPerSeqStep, swingFrac: swingFrac)
                }
                extSeqPendingDelay -= 1
            }
            if arpNoteCount > 0 && extArpPendingDelay >= 0 {
                if extArpPendingDelay == 0 {
                    _ = fireArpStep(mode: arpMode, noteCount: arpNoteCount, samplesPerStep: samplesPerArpStep, swingFrac: swingFrac)
                }
                extArpPendingDelay -= 1
            }
        } else {
            if seqIsRunning {
                if seqSampleAccum <= 0 {
                    let stepDur = fireSequencerStep(pIdx: pIdx, samplesPerStep: samplesPerSeqStep, swingFrac: swingFrac)
                    seqSampleAccum += stepDur
                }
                seqSampleAccum -= 1.0
            }
            if arpNoteCount > 0 {
                if arpSampleAccum <= 0 {
                    let stepDur = fireArpStep(mode: arpMode, noteCount: arpNoteCount, samplesPerStep: samplesPerArpStep, swingFrac: swingFrac)
                    arpSampleAccum += stepDur
                }
                arpSampleAccum -= 1.0
            }
        }

        // Outbound 24 PPQN MIDI Clock + Start/Stop transport when Clock Mode == SEND
        let transportActive = seqIsRunning || arpNoteCount > 0
        if clockMode == .send {
            if transportActive && !clockOutWasRunning {
                clockOutWasRunning = true
                clockOutAccum = 0
                emitMidiOut(Self.midiOutKindStart << 24)
            }
            if transportActive {
                if clockOutAccum <= 0 {
                    emitMidiOut(Self.midiOutKindClock << 24)
                    clockOutAccum += (sampleRate * 60.0) / (max(40.0, activeBpm) * 24.0)
                }
                clockOutAccum -= 1.0
            } else if clockOutWasRunning {
                clockOutWasRunning = false
                flushActiveMidiOutGates()
                emitMidiOut(Self.midiOutKindStop << 24)
            }
        } else if clockOutWasRunning {
            clockOutWasRunning = false
            emitMidiOut(Self.midiOutKindStop << 24)
        }

        // Slow organic drift LFO + MIDI pitch bend
        lfoPhase += (0.18 + smoothDrift * 0.55) / sampleRate
        if lfoPhase >= 1.0 { lfoPhase -= 1.0 }
        let driftLFO = sin(lfoPhase * 2.0 * Double.pi)
        let bendSemi = Double(Float(bitPattern: pitchBendBits.load(ordering: .relaxed)))
        let bendMult = bendSemi == 0 ? 1.0 : pow(2.0, bendSemi / 12.0)
        let driftDetune = (1.0 + (0.002 + smoothDrift * 0.011) * driftLFO) * bendMult

        // STRIKE controls attack punch & brightness; DECAY independently controls note tail length (60ms .. 3.2s)
        let isHairMode = family == .hair
        let isEightBitMode = family == .eightBit
        let isDirectEngine = isHairMode || isEightBitMode
        let attackSec = isDirectEngine ? 0.003 : (0.060 - smoothStrike * 0.057)
        let attackRate = 1.0 / max(1.0, attackSec * sampleRate)
        let decaySec = 0.06 + (smoothDecay * smoothDecay) * 3.14
        let decayCoeff = exp(-1.0 / max(200.0, decaySec * sampleRate))
        let holdDecayCoeff = exp(-1.0 / max(400.0, (0.45 + smoothDecay * 3.8) * sampleRate))
        let exciterDecay = exp(-1.0 / (0.006 * sampleRate))

        var dryL = 0.0
        var dryR = 0.0

        for i in 0..<Self.voiceCount {
            guard voices[i].active else { continue }

            // Envelope
            if voices[i].envStage == 1 {
                voices[i].env += attackRate
                if voices[i].env >= 1.0 {
                    voices[i].env = 1.0
                    voices[i].envStage = 2
                }
            } else {
                voices[i].env *= voices[i].heldByMidi ? holdDecayCoeff : decayCoeff
                if voices[i].env < 0.0005 {
                    voices[i].active = false
                    voices[i].env = 0
                    continue
                }
            }

            var sig: Double
            if isHairMode {
                let fNote = voices[i].freqHz * bendMult
                let sample = evalPlaitsVoice(
                    &voices[i],
                    engine: plaitsEngine,
                    freq: fNote,
                    h: smoothStrike,
                    t: smoothBore,
                    m: smoothDrift
                )
                voices[i].exciterEnv *= exciterDecay
                sig = sample * voices[i].env * voices[i].velocity
            } else if isEightBitMode {
                let fNote = voices[i].freqHz * bendMult
                let sample = evalEightBitVoice(
                    &voices[i],
                    engine: eightBitEngine,
                    freq: fNote,
                    p1: smoothStrike,
                    p2: smoothBore,
                    p3: smoothDrift
                )
                voices[i].exciterEnv *= exciterDecay
                sig = sample * voices[i].env * voices[i].velocity
            } else {
                // Exciter strike transient (filtered noise burst into resonator)
                let ex = voices[i].exciterEnv * nextNoise() * (0.18 + smoothStrike * 0.42)
                voices[i].exciterEnv *= exciterDecay

                let fA = voices[i].freqHz * driftDetune
                // Second oscillator tuned subtle fifth/sub-octave blend with stereo detune
                let fB = voices[i].freqHz * (0.5015 + smoothDrift * 0.004)
                voices[i].phaseA += fA / sampleRate
                if voices[i].phaseA >= 1.0 { voices[i].phaseA -= 1.0 }
                voices[i].phaseB += fB / sampleRate
                if voices[i].phaseB >= 1.0 { voices[i].phaseB -= 1.0 }

                let wA = evalWave(phase: voices[i].phaseA, family: family, bite: smoothStrike, morph: voices[i].morphBoost)
                let wB = evalWave(phase: voices[i].phaseB, family: family, bite: smoothStrike * 0.7, morph: 0.2)
                sig = (wA * 0.68 + wB * 0.32 + ex) * voices[i].env * voices[i].velocity
            }

            // Kerf CUT micro-stutter chop on bit-7 steps
            if voices[i].cutActive {
                voices[i].cutPhase += 14.0 / sampleRate
                if voices[i].cutPhase >= 1.0 { voices[i].cutPhase -= 1.0 }
                if voices[i].cutPhase > 0.62 {
                    sig *= 0.12
                }
            }

            let gainL = 0.5 - voices[i].pan * 0.45
            let gainR = 0.5 + voices[i].pan * 0.45
            dryL += sig * gainL
            dryR += sig * gainR
        }

        var mixL: Double
        var mixR: Double
        if isDirectEngine {
            // Hair (Plaits) & 8-Bit (Chip) modes keep the 4 knobs 100% dedicated to the engine
            // and route directly into the reorderable 8-FX stereo rack.
            mixL = dryL
            mixR = dryR
        } else {
            // Gentle warm tone filter so 8-bit & hard-carved edges stay musical
            let toneCut = 0.14 + smoothStrike * 0.48
            lpToneL += (dryL - lpToneL) * toneCut
            lpToneR += (dryR - lpToneR) * toneCut
            let shapedL = dryL * 0.45 + lpToneL * 0.55
            let shapedR = dryR * 0.45 + lpToneR * 0.55

            // 12-band scale-tuned Resonator + feedback tube (BORE)
            var resL = 0.0
            var resR = 0.0
            if smoothBore > 0.01 {
                let fbAmt = smoothBore * 0.36
                let resInL = shapedL + BrownBandCurve.softLimit(tubeFbR * fbAmt)
                let resInR = shapedR + BrownBandCurve.softLimit(tubeFbL * fbAmt)
                for b in 0..<Self.resonatorCount {
                    resL += resonators[b].processL(resInL)
                    resR += resonators[b].processR(resInR)
                }
                resL *= 0.32
                resR *= 0.32
                tubeFbL = resL
                tubeFbR = resR
            } else {
                tubeFbL = 0
                tubeFbR = 0
            }

            let boreMix = smoothBore * 0.72
            mixL = shapedL * (1.0 - boreMix * 0.42) + resL * boreMix
            mixR = shapedR * (1.0 - boreMix * 0.42) + resR * boreMix

            // Dispersion allpass chain + stereo cross-delay + plate reverb (DRIFT)
            if smoothDrift > 0.01 {
                var dL = mixL
                var dR = mixR
                let dispG = 0.35 + smoothDrift * 0.35
                for i in 0..<dispL.count {
                    dL = dispL[i].process(dL, coeff: dispG)
                    dR = dispR[i].process(dR, coeff: dispG)
                }

                let tapL = delayL[delayIdxL]
                let tapR = delayR[delayIdxR]
                let delayFb = 0.20 + smoothDrift * 0.34
                delayL[delayIdxL] = dL + tapR * delayFb
                delayR[delayIdxR] = dR + tapL * delayFb
                delayIdxL += 1; if delayIdxL >= delayLenL { delayIdxL = 0 }
                delayIdxR += 1; if delayIdxR >= delayLenR { delayIdxR = 0 }

                var revL = (mixL + tapL * 0.55) * 0.5
                var revR = (mixR + tapR * 0.55) * 0.5
                let plateG = 0.46 + smoothDrift * 0.18
                for i in 0..<plateL.count {
                    revL = plateL[i].process(revL, coeff: plateG)
                    revR = plateR[i].process(revR, coeff: plateG)
                }

                let wet = smoothDrift * 0.56
                mixL = mixL * (1.0 - wet * 0.25) + (tapL * 0.36 + revL * 0.64) * wet
                mixR = mixR * (1.0 - wet * 0.25) + (tapR * 0.36 + revR * 0.64) * wet
            }
        }

        // Reorderable 8-FX stereo rack (Distortion, Reverb, Reverse Bloom, Delay, Phaser, Flanger, Bitcrush, Chorus)
        let (fxL, fxR) = fxChain.process(left: mixL, right: mixR)

        // DC blocker (~10 Hz highpass) + transparent soft-knee limiter + calibrated output trim
        let outL = BrownBandCurve.softLimit(fxL - dcX1L + 0.9985 * dcY1L)
        dcX1L = fxL; dcY1L = outL
        let outR = BrownBandCurve.softLimit(fxR - dcX1R + 0.9985 * dcY1R)
        dcX1R = fxR; dcY1R = outR

        return (outL * 0.92, outR * 0.92)
    }
}
