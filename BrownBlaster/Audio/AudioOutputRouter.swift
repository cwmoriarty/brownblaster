import AVFAudio
import AVKit
import Foundation
import Observation
import SwiftUI
import UIKit

enum OutputRouteKind: String, CaseIterable, Identifiable {
    case phone
    case bluetooth
    case airPlay
    case cast

    var id: String { rawValue }

    var title: String {
        switch self {
        case .phone:
            return UIDevice.current.userInterfaceIdiom == .pad ? "iPad" : "Phone"
        case .bluetooth: return "Bluetooth"
        case .airPlay: return "AirPlay"
        case .cast: return "Cast"
        }
    }

    var symbolName: String {
        switch self {
        case .phone:
            return UIDevice.current.userInterfaceIdiom == .pad ? "ipad" : "iphone"
        case .bluetooth: return "headphones"
        case .airPlay: return "airplayaudio"
        case .cast: return "tv.badge.wifi"
        }
    }
}

struct CastDevice: Identifiable, Equatable, Sendable {
    let id: String
    let name: String
    let modelName: String
}

@MainActor
protocol CastDeviceProviding: AnyObject {
    var isAvailable: Bool { get }
    var isConnected: Bool { get }
    var connectedDeviceName: String? { get }
    var discoveredDevices: [CastDevice] { get }
    var statusMessage: String { get }
    var onConnectionChanged: (@MainActor (Bool) -> Void)? { get set }
    func startDiscovery()
    func connect(to device: CastDevice)
    func disconnect()
    func sendCastState(isPlaying: Bool, volume: Float, bandGains: [Float], remainingSeconds: Int)
}

@Observable
@MainActor
final class StubCastProvider: CastDeviceProviding {
    let isAvailable: Bool = false
    let isConnected: Bool = false
    let connectedDeviceName: String? = nil
    let discoveredDevices: [CastDevice] = []
    let statusMessage: String = "Google Cast unavailable"
    var onConnectionChanged: (@MainActor (Bool) -> Void)?

    func startDiscovery() {}
    func connect(to device: CastDevice) {}
    func disconnect() {}
    func sendCastState(isPlaying: Bool, volume: Float, bandGains: [Float], remainingSeconds: Int) {}
}

private final class RouteObserverBag {
    var tokens: [NSObjectProtocol] = []

    deinit {
        for token in tokens {
            NotificationCenter.default.removeObserver(token)
        }
    }
}

@Observable
@MainActor
final class AudioOutputRouter {
    private(set) var activeRoute: OutputRouteKind = .phone
    private(set) var activeDeviceName: String = UIDevice.current.userInterfaceIdiom == .pad ? "iPad" : "iPhone"
    let castProvider: any CastDeviceProviding

    var availableRoutes: [OutputRouteKind] {
        castProvider.isAvailable ? OutputRouteKind.allCases : [.phone, .bluetooth, .airPlay]
    }

    private let observerBag = RouteObserverBag()

    init(castProvider: (any CastDeviceProviding)? = nil) {
        self.castProvider = castProvider ?? GoogleCastProvider()
        refreshRoute()
        registerNotifications()
    }

    func refreshRoute() {
        if castProvider.isConnected {
            activeRoute = .cast
            activeDeviceName = castProvider.connectedDeviceName ?? "Google Cast"
            return
        }

        let outputs = AVAudioSession.sharedInstance().currentRoute.outputs
        guard let primary = outputs.first else {
            activeRoute = .phone
            activeDeviceName = UIDevice.current.userInterfaceIdiom == .pad ? "iPad" : "iPhone"
            return
        }

        if let airPlayPort = outputs.first(where: { $0.portType == .airPlay }) {
            activeRoute = .airPlay
            activeDeviceName = airPlayPort.portName
        } else if let btPort = outputs.first(where: {
            $0.portType == .bluetoothA2DP || $0.portType == .bluetoothHFP || $0.portType == .bluetoothLE
        }) {
            activeRoute = .bluetooth
            activeDeviceName = btPort.portName
        } else if let phonePort = outputs.first(where: {
            $0.portType == .builtInSpeaker || $0.portType == .builtInReceiver
        }) {
            activeRoute = .phone
            activeDeviceName = phonePort.portName
        } else {
            activeRoute = .phone
            activeDeviceName = primary.portName
        }
    }

    private func registerNotifications() {
        observerBag.tokens.append(
            NotificationCenter.default.addObserver(
                forName: AVAudioSession.routeChangeNotification,
                object: AVAudioSession.sharedInstance(),
                queue: .main
            ) { [weak self] _ in
                Task { @MainActor [weak self] in
                    self?.refreshRoute()
                }
            }
        )
    }
}

struct SystemRoutePickerButton: UIViewRepresentable {
    var tintColor: UIColor = UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 0xEC / 255.0, green: 0xE9 / 255.0, blue: 0xE2 / 255.0, alpha: 1.0)
            : UIColor(red: 0x2A / 255.0, green: 0x2A / 255.0, blue: 0x2A / 255.0, alpha: 1.0)
    }
    var activeTintColor: UIColor = UIColor(red: 0xE8 / 255.0, green: 0x54 / 255.0, blue: 0x1E / 255.0, alpha: 1.0)

    func makeUIView(context: Context) -> AVRoutePickerView {
        let picker = AVRoutePickerView()
        picker.prioritizesVideoDevices = false
        picker.tintColor = tintColor
        picker.activeTintColor = activeTintColor
        picker.backgroundColor = .clear
        picker.isUserInteractionEnabled = false
        return picker
    }

    func updateUIView(_ uiView: AVRoutePickerView, context: Context) {
        uiView.prioritizesVideoDevices = false
        uiView.tintColor = tintColor
        uiView.activeTintColor = activeTintColor
    }
}

struct SystemRoutePickerOverlay: UIViewRepresentable {
    func makeUIView(context: Context) -> AVRoutePickerView {
        let picker = AVRoutePickerView()
        picker.prioritizesVideoDevices = false
        picker.tintColor = .clear
        picker.activeTintColor = .clear
        picker.backgroundColor = .clear
        return picker
    }

    func updateUIView(_ uiView: AVRoutePickerView, context: Context) {
        uiView.prioritizesVideoDevices = false
    }
}
