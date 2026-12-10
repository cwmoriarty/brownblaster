import Foundation
import Synchronization

// All real-time audio types opt out of the module's default MainActor isolation.

nonisolated enum KerfWaveFamily: Int, CaseIterable, Identifiable, Sendable {
    case mask = 0
    case bend = 1
    case eightBit = 2

    var id: Int { rawValue }

    var label: String {
        switch self {
        case .mask: return "Mask"
        case .bend: return "Bend"
        case .eightBit: return "8-bit"
        }
    }

    var lcdCode: String {
        switch self {
        case .mask: return "nAS"
        case .bend: return "bEnd"
        case .eightBit: return "8bIt"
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
    var freqHz: Double = 146.83
    var env: Double = 0
    var envStage: Int = 0 // 0=idle, 1=attack, 2=decay/sustain
    var velocity: Double = 1.0
    var exciterEnv: Double = 0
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
    }
}

nonisolated final class KerfDSP: @unchecked Sendable {
    static let blockSize = KerfBlockSculptor.tableSize
    static let stepCount = 8
    static let voiceCount = 8
    static let resonatorCount = 12
    private static let midiQueueCapacity = 32
    private static let midiQueueMask = midiQueueCapacity - 1

    // Pre-cached immutable step arrays for zero-allocation audio thread reads
    private static let cachedPatternSteps: [[KerfMelodyStep]] = KerfPatternPreset.allCases.map { $0.melodySteps }
    private static let cachedPatternDivisions: [Double] = KerfPatternPreset.allCases.map { $0.stepsPerBeat }

    // Default musical 8-byte binary sequence (rich rhythmic pattern on unlock)
    // Bits: 0..2 = note(0..7), 3 = octave(+12), 4 = accent, 5 = gate, 6 = wave morph, 7 = cut stutter
    static let defaultSequenceBytes: [UInt8] = [
        0b0011_0000, // Step 0: D3 accent + gate
        0b0010_0010, // Step 1: G3 gate
        0b0110_0100, // Step 2: C4 morph + gate
        0b0000_0000, // Step 3: rest
        0b0011_0011, // Step 4: A3 accent + gate
        0b0010_1000, // Step 5: D4 oct + gate
        0b1010_0101, // Step 6: D4 cut + gate
        0b0110_0001, // Step 7: F3 morph + gate
    ]

    let sampleRate: Double
    let fxChain: KerfFXChain

    // Lock-free parameters written from MainActor, read on audio render thread
    private let blockBits: UnsafeMutablePointer<Atomic<UInt32>>
    private let seqBytes: UnsafeMutablePointer<Atomic<UInt8>>
    private let waveFamilyRaw = Atomic<Int>(KerfWaveFamily.bend.rawValue)
    private let scaleRaw = Atomic<Int>(KerfScale.minorPent.rawValue)
    private let patternRaw = Atomic<Int>(KerfPatternPreset.binaryMatrix.rawValue)
    private let strikeBits = Atomic<UInt32>(Float(0.48).bitPattern)
    private let boreBits = Atomic<UInt32>(Float(0.58).bitPattern)
    private let driftBits = Atomic<UInt32>(Float(0.42).bitPattern)
    private let bpmBits = Atomic<UInt32>(Float(112.0).bitPattern)
    private let pitchBendBits = Atomic<UInt32>(Float(0.0).bitPattern)
    private let seqRunning = Atomic<Bool>(true)
    private let currentStepAtom = Atomic<Int>(0)

    // Lock-free 32-event MIDI queue (packed UInt32: bit16 = isNoteOn, bits8..15 = midiNote, bits0..7 = velocity 0..127)
    private let midiQueue: UnsafeMutablePointer<Atomic<UInt32>>
    private let midiWriteHead = Atomic<UInt64>(0)
    private var midiReadHead: UInt64 = 0
    private var lastPatternRaw: Int = KerfPatternPreset.binaryMatrix.rawValue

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

        self.seqBytes = .allocate(capacity: Self.stepCount)
        for i in 0..<Self.stepCount {
            seqBytes.advanced(by: i).initialize(to: Atomic<UInt8>(Self.defaultSequenceBytes[i]))
        }

        self.midiQueue = .allocate(capacity: Self.midiQueueCapacity)
        for i in 0..<Self.midiQueueCapacity {
            midiQueue.advanced(by: i).initialize(to: Atomic<UInt32>(0))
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
        seqBytes.deinitialize(count: Self.stepCount)
        seqBytes.deallocate()
        midiQueue.deinitialize(count: Self.midiQueueCapacity)
        midiQueue.deallocate()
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

    func setSequenceBytes(_ bytes: [UInt8]) {
        let count = min(bytes.count, Self.stepCount)
        for i in 0..<count {
            seqBytes[i].store(bytes[i], ordering: .relaxed)
        }
    }

    func setWaveFamily(_ family: KerfWaveFamily) {
        waveFamilyRaw.store(family.rawValue, ordering: .relaxed)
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

    func setBPM(_ bpm: Float) {
        bpmBits.store(min(max(bpm, 56), 184).bitPattern, ordering: .relaxed)
    }

    func setPitchBend(semitones: Float) {
        pitchBendBits.store(min(max(semitones, -2.0), 2.0).bitPattern, ordering: .relaxed)
    }

    func setSequencerRunning(_ running: Bool) {
        seqRunning.store(running, ordering: .relaxed)
    }

    func triggerPadNote(degree: Int) {
        let scale = KerfScale(rawValue: scaleRaw.load(ordering: .relaxed)) ?? .minorPent
        let clamped = min(max(degree, 0), 11)
        let midi = 50 + scale.intervals12[clamped]
        enqueueMidiNoteOn(midi: midi, velocity: 0.92, sustain: false)
    }

    /// Thread-safe lock-free MIDI Note On (safe from UI, strum strip, or CoreMIDI thread).
    func enqueueMidiNoteOn(midi: Int, velocity: Float = 0.90, sustain: Bool = false) {
        let m = UInt32(min(max(midi, 12), 115))
        let v = UInt32(min(max(Int((velocity * 127.0).rounded()), 1), 127))
        let sustainBit: UInt32 = sustain ? (1 << 17) : 0
        let packed: UInt32 = (1 << 16) | sustainBit | (m << 8) | v
        let idx = midiWriteHead.wrappingAdd(1, ordering: .acquiringAndReleasing).oldValue
        midiQueue[Int(idx) & Self.midiQueueMask].store(packed, ordering: .releasing)
    }

    /// Thread-safe lock-free MIDI Note Off.
    func enqueueMidiNoteOff(midi: Int) {
        let m = UInt32(min(max(midi, 12), 115))
        let packed: UInt32 = (m << 8)
        let idx = midiWriteHead.wrappingAdd(1, ordering: .acquiringAndReleasing).oldValue
        midiQueue[Int(idx) & Self.midiQueueMask].store(packed, ordering: .releasing)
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
        currentStepAtom.store(0, ordering: .relaxed)
        midiReadHead = midiWriteHead.load(ordering: .acquiring)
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

        let targetStrike = Double(Float(bitPattern: strikeBits.load(ordering: .relaxed)))
        let targetBore = Double(Float(bitPattern: boreBits.load(ordering: .relaxed)))
        let targetDrift = Double(Float(bitPattern: driftBits.load(ordering: .relaxed)))
        smoothStrike += (targetStrike - smoothStrike) * 0.0015
        smoothBore += (targetBore - smoothBore) * 0.0015
        smoothDrift += (targetDrift - smoothDrift) * 0.0015

        let scale = KerfScale(rawValue: scaleRaw.load(ordering: .relaxed)) ?? .minorPent
        let family = KerfWaveFamily(rawValue: waveFamilyRaw.load(ordering: .relaxed)) ?? .bend

        // Drain lock-free MIDI / keyboard / strum event ring
        let writeHead = midiWriteHead.load(ordering: .acquiring)
        while midiReadHead < writeHead {
            let packed = midiQueue[Int(midiReadHead) & Self.midiQueueMask].load(ordering: .acquiring)
            midiReadHead &+= 1
            let isNoteOn = (packed & (1 << 16)) != 0
            let sustain = (packed & (1 << 17)) != 0
            let midi = Int((packed >> 8) & 0xFF)
            let vel = Double(packed & 0xFF) / 127.0
            if isNoteOn {
                triggerMidiNote(
                    midi: midi,
                    velocity: max(0.15, vel),
                    morphBoost: 0.22,
                    cutActive: false,
                    heldByMidi: sustain
                )
            } else {
                for i in 0..<Self.voiceCount {
                    if voices[i].active && voices[i].midiNote == midi {
                        voices[i].heldByMidi = false
                    }
                }
            }
        }

        // Advance sequencer (either 8-step binary matrix OR 32-step Bach/IDM melodic preset)
        let pRaw = patternRaw.load(ordering: .relaxed)
        if pRaw != lastPatternRaw {
            lastPatternRaw = pRaw
            seqStepIndex = 0
            seqSampleAccum = 0
        }
        if seqRunning.load(ordering: .relaxed) {
            let bpm = Double(Float(bitPattern: bpmBits.load(ordering: .relaxed)))
            let div = (pRaw >= 0 && pRaw < Self.cachedPatternDivisions.count)
                ? Self.cachedPatternDivisions[pRaw]
                : 2.0
            let samplesPerStep = (sampleRate * 60.0) / (max(40.0, bpm) * div)
            if seqSampleAccum <= 0 {
                if pRaw == KerfPatternPreset.binaryMatrix.rawValue || pRaw < 0 || pRaw >= Self.cachedPatternSteps.count {
                    let step = seqStepIndex % Self.stepCount
                    let byte = seqBytes[step].load(ordering: .relaxed)
                    currentStepAtom.store(step, ordering: .relaxed)
                    if byte != 0 {
                        let deg = Int(byte & 0b0000_0111)
                        let oct = (byte & 0b0000_1000) != 0 ? 1 : 0
                        let accent = (byte & 0b0001_0000) != 0
                        let gate = (byte & 0b0010_0000) != 0
                        let morph = (byte & 0b0100_0000) != 0
                        let cut = (byte & 0b1000_0000) != 0
                        let vel = accent ? 1.0 : (gate ? 0.76 : 0.45)
                        triggerNote(
                            scale: scale,
                            degree: deg,
                            octaveOffset: oct,
                            velocity: vel,
                            morphBoost: morph ? 0.65 : 0.0,
                            cutActive: cut
                        )
                    }
                    seqStepIndex = (step + 1) % Self.stepCount
                } else {
                    let steps = Self.cachedPatternSteps[pRaw]
                    let step = seqStepIndex % max(1, steps.count)
                    currentStepAtom.store(step, ordering: .relaxed)
                    let ev = steps[step]
                    if let note = ev.note {
                        triggerMidiNote(
                            midi: note,
                            velocity: Double(ev.velocity),
                            morphBoost: ev.morph ? 0.55 : 0.0,
                            cutActive: ev.cut,
                            heldByMidi: false
                        )
                    }
                    if let bass = ev.bassNote {
                        triggerMidiNote(
                            midi: bass,
                            velocity: Double(ev.velocity) * 0.78,
                            morphBoost: 0.0,
                            cutActive: false,
                            heldByMidi: false
                        )
                    }
                    seqStepIndex = (step + 1) % max(1, steps.count)
                }
                seqSampleAccum += samplesPerStep
            }
            seqSampleAccum -= 1.0
        }

        // Slow organic drift LFO + MIDI pitch bend
        lfoPhase += (0.18 + smoothDrift * 0.55) / sampleRate
        if lfoPhase >= 1.0 { lfoPhase -= 1.0 }
        let driftLFO = sin(lfoPhase * 2.0 * Double.pi)
        let bendSemi = Double(Float(bitPattern: pitchBendBits.load(ordering: .relaxed)))
        let bendMult = bendSemi == 0 ? 1.0 : pow(2.0, bendSemi / 12.0)
        let driftDetune = (1.0 + (0.002 + smoothDrift * 0.011) * driftLFO) * bendMult

        // Envelope timing controlled by STRIKE: high Strike = crisp percussive pluck, low Strike = warm pad
        let attackRate = 1.0 / ((0.065 - smoothStrike * 0.062) * sampleRate)
        let decayTau = (1.65 - smoothStrike * 1.32) * sampleRate
        let decayCoeff = exp(-1.0 / max(200.0, decayTau))
        let holdDecayCoeff = exp(-1.0 / (2.8 * sampleRate))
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
            var sig = (wA * 0.68 + wB * 0.32 + ex) * voices[i].env * voices[i].velocity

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
        var mixL = shapedL * (1.0 - boreMix * 0.42) + resL * boreMix
        var mixR = shapedR * (1.0 - boreMix * 0.42) + resR * boreMix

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

        // Reorderable 8-FX stereo rack (Distortion, Reverb, Reverse Bloom, Delay, Phaser, Flanger, Bitcrush, Chorus)
        let (fxL, fxR) = fxChain.process(left: mixL, right: mixR)

        // DC blocker (~10 Hz highpass) + calibrated output trim
        let outL = fxL - dcX1L + 0.9985 * dcY1L
        dcX1L = fxL; dcY1L = outL
        let outR = fxR - dcX1R + 0.9985 * dcY1R
        dcX1R = fxR; dcY1R = outR

        return (outL * 0.90, outR * 0.90)
    }
}
