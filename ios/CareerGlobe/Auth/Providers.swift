import AuthenticationServices
import CryptoKit
import SwiftUI

private func randomNonce(_ n: Int = 32) -> String {
    let chars = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVXYZabcdefghijklmnopqrstuvwxyz-._")
    return String((0..<n).map { _ in chars[Int.random(in: 0..<chars.count)] })
}
private func sha256(_ s: String) -> String { SHA256.hash(data: Data(s.utf8)).map { String(format: "%02x", $0) }.joined() }

/// Sign in with Apple through the system sheet; returns the identity token and the raw nonce for Firebase.
@MainActor
final class AppleSignIn: NSObject, ASAuthorizationControllerDelegate, ASAuthorizationControllerPresentationContextProviding {
    private var cont: CheckedContinuation<(String, String), Error>?
    private var nonce = ""
    func run() async throws -> (String, String) {
        nonce = randomNonce()
        let req = ASAuthorizationAppleIDProvider().createRequest()
        req.requestedScopes = [.fullName, .email]; req.nonce = sha256(nonce)
        let c = ASAuthorizationController(authorizationRequests: [req])
        c.delegate = self; c.presentationContextProvider = self
        return try await withCheckedThrowingContinuation { k in cont = k; c.performRequests() }
    }
    func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
        if let cred = authorization.credential as? ASAuthorizationAppleIDCredential, let d = cred.identityToken, let t = String(data: d, encoding: .utf8) { cont?.resume(returning: (t, nonce)) }
        else { cont?.resume(throwing: ApiError(status: 0, code: "apple", message: "Apple sign-in did not return a token.")) }
        cont = nil
    }
    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) { cont?.resume(throwing: error); cont = nil }
    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor { UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow }.first ?? ASPresentationAnchor() }
}

/// Google sign-in through the system web sheet (OpenID Connect, implicit flow); returns the Google ID token for Firebase.
/// Needs GOOGLE_IOS_CLIENT_ID and GOOGLE_REVERSED_CLIENT_ID in ios/Local.xcconfig.
@MainActor
final class GoogleSignIn: NSObject, ASWebAuthenticationPresentationContextProviding {
    func run() async throws -> String {
        let client = (Bundle.main.object(forInfoDictionaryKey: "GoogleClientID") as? String) ?? ""
        let scheme = ((Bundle.main.object(forInfoDictionaryKey: "CFBundleURLTypes") as? [[String: Any]])?.first?["CFBundleURLSchemes"] as? [String])?.first ?? ""
        guard !client.isEmpty else { throw ApiError(status: 0, code: "google", message: "Google sign-in is not set up in this build yet.") }
        let nonce = randomNonce()
        var comps = URLComponents(string: "https://accounts.google.com/o/oauth2/v2/auth")!
        comps.queryItems = [URLQueryItem(name: "client_id", value: client), URLQueryItem(name: "redirect_uri", value: "\(scheme):/oauth2redirect"),
                            URLQueryItem(name: "response_type", value: "id_token"), URLQueryItem(name: "scope", value: "openid email profile"), URLQueryItem(name: "nonce", value: nonce)]
        let url: URL = try await withCheckedThrowingContinuation { k in
            let s = ASWebAuthenticationSession(url: comps.url!, callbackURLScheme: scheme) { u, e in if let u { k.resume(returning: u) } else { k.resume(throwing: e ?? ApiError(status: 0, code: "google", message: "Google sign-in was cancelled.")) } }
            s.presentationContextProvider = self; s.start()
        }
        let fragment = url.fragment ?? ""
        let items = Dictionary(uniqueKeysWithValues: fragment.split(separator: "&").compactMap { p -> (String, String)? in let kv = p.split(separator: "=", maxSplits: 1).map(String.init); return kv.count == 2 ? (kv[0], kv[1]) : nil })
        guard let t = items["id_token"] else { throw ApiError(status: 0, code: "google", message: "Google sign-in did not return a token.") }
        return t
    }
    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor { UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow }.first ?? ASPresentationAnchor() }
}
