import SwiftUI
import UserNotifications

/// Screens that are pushed on top of the current root. The numbers match docs/SPEC.md (S01–S30).
enum Route: Hashable {
    case signup, reset, verify
    case onbReview, onbRoles, onbLocations, onbLevel, onbNotify          // S09–S13 (S08 is a root)
    case company(Int64), job(Int64), application(Int64)                  // S18, S20, S24
    case inbox, settings, legal(String)                                  // S27, S29
}

/// What fills the window: the splash, the welcome carousel, the public screens, an onboarding step, or the tabs.
enum Root: Hashable { case splash, welcome, access, login, removed, verify, onbResume, onbReview, onbRoles, onbLocations, onbLevel, onbNotify, main }

/// App-wide objects: the API client, the signed-in session, preferences and small on-device flags (never secrets).
@MainActor
final class AppState: ObservableObject {
    let api = Api()
    let session: Session
    let prefs: PrefsRepo
    @Published var root: Root = .splash
    @Published var path: [Route] = []
    @Published var themeMode: String { didSet { UserDefaults.standard.set(themeMode, forKey: "cg.theme") } }
    var draft: Profile?
    var pushToken: String?

    private let d = UserDefaults.standard
    var welcomed: Bool { get { d.bool(forKey: "cg.welcomed") } set { d.set(newValue, forKey: "cg.welcomed") } }
    var onboardingSkipped: Bool { get { d.bool(forKey: "cg.onboardingSkipped") } set { d.set(newValue, forKey: "cg.onboardingSkipped") } }
    var hintSeen: Bool { get { d.bool(forKey: "cg.hintSeen") } set { d.set(newValue, forKey: "cg.hintSeen") } }
    var region: String { get { d.string(forKey: "cg.region") ?? "in" } set { d.set(newValue, forKey: "cg.region") } }
    var recent: [String] { get { d.stringArray(forKey: "cg.recent") ?? [] } set { d.set(Array(newValue.prefix(8)), forKey: "cg.recent") } }

    init() {
        let api = self.api
        session = Session(api: api)
        prefs = PrefsRepo(api: api)
        themeMode = UserDefaults.standard.string(forKey: "cg.theme") ?? "light"
    }

    var colorScheme: ColorScheme? { themeMode == "dark" ? .dark : themeMode == "system" ? nil : .light }

    func go(_ r: Root) { path = []; root = r }
    func push(_ r: Route) { path.append(r) }
    func pop() { if !path.isEmpty { path.removeLast() } }

    /// The first onboarding screen still to do, or nil when onboarding is done or skipped (same rule as the web app).
    func nextOnboarding(_ me: Me?) -> Root? {
        guard let o = me?.onboarding else { return nil }
        if !o.hasResume && !onboardingSkipped { return .onbResume }
        if o.hasResume && !o.profileConfirmed { return .onbReview }
        if !o.hasPreferences { return .onbRoles }
        return nil
    }

    /// Where to go once someone is signed in: the code screen, the removed notice, email verification, onboarding, or the globe.
    func routeAfterSignIn() async {
        var state = await session.loadMe()
        if state == .needsCode, let t = session.ticket {
            session.ticket = nil
            _ = try? await api.raw("POST", "/v1/access/redeem", body: ["ticket": t])
            state = await session.loadMe()
        }
        switch state {
        case .needsCode: go(.access)
        case .removed: go(.removed)
        case .unverified: go(.verify)
        case .member: go(nextOnboarding(session.me) ?? .main)
        default: go(.login)
        }
    }

    func openLink(_ link: String) {
        let parts = link.trimmingCharacters(in: CharacterSet(charactersIn: "/")).split(separator: "/").map(String.init)
        guard parts.count > 1, let id = Int64(parts[1]) else { return }
        switch parts[0] { case "jobs": push(.job(id)); case "companies": push(.company(id)); case "tracker": push(.application(id)); default: break }
    }
}

/// Preferences are saved with one PUT; the onboarding and settings screens edit parts of the same object.
@MainActor
final class PrefsRepo {
    private let api: Api
    private var cached: Preferences?
    init(api: Api) { self.api = api }

    func load(force: Bool = false) async throws -> Preferences {
        if force || cached == nil { cached = try await api.get("/v1/preferences") }
        return cached!
    }
    @discardableResult
    func save(_ change: (inout Preferences) -> Void) async throws -> Preferences {
        var p = try await load(); change(&p)
        let body: [String: Any?] = ["categories": p.categories, "cities": p.cities, "anywhere": p.anywhere, "remote_ok": p.remoteOk, "seniority": p.seniority,
                                    "min_salary": p.minSalary, "push_time": p.pushTime, "push_enabled": p.pushEnabled, "theme": p.theme]
        cached = try await api.put("/v1/preferences", body.mapValues { $0 ?? NSNull() })
        return cached!
    }
}
