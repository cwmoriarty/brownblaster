import AVFAudio
import Accelerate
import Foundation
import MediaPlayer
import Observation
import os
import Synchronization

private let audioLog = Logger(subsystem: "com.cwmoriarty.brownblaster", category: "audio")

// The render callback runs on Core Audio's real-time thread, so all DSP and
// ring-buffer types must opt out of the module's default MainActor isolation.

nonisolated private struct BiquadCoeffs {
    var b0: Double = 1
    var b1: Double = 0
    var b2: Double = 0
    var a1: Double = 0
    var a2: Double = 0

    static func lowpass(cutoff: Double, q: Double, sampleRate: Double) -> BiquadCoeffs {
        let w0 = 2.0 * Double.pi * cutoff / sampleRate
        let cosW0 = cos(w0)
        let sinW0 = sin(w0)
        let alpha = sinW0 / (2.0 * q)
        let a0 = 1.0 + alpha
        let oneMinusCos = 1.0 - cosW0
        return BiquadCoeffs(
            b0: (oneMinusCos * 0.5) / a0,
            b1: oneMinusCos / a0,
            b2: (oneMinusCos * 0.5) / a0,
            a1: (-2.0 * cosW0) / a0,
            a2: (1.0 - alpha) / a0
        )
    }

    static func highpass(cutoff: Double, q: Double, sampleRate: Double) -> BiquadCoeffs {
        let w0 = 2.0 * Double.pi * cutoff / sampleRate
        let cosW0 = cos(w0)
        let sinW0 = sin(w0)
        let alpha = sinW0 / (2.0 * q)
        let a0 = 1.0 + alpha
        let onePlusCos = 1.0 + cosW0
        return BiquadCoeffs(
            b0: (onePlusCos * 0.5) / a0,
            b1: -onePlusCos / a0,
            b2: (onePlusCos * 0.5) / a0,
            a1: (-2.0 * cosW0) / a0,
            a2: (1.0 - alpha) / a0
        )
    }
}

nonisolated private struct BiquadDelay {
    var z1: Double = 0
    var z2: Double = 0

    @inline(__always)
    mutating func process(_ x: Double, _ c: BiquadCoeffs) -> Double {
        let y = c.b0 * x + z1
        z1 = c.b1 * x - c.a1 * y + z2
        z2 = c.b2 * x - c.a2 * y
        return y
    }
}

// 8th-order Butterworth HPF (4 biquads) + 8th-order Butterworth LPF (4 biquads) =
// flat maximally-smooth passband with brick-wall -48 dB/oct skirts on both sides.
nonisolated private struct SteepBandCoeffs {
    // Q_k = 1 / (2 * cos((2k + 1) * pi / 16)) for k = 0, 1, 2, 3
    static let butterworth8Q: (Double, Double, Double, Double) = (
        0.5097955791041592,
        0.6013448869350453,
        0.8999762231364156,
        2.5629154477415055
    )

    var hp0: BiquadCoeffs
    var hp1: BiquadCoeffs
    var hp2: BiquadCoeffs
    var hp3: BiquadCoeffs
    var lp0: BiquadCoeffs
    var lp1: BiquadCoeffs
    var lp2: BiquadCoeffs
    var lp3: BiquadCoeffs
    var bandScale: Double

    static func make(
        centerFreq: Double,
        lowCutoff: Double,
        highCutoff: Double,
        sampleRate: Double,
        tiltOctaveDB: Double,
        baseScale: Double
    ) -> SteepBandCoeffs {
        let q = butterworth8Q
        // Equivalent noise bandwidth of a flat-top 8th-order Butterworth band is ~1.026 * (fHi - fLo).
        // Normalize uniform white noise U(-1, 1) (variance 1/3) to equal RMS per band, then tilt.
        let bwHz = max(1.0, (highCutoff - lowCutoff) * 1.026)
        let expectedRMS = sqrt((1.0 / 3.0) * (bwHz / (sampleRate * 0.5)))
        let norm = expectedRMS > 0 ? (1.0 / expectedRMS) : 0.0
        let tiltDB = tiltOctaveDB * log2(centerFreq / 250.0)
        let tiltLinear = pow(10.0, tiltDB / 20.0)

        return SteepBandCoeffs(
            hp0: .highpass(cutoff: lowCutoff, q: q.0, sampleRate: sampleRate),
            hp1: .highpass(cutoff: lowCutoff, q: q.1, sampleRate: sampleRate),
            hp2: .highpass(cutoff: lowCutoff, q: q.2, sampleRate: sampleRate),
            hp3: .highpass(cutoff: lowCutoff, q: q.3, sampleRate: sampleRate),
            lp0: .lowpass(cutoff: highCutoff, q: q.0, sampleRate: sampleRate),
            lp1: .lowpass(cutoff: highCutoff, q: q.1, sampleRate: sampleRate),
            lp2: .lowpass(cutoff: highCutoff, q: q.2, sampleRate: sampleRate),
            lp3: .lowpass(cutoff: highCutoff, q: q.3, sampleRate: sampleRate),
            bandScale: norm * tiltLinear * baseScale
        )
    }
}

