import AVFAudio
import Foundation
import MediaPlayer
import Observation
import os
import Synchronization

private let audioLog = Logger(subsystem: "com.cwmoriarty.brownblaster", category: "audio")

// The render callback runs on Core Audio's real-time thread, so the DSP types
// must not inherit the module's default MainActor isolation.
nonisolated private struct BandpassCoeffs {
    var b0: Double = 0
    var b2: Double = 0
    var a1: Double = 0
    var a2: Double = 0
    var bandScale: Double = 0

    static func make(frequency: Double, bandwidthOctaves: Double, sampleRate: Double, tiltOctaveDB: Double, baseScale: Double) -> BandpassCoeffs {
        let w0 = 2.0 * Double.pi * frequency / sampleRate
        let sinW0 = sin(w0)
        let cosW0 = cos(w0)
        let alpha = sinW0 * sinh((log(2.0) * 0.5) * bandwidthOctaves * (w0 / sinW0))
        let a0 = 1.0 + alpha

        // Two cascaded constant-0dB-peak bandpass sections have ENBW = (pi/4) * (f0/Q).
        // Normalize uniform white noise U(-1, 1) (variance 1/3) to equal RMS per band,
        // then apply a gentle low-end brown tilt.
        let q = sinW0 / (2.0 * alpha)
        let enbw = (Double.pi * 0.25) * (frequency / q)
        let expectedRMS = sqrt((1.0 / 3.0) * (enbw / (sampleRate * 0.5)))
        let norm = expectedRMS > 0 ? (1.0 / expectedRMS) : 0.0
        let tiltDB = tiltOctaveDB * log2(frequency / 250.0)
        let tiltLinear = pow(10.0, tiltDB / 20.0)

        return BandpassCoeffs(
            b0: alpha / a0,
            b2: -alpha / a0,
            a1: (-2.0 * cosW0) / a0,
            a2: (1.0 - alpha) / a0,
            bandScale: norm * tiltLinear * baseScale
        )
    }
}

nonisolated private struct BandFilterState {
    // Stage 1 & 2 Direct Form II Transposed delay states (left & right)
    var l1z1: Double = 0
    var l1z2: Double = 0
    var l2z1: Double = 0
    var l2z2: Double = 0
    var r1z1: Double = 0
    var r1z2: Double = 0
    var r2z1: Double = 0
    var r2z2: Double = 0
    var currentGain: Double = 0

    mutating func clearDelays() {
        l1z1 = 0; l1z2 = 0; l2z1 = 0; l2z2 = 0
        r1z1 = 0; r1z2 = 0; r2z1 = 0; r2z2 = 0
    }
}

nonisolated enum BrownBandCurve {
    static let muteThresholdDB: Float = -11.9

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
}

