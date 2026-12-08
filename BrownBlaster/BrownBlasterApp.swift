import SwiftUI
import UIKit

enum AppThemeMode: String, CaseIterable, Identifiable {
    case system
    case light
    case dark

    var id: String { rawValue }

    var label: String {
        switch self {
        case .system: return "AUTO"
        case .light: return "LIGHT"
        case .dark: return "DARK"
        }
    }

    var symbolName: String {
        switch self {
        case .system: return "circle.lefthalf.filled"
        case .light: return "sun.max.fill"
        case .dark: return "moon.fill"
        }
    }

    var preferredColorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }

    var next: AppThemeMode {
        switch self {
        case .system: return .dark
        case .dark: return .light
        case .light: return .system
        }
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        application.isIdleTimerDisabled = false
        return true
    }

    func application(
        _ application: UIApplication,
        supportedInterfaceOrientationsFor window: UIWindow?
    ) -> UIInterfaceOrientationMask {
        if UIDevice.current.userInterfaceIdiom == .pad {
            return .all
        }
        return [.landscapeLeft, .landscapeRight]
    }
}

@main
struct BrownBlasterApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @State private var engine = BrownNoiseEngine()
    @State private var router = AudioOutputRouter()
    @AppStorage("brownblaster.theme") private var themeModeRaw: String = AppThemeMode.system.rawValue

    private var themeModeBinding: Binding<AppThemeMode> {
        Binding(
            get: { AppThemeMode(rawValue: themeModeRaw) ?? .system },
            set: { themeModeRaw = $0.rawValue }
        )
    }

    var body: some Scene {
        WindowGroup {
            ContentView(
                engine: engine,
                router: router,
                themeMode: themeModeBinding
            )
            .onAppear {
                bindCastBridge()
            }
            .statusBarHidden(UIDevice.current.userInterfaceIdiom == .phone)
            .preferredColorScheme(themeModeBinding.wrappedValue.preferredColorScheme)
        }
    }

    private func bindCastBridge() {
        engine.onStateChanged = { [router] isPlaying, volume, bandGains, remainingSeconds in
            router.castProvider.sendCastState(
                isPlaying: isPlaying,
                volume: volume,
                bandGains: bandGains,
                remainingSeconds: remainingSeconds
            )
        }
        router.castProvider.onConnectionChanged = { [engine, router] connected in
            engine.isCastingExternally = connected
            router.refreshRoute()
        }
    }
}
