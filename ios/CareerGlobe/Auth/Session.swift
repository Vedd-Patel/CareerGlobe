import Foundation
import SwiftUI
import AuthenticationServices

struct SessionUser: Codable, Equatable { var uid: String, email: String?, name: String?, emailVerified: Bool }
enum AccountState { case unknown, signedOut, needsCode, removed, unverified, member, error }

/// Sign-in and "who am I to the API". Firebase Auth over its REST API when FirebaseAPIKey is set;
/// otherwise (local development only) a fake account the API accepts with DEV_AUTH=1.
/// The REST calls keep the app free of the Firebase SDK until the Firebase project exists; the rest of
/// the app only sees this class, so the SDK can replace the REST calls without touching any screen.
@MainActor
final class Session: ObservableObject {
    @Published var user: SessionUser?
    @Published var accountState: AccountState = .unknown
    @Published var me: Me?
    @Published var accountError = ""
    var ticket: String?

    private let api: Api
    private let idp = "https://identitytoolkit.googleapis.com/v1"
    private var idToken: String?
    private var idTokenExpiry = Date.distantPast
    private var firebase: Bool { !Config.firebaseKey.isEmpty }
    var available: Bool { firebase || Config.devAuth }

    init(api: Api) {
        self.api = api
        let d = UserDefaults.standard
        if let id = d.string(forKey: "cg.device") { api.deviceId = id } else { let id = UUID().uuidString; d.set(id, forKey: "cg.device"); api.deviceId = id }
        api.tokenSource = { [weak self] in await self?.token() }
        if firebase {
            if Keychain.get("refresh") != nil, let u = d.data(forKey: "cg.user"), let su = try? JSONDecoder().decode(SessionUser.self, from: u) { user = su }
        } else if Config.devAuth, let u = d.data(forKey: "cg.devUser") { user = try? JSONDecoder().decode(SessionUser.self, from: u) }
    }

    private func token() async -> String? {
        if firebase {
            if let t = idToken, idTokenExpiry > Date().addingTimeInterval(60) { return t }
            return try? await refresh()
        }
        guard Config.devAuth, let u = user else { return nil }
        return "dev:\(u.uid):\(u.email ?? "")"
    }

    // MARK: sign-in
    func signInEmail(_ email: String, _ password: String) async throws {
        if !firebase { return devSignIn(email) }
        try await accept(try await idpCall("accounts:signInWithPassword", ["email": email, "password": password, "returnSecureToken": true]))
    }

    func signUpEmail(_ email: String, _ password: String) async throws {
        if !firebase { return devSignIn(email) }
        try await accept(try await idpCall("accounts:signUp", ["email": email, "password": password, "returnSecureToken": true]))
        try await resendVerification()
    }

    /// Sign in with Apple: the identity token from the system sheet is exchanged for a Firebase session.
    func signInApple(identityToken: String, nonce: String) async throws {
        if !firebase { return devSignIn("dev.apple@example.com") }
        try await accept(try await idpCall("accounts:signInWithIdp", [
            "postBody": "id_token=\(identityToken)&providerId=apple.com&nonce=\(nonce)", "requestUri": "http://localhost", "returnSecureToken": true, "returnIdpCredential": true
        ]))
    }

    /// Sign in with Google: an ID token from the Google sign-in sheet is exchanged the same way.
    func signInGoogle(idToken: String) async throws {
        if !firebase { return devSignIn("dev.google@example.com") }
        try await accept(try await idpCall("accounts:signInWithIdp", [
            "postBody": "id_token=\(idToken)&providerId=google.com", "requestUri": "http://localhost", "returnSecureToken": true, "returnIdpCredential": true
        ]))
    }

    func devGoogle() { devSignIn("dev.google@example.com") }
    func devApple() { devSignIn("dev.apple@example.com") }

    private func devSignIn(_ email: String) {
        let uid = String(email.split(separator: "@").first ?? "me").filter { $0.isLetter || $0.isNumber }.lowercased()
        let u = SessionUser(uid: uid.isEmpty ? "me" : uid, email: email, name: uid, emailVerified: true)
        UserDefaults.standard.set(try? JSONEncoder().encode(u), forKey: "cg.devUser")
        user = u
    }

    func resendVerification() async throws {
        guard firebase, let t = await token() else { return }
        _ = try await idpCall("accounts:sendOobCode", ["requestType": "VERIFY_EMAIL", "idToken": t])
    }

    func reloadUser() async throws {
        guard firebase else { return }
        idToken = nil
        let t = try await refresh()
        let r = try await idpCall("accounts:lookup", ["idToken": t])
        if let u = (r["users"] as? [[String: Any]])?.first {
            user = SessionUser(uid: u["localId"] as? String ?? "", email: u["email"] as? String, name: u["displayName"] as? String, emailVerified: u["emailVerified"] as? Bool ?? false)
            persist()
        }
    }

