import AVFAudio
import Foundation
import MediaPlayer
import Observation
import os

private let audioLog = Logger(subsystem: "com.cwmoriarty.brownblaster", category: "audio")

// The render callback runs on Core Audio's real-time thread, so the DSP types
// must not inherit the module's default MainActor isolation.
nonisolated private struct BrownDSPState {
    var lastL: Float = 0
    var lastR: Float = 0
    var seedL: UInt64 = 0x9E37_79B9_7F4A_7C15
    var seedR: UInt64 = 0xBF58_476D_1CE4_E5B9

    @inline(__always)
    static func nextWhite(_ state: inout UInt64) -> Float {
        state ^= state >> 12
        state ^= state << 25
        state ^= state >> 27
        let bits = (state &* 0x2545_F491_4F6C_DD1D) >> 40
        return (Float(bits) * (2.0 / 16_777_216.0)) - 1.0
    }
}

nonisolated private final class DSPStorage: @unchecked Sendable {
    let pointer: UnsafeMutablePointer<BrownDSPState>

    init() {
        pointer = .allocate(capacity: 1)
        pointer.initialize(to: BrownDSPState())
    }

    deinit {
        pointer.deinitialize(count: 1)
        pointer.deallocate()
    }

    func makeSourceNode(format: AVAudioFormat) -> AVAudioSourceNode {
        let statePtr = pointer
        return AVAudioSourceNode(format: format) { _, _, frameCount, audioBufferList -> OSStatus in
            let abl = UnsafeMutableAudioBufferListPointer(audioBufferList)
            let frames = Int(frameCount)
            var lastL = statePtr.pointee.lastL
            var lastR = statePtr.pointee.lastR
            var seedL = statePtr.pointee.seedL
            var seedR = statePtr.pointee.seedR

            if abl.count >= 2 {
                let left = abl[0].mData?.assumingMemoryBound(to: Float.self)
                let right = abl[1].mData?.assumingMemoryBound(to: Float.self)
                for frame in 0..<frames {
                    let whiteL = BrownDSPState.nextWhite(&seedL)
                    let whiteR = BrownDSPState.nextWhite(&seedR)
                    lastL = (lastL + 0.02 * whiteL) / 1.02
                    lastR = (lastR + 0.02 * whiteR) / 1.02
                    left?[frame] = min(max(lastL * 3.0, -0.98), 0.98)
                    right?[frame] = min(max(lastR * 3.0, -0.98), 0.98)
                }
            } else if abl.count == 1, let buffer = abl[0].mData?.assumingMemoryBound(to: Float.self) {
                let channels = max(1, Int(abl[0].mNumberChannels))
                for frame in 0..<frames {
                    let whiteL = BrownDSPState.nextWhite(&seedL)
                    let whiteR = BrownDSPState.nextWhite(&seedR)
                    lastL = (lastL + 0.02 * whiteL) / 1.02
                    lastR = (lastR + 0.02 * whiteR) / 1.02
                    let base = frame * channels
                    buffer[base] = min(max(lastL * 3.0, -0.98), 0.98)
                    if channels > 1 {
                        buffer[base + 1] = min(max(lastR * 3.0, -0.98), 0.98)
                    }
                }
            }

            statePtr.pointee.lastL = lastL
            statePtr.pointee.lastR = lastR
            statePtr.pointee.seedL = seedL
            statePtr.pointee.seedR = seedR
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
            syncEQBands()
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

    private let dspStorage = DSPStorage()
    private let audioEngine = AVAudioEngine()
    private let sourceNode: AVAudioSourceNode
    private let eqNode: AVAudioUnitEQ
    private let renderFormat: AVAudioFormat
    private let observerBag = EngineObserverBag()

    private var fadeMultiplier: Float = 0.0
    private var fadeTask: Task<Void, Never>?
    private var sleepTask: Task<Void, Never>?
    private var sleepDeadline: Date?
    private var isSleepFadingOut = false
    private var wasPlayingBeforeInterruption = false

    init() {
        let format = AVAudioFormat(standardFormatWithSampleRate: 48_000, channels: 2)!
        self.renderFormat = format
        self.sourceNode = dspStorage.makeSourceNode(format: format)
        self.eqNode = AVAudioUnitEQ(numberOfBands: Self.frequencies.count)

        let defaults = UserDefaults.standard
        if let savedNumbers = defaults.array(forKey: Self.bandGainsDefaultsKey) as? [NSNumber],
           savedNumbers.count == Self.frequencies.count {
            self.bandGains = savedNumbers.map {
                min(max($0.floatValue, Self.gainRange.lowerBound), Self.gainRange.upperBound)
            }
        }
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
        eqNode.globalGain = -2.0
        for index in 0..<Self.frequencies.count {
            let band = eqNode.bands[index]
            band.filterType = .parametric
            band.frequency = Self.frequencies[index]
            band.bandwidth = 0.7
            band.gain = bandGains[index]
            band.bypass = false
        }

        audioEngine.attach(sourceNode)
        audioEngine.attach(eqNode)
        ensureGraphConnected()
        audioEngine.mainMixerNode.outputVolume = 0.0
    }

    private func ensureGraphConnected() {
        audioEngine.connect(sourceNode, to: eqNode, format: renderFormat)
        audioEngine.connect(eqNode, to: audioEngine.mainMixerNode, format: renderFormat)
        audioEngine.connect(audioEngine.mainMixerNode, to: audioEngine.outputNode, format: nil)
        applyMixerVolume()
        audioEngine.prepare()
    }

    private func syncEQBands() {
        let count = min(bandGains.count, eqNode.bands.count)
        for index in 0..<count {
            let clamped = min(max(bandGains[index], Self.gainRange.lowerBound), Self.gainRange.upperBound)
            eqNode.bands[index].gain = clamped
        }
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
