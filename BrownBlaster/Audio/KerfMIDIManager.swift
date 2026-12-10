import CoreAudioKit
import CoreMIDI
import Foundation
import Observation
import SwiftUI

/// Handles CoreMIDI + Bluetooth MIDI (BLE MIDI) input on iOS, routing real-time notes and
/// pitch bend directly to `KerfDSP` and mapping CC / Program Change to every Kerf parameter + FX.
@Observable
@MainActor
final class KerfMIDIManager {
    private static let ccMapDefaultsKey = "brownblaster.kerf.midiCCMap"

    private(set) var connectedSources: [String] = []
    private(set) var lastEventSummary: String = "Listening for Bluetooth or USB MIDI"
    private(set) var activityPulseCount: Int = 0
    var learningTarget: KerfMidiTarget? = nil
    private(set) var ccAssignments: [KerfMidiTarget: Int] = [:]

    var isConnected: Bool { !connectedSources.isEmpty }

    var onNoteActivity: (@MainActor () -> Void)?
    var onControlChange: (@MainActor (KerfMidiTarget, Float) -> Void)?
    var onProgramChange: (@MainActor (Int) -> Void)?

    private var clientRef = MIDIClientRef()
    private var inputPortRef = MIDIPortRef()
    private var connectedEndpoints: Set<MIDIEndpointRef> = []
    private let kerfDSP: KerfDSP
    private var isStarted = false

    init(kerfDSP: KerfDSP) {
        self.kerfDSP = kerfDSP
        self.ccAssignments = Self.loadCCAssignments()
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

        let dsp = kerfDSP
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
                    guard msgType == 0x2 else { continue } // MIDI 1.0 Channel Voice

                    let statusByte = Int((word >> 16) & 0xF0)
                    let data1 = Int((word >> 8) & 0x7F)
                    let data2 = Int(word & 0x7F)

                    switch statusByte {
                    case 0x90: // Note On (vel 0 = Note Off)
                        if data2 > 0 {
                            dsp.enqueueMidiNoteOn(midi: data1, velocity: Float(data2) / 127.0, sustain: true)
                            Task { @MainActor [weak self] in
                                self?.recordNoteOn(midi: data1, velocity: data2)
                            }
                        } else {
                            dsp.enqueueMidiNoteOff(midi: data1)
                        }

                    case 0x80: // Note Off
                        dsp.enqueueMidiNoteOff(midi: data1)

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

    func refreshSources() {
        guard isStarted, inputPortRef != 0 else { return }

        let count = MIDIGetNumberOfSources()
        var names: [String] = []
        var activeEndpoints: Set<MIDIEndpointRef> = []

        for idx in 0..<count {
            let src = MIDIGetSource(idx)
            guard src != 0 else { continue }
            activeEndpoints.insert(src)
            if !connectedEndpoints.contains(src) {
                MIDIPortConnectSource(inputPortRef, src, nil)
                connectedEndpoints.insert(src)
            }
            names.append(Self.endpointName(src))
        }

        for stale in connectedEndpoints.subtracting(activeEndpoints) {
            MIDIPortDisconnectSource(inputPortRef, stale)
            connectedEndpoints.remove(stale)
        }

        connectedSources = names
        if names.isEmpty {
            lastEventSummary = "No Bluetooth MIDI devices connected"
        } else if lastEventSummary.hasPrefix("No Bluetooth") || lastEventSummary.hasPrefix("Listening") {
            lastEventSummary = "Connected to \(names.joined(separator: ", "))"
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
