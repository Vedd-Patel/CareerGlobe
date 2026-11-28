import SwiftUI
import UserNotifications

final class AppDelegate: NSObject, UIApplicationDelegate {
    weak var state: AppState?
    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        let token = deviceToken.map { String(format: "%02x", $0) }.joined()
        Task { @MainActor in
            state?.pushToken = token
            _ = try? await state?.api.raw("POST", "/v1/push-tokens", body: ["platform": "ios", "token": token])
        }
    }
}

@main
struct CareerGlobeApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var delegate
    @StateObject private var state = AppState()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(state)
                .environmentObject(state.session)
                .preferredColorScheme(state.colorScheme)
                .tint(Cg.accent)
                .onAppear { delegate.state = state }
        }
    }
}
