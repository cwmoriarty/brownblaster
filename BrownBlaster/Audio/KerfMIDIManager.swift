import CoreAudioKit
import CoreMIDI
import Foundation
import Observation
import SwiftUI
import Synchronization

/// Dedicated real-time-safe CoreMIDI outbound dispatcher (runs on a high-priority 2ms timer,
/// never touching MainActor) sending Note On/Off and 24 PPQN MIDI Clock + Start/Stop to all
/// external BLE/USB MIDI destinations and the BraunPflaster virtual MIDI source.
nonisolated private final class KerfMIDIOutDispatcher: @unchecked Sendable {
    private let kerfDSP: KerfDSP
    private let lock = NSLock()
    private var outputPortRef: MIDIPortRef = 0
    private var virtualSourceRef: MIDIEndpointRef = 0
    private var destinations: [MIDIEndpointRef] = []
    private var channelIndex: UInt32 = 0 // 0...15
    private var sendQueue: DispatchQueue?
    private var timer: DispatchSourceTimer?
    private var drainBuffer = [UInt32](repeating: 0, count: 64)

    init(kerfDSP: KerfDSP) {
        self.kerfDSP = kerfDSP
    }

    func configure(outputPort: MIDIPortRef, virtualSource: MIDIEndpointRef) {
        lock.lock()
        self.outputPortRef = outputPort
        self.virtualSourceRef = virtualSource
        lock.unlock()
    }

    func updateDestinations(_ dests: [MIDIEndpointRef]) {
        lock.lock()
        self.destinations = dests
        lock.unlock()
    }

    func setChannel(_ channel1To16: Int) {
        lock.lock()
        self.channelIndex = UInt32(min(max(channel1To16 - 1, 0), 15))
        lock.unlock()
    }

    func start() {
        lock.lock()
        defer { lock.unlock() }
        guard timer == nil else { return }
        let q = DispatchQueue(label: "com.cwmoriarty.brownblaster.midiout", qos: .userInteractive)
        let t = DispatchSource.makeTimerSource(flags: .strict, queue: q)
        t.schedule(deadline: .now(), repeating: .milliseconds(2), leeway: .microseconds(500))
        t.setEventHandler { [weak self] in
            self?.drainAndSend()
        }
        self.sendQueue = q
        self.timer = t
        t.resume()
    }

    func sendAllNotesOffAndStop(sendStop: Bool) {
        lock.lock()
        let outPort = outputPortRef
        let vSrc = virtualSourceRef
        let dests = destinations
        let ch = channelIndex
        lock.unlock()
        guard outPort != 0 || vSrc != 0 else { return }

        // CC 123 (All Notes Off) on active channel
        let ccWord: UInt32 = (0x2 << 28) | (0xB0 << 16) | (ch << 16) | (123 << 8)
        sendSingleUMPWord(ccWord, outPort: outPort, virtualSource: vSrc, destinations: dests)
        if sendStop {
            let stopWord: UInt32 = (0x1 << 28) | (0xFC << 16)
            sendSingleUMPWord(stopWord, outPort: outPort, virtualSource: vSrc, destinations: dests)
        }
    }

    private func drainAndSend() {
        let count = kerfDSP.drainMidiOutEvents(into: &drainBuffer)
        guard count > 0 else { return }

        lock.lock()
        let outPort = outputPortRef
        let vSrc = virtualSourceRef
        let dests = destinations
        let ch = channelIndex
        lock.unlock()

        guard outPort != 0 || vSrc != 0 else { return }
        guard !dests.isEmpty || vSrc != 0 else { return }

        for i in 0..<count {
            let ev = drainBuffer[i]
            let kind = (ev >> 24) & 0x0F
            let midi = (ev >> 8) & 0x7F
            let vel = ev & 0x7F

            let umpWord: UInt32
            switch kind {
            case KerfDSP.midiOutKindNoteOn:
                umpWord = (0x2 << 28) | ((0x90 | ch) << 16) | (midi << 8) | max(1, vel)
            case KerfDSP.midiOutKindNoteOff:
                umpWord = (0x2 << 28) | ((0x80 | ch) << 16) | (midi << 8)
            case KerfDSP.midiOutKindClock:
                umpWord = (0x1 << 28) | (0xF8 << 16)
            case KerfDSP.midiOutKindStart:
                umpWord = (0x1 << 28) | (0xFA << 16)
            case KerfDSP.midiOutKindStop:
                umpWord = (0x1 << 28) | (0xFC << 16)
            default:
                continue
            }
            sendSingleUMPWord(umpWord, outPort: outPort, virtualSource: vSrc, destinations: dests)
        }
    }

    private func sendSingleUMPWord(
        _ word: UInt32,
        outPort: MIDIPortRef,
        virtualSource: MIDIEndpointRef,
        destinations: [MIDIEndpointRef]
    ) {
        var eventList = MIDIEventList()
        var packet = MIDIEventListInit(&eventList, ._1_0)
        var w = word
        packet = MIDIEventListAdd(&eventList, MemoryLayout<MIDIEventList>.size, packet, 0, 1, &w)
        if outPort != 0 {
            for dest in destinations {
                MIDISendEventList(outPort, dest, &eventList)
            }
        }
        if virtualSource != 0 {
            MIDIReceivedEventList(virtualSource, &eventList)
        }
    }
}

