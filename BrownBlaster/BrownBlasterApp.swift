import SwiftUI
import UIKit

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
        [.landscapeLeft, .landscapeRight]
    }
}

@main
struct BrownBlasterApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @State private var engine = BrownNoiseEngine()
    @State private var router = AudioOutputRouter()

    var body: some Scene {
        WindowGroup {
            ContentView(engine: engine, router: router)
                .statusBarHidden(true)
                .preferredColorScheme(.light)
        }
    }
}