nonisolated private final class DSPStorage: @unchecked Sendable {
    static let bandCount = 12
    private let sampleRate: Double
    private let smoothingAlpha: Double

    private var seedL: UInt64 = 0x9E37_79B9_7F4A_7C15
    private var seedR: UInt64 = 0xBF58_476D_1CE4_E5B9
    private let coeffs: UnsafeMutablePointer<BandpassCoeffs>
    private let states: UnsafeMutablePointer<BandFilterState>
    private let targetGainBits: UnsafeMutablePointer<Atomic<UInt32>>

    init(frequencies: [Float], initialGainsDB: [Float], sampleRate: Double = 48_000.0) {
        precondition(frequencies.count == Self.bandCount)
        self.sampleRate = sampleRate
        self.smoothingAlpha = 1.0 - exp(-1.0 / (0.012 * sampleRate))

        coeffs = .allocate(capacity: Self.bandCount)
        states = .allocate(capacity: Self.bandCount)
        targetGainBits = .allocate(capacity: Self.bandCount)

        for i in 0..<Self.bandCount {
            // 1k -> 2k is a full octave step; give 2k slightly wider passband while
            // preserving steep 4th-order (-12 dB/oct) roll-off above ~2.7 kHz.
            let bw: Double = (i == Self.bandCount - 1) ? 0.95 : 0.85
            coeffs.advanced(by: i).initialize(to: BandpassCoeffs.make(
                frequency: Double(frequencies[i]),
                bandwidthOctaves: bw,
                sampleRate: sampleRate,
                tiltOctaveDB: -2.0,
                baseScale: 0.048
            ))
            let gainDB = i < initialGainsDB.count ? initialGainsDB[i] : 0.0
            let linear = BrownBandCurve.linearGain(forDB: gainDB)
            var state = BandFilterState()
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
                return noErr
            }

            var seedL = self.seedL
            var seedR = self.seedR

            let isNonInterleavedStereo = abl.count >= 2
            let leftPtr = isNonInterleavedStereo ? abl[0].mData?.assumingMemoryBound(to: Float.self) : nil
            let rightPtr = isNonInterleavedStereo ? abl[1].mData?.assumingMemoryBound(to: Float.self) : nil
            let interleavedPtr = (!isNonInterleavedStereo && abl.count == 1)
                ? abl[0].mData?.assumingMemoryBound(to: Float.self)
                : nil
            let channels = (!isNonInterleavedStereo && abl.count == 1) ? max(1, Int(abl[0].mNumberChannels)) : 2

            for frame in 0..<frames {
                let xL = Self.nextWhite(&seedL)
                let xR = Self.nextWhite(&seedR)
                var sumL = 0.0
                var sumR = 0.0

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

                    let c = cPtr[i]
                    // Left channel: 2 cascaded 2nd-order bandpass stages (DF-II Transposed)
                    let yl1 = c.b0 * xL + sPtr[i].l1z1
                    sPtr[i].l1z1 = -c.a1 * yl1 + sPtr[i].l1z2
                    sPtr[i].l1z2 = c.b2 * xL - c.a2 * yl1

                    let yl2 = c.b0 * yl1 + sPtr[i].l2z1
                    sPtr[i].l2z1 = -c.a1 * yl2 + sPtr[i].l2z2
                    sPtr[i].l2z2 = c.b2 * yl1 - c.a2 * yl2

                    // Right channel: independent stereo noise through matched stages
                    let yr1 = c.b0 * xR + sPtr[i].r1z1
                    sPtr[i].r1z1 = -c.a1 * yr1 + sPtr[i].r1z2
                    sPtr[i].r1z2 = c.b2 * xR - c.a2 * yr1

                    let yr2 = c.b0 * yr1 + sPtr[i].r2z1
                    sPtr[i].r2z1 = -c.a1 * yr2 + sPtr[i].r2z2
                    sPtr[i].r2z2 = c.b2 * yr1 - c.a2 * yr2

                    let weight = g * c.bandScale
                    sumL += yl2 * weight
                    sumR += yr2 * weight
                }

                // Gentle soft limiting protects headroom when all 12 bands are boosted to +12 dB.
                let outL = Float(tanh(sumL))
                let outR = Float(tanh(sumR))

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
            }

            self.seedL = seedL
            self.seedR = seedR
            return noErr
        }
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

    private let dspStorage: DSPStorage
    private let audioEngine = AVAudioEngine()
    private let sourceNode: AVAudioSourceNode
    private let renderFormat: AVAudioFormat
    private let observerBag = EngineObserverBag()

    private var fadeMultiplier: Float = 0.0
    private var fadeTask: Task<Void, Never>?
    private var sleepTask: Task<Void, Never>?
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
        self.sourceNode = dspStorage.makeSourceNode(format: format)

        if defaults.object(forKey: Self.volumeDefaultsKey) != nil {
            self.volume = min(max(defaults.float(forKey: Self.volumeDefaultsKey), 0.0), 1.0)
        }

        configureGraph()
        registerNotifications()
        configureRemoteCommands()
    }

    func togglePlayback() {
        if isPlaying {
            stop(fadeDuration: 0.15)
        } else {
            start()
        }
    }

    func start() {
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
        audioEngine.mainMixerNode.outputVolume = isCastingExternally ? 0.0 : (volume * fadeMultiplier)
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
            MPMediaItemPropertyTitle: "Brown Noise",
            MPMediaItemPropertyArtist: "BrownBlaster",
            MPNowPlayingInfoPropertyIsLiveStream: true,
            MPNowPlayingInfoPropertyPlaybackRate: isPlaying ? 1.0 : 0.0
        ]
    }
}