/// Thread-safe external 24 PPQN MIDI clock BPM estimator for the CoreMIDI receive thread.
nonisolated private final class KerfExternalClockTracker: @unchecked Sendable {
    private var lastTickTime: Double = 0
    private var smoothedBpm: Double = 120.0

    func reset() {
        lastTickTime = 0
    }

    func recordTick(now: Double) -> Float? {
        defer { lastTickTime = now }
        guard lastTickTime > 0 else { return nil }
        let dt = now - lastTickTime
        guard dt > 0.008 && dt < 0.080 else { return nil } // 31..312 BPM guard
        let instantBpm = 60.0 / (dt * 24.0)
        smoothedBpm = smoothedBpm * 0.84 + instantBpm * 0.16
        return Float(min(max(smoothedBpm, 56.0), 184.0))
    }
}

/// Handles CoreMIDI + Bluetooth MIDI (BLE MIDI) input & output on iOS:
/// - Receives notes, pitch bend, CC, Program Change, and 24 PPQN External MIDI Clock Sync
/// - Sends sequencer, arpeggiator, and keyboard notes + 24 PPQN Clock/Start/Stop to BLE/USB/Virtual destinations
@Observable
@MainActor
final class KerfMIDIManager {
    private static let ccMapDefaultsKey = "brownblaster.kerf.midiCCMap"
    private static let outNotesDefaultsKey = "brownblaster.kerf.midiOutNotes"
    private static let clockModeDefaultsKey = "brownblaster.kerf.midiClockMode"
    private static let outChannelDefaultsKey = "brownblaster.kerf.midiOutChannel"

    private(set) var connectedSources: [String] = []
    private(set) var connectedDestinations: [String] = []
    private(set) var lastEventSummary: String = "Listening for Bluetooth or USB MIDI"
    private(set) var activityPulseCount: Int = 0
    private(set) var isExternalClockLocked: Bool = false
    var learningTarget: KerfMidiTarget? = nil
    private(set) var ccAssignments: [KerfMidiTarget: Int] = [:]

    var midiOutNotesEnabled: Bool {
        didSet {
            UserDefaults.standard.set(midiOutNotesEnabled, forKey: Self.outNotesDefaultsKey)
            kerfDSP.setMidiOutNotesEnabled(midiOutNotesEnabled)
            if !midiOutNotesEnabled {
                outDispatcher.sendAllNotesOffAndStop(sendStop: false)
            }
        }
    }