nonisolated private struct ChannelChainState {
    var hp0 = BiquadDelay()
    var hp1 = BiquadDelay()
    var hp2 = BiquadDelay()
    var hp3 = BiquadDelay()
    var lp0 = BiquadDelay()
    var lp1 = BiquadDelay()
    var lp2 = BiquadDelay()
    var lp3 = BiquadDelay()

    @inline(__always)
    mutating func process(_ x: Double, _ c: SteepBandCoeffs) -> Double {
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

    mutating func clear() {
        self = ChannelChainState()
    }
}

nonisolated private struct BandFilterState {
    var left = ChannelChainState()
    var right = ChannelChainState()
    var seedL: UInt64 = 1
    var seedR: UInt64 = 2
    var currentGain: Double = 0

    mutating func clearDelays() {
        left.clear()
        right.clear()
    }
}

nonisolated enum BrownBandCurve {
    static let muteThresholdDB: Float = -11.9
    static let frequencies: [Double] = [32, 45, 63, 90, 125, 180, 250, 350, 500, 700, 1000, 2000]

    /// 13 contiguous crossover edges around the 12 band centers.
    /// Adjacent bands meet at their exact geometric mean (-3 dB Butterworth power point),
    /// and uncorrelated per-band noise sums to flat 0.0 dB power with zero comb filtering.
    static let crossoverEdges: [Double] = {
        var edges: [Double] = []
        edges.reserveCapacity(frequencies.count + 1)
        edges.append(frequencies[0] / sqrt(frequencies[1] / frequencies[0])) // ~26.99 Hz
        for i in 0..<(frequencies.count - 1) {
            edges.append(sqrt(frequencies[i] * frequencies[i + 1]))
        }
        edges.append(2450.0) // steep -48 dB/oct brick wall above 2 kHz band
        return edges
    }()

    /// Maps slider gain (-12...12 dB) to linear band gain with exact 0.0 silence at the bottom stop.
    /// Above -6 dB matches true dB amplitude; between -12 and -6 applies a smooth cubic taper to 0.
    static func linearGain(forDB gainDB: Float) -> Float {
        if gainDB <= muteThresholdDB {
            return 0.0
        }
        let clamped = Double(min(max(gainDB, -12.0), 12.0))
        let base = pow(10.0, clamped / 20.0)
        if clamped < -6.0 {
            let t = (clamped + 12.0) / 6.0
            let smooth = t * t * (3.0 - 2.0 * t)
            return Float(base * smooth)
        }
        return Float(base)
    }

    /// Perceptual audio-taper volume curve: fine low-volume bedtime control, full output at top.
    static func audioTaperGain(_ volume: Float) -> Float {
        let v = min(max(volume, 0.0), 1.0)
        return v * (0.28 + 0.72 * v)
    }

    /// Piecewise-log mapping from normalized x (0...1 across the 12 equal-width fader columns)
    /// to frequency in Hz so that each band center lines up directly over its fader label.
    static func frequency(forNormalizedX u: Double) -> Double {
        let count = Double(frequencies.count)
        let pos = u * count - 0.5 // band i sits at pos == Double(i)
        if pos <= 0 {
            let ratio = frequencies[1] / frequencies[0]
            return frequencies[0] * pow(ratio, pos)
        }
        let last = frequencies.count - 1
        if pos >= Double(last) {
            let ratio = frequencies[last] / frequencies[last - 1]
            return frequencies[last] * pow(ratio, pos - Double(last))
        }
        let lo = Int(floor(pos))
        let frac = pos - Double(lo)
        return frequencies[lo] * pow(frequencies[lo + 1] / frequencies[lo], frac)
    }

    /// Strictly linear below |x| = 0.85 (0% THD for normal & solo +12 dB playback);
    /// smooth soft-knee ceiling at +/-0.98 when many bands are maxed simultaneously.
    @inline(__always)
    static func softLimit(_ x: Double) -> Double {
        let knee = 0.85
        let headroom = 0.13
        let ax = abs(x)
        if ax <= knee { return x }
        let limited = knee + headroom * tanh((ax - knee) / headroom)
        return x >= 0 ? limited : -limited
    }
}

nonisolated private final class DSPStorage: @unchecked Sendable {
    static let bandCount = 12
    static let ringSize = 16_384 // power of 2 (~0.34 s at 48 kHz -> 2.93 Hz FFT bin spacing)
    static let ringMask = ringSize - 1

    let sampleRate: Double
    let kerfDSP: KerfDSP
    private let smoothingAlpha: Double
    private let coeffs: UnsafeMutablePointer<SteepBandCoeffs>
    private let states: UnsafeMutablePointer<BandFilterState>
    private let targetGainBits: UnsafeMutablePointer<Atomic<UInt32>>
    private let ringBuffer: UnsafeMutablePointer<Float>
    private let ringWriteIndex = Atomic<UInt64>(0)
    private let captureEnabled = Atomic<Bool>(false)
    private let kerfEnabled = Atomic<Bool>(false)
    private var kerfMix: Double = 0.0

    init(frequencies: [Float], initialGainsDB: [Float], sampleRate: Double = 48_000.0) {
        precondition(frequencies.count == Self.bandCount)
        self.sampleRate = sampleRate
        self.kerfDSP = KerfDSP(sampleRate: sampleRate)
        self.smoothingAlpha = 1.0 - exp(-1.0 / (0.012 * sampleRate))

        coeffs = .allocate(capacity: Self.bandCount)
        states = .allocate(capacity: Self.bandCount)
        targetGainBits = .allocate(capacity: Self.bandCount)
        ringBuffer = .allocate(capacity: Self.ringSize)
        ringBuffer.initialize(repeating: 0, count: Self.ringSize)

        let edges = BrownBandCurve.crossoverEdges
        var splitMix: UInt64 = 0xD1B5_4A32_D192_ED03

        for i in 0..<Self.bandCount {
            coeffs.advanced(by: i).initialize(to: SteepBandCoeffs.make(
                centerFreq: Double(frequencies[i]),
                lowCutoff: edges[i],
                highCutoff: edges[i + 1],
                sampleRate: sampleRate,
                tiltOctaveDB: -1.8,
                baseScale: 0.036
            ))
            let gainDB = i < initialGainsDB.count ? initialGainsDB[i] : 0.0
            let linear = BrownBandCurve.linearGain(forDB: gainDB)
            var state = BandFilterState()
            state.seedL = Self.nextSeed(&splitMix)
            state.seedR = Self.nextSeed(&splitMix)
            state.currentGain = Double(linear)
            states.advanced(by: i).initialize(to: state)
            targetGainBits.advanced(by: i).initialize(to: Atomic<UInt32>(linear.bitPattern))
        }
    }

    deinit {
        coeffs.deinitialize(count: Self.bandCount)
        coeffs.deallocate()
        states.deinitialize(count: Self.bandCount)
        states.deallocate()
        targetGainBits.deinitialize(count: Self.bandCount)
        targetGainBits.deallocate()
        ringBuffer.deinitialize(count: Self.ringSize)
        ringBuffer.deallocate()
    }

    func setCaptureEnabled(_ enabled: Bool) {
        captureEnabled.store(enabled, ordering: .relaxed)
    }

    func setKerfEnabled(_ enabled: Bool) {
        kerfEnabled.store(enabled, ordering: .releasing)
    }

    func copyLatestRingSamples(into destination: inout [Float]) {
        if destination.count != Self.ringSize {
            destination = [Float](repeating: 0, count: Self.ringSize)
        }
        let writePos = ringWriteIndex.load(ordering: .acquiring)
        let start = Int(writePos & UInt64(Self.ringMask))
        let firstCount = Self.ringSize - start
        destination.withUnsafeMutableBufferPointer { dst in
            guard let base = dst.baseAddress else { return }
            base.update(from: ringBuffer.advanced(by: start), count: firstCount)
            if start > 0 {
                base.advanced(by: firstCount).update(from: ringBuffer, count: start)
            }
        }
    }

    func clearRingBuffer() {
        ringBuffer.update(repeating: 0, count: Self.ringSize)
    }

    func setTargetGains(_ gainsDB: [Float], immediate: Bool = false) {
        let count = min(gainsDB.count, Self.bandCount)
        for i in 0..<count {
            let linear = BrownBandCurve.linearGain(forDB: gainsDB[i])
            targetGainBits[i].store(linear.bitPattern, ordering: .relaxed)
            if immediate {
                states[i].currentGain = Double(linear)
                if linear == 0.0 {
                    states[i].clearDelays()
                }
            }
        }
    }

    private static func nextSeed(_ x: inout UInt64) -> UInt64 {
        x &+= 0x9E37_79B9_7F4A_7C15
        var z = x
        z = (z ^ (z >> 30)) &* 0xBF58_476D_1CE4_E5B9
        z = (z ^ (z >> 27)) &* 0x94D0_49BB_1331_11EB
        let out = z ^ (z >> 31)
        return out == 0 ? 1 : out
    }

    @inline(__always)
    private static func nextWhite(_ state: inout UInt64) -> Double {
        state ^= state >> 12
        state ^= state << 25
        state ^= state >> 27
        let bits = (state &* 0x2545_F491_4F6C_DD1D) >> 40
        return (Double(bits) * (2.0 / 16_777_216.0)) - 1.0
    }

    func makeSourceNode(format: AVAudioFormat) -> AVAudioSourceNode {
        AVAudioSourceNode(format: format) { [self] _, _, frameCount, audioBufferList -> OSStatus in
            let abl = UnsafeMutableAudioBufferListPointer(audioBufferList)
            let frames = Int(frameCount)
            let alpha = self.smoothingAlpha
            let cPtr = self.coeffs
            let sPtr = self.states
            let tPtr = self.targetGainBits
            let bandCount = Self.bandCount
            let shouldCapture = self.captureEnabled.load(ordering: .relaxed)
            let isKerf = self.kerfEnabled.load(ordering: .acquiring)
            let ring = self.ringBuffer
            var writePos = self.ringWriteIndex.load(ordering: .relaxed)

            if !isKerf && self.kerfMix <= 1e-5 {
                self.kerfMix = 0.0
                var allSilent = true
                for i in 0..<bandCount {
                    let target = Double(Float(bitPattern: tPtr[i].load(ordering: .relaxed)))
                    if target > 0.0 || sPtr[i].currentGain > 0.0 {
                        allSilent = false
                        break
                    }
                }

                if allSilent {
                    for buf in abl {
                        if let mData = buf.mData, buf.mDataByteSize > 0 {
                            mData.initializeMemory(as: UInt8.self, repeating: 0, count: Int(buf.mDataByteSize))
                        }
                    }
                    if shouldCapture {
                        for _ in 0..<frames {
                            ring[Int(writePos & UInt64(Self.ringMask))] = 0
                            writePos &+= 1
                        }
                        self.ringWriteIndex.store(writePos, ordering: .releasing)
                    }
                    return noErr
                }
            }

            let isNonInterleavedStereo = abl.count >= 2
            let leftPtr = isNonInterleavedStereo ? abl[0].mData?.assumingMemoryBound(to: Float.self) : nil
            let rightPtr = isNonInterleavedStereo ? abl[1].mData?.assumingMemoryBound(to: Float.self) : nil
            let interleavedPtr = (!isNonInterleavedStereo && abl.count == 1)
                ? abl[0].mData?.assumingMemoryBound(to: Float.self)
                : nil
            let channels = (!isNonInterleavedStereo && abl.count == 1) ? max(1, Int(abl[0].mNumberChannels)) : 2
            let kerfTarget = isKerf ? 1.0 : 0.0
            let kerfRamp = 1.0 - exp(-1.0 / (0.015 * self.sampleRate))

            for frame in 0..<frames {
                self.kerfMix += (kerfTarget - self.kerfMix) * kerfRamp
                let kMix = self.kerfMix
                let bMix = 1.0 - kMix

                var sumL = 0.0
                var sumR = 0.0

                if bMix > 1e-4 {
                    for i in 0..<bandCount {
                        let target = Double(Float(bitPattern: tPtr[i].load(ordering: .relaxed)))
                        var g = sPtr[i].currentGain
                        if target == 0.0 && g == 0.0 {
                            continue
                        }
                        g += (target - g) * alpha
                        if target == 0.0 && g < 1e-6 {
                            g = 0.0
                            sPtr[i].currentGain = 0.0
                            sPtr[i].clearDelays()
                            continue
                        }
                        sPtr[i].currentGain = g

                        // Independent per-band stereo white noise prevents comb filtering at crossovers.
                        let xL = Self.nextWhite(&sPtr[i].seedL)
                        let xR = Self.nextWhite(&sPtr[i].seedR)
                        let c = cPtr[i]
                        let yL = sPtr[i].left.process(xL, c)
                        let yR = sPtr[i].right.process(xR, c)
                        let weight = g * c.bandScale * bMix
                        sumL += yL * weight
                        sumR += yR * weight
                    }
                }

                if kMix > 1e-4 {
                    let (kL, kR) = self.kerfDSP.renderFrame()
                    sumL += kL * kMix
                    sumR += kR * kMix
                }

                // Linear up to +/-0.85 (0% THD); smooth knee above 0.85 into (-0.98, 0.98).
                let outL = Float(BrownBandCurve.softLimit(sumL))
                let outR = Float(BrownBandCurve.softLimit(sumR))

                if isNonInterleavedStereo {
                    leftPtr?[frame] = outL
                    rightPtr?[frame] = outR
                } else if let buf = interleavedPtr {
                    let base = frame * channels
                    buf[base] = outL
                    if channels > 1 {
                        buf[base + 1] = outR
                    }
                }

                if shouldCapture {
                    // Use equal-power sum so stereo decorrelated noise keeps true band RMS.
                    ring[Int(writePos & UInt64(Self.ringMask))] = (outL + outR) * 0.70710678
                    writePos &+= 1
                }
            }

            if shouldCapture {
                self.ringWriteIndex.store(writePos, ordering: .releasing)
            }
            return noErr
        }
    }
}

/// Real-time 16,384-point Blackman-windowed FFT spectrum analyzer (2.93 Hz resolution, -58 dB sidelobes).
nonisolated private final class SpectrumAnalyzer: @unchecked Sendable {
    static let pointCount = 96
    private let fftSize = DSPStorage.ringSize
    private let halfSize = DSPStorage.ringSize / 2
    private let log2n: vDSP_Length
    private let fftSetup: FFTSetup
    private let sampleRate: Double
    private let window: [Float]
    private let windowPowerSum: Double

    private var timeBuffer: [Float]
    private var windowed: [Float]
    private var realPart: [Float]
    private var imagPart: [Float]
    private var powerBins: [Float]
    private var smoothed: [Float]
    private let binRanges: [(lo: Int, hi: Int, bwRef: Double)]

    init(sampleRate: Double) {
        self.sampleRate = sampleRate
        self.log2n = vDSP_Length(log2(Double(DSPStorage.ringSize)))
        self.fftSetup = vDSP_create_fftsetup(log2n, FFTRadix(kFFTRadix2))!

        var win = [Float](repeating: 0, count: DSPStorage.ringSize)
        vDSP_blkman_window(&win, vDSP_Length(DSPStorage.ringSize), 0)
        self.window = win
        var wSqSum: Float = 0
        vDSP_svesq(win, 1, &wSqSum, vDSP_Length(DSPStorage.ringSize))
        self.windowPowerSum = Double(wSqSum)

        self.timeBuffer = [Float](repeating: 0, count: DSPStorage.ringSize)
        self.windowed = [Float](repeating: 0, count: DSPStorage.ringSize)
        self.realPart = [Float](repeating: 0, count: DSPStorage.ringSize / 2)
        self.imagPart = [Float](repeating: 0, count: DSPStorage.ringSize / 2)
        self.powerBins = [Float](repeating: 0, count: DSPStorage.ringSize / 2)
        self.smoothed = [Float](repeating: 0, count: Self.pointCount)

        let binHz = sampleRate / Double(DSPStorage.ringSize)
        var ranges: [(lo: Int, hi: Int, bwRef: Double)] = []
        ranges.reserveCapacity(Self.pointCount)
        let halfOct = 0.055 // tight fractional-octave integration tracks -48 dB/oct skirts cleanly
        for i in 0..<Self.pointCount {
            let u = Double(i) / Double(Self.pointCount - 1)
            let f = BrownBandCurve.frequency(forNormalizedX: u)
            let fLo = f * pow(2.0, -halfOct)
            let fHi = f * pow(2.0, halfOct)
            let lo = max(1, min(DSPStorage.ringSize / 2 - 2, Int(floor(fLo / binHz))))
            let hi = max(lo, min(DSPStorage.ringSize / 2 - 1, Int(ceil(fHi / binHz))))
            // Compare integrated power in this window against a half-octave reference width so
            // flat-per-band noise maps evenly across low and high frequencies on the screen.
            let halfOctRatio = f * (pow(2.0, 0.25) - pow(2.0, -0.25))
            let actualSpanHz = Double(hi - lo + 1) * binHz
            ranges.append((lo: lo, hi: hi, bwRef: halfOctRatio / max(binHz, actualSpanHz)))
        }
        self.binRanges = ranges
    }

    deinit {
        vDSP_destroy_fftsetup(fftSetup)
    }

    func compute(from storage: DSPStorage, outputGain: Float) -> [Float] {
        guard outputGain > 1e-4 else {
            return decayToZero()
        }

        storage.copyLatestRingSamples(into: &timeBuffer)

        var peak: Float = 0
        vDSP_maxmgv(timeBuffer, 1, &peak, vDSP_Length(fftSize))
        guard peak > 1e-7 else {
            return decayToZero()
        }

        vDSP_vmul(timeBuffer, 1, window, 1, &windowed, 1, vDSP_Length(fftSize))

        realPart.withUnsafeMutableBufferPointer { rBuf in
            imagPart.withUnsafeMutableBufferPointer { iBuf in
                var split = DSPSplitComplex(realp: rBuf.baseAddress!, imagp: iBuf.baseAddress!)
                windowed.withUnsafeBufferPointer { wBuf in
                    wBuf.baseAddress!.withMemoryRebound(to: DSPComplex.self, capacity: halfSize) { cPtr in
                        vDSP_ctoz(cPtr, 2, &split, 1, vDSP_Length(halfSize))
                    }
                }
                vDSP_fft_zrip(fftSetup, &split, 1, log2n, FFTDirection(FFT_FORWARD))
                vDSP_zvmags(&split, 1, &powerBins, 1, vDSP_Length(halfSize))
            }
        }

        // Convert vDSP_fft_zrip squared magnitude (which has factor 4x from unnormalized real FFT)
        // into one-sided mean-square power per bin, scaled by the active output gain.
        let gainSq = Double(outputGain) * Double(outputGain)
        let normFactor = (2.0 * gainSq) / (4.0 * Double(fftSize) * windowPowerSum)

        // Vertical display range: -56 dBFS (OFF floor) to -6 dBFS (+12 dB ceiling)
        // so a 0 dB band centers naturally near the 0 dB handle line.
        let minDB = -56.0
        let maxDB = -6.0
        let spanDB = maxDB - minDB

        for i in 0..<Self.pointCount {
            let r = binRanges[i]
            var sumP = 0.0
            for b in r.lo...r.hi {
                sumP += Double(powerBins[b])
            }
            let bandPower = sumP * normFactor * r.bwRef
            let targetNorm: Float
            if bandPower <= 1e-12 {
                targetNorm = 0
            } else {
                let db = 10.0 * log10(bandPower)
                targetNorm = Float(min(max((db - minDB) / spanDB, 0.0), 1.0))
            }

            let prev = smoothed[i]
            let coeff: Float = targetNorm > prev ? 0.42 : 0.20
            let next = prev + (targetNorm - prev) * coeff
            smoothed[i] = next < 0.002 ? 0 : next
        }

        return smoothed
    }

    func decayToZero() -> [Float] {
        var anyNonZero = false
        for i in 0..<Self.pointCount {
            let v = smoothed[i] * 0.72
            if v < 0.002 {
                smoothed[i] = 0
            } else {
                smoothed[i] = v
                anyNonZero = true
            }
        }
        return anyNonZero ? smoothed : [Float](repeating: 0, count: Self.pointCount)
    }
}

private final class EngineObserverBag {
    var tokens: [NSObjectProtocol] = []

    deinit {
        for token in tokens {
            NotificationCenter.default.removeObserver(token)
        }
    }
}

@Observable
@MainActor
final class BrownNoiseEngine {
    static let frequencies: [Float] = [32, 45, 63, 90, 125, 180, 250, 350, 500, 700, 1000, 2000]
    static let bandLabels: [String] = ["32", "45", "63", "90", "125", "180", "250", "350", "500", "700", "1k", "2k"]
    static let defaultBandGains: [Float] = [4.0, 3.1, 2.2, 1.3, 0.4, -0.5, -1.4, -2.3, -3.2, -4.1, -5.0, -6.0]
    static let gainRange: ClosedRange<Float> = -12.0...12.0
    static let sleepPresets: [Int] = [15, 30, 45, 60]
    static let spectrumPointCount: Int = SpectrumAnalyzer.pointCount

    private static let bandGainsDefaultsKey = "brownblaster.bandGains"
    private static let volumeDefaultsKey = "brownblaster.volume"

    var bandGains: [Float] = BrownNoiseEngine.defaultBandGains {
        didSet {
            syncBandGains()
            UserDefaults.standard.set(bandGains, forKey: Self.bandGainsDefaultsKey)
            notifyStateChanged()
        }
    }

    var volume: Float = 0.72 {
        didSet {
            let clamped = min(max(volume, 0.0), 1.0)
            if volume != clamped {
                volume = clamped
                return
            }
            applyMixerVolume()
            UserDefaults.standard.set(volume, forKey: Self.volumeDefaultsKey)
            notifyStateChanged()
        }
    }

    var isCastingExternally: Bool = false {
        didSet {
            applyMixerVolume()
            notifyStateChanged()
        }
    }

    var onStateChanged: (@MainActor (Bool, Float, [Float], Int) -> Void)?

    private(set) var isPlaying: Bool = false {
        didSet { notifyStateChanged() }
    }
    private(set) var playbackError: String?
    private(set) var remainingSeconds: Int = 0 {
        didSet { notifyStateChanged() }
    }
    private(set) var spectrumLevels: [Float] = [Float](repeating: 0, count: SpectrumAnalyzer.pointCount)

    // MARK: - Hidden Kerf Synth Mode State
    private(set) var isKerfMode: Bool = false
    var kerfBlock: [Float] = KerfBlockSculptor.defaultBlock()
    var kerfTool: KerfSculptTool = .carve
    var kerfWaveFamily: KerfWaveFamily = .bend {
        didSet {
            dspStorage.kerfDSP.setWaveFamily(kerfWaveFamily)
            let code: String = {
                switch kerfWaveFamily {
                case .hair:     return kerfPlaitsEngine.lcdCode
                case .eightBit: return kerfEightBitEngine.lcdCode
                default:        return kerfWaveFamily.lcdCode
                }
            }()
            flashKerfLCD(code)
        }
    }
    var kerfPlaitsEngine: KerfPlaitsEngine = .virtualAnalog {
        didSet {
            dspStorage.kerfDSP.setPlaitsEngine(kerfPlaitsEngine)
            flashKerfLCD(kerfPlaitsEngine.lcdCode)
        }
    }
    var kerfEightBitEngine: KerfEightBitEngine = .nesPulse {
        didSet {
            dspStorage.kerfDSP.setEightBitEngine(kerfEightBitEngine)
            flashKerfLCD(kerfEightBitEngine.lcdCode)
        }
    }
    var kerfScale: KerfScale = .minorPent {
        didSet {
            dspStorage.kerfDSP.setScale(kerfScale)
            flashKerfLCD(kerfScale.lcdCode)
        }
    }
    var kerfStrike: Float = 0.48 {
        didSet { dspStorage.kerfDSP.setStrike(kerfStrike) }
    }
    var kerfBore: Float = 0.58 {
        didSet { dspStorage.kerfDSP.setBore(kerfBore) }
    }
    var kerfDrift: Float = 0.42 {
        didSet { dspStorage.kerfDSP.setDrift(kerfDrift) }
    }
    var kerfDecay: Float = 0.52 {
        didSet { dspStorage.kerfDSP.setDecay(kerfDecay) }
    }
    var kerfBPM: Float = 94.0 {
        didSet {
            let clamped = min(max(kerfBPM, 56), 184)
            if kerfBPM != clamped { kerfBPM = clamped; return }
            dspStorage.kerfDSP.setBPM(clamped)
        }
    }
    var kerfSequencerRunning: Bool = true {
        didSet {
            dspStorage.kerfDSP.setSequencerRunning(kerfSequencerRunning)
            flashKerfLCD(kerfSequencerRunning ? "SEq" : "FrEE")
        }
    }
    var kerfPattern: KerfPatternPreset = .bachCMinorFugue {
        didSet {
            dspStorage.kerfDSP.setPattern(kerfPattern)
            flashKerfLCD(kerfPattern.lcdCode)
        }
    }
    private(set) var kerfFXSlots: [KerfFXSlotState] = KerfFXSlotState.defaults()
    let midiManager: KerfMIDIManager
    private(set) var kerfCurrentStep: Int = 0
    private(set) var kerfStatusFlash: String? = nil
    private(set) var kerfStatusUnit: String? = nil
    private(set) var kerfSwing: Int = 0 // 0...128
    private(set) var kerfTuringAmount: Int = 0 // 0 (locked) ... 128 (pure randomness)
    private(set) var kerfTuringLockedLoop: Bool = false
    private(set) var kerfTuringDisplaySteps: [(note: Int?, bass: Int?)]? = nil
    var kerfArpMode: KerfArpMode = .off {
        didSet {
            dspStorage.kerfDSP.setArpMode(kerfArpMode)
            if kerfArpMode == .off {
                kerfArpPlayingNote = -1
            }
            flashKerfLCD(kerfArpMode.lcdCode, unit: "ARP")
        }
    }
    var kerfArpLatch: Bool = true {
        didSet {
            dspStorage.kerfDSP.setArpLatch(kerfArpLatch)
            flashKerfLCD(kerfArpLatch ? "HoLd" : "FrEE", unit: "ARP")
        }
    }
    private(set) var kerfArpLatchedNotes: Set<Int> = []
    private(set) var kerfOctaveShift: Int = 0 // -2...2

    func shiftKerfOctave(_ delta: Int) {
        let next = min(max(kerfOctaveShift + delta, -2), 2)
        guard next != kerfOctaveShift else { return }
        kerfOctaveShift = next
        let label = next < 0 ? "-\(abs(next))" : (next > 0 ? " \(next)" : " 0")
        flashKerfLCD(label, unit: "OCT")
    }
    private(set) var kerfArpPlayingNote: Int = -1
    var kerfGestureLoopEnabled: Bool = false
    private(set) var kerfGestureTrail: [KerfGesturePoint] = []
    private(set) var kerfGestureCursor: (u: Float, v: Float)? = nil
    private var kerfMidiSculptU: Float = 0.5
    private var lastNonZeroVolume: Float = 0.72
    private var kerfGesturePlaybackIndex: Int = 0
    private var kerfTickTask: Task<Void, Never>?
    private var kerfFlashTask: Task<Void, Never>?

    var activeKerfFXCount: Int {
        kerfFXSlots.filter(\.isEnabled).count
    }

    /// Rotary power-volume dial value (`0.0` when powered OFF; `volume` when powered ON).
    var powerVolumeDialValue: Float {
        isPlaying ? volume : 0.0
    }

    /// Handles the Braun rotary power-volume pot: powers off easily at zero (`< 0.04`)
    /// and clicks on cleanly once turned past the dead zone (`>= 0.11`).
    func setPowerVolumeFromDial(_ rawValue: Float) {
        let clamped = min(max(rawValue, 0.0), 1.0)
        if clamped <= 0.001 {
            if isPlaying {
                stop(fadeDuration: 0.15)
            }
        } else {
            volume = clamped
            if clamped >= 0.12 {
                lastNonZeroVolume = clamped
            }
            if !isPlaying {
                start()
            }
        }
    }

    var allBandsAtMinimum: Bool {
        bandGains.allSatisfy { $0 <= BrownBandCurve.muteThresholdDB }
    }

    private let dspStorage: DSPStorage
    private let spectrumAnalyzer: SpectrumAnalyzer
    private let audioEngine = AVAudioEngine()
    private let sourceNode: AVAudioSourceNode
    private let renderFormat: AVAudioFormat
    private let observerBag = EngineObserverBag()

    private var fadeMultiplier: Float = 0.0
    private var fadeTask: Task<Void, Never>?
    private var sleepTask: Task<Void, Never>?
    private var spectrumTask: Task<Void, Never>?
    private var sleepDeadline: Date?
    private var isSleepFadingOut = false
    private var wasPlayingBeforeInterruption = false

    init() {
        let defaults = UserDefaults.standard
        var initialGains = Self.defaultBandGains
        if let savedNumbers = defaults.array(forKey: Self.bandGainsDefaultsKey) as? [NSNumber],
           savedNumbers.count == Self.frequencies.count {
            initialGains = savedNumbers.map {
                min(max($0.floatValue, Self.gainRange.lowerBound), Self.gainRange.upperBound)
            }
        }
        self.bandGains = initialGains

        let format = AVAudioFormat(standardFormatWithSampleRate: 48_000, channels: 2)!
        self.renderFormat = format
        self.dspStorage = DSPStorage(
            frequencies: Self.frequencies,
            initialGainsDB: initialGains,
            sampleRate: format.sampleRate
        )
        self.spectrumAnalyzer = SpectrumAnalyzer(sampleRate: format.sampleRate)
        self.sourceNode = dspStorage.makeSourceNode(format: format)
        self.midiManager = KerfMIDIManager(kerfDSP: dspStorage.kerfDSP)

        if defaults.object(forKey: Self.volumeDefaultsKey) != nil {
            self.volume = min(max(defaults.float(forKey: Self.volumeDefaultsKey), 0.0), 1.0)
            if self.volume >= 0.15 {
                self.lastNonZeroVolume = self.volume
            }
        }

        configureGraph()
        registerNotifications()
        configureRemoteCommands()
        configureMidiCallbacks()
    }

    func setSpectrumMonitoring(_ enabled: Bool) {
        dspStorage.setCaptureEnabled(enabled)
        if enabled {
            guard spectrumTask == nil else { return }
            let storage = dspStorage
            let analyzer = spectrumAnalyzer
            spectrumTask = Task { @MainActor [weak self] in
                while !Task.isCancelled {
                    guard let self else { return }
                    // Reflect real output level (including fade out and master volume).
                    let activeGain = self.audioEngine.isRunning ? (self.volume * self.fadeMultiplier) : 0.0
                    let levels = await Task.detached(priority: .userInitiated) {
                        analyzer.compute(from: storage, outputGain: activeGain)
                    }.value
                    if Task.isCancelled { return }
                    self.spectrumLevels = levels
                    try? await Task.sleep(nanoseconds: 33_000_000) // ~30 fps
                }
            }
        } else {
            spectrumTask?.cancel()
            spectrumTask = nil
            dspStorage.clearRingBuffer()
            spectrumLevels = [Float](repeating: 0, count: Self.spectrumPointCount)
        }
    }

    func togglePlayback() {
        if isPlaying {
            stop(fadeDuration: 0.15)
        } else {
            start()
        }
    }

    func start() {
        if volume < 0.06 {
            volume = max(0.35, lastNonZeroVolume)
        }
        do {
            try configureAudioSession()
            if !audioEngine.isRunning {
                ensureGraphConnected()
                try audioEngine.start()
            }
            playbackError = nil
            isSleepFadingOut = false
            isPlaying = true
            updateNowPlayingInfo()
            rampFade(to: 1.0, duration: 0.15, pauseOnZero: false)
        } catch {
            audioLog.error("Playback start failed: \(error.localizedDescription, privacy: .public)")
            playbackError = error.localizedDescription
            isPlaying = false
            updateNowPlayingInfo()
        }
    }

    func stop(fadeDuration: TimeInterval = 0.15) {
        clearSleepTimer()
        isSleepFadingOut = false
        isPlaying = false
        if isKerfMode {
            midiManager.sendAllNotesOffAndStop(sendStop: true)
        }
        updateNowPlayingInfo()
        rampFade(to: 0.0, duration: fadeDuration, pauseOnZero: true)
    }

    func setBandGain(_ gain: Float, at index: Int) {
        guard bandGains.indices.contains(index) else { return }
        let clamped = min(max(gain, Self.gainRange.lowerBound), Self.gainRange.upperBound)
        if bandGains[index] != clamped {
            bandGains[index] = clamped
        }
    }

    func addSleepMinutes(_ minutes: Int) {
        guard minutes > 0 else { return }
        let now = Date()
        let maxInterval = TimeInterval(99 * 3600)
        let baseDeadline = sleepDeadline.map { max($0, now) } ?? now
        let updatedDeadline = min(
            baseDeadline.addingTimeInterval(TimeInterval(minutes * 60)),
            now.addingTimeInterval(maxInterval)
        )

        sleepDeadline = updatedDeadline
        remainingSeconds = max(0, Int(ceil(updatedDeadline.timeIntervalSince(now))))

        if isSleepFadingOut && isPlaying {
            isSleepFadingOut = false
            rampFade(to: 1.0, duration: 0.15, pauseOnZero: false)
        }

        guard sleepTask == nil else { return }
        sleepTask = Task { @MainActor [weak self] in
            guard let self else { return }
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 250_000_000)
                if Task.isCancelled { return }
                guard let deadline = self.sleepDeadline else { return }
                let left = max(0, Int(ceil(deadline.timeIntervalSinceNow)))
                if self.remainingSeconds != left {
                    self.remainingSeconds = left
                }
                if left == 0 {
                    self.finishSleepTimer()
                    return
                }
            }
        }
    }

    func clearSleepTimer() {
        sleepTask?.cancel()
        sleepTask = nil
        sleepDeadline = nil
        remainingSeconds = 0
    }

    // MARK: - Hidden Kerf Synth Controls

    func enterKerfMode() {
        guard !isKerfMode else { return }
        clearSleepTimer()
        isKerfMode = true
        dspStorage.kerfDSP.setBlock(kerfBlock)
        dspStorage.kerfDSP.setWaveFamily(kerfWaveFamily)
        dspStorage.kerfDSP.setPlaitsEngine(kerfPlaitsEngine)
        dspStorage.kerfDSP.setEightBitEngine(kerfEightBitEngine)
        dspStorage.kerfDSP.setScale(kerfScale)
        dspStorage.kerfDSP.setStrike(kerfStrike)
        dspStorage.kerfDSP.setBore(kerfBore)
        dspStorage.kerfDSP.setDrift(kerfDrift)
        dspStorage.kerfDSP.setDecay(kerfDecay)
        dspStorage.kerfDSP.setBPM(kerfBPM)
        dspStorage.kerfDSP.setSwing(kerfSwing)
        dspStorage.kerfDSP.setTuringAmount(kerfTuringAmount)
        dspStorage.kerfDSP.setArpMode(kerfArpMode)
        dspStorage.kerfDSP.setArpLatch(kerfArpLatch)
        dspStorage.kerfDSP.setPattern(kerfPattern)
        dspStorage.kerfDSP.setSequencerRunning(kerfSequencerRunning)
        dspStorage.kerfDSP.fxChain.syncSlots(kerfFXSlots)
        dspStorage.setKerfEnabled(true)
        midiManager.startIfNeeded()
        flashKerfLCD(kerfPattern.lcdCode)
        startKerfUITick()
        if !isPlaying {
            start()
        } else {
            updateNowPlayingInfo()
        }
    }

    func exitKerfMode() {
        guard isKerfMode else { return }
        midiManager.sendAllNotesOffAndStop(sendStop: true)
        stop(fadeDuration: 0.15)
        kerfTickTask?.cancel()
        kerfTickTask = nil
        kerfFlashTask?.cancel()
        kerfFlashTask = nil
        kerfStatusFlash = nil
        kerfStatusUnit = nil
        kerfGestureCursor = nil
        kerfArpLatchedNotes = []
        kerfArpPlayingNote = -1
        isKerfMode = false
        dspStorage.setKerfEnabled(false)
        dspStorage.kerfDSP.resetAudioState()
        updateNowPlayingInfo()
    }

    func beginKerfSculptStroke() {
        if kerfGestureLoopEnabled {
            kerfGestureTrail.removeAll(keepingCapacity: true)
            kerfGesturePlaybackIndex = 0
        }
    }

    func sculptKerfBlock(u: Float, v: Float, deltaX: Float) {
        var updated = kerfBlock
        KerfBlockSculptor.apply(tool: kerfTool, u: u, v: v, deltaX: deltaX, strength: 0.42, to: &updated)
        kerfBlock = updated
        dspStorage.kerfDSP.setBlock(updated)
        kerfGestureCursor = (u: u, v: v)
        if kerfGestureLoopEnabled && kerfGestureTrail.count < 72 {
            kerfGestureTrail.append(KerfGesturePoint(u: u, v: v, tool: kerfTool))
        }
    }

    func endKerfSculptStroke() {
        if !kerfGestureLoopEnabled {
            kerfGestureCursor = nil
        }
    }

    func resetKerfBlock() {
        kerfGestureTrail.removeAll()
        kerfGestureCursor = nil
        kerfGesturePlaybackIndex = 0
        let fresh = KerfBlockSculptor.defaultBlock()
        kerfBlock = fresh
        dspStorage.kerfDSP.setBlock(fresh)
        flashKerfLCD("rSt")
    }

    func toggleKerfGestureLoop() {
        kerfGestureLoopEnabled.toggle()
        if !kerfGestureLoopEnabled {
            kerfGestureTrail.removeAll()
            kerfGestureCursor = nil
            flashKerfLCD("HoLd")
        } else {
            flashKerfLCD("Loop")
        }
    }

    /// Tapping "Hair": enters Mutable Plaits synth mode if not active, or scrolls to the next Plaits engine.
    func selectOrCycleHairEngine() {
        if kerfWaveFamily != .hair {
            kerfWaveFamily = .hair
        } else {
            kerfPlaitsEngine = kerfPlaitsEngine.next()
        }
    }

    func stepPlaitsEngine(delta: Int) {
        if kerfWaveFamily != .hair {
            kerfWaveFamily = .hair
        }
        kerfPlaitsEngine = kerfPlaitsEngine.stepped(by: delta)
    }

    /// Tapping "8-bit": enters 8-bit chiptune mode if not active, or scrolls to the next generator.
    func selectOrCycleEightBitEngine() {
        if kerfWaveFamily != .eightBit {
            kerfWaveFamily = .eightBit
        } else {
            kerfEightBitEngine = kerfEightBitEngine.next()
        }
    }

    func stepEightBitEngine(delta: Int) {
        if kerfWaveFamily != .eightBit {
            kerfWaveFamily = .eightBit
        }
        kerfEightBitEngine = kerfEightBitEngine.stepped(by: delta)
    }

    func selectKerfPattern(_ pattern: KerfPatternPreset, applyDefaultTempo: Bool = true) {
        kerfPattern = pattern
        dspStorage.kerfDSP.resetTuringToPattern()
        kerfTuringLockedLoop = false
        kerfTuringDisplaySteps = nil
        if applyDefaultTempo {
            kerfBPM = pattern.defaultBPM
        }
        if !kerfSequencerRunning {
            kerfSequencerRunning = true
        }
    }

    func setKerfSwing(_ value: Int, holdLCD: Bool = false) {
        let clamped = min(max(value, 0), 128)
        kerfSwing = clamped
        dspStorage.kerfDSP.setSwing(clamped)
        flashKerfLCD(String(format: "%3d", clamped), unit: "SWG", autoDismiss: !holdLCD)
    }

    func setKerfTuringAmount(_ value: Int, holdLCD: Bool = false) {
        let clamped = min(max(value, 0), 128)
        kerfTuringAmount = clamped
        dspStorage.kerfDSP.setTuringAmount(clamped)
        let unit: String = clamped == 0 ? "LCK" : (clamped >= 128 ? "RND" : "TRN")
        flashKerfLCD(String(format: "%3d", clamped), unit: unit, autoDismiss: !holdLCD)
    }

    func finishKerfLCDHold() {
        guard let code = kerfStatusFlash else { return }
        flashKerfLCD(code, unit: kerfStatusUnit, autoDismiss: true)
    }

    func stepKerfPattern(delta: Int) {
        let all = KerfPatternPreset.allCases
        let count = all.count
        let nextIdx = ((kerfPattern.rawValue + delta) % count + count) % count
        selectKerfPattern(all[nextIdx], applyDefaultTempo: true)
    }

    func triggerKerfNote(degree: Int) {
        if !isPlaying {
            start()
        }
        dspStorage.kerfDSP.triggerPadNote(degree: degree)
    }

    func triggerKerfMidiNote(_ midi: Int, velocity: Float = 0.90, sustain: Bool = false) {
        if !isPlaying {
            start()
        }
        dspStorage.kerfDSP.enqueueMidiNoteOn(midi: midi, velocity: velocity, sustain: sustain)
    }

    func releaseKerfMidiNote(_ midi: Int) {
        dspStorage.kerfDSP.enqueueMidiNoteOff(midi: midi, fromExternalMidi: false)
    }

    func cycleKerfArpMode() {
        let wasOff = (kerfArpMode == .off)
        let next = kerfArpMode.next()
        if wasOff && next != .off {
            if !kerfArpLatch { kerfArpLatch = true }
            if kerfSequencerRunning { kerfSequencerRunning = false }
        }
        kerfArpMode = next
    }

    func disableKerfArp() {
        kerfArpMode = .off
        clearKerfArpNotes()
    }

    func toggleKerfArpHoldOrClear() {
        if !kerfArpLatchedNotes.isEmpty {
            clearKerfArpNotes()
        } else {
            kerfArpLatch.toggle()
        }
    }

    func toggleKerfArpNote(_ midi: Int) {
        if !isPlaying {
            start()
        }
        if kerfArpLatchedNotes.contains(midi) {
            kerfArpLatchedNotes.remove(midi)
        } else {
            kerfArpLatchedNotes.insert(midi)
        }
        dspStorage.kerfDSP.enqueueArpToggleNote(midi: midi)
    }

    func clearKerfArpNotes() {
        kerfArpLatchedNotes = []
        kerfArpPlayingNote = -1
        dspStorage.kerfDSP.enqueueArpClear()
        flashKerfLCD("CLr", unit: "ARP")
    }

    func toggleKerfFX(_ type: KerfFXType) {
        guard let idx = kerfFXSlots.firstIndex(where: { $0.type == type }) else { return }
        kerfFXSlots[idx].isEnabled.toggle()
        dspStorage.kerfDSP.fxChain.setEnabled(type, kerfFXSlots[idx].isEnabled)
    }

    func setKerfFXEnabled(_ type: KerfFXType, enabled: Bool) {
        guard let idx = kerfFXSlots.firstIndex(where: { $0.type == type }) else { return }
        if kerfFXSlots[idx].isEnabled == enabled { return }
        kerfFXSlots[idx].isEnabled = enabled
        dspStorage.kerfDSP.fxChain.setEnabled(type, enabled)
    }

    func setKerfFXParam(_ type: KerfFXType, knob: Int, value: Float) {
        guard let idx = kerfFXSlots.firstIndex(where: { $0.type == type }) else { return }
        kerfFXSlots[idx].setKnobValue(knob, value)
        dspStorage.kerfDSP.fxChain.setParam(type, knob: knob, value: value)
    }

    func moveKerfFX(from sourceIndex: Int, to destinationIndex: Int) {
        guard sourceIndex != destinationIndex,
              kerfFXSlots.indices.contains(sourceIndex),
              kerfFXSlots.indices.contains(destinationIndex) else { return }
        let moved = kerfFXSlots.remove(at: sourceIndex)
        kerfFXSlots.insert(moved, at: destinationIndex)
        dspStorage.kerfDSP.fxChain.setOrder(kerfFXSlots.map(\.type))
    }

    func resetKerfFXChain() {
        kerfFXSlots = KerfFXSlotState.defaults()
        dspStorage.kerfDSP.fxChain.syncSlots(kerfFXSlots)
        dspStorage.kerfDSP.fxChain.clearAudioState()
    }

    private func configureMidiCallbacks() {
        midiManager.onNoteActivity = { [weak self] in
            guard let self else { return }
            if !self.isKerfMode {
                self.enterKerfMode()
            } else if !self.isPlaying {
                self.start()
            }
        }
        midiManager.onProgramChange = { [weak self] program in
            guard let self else { return }
            let all = KerfPatternPreset.allCases
            self.selectKerfPattern(all[program % all.count], applyDefaultTempo: true)
        }
        midiManager.onControlChange = { [weak self] target, value in
            guard let self else { return }
            self.applyMidiControl(target: target, value: value)
        }
        midiManager.onExternalClockBPM = { [weak self] extBpm in
            guard let self else { return }
            let rounded = extBpm.rounded()
            if abs(self.kerfBPM - rounded) >= 0.5 {
                self.kerfBPM = rounded
            }
        }
        midiManager.onExternalTransport = { [weak self] running in
            guard let self else { return }
            if running {
                if !self.isKerfMode {
                    self.enterKerfMode()
                } else if !self.isPlaying {
                    self.start()
                }
            }
            if self.kerfSequencerRunning != running {
                self.kerfSequencerRunning = running
            }
        }
    }

    private func applyMidiControl(target: KerfMidiTarget, value: Float) {
        switch target {
        case .volume:           setPowerVolumeFromDial(value)
        case .strike:           kerfStrike = value
        case .bore:             kerfBore = value
        case .drift:            kerfDrift = value
        case .decay:            kerfDecay = value
        case .bpm:              kerfBPM = (56.0 + value * 128.0).rounded()
        case .waveFamily:
            let all = KerfWaveFamily.allCases
            let idx = min(all.count - 1, Int(value * Float(all.count)))
            if kerfWaveFamily != all[idx] { kerfWaveFamily = all[idx] }
        case .scale:
            let all = KerfScale.allCases
            let idx = min(all.count - 1, Int(value * Float(all.count)))
            if kerfScale != all[idx] { kerfScale = all[idx] }
        case .pattern:
            let all = KerfPatternPreset.allCases
            let idx = min(all.count - 1, Int(value * Float(all.count)))
            if kerfPattern != all[idx] { selectKerfPattern(all[idx], applyDefaultTempo: true) }
        case .sequencerRun:
            let shouldRun = value >= 0.5
            if kerfSequencerRunning != shouldRun { kerfSequencerRunning = shouldRun }
        case .blockSculptPos:
            kerfMidiSculptU = value
        case .blockSculptDepth:
            let v = value * 2.0 - 1.0
            sculptKerfBlock(u: kerfMidiSculptU, v: v, deltaX: 0.25)
        case .plaitsEngine:
            let all = KerfPlaitsEngine.allCases
            let idx = min(all.count - 1, Int(value * Float(all.count)))
            if kerfWaveFamily != .hair { kerfWaveFamily = .hair }
            if kerfPlaitsEngine != all[idx] { kerfPlaitsEngine = all[idx] }
        case .swing:
            setKerfSwing(Int((value * 128.0).rounded()))
        case .turingMachine:
            setKerfTuringAmount(Int((value * 128.0).rounded()))
        case .eightBitEngine:
            let all = KerfEightBitEngine.allCases
            let idx = min(all.count - 1, Int(value * Float(all.count)))
            if kerfWaveFamily != .eightBit { kerfWaveFamily = .eightBit }
            if kerfEightBitEngine != all[idx] { kerfEightBitEngine = all[idx] }
        case .arpMode:
            let all = KerfArpMode.allCases
            let idx = min(all.count - 1, Int(value * Float(all.count)))
            if kerfArpMode != all[idx] { kerfArpMode = all[idx] }
        case .arpLatch:
            let shouldLatch = value >= 0.5
            if kerfArpLatch != shouldLatch { kerfArpLatch = shouldLatch }

        case .fxDistortionOn:   setKerfFXEnabled(.distortion, enabled: value >= 0.5)
        case .fxDistortionP1:   setKerfFXParam(.distortion, knob: 0, value: value)
        case .fxDistortionP2:   setKerfFXParam(.distortion, knob: 1, value: value)
        case .fxDistortionP3:   setKerfFXParam(.distortion, knob: 2, value: value)
        case .fxDistortionP4:   setKerfFXParam(.distortion, knob: 3, value: value)
        case .fxReverbOn:       setKerfFXEnabled(.reverb, enabled: value >= 0.5)
        case .fxReverbP1:       setKerfFXParam(.reverb, knob: 0, value: value)
        case .fxReverbP2:       setKerfFXParam(.reverb, knob: 1, value: value)
        case .fxReverbP3:       setKerfFXParam(.reverb, knob: 2, value: value)
        case .fxReverbP4:       setKerfFXParam(.reverb, knob: 3, value: value)
        case .fxReverseBloomOn: setKerfFXEnabled(.reverseBloom, enabled: value >= 0.5)
        case .fxReverseBloomP1: setKerfFXParam(.reverseBloom, knob: 0, value: value)
        case .fxReverseBloomP2: setKerfFXParam(.reverseBloom, knob: 1, value: value)
        case .fxReverseBloomP3: setKerfFXParam(.reverseBloom, knob: 2, value: value)
        case .fxReverseBloomP4: setKerfFXParam(.reverseBloom, knob: 3, value: value)
        case .fxDelayOn:        setKerfFXEnabled(.delay, enabled: value >= 0.5)
        case .fxDelayP1:        setKerfFXParam(.delay, knob: 0, value: value)
        case .fxDelayP2:        setKerfFXParam(.delay, knob: 1, value: value)
        case .fxDelayP3:        setKerfFXParam(.delay, knob: 2, value: value)
        case .fxDelayP4:        setKerfFXParam(.delay, knob: 3, value: value)
        case .fxPhaserOn:       setKerfFXEnabled(.phaser, enabled: value >= 0.5)
        case .fxPhaserP1:       setKerfFXParam(.phaser, knob: 0, value: value)
        case .fxPhaserP2:       setKerfFXParam(.phaser, knob: 1, value: value)
        case .fxPhaserP3:       setKerfFXParam(.phaser, knob: 2, value: value)
        case .fxPhaserP4:       setKerfFXParam(.phaser, knob: 3, value: value)
        case .fxFlangerOn:      setKerfFXEnabled(.flanger, enabled: value >= 0.5)
        case .fxFlangerP1:      setKerfFXParam(.flanger, knob: 0, value: value)
        case .fxFlangerP2:      setKerfFXParam(.flanger, knob: 1, value: value)
        case .fxFlangerP3:      setKerfFXParam(.flanger, knob: 2, value: value)
        case .fxFlangerP4:      setKerfFXParam(.flanger, knob: 3, value: value)
        case .fxBitcrushOn:     setKerfFXEnabled(.bitcrush, enabled: value >= 0.5)
        case .fxBitcrushP1:     setKerfFXParam(.bitcrush, knob: 0, value: value)
        case .fxBitcrushP2:     setKerfFXParam(.bitcrush, knob: 1, value: value)
        case .fxBitcrushP3:     setKerfFXParam(.bitcrush, knob: 2, value: value)
        case .fxBitcrushP4:     setKerfFXParam(.bitcrush, knob: 3, value: value)
        case .fxChorusOn:       setKerfFXEnabled(.chorus, enabled: value >= 0.5)
        case .fxChorusP1:       setKerfFXParam(.chorus, knob: 0, value: value)
        case .fxChorusP2:       setKerfFXParam(.chorus, knob: 1, value: value)
        case .fxChorusP3:       setKerfFXParam(.chorus, knob: 2, value: value)
        case .fxChorusP4:       setKerfFXParam(.chorus, knob: 3, value: value)
        case .fxTapeOn:         setKerfFXEnabled(.tape, enabled: value >= 0.5)
        case .fxTapeP1:         setKerfFXParam(.tape, knob: 0, value: value)
        case .fxTapeP2:         setKerfFXParam(.tape, knob: 1, value: value)
        case .fxTapeP3:         setKerfFXParam(.tape, knob: 2, value: value)
        case .fxTapeP4:         setKerfFXParam(.tape, knob: 3, value: value)
        case .fxFreezeOn:       setKerfFXEnabled(.freeze, enabled: value >= 0.5)
        case .fxFreezeP1:       setKerfFXParam(.freeze, knob: 0, value: value)
        case .fxFreezeP2:       setKerfFXParam(.freeze, knob: 1, value: value)
        case .fxFreezeP3:       setKerfFXParam(.freeze, knob: 2, value: value)
        case .fxFreezeP4:       setKerfFXParam(.freeze, knob: 3, value: value)
        case .fxHarmonicTremOn: setKerfFXEnabled(.harmonicTremolo, enabled: value >= 0.5)
        case .fxHarmonicTremP1: setKerfFXParam(.harmonicTremolo, knob: 0, value: value)
        case .fxHarmonicTremP2: setKerfFXParam(.harmonicTremolo, knob: 1, value: value)
        case .fxHarmonicTremP3: setKerfFXParam(.harmonicTremolo, knob: 2, value: value)
        case .fxHarmonicTremP4: setKerfFXParam(.harmonicTremolo, knob: 3, value: value)
        }
    }

    func cycleKerfScale() {
        let all = KerfScale.allCases
        let nextIdx = (kerfScale.rawValue + 1) % all.count
        kerfScale = all[nextIdx]
    }

    /// Randomizes only the melody (never changes the active synth engine, wave family, block, or knobs).
    func randomizeKerfPatch() {
        let candidates = KerfPatternPreset.allCases.filter { $0 != kerfPattern }
        if let pick = (candidates.isEmpty ? KerfPatternPreset.allCases : candidates).randomElement() {
            selectKerfPattern(pick, applyDefaultTempo: true)
        }
        flashKerfLCD("rnd")
    }

    func flashKerfLCD(_ code: String, unit: String? = nil, autoDismiss: Bool = true) {
        kerfFlashTask?.cancel()
        kerfStatusFlash = code
        kerfStatusUnit = unit
        guard autoDismiss else { return }
        kerfFlashTask = Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 900_000_000)
            guard let self, !Task.isCancelled else { return }
            self.kerfStatusFlash = nil
            self.kerfStatusUnit = nil
        }
    }

    private func startKerfUITick() {
        kerfTickTask?.cancel()
        kerfTickTask = Task { @MainActor [weak self] in
            while !Task.isCancelled {
                guard let self, self.isKerfMode else { return }
                let step = self.dspStorage.kerfDSP.currentPlayingStep
                if self.kerfCurrentStep != step {
                    self.kerfCurrentStep = step
                }
                let mutated = self.dspStorage.kerfDSP.isTuringSequenceMutated
                if self.kerfTuringLockedLoop != mutated {
                    self.kerfTuringLockedLoop = mutated
                }
                if mutated {
                    self.kerfTuringDisplaySteps = self.dspStorage.kerfDSP.snapshotTuringSteps(
                        count: self.kerfPattern.melodySteps.count
                    )
                } else if self.kerfTuringDisplaySteps != nil {
                    self.kerfTuringDisplaySteps = nil
                }
                let arpLatched = self.dspStorage.kerfDSP.snapshotArpLatchedNotes()
                if self.kerfArpLatchedNotes != arpLatched {
                    self.kerfArpLatchedNotes = arpLatched
                }
                let arpNote = self.dspStorage.kerfDSP.currentArpPlayingNote
                if self.kerfArpPlayingNote != arpNote {
                    self.kerfArpPlayingNote = arpNote
                }
                self.midiManager.updateExternalClockLockState()
                if self.kerfGestureLoopEnabled && !self.kerfGestureTrail.isEmpty && self.isPlaying {
                    let pt = self.kerfGestureTrail[self.kerfGesturePlaybackIndex % self.kerfGestureTrail.count]
                    self.kerfGesturePlaybackIndex = (self.kerfGesturePlaybackIndex + 1) % self.kerfGestureTrail.count
                    var updated = self.kerfBlock
                    KerfBlockSculptor.apply(tool: pt.tool, u: pt.u, v: pt.v, deltaX: 0.2, strength: 0.16, to: &updated)
                    self.kerfBlock = updated
                    self.dspStorage.kerfDSP.setBlock(updated)
                    self.kerfGestureCursor = (u: pt.u, v: pt.v)
                }
                try? await Task.sleep(nanoseconds: 33_000_000) // ~30 fps
            }
        }
    }

    private func finishSleepTimer() {
        clearSleepTimer()
        guard isPlaying else { return }
        isSleepFadingOut = true
        rampFade(to: 0.0, duration: 5.0, pauseOnZero: true)
    }

    private func configureGraph() {
        audioEngine.attach(sourceNode)
        ensureGraphConnected()
        audioEngine.mainMixerNode.outputVolume = 0.0
    }

    private func ensureGraphConnected() {
        audioEngine.connect(sourceNode, to: audioEngine.mainMixerNode, format: renderFormat)
        audioEngine.connect(audioEngine.mainMixerNode, to: audioEngine.outputNode, format: nil)
        applyMixerVolume()
        audioEngine.prepare()
    }

    private func syncBandGains() {
        dspStorage.setTargetGains(bandGains)
    }

    private func applyMixerVolume() {
        audioEngine.mainMixerNode.outputVolume = isCastingExternally
            ? 0.0
            : (BrownBandCurve.audioTaperGain(volume) * fadeMultiplier)
    }

    private func notifyStateChanged() {
        onStateChanged?(isPlaying, volume, bandGains, remainingSeconds)
    }

    private func configureAudioSession() throws {
        let session = AVAudioSession.sharedInstance()
        // .playback already routes to the speaker, Bluetooth A2DP, and AirPlay.
        // Passing .allowAirPlay or .allowBluetoothA2DP here is only valid for
        // .playAndRecord and makes setCategory throw, which left playback silent.
        try session.setCategory(.playback, mode: .default, options: [])
        try session.setActive(true)
    }

    private func rampFade(to target: Float, duration: TimeInterval, pauseOnZero: Bool) {
        fadeTask?.cancel()
        let startValue = fadeMultiplier
        let steps = max(1, Int((duration / 0.015).rounded()))
        let stepNs = UInt64((duration / Double(steps)) * 1_000_000_000)

        fadeTask = Task { @MainActor [weak self] in
            guard let self else { return }
            for step in 1...steps {
                try? await Task.sleep(nanoseconds: stepNs)
                if Task.isCancelled { return }
                let progress = Float(step) / Float(steps)
                let eased = 0.5 - 0.5 * cos(progress * .pi)
                self.fadeMultiplier = startValue + (target - startValue) * eased
                self.applyMixerVolume()
            }
            if Task.isCancelled { return }
            self.fadeMultiplier = target
            self.applyMixerVolume()

            if pauseOnZero && target == 0.0 {
                self.isSleepFadingOut = false
                self.isPlaying = false
                self.updateNowPlayingInfo()
                self.audioEngine.pause()
            }
        }
    }

    private func registerNotifications() {
        let center = NotificationCenter.default

        observerBag.tokens.append(
            center.addObserver(
                forName: AVAudioSession.interruptionNotification,
                object: AVAudioSession.sharedInstance(),
                queue: .main
            ) { [weak self] notification in
                let typeRaw = notification.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt
                let optionsRaw = notification.userInfo?[AVAudioSessionInterruptionOptionKey] as? UInt
                Task { @MainActor [weak self] in
                    self?.handleInterruption(typeRaw: typeRaw, optionsRaw: optionsRaw)
                }
            }
        )

        observerBag.tokens.append(
            center.addObserver(
                forName: AVAudioSession.routeChangeNotification,
                object: AVAudioSession.sharedInstance(),
                queue: .main
            ) { [weak self] notification in
                let reasonRaw = notification.userInfo?[AVAudioSessionRouteChangeReasonKey] as? UInt
                Task { @MainActor [weak self] in
                    self?.handleRouteChange(reasonRaw: reasonRaw)
                }
            }
        )

        observerBag.tokens.append(
            center.addObserver(
                forName: .AVAudioEngineConfigurationChange,
                object: audioEngine,
                queue: .main
            ) { [weak self] _ in
                Task { @MainActor [weak self] in
                    self?.handleConfigurationChange()
                }
            }
        )
    }

    private func handleInterruption(typeRaw: UInt?, optionsRaw: UInt?) {
        guard let typeRaw, let type = AVAudioSession.InterruptionType(rawValue: typeRaw) else { return }
        switch type {
        case .began:
            wasPlayingBeforeInterruption = isPlaying
            if isPlaying {
                fadeTask?.cancel()
                fadeMultiplier = 0.0
                applyMixerVolume()
                audioEngine.pause()
                isPlaying = false
                updateNowPlayingInfo()
            }
        case .ended:
            let options = AVAudioSession.InterruptionOptions(rawValue: optionsRaw ?? 0)
            if wasPlayingBeforeInterruption && options.contains(.shouldResume) {
                wasPlayingBeforeInterruption = false
                start()
            }
        @unknown default:
            break
        }
    }

    private func handleRouteChange(reasonRaw: UInt?) {
        guard let reasonRaw, let reason = AVAudioSession.RouteChangeReason(rawValue: reasonRaw) else { return }
        switch reason {
        case .oldDeviceUnavailable:
            if isPlaying {
                stop(fadeDuration: 0.15)
            }
        default:
            if isPlaying && !audioEngine.isRunning {
                try? configureAudioSession()
                ensureGraphConnected()
                try? audioEngine.start()
            }
        }
    }

    private func handleConfigurationChange() {
        guard isPlaying else { return }
        if !audioEngine.isRunning {
            try? configureAudioSession()
            ensureGraphConnected()
            try? audioEngine.start()
        }
    }

    private func configureRemoteCommands() {
        let center = MPRemoteCommandCenter.shared()
        center.nextTrackCommand.isEnabled = false
        center.previousTrackCommand.isEnabled = false
        center.changePlaybackPositionCommand.isEnabled = false

        center.playCommand.isEnabled = true
        center.playCommand.addTarget { [weak self] _ in
            Task { @MainActor [weak self] in
                guard let self, !self.isPlaying else { return }
                self.start()
            }
            return .success
        }

        center.pauseCommand.isEnabled = true
        center.pauseCommand.addTarget { [weak self] _ in
            Task { @MainActor [weak self] in
                guard let self, self.isPlaying else { return }
                self.stop()
            }
            return .success
        }

        center.togglePlayPauseCommand.isEnabled = true
        center.togglePlayPauseCommand.addTarget { [weak self] _ in
            Task { @MainActor [weak self] in
                self?.togglePlayback()
            }
            return .success
        }
    }

    private func updateNowPlayingInfo() {
        MPNowPlayingInfoCenter.default().nowPlayingInfo = [
            MPMediaItemPropertyTitle: isKerfMode ? "BP32 Synth" : "Brown Noise",
            MPMediaItemPropertyArtist: isKerfMode ? "BP32" : "BrownBlaster",
            MPNowPlayingInfoPropertyIsLiveStream: true,
            MPNowPlayingInfoPropertyPlaybackRate: isPlaying ? 1.0 : 0.0
        ]
    }
}