    func resetPassword(_ email: String) async throws { if firebase { _ = try await idpCall("accounts:sendOobCode", ["requestType": "PASSWORD_RESET", "email": email]) } }

    func signOut() {
        idToken = nil; Keychain.set(nil, for: "refresh")
        UserDefaults.standard.removeObject(forKey: "cg.devUser"); UserDefaults.standard.removeObject(forKey: "cg.user")
        user = nil; me = nil; accountState = .signedOut
    }

    // MARK: account state
    @discardableResult
    func loadMe() async -> AccountState {
        do { me = try await api.get("/v1/me"); accountState = .member }
        catch let e as ApiError {
            me = nil; accountError = e.message
            switch e.code {
            case "access_code_required": accountState = .needsCode
            case "access_removed": accountState = .removed
            case "email_not_verified": accountState = .unverified
            case "unauthorized": accountState = .signedOut
            default: accountState = .error
            }
        } catch { accountState = .error; accountError = "Something went wrong." }
        return accountState
    }

    /// Words for a sign-in failure.
    func message(_ e: Error) -> String {
        if let a = e as? ApiError { return a.message }
        if (e as? ASAuthorizationError)?.code == .canceled { return "" }
        return (e as? LocalizedError)?.errorDescription ?? "Something went wrong."
    }

    // MARK: Firebase REST
    private func idpCall(_ endpoint: String, _ body: [String: Any]) async throws -> [String: Any] {
        var req = URLRequest(url: URL(string: "\(idp)/\(endpoint)?key=\(Config.firebaseKey)")!)
        req.httpMethod = "POST"; req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.httpBody = try JSONSerialization.data(withJSONObject: body)
        let data: Data, res: URLResponse
        do { (data, res) = try await URLSession.shared.data(for: req) } catch { throw ApiError(status: 0, code: "offline", message: "You're offline or the server can't be reached.") }
        let o = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any] ?? [:]
        if let code = (res as? HTTPURLResponse)?.statusCode, !(200..<300).contains(code) {
            let m = ((o["error"] as? [String: Any])?["message"] as? String) ?? ""
            throw ApiError(status: code, code: m, message: Self.explain(m))
        }
        return o
    }

    private static func explain(_ m: String) -> String {
        if m.hasPrefix("EMAIL_EXISTS") { return "An account with this email already exists. Log in instead." }
        if m.hasPrefix("WEAK_PASSWORD") { return "Choose a password of at least 8 characters." }
        if m.hasPrefix("INVALID_EMAIL") { return "That email address doesn't look right." }
        if m.hasPrefix("TOO_MANY_ATTEMPTS") { return "Too many attempts. Try again in a few minutes." }
        if m.hasPrefix("INVALID_PASSWORD") || m.hasPrefix("EMAIL_NOT_FOUND") || m.hasPrefix("INVALID_LOGIN_CREDENTIALS") { return "Email or password is wrong." }
        return "Something went wrong."
    }

    private func accept(_ r: [String: Any]) async throws {
        idToken = r["idToken"] as? String
        idTokenExpiry = Date().addingTimeInterval(Double(r["expiresIn"] as? String ?? "3600") ?? 3600)
        Keychain.set(r["refreshToken"] as? String, for: "refresh")
        user = SessionUser(uid: r["localId"] as? String ?? "", email: r["email"] as? String, name: r["displayName"] as? String, emailVerified: false)
        try? await reloadUser()
        persist()
    }

    private func persist() { UserDefaults.standard.set(try? JSONEncoder().encode(user), forKey: "cg.user") }

    private func refresh() async throws -> String {
        guard let rt = Keychain.get("refresh") else { throw ApiError(status: 401, code: "unauthorized", message: "Sign in again.") }
        var req = URLRequest(url: URL(string: "https://securetoken.googleapis.com/v1/token?key=\(Config.firebaseKey)")!)
        req.httpMethod = "POST"; req.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        req.httpBody = Data("grant_type=refresh_token&refresh_token=\(rt)".utf8)
        let (data, _) = try await URLSession.shared.data(for: req)
        guard let o = try? JSONSerialization.jsonObject(with: data) as? [String: Any], let t = o["id_token"] as? String else { throw ApiError(status: 401, code: "unauthorized", message: "Sign in again.") }
        idToken = t; idTokenExpiry = Date().addingTimeInterval(Double(o["expires_in"] as? String ?? "3600") ?? 3600)
        if let n = o["refresh_token"] as? String { Keychain.set(n, for: "refresh") }
        return t
    }
}