    var midiClockMode: KerfMidiClockMode {
        didSet {
            UserDefaults.standard.set(midiClockMode.rawValue, forKey: Self.clockModeDefaultsKey)
            kerfDSP.setMidiClockMode(midiClockMode)
            if midiClockMode != .sync {
                isExternalClockLocked = false
            }
            if midiClockMode != .send {
                outDispatcher.sendAllNotesOffAndStop(sendStop: true)
            }
            lastEventSummary = midiClockMode.summary
        }
    }

    var midiOutChannel: Int {
        didSet {
            let clamped = min(max(midiOutChannel, 1), 16)
            if midiOutChannel != clamped {
                midiOutChannel = clamped
                return
            }
            UserDefaults.standard.set(clamped, forKey: Self.outChannelDefaultsKey)
            outDispatcher.setChannel(clamped)
        }
    }

    var isConnected: Bool { !connectedSources.isEmpty || !connectedDestinations.isEmpty }

    var onNoteActivity: (@MainActor () -> Void)?
    var onControlChange: (@MainActor (KerfMidiTarget, Float) -> Void)?
    var onProgramChange: (@MainActor (Int) -> Void)?
    var onExternalClockBPM: (@MainActor (Float) -> Void)?
    var onExternalTransport: (@MainActor (Bool) -> Void)?

    private var clientRef = MIDIClientRef()
    private var inputPortRef = MIDIPortRef()
    private var outputPortRef = MIDIPortRef()
    private var virtualSourceRef = MIDIEndpointRef()
    private var connectedEndpoints: Set<MIDIEndpointRef> = []
    private let kerfDSP: KerfDSP
    private let outDispatcher: KerfMIDIOutDispatcher
    private let clockTracker = KerfExternalClockTracker()
    private var isStarted = false

    init(kerfDSP: KerfDSP) {
        self.kerfDSP = kerfDSP
        self.outDispatcher = KerfMIDIOutDispatcher(kerfDSP: kerfDSP)
        self.ccAssignments = Self.loadCCAssignments()

        let ud = UserDefaults.standard
        let savedOut = ud.object(forKey: Self.outNotesDefaultsKey) == nil ? true : ud.bool(forKey: Self.outNotesDefaultsKey)
        let savedClockRaw = ud.object(forKey: Self.clockModeDefaultsKey) == nil ? KerfMidiClockMode.send.rawValue : ud.integer(forKey: Self.clockModeDefaultsKey)
        let savedChannel = ud.object(forKey: Self.outChannelDefaultsKey) == nil ? 1 : min(max(ud.integer(forKey: Self.outChannelDefaultsKey), 1), 16)

        self.midiOutNotesEnabled = savedOut
        self.midiClockMode = KerfMidiClockMode(rawValue: savedClockRaw) ?? .send
        self.midiOutChannel = savedChannel

        kerfDSP.setMidiOutNotesEnabled(savedOut)
        kerfDSP.setMidiClockMode(self.midiClockMode)
        outDispatcher.setChannel(savedChannel)
    }

    func startIfNeeded() {
        guard !isStarted else {
            refreshSources()
            return
        }
        isStarted = true

        let status = MIDIClientCreateWithBlock("BrownBlasterKerfMIDI" as CFString, &clientRef) { [weak self] _ in
            Task { @MainActor [weak self] in
                self?.refreshSources()
            }
        }
        guard status == noErr else {
            lastEventSummary = "MIDI unavailable (\(status))"
            return
        }

        // Create MIDI Out port + BraunPflaster Virtual Source for DAWs / hardware synths
        MIDIOutputPortCreate(clientRef, "KerfOutput" as CFString, &outputPortRef)
        MIDISourceCreateWithProtocol(clientRef, "BraunPflaster" as CFString, ._1_0, &virtualSourceRef)
        outDispatcher.configure(outputPort: outputPortRef, virtualSource: virtualSourceRef)
        outDispatcher.setChannel(midiOutChannel)
        outDispatcher.start()

        let dsp = kerfDSP
        let tracker = clockTracker
        let portStatus = MIDIInputPortCreateWithProtocol(
            clientRef,
            "KerfInput" as CFString,
            ._1_0,
            &inputPortRef
        ) { [weak self] eventList, _ in
            // Real-time CoreMIDI callback thread — parse MIDI 1.0 UMP packets cleanly
            var packetPtr = UnsafeRawPointer(eventList)
                .advanced(by: MemoryLayout<MIDIEventList>.offset(of: \.packet)!)
                .assumingMemoryBound(to: MIDIEventPacket.self)
            let numPackets = Int(eventList.pointee.numPackets)

            for _ in 0..<numPackets {
                let wordCount = Int(packetPtr.pointee.wordCount)
                let wordsPtr = UnsafeRawPointer(packetPtr)
                    .advanced(by: MemoryLayout<MIDIEventPacket>.offset(of: \.words)!)
                    .assumingMemoryBound(to: UInt32.self)

                for i in 0..<wordCount {
                    let word = wordsPtr[i]
                    let msgType = (word >> 28) & 0x0F

                    // Message Type 0x1: MIDI 1.0 System Real-Time & Common (Clock 0xF8, Start 0xFA, Continue 0xFB, Stop 0xFC)
                    if msgType == 0x1 {
                        let sysStatus = Int((word >> 16) & 0xFF)
                        switch sysStatus {
                        case 0xF8: // MIDI Clock Tick (24 PPQN)
                            let measured = tracker.recordTick(now: CFAbsoluteTimeGetCurrent())
                            dsp.enqueueExternalClock(command: KerfDSP.extClockCmdTick, measuredBPM: measured)
                            if let bpm = measured {
                                Task { @MainActor [weak self] in
                                    self?.handleExternalClockBPM(bpm)
                                }
                            }
                        case 0xFA: // MIDI Start
                            tracker.reset()
                            dsp.enqueueExternalClock(command: KerfDSP.extClockCmdStart)
                            Task { @MainActor [weak self] in
                                self?.handleExternalTransport(running: true, label: "External MIDI Start")
                            }
                        case 0xFB: // MIDI Continue
                            dsp.enqueueExternalClock(command: KerfDSP.extClockCmdContinue)
                            Task { @MainActor [weak self] in
                                self?.handleExternalTransport(running: true, label: "External MIDI Continue")
                            }
                        case 0xFC: // MIDI Stop
                            dsp.enqueueExternalClock(command: KerfDSP.extClockCmdStop)
                            Task { @MainActor [weak self] in
                                self?.handleExternalTransport(running: false, label: "External MIDI Stop")
                            }
                        default:
                            break
                        }
                        continue
                    }

                    guard msgType == 0x2 else { continue } // MIDI 1.0 Channel Voice

                    let statusByte = Int((word >> 16) & 0xF0)
                    let data1 = Int((word >> 8) & 0x7F)
                    let data2 = Int(word & 0x7F)

                    switch statusByte {
                    case 0x90: // Note On (vel 0 = Note Off)
                        if data2 > 0 {
                            dsp.enqueueMidiNoteOn(midi: data1, velocity: Float(data2) / 127.0, sustain: true, fromExternalMidi: true)
                            Task { @MainActor [weak self] in
                                self?.recordNoteOn(midi: data1, velocity: data2)
                            }
                        } else {
                            dsp.enqueueMidiNoteOff(midi: data1, fromExternalMidi: true)
                        }

                    case 0x80: // Note Off
                        dsp.enqueueMidiNoteOff(midi: data1, fromExternalMidi: true)

                    case 0xE0: // Pitch Bend (14-bit: LSB=data1, MSB=data2)
                        let raw14 = (data2 << 7) | data1
                        let norm = (Float(raw14) - 8192.0) / 8192.0
                        dsp.setPitchBend(semitones: norm * 2.0)

                    case 0xB0: // Control Change
                        let norm = Float(data2) / 127.0
                        Task { @MainActor [weak self] in
                            self?.handleControlChange(cc: data1, value: norm, rawValue: data2)
                        }

                    case 0xC0: // Program Change
                        Task { @MainActor [weak self] in
                            self?.handleProgramChange(program: data1)
                        }

                    default:
                        break
                    }
                }
                packetPtr = UnsafePointer(MIDIEventPacketNext(packetPtr))
            }
        }

        if portStatus != noErr {
            lastEventSummary = "MIDI port error (\(portStatus))"
            return
        }

        refreshSources()
    }

    func sendAllNotesOffAndStop(sendStop: Bool = true) {
        kerfDSP.requestMidiOutFlush()
        outDispatcher.sendAllNotesOffAndStop(sendStop: sendStop && midiClockMode == .send)
    }

    func refreshSources() {
        guard isStarted, inputPortRef != 0 else { return }

        // 1) Refresh MIDI Input Sources (excluding our own BraunPflaster virtual source)
        let srcCount = MIDIGetNumberOfSources()
        var srcNames: [String] = []
        var activeEndpoints: Set<MIDIEndpointRef> = []

        for idx in 0..<srcCount {
            let src = MIDIGetSource(idx)
            guard src != 0, src != virtualSourceRef else { continue }
            let name = Self.endpointName(src)
            if name == "BraunPflaster" { continue }
            activeEndpoints.insert(src)
            if !connectedEndpoints.contains(src) {
                MIDIPortConnectSource(inputPortRef, src, nil)
                connectedEndpoints.insert(src)
            }
            srcNames.append(name)
        }

        for stale in connectedEndpoints.subtracting(activeEndpoints) {
            MIDIPortDisconnectSource(inputPortRef, stale)
            connectedEndpoints.remove(stale)
        }
        connectedSources = srcNames

        // 2) Refresh MIDI Output Destinations (external BLE/USB synths + DAWs)
        let destCount = MIDIGetNumberOfDestinations()
        var destRefs: [MIDIEndpointRef] = []
        var destNames: [String] = []
        for idx in 0..<destCount {
            let dest = MIDIGetDestination(idx)
            guard dest != 0, dest != virtualSourceRef else { continue }
            let name = Self.endpointName(dest)
            if name == "BraunPflaster" { continue }
            destRefs.append(dest)
            destNames.append(name)
        }
        outDispatcher.updateDestinations(destRefs)
        connectedDestinations = destNames

        let allNames = Array(NSOrderedSet(array: srcNames + destNames)) as? [String] ?? (srcNames + destNames)
        if allNames.isEmpty {
            lastEventSummary = "Virtual Out ready · Listening for BLE/USB MIDI"
        } else if lastEventSummary.hasPrefix("No Bluetooth") || lastEventSummary.hasPrefix("Listening") || lastEventSummary.hasPrefix("Virtual Out") {
            lastEventSummary = "Connected to \(allNames.joined(separator: ", "))"
        }
    }

    func updateExternalClockLockState() {
        let locked = kerfDSP.isExternalClockLocked && midiClockMode == .sync
        if isExternalClockLocked != locked {
            isExternalClockLocked = locked
        }
    }

    func ccNumber(for target: KerfMidiTarget) -> Int {
        ccAssignments[target] ?? target.defaultCC
    }

    func beginLearn(target: KerfMidiTarget) {
        learningTarget = (learningTarget == target) ? nil : target
    }

    func resetCCDefaults() {
        learningTarget = nil
        var fresh: [KerfMidiTarget: Int] = [:]
        for t in KerfMidiTarget.allCases {
            fresh[t] = t.defaultCC
        }
        ccAssignments = fresh
        saveCCAssignments()
        lastEventSummary = "MIDI CC map reset to defaults"
    }

    private func recordNoteOn(midi: Int, velocity: Int) {
        activityPulseCount &+= 1
        lastEventSummary = "Note \(Self.midiNoteName(midi)) · vel \(velocity)"
        onNoteActivity?()
    }

    private func handleExternalClockBPM(_ bpm: Float) {
        guard midiClockMode == .sync else { return }
        isExternalClockLocked = true
        onExternalClockBPM?(bpm)
    }

    private func handleExternalTransport(running: Bool, label: String) {
        guard midiClockMode == .sync else { return }
        activityPulseCount &+= 1
        lastEventSummary = label
        onExternalTransport?(running)
    }

    private func handleControlChange(cc: Int, value: Float, rawValue: Int) {
        activityPulseCount &+= 1

        if let target = learningTarget {
            ccAssignments[target] = cc
            saveCCAssignments()
            learningTarget = nil
            lastEventSummary = "Mapped CC \(cc) -> \(target.displayName)"
            onControlChange?(target, value)
            return
        }

        // Match any target assigned to this CC (also support CC 73 as alias for Drift when unmapped)
        var matchedAny = false
        for target in KerfMidiTarget.allCases where ccNumber(for: target) == cc {
            matchedAny = true
            onControlChange?(target, value)
            lastEventSummary = "CC \(cc) (\(rawValue)) -> \(target.displayName)"
        }
        if !matchedAny && cc == 73 {
            onControlChange?(.drift, value)
            lastEventSummary = "CC 73 (\(rawValue)) -> Drift"
        } else if !matchedAny {
            lastEventSummary = "CC \(cc) · \(rawValue) (tap Learn to map)"
        }
    }

    private func handleProgramChange(program: Int) {
        activityPulseCount &+= 1
        lastEventSummary = "Program \(program + 1)"
        onProgramChange?(program)
    }

    private static func endpointName(_ endpoint: MIDIEndpointRef) -> String {
        var nameRef: Unmanaged<CFString>?
        if MIDIObjectGetStringProperty(endpoint, kMIDIPropertyDisplayName, &nameRef) == noErr,
           let cfName = nameRef?.takeRetainedValue() {
            return cfName as String
        }
        if MIDIObjectGetStringProperty(endpoint, kMIDIPropertyName, &nameRef) == noErr,
           let cfName = nameRef?.takeRetainedValue() {
            return cfName as String
        }
        return "Bluetooth MIDI Device"
    }

    private static func midiNoteName(_ midi: Int) -> String {
        let names = ["C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"]
        let clamped = min(max(midi, 0), 127)
        return "\(names[clamped % 12])\((clamped / 12) - 1)"
    }

    private static func loadCCAssignments() -> [KerfMidiTarget: Int] {
        var result: [KerfMidiTarget: Int] = [:]
        for t in KerfMidiTarget.allCases {
            result[t] = t.defaultCC
        }
        if let dict = UserDefaults.standard.dictionary(forKey: ccMapDefaultsKey) as? [String: Int] {
            for (k, v) in dict {
                if let target = KerfMidiTarget(rawValue: k), (0...127).contains(v) {
                    result[target] = v
                }
            }
        }
        return result
    }

    private func saveCCAssignments() {
        var dict: [String: Int] = [:]
        for (k, v) in ccAssignments {
            dict[k.rawValue] = v
        }
        UserDefaults.standard.set(dict, forKey: Self.ccMapDefaultsKey)
    }
}

/// Embeds Apple's native Bluetooth LE MIDI central pairing controller inside SwiftUI.
struct BluetoothMIDICentralRepresentable: UIViewControllerRepresentable {
    let onDevicesChanged: () -> Void

    func makeUIViewController(context: Context) -> CABTMIDICentralViewController {
        CABTMIDICentralViewController()
    }

    func updateUIViewController(_ uiViewController: CABTMIDICentralViewController, context: Context) {}

    static func dismantleUIViewController(_ uiViewController: CABTMIDICentralViewController, coordinator: ()) {}
}
