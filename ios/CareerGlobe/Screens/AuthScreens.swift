import SwiftUI
import Combine

private struct AuthPage<Content: View>: View {
    @ViewBuilder var content: () -> Content
    var body: some View {
        ScrollView { VStack(alignment: .leading, spacing: Space.s4) { content() }.padding(.horizontal, Space.s6).padding(.vertical, Space.s8).frame(maxWidth: .infinity, alignment: .leading) }
            .background(Cg.bg.ignoresSafeArea()).scrollDismissesKeyboard(.interactively)
    }
}

/// S02: the logo for under a second, then on to the right place.
struct SplashScreen: View {
    @EnvironmentObject var app: AppState
    var body: some View {
        ZStack { Cg.bg.ignoresSafeArea(); VStack(spacing: Space.s4) { BrandMark(size: 96); Text("CareerGlobe").font(.cgTitle).foregroundStyle(Cg.text) } }
            .task {
                let start = Date()
                if app.session.user != nil, await app.session.loadMe() == .member { try? await Task.sleep(for: .milliseconds(max(0, Int(800 - Date().timeIntervalSince(start) * 1000)))); await app.routeAfterSignIn() }
                else { try? await Task.sleep(for: .milliseconds(max(0, Int(800 - Date().timeIntervalSince(start) * 1000)))); app.go(app.welcomed ? .login : .welcome) }
            }
    }
}

/// S03: three slides, Skip and Get started.
struct WelcomeScreen: View {
    @EnvironmentObject var app: AppState
    @State private var page = 0
    private let slides = [("globe.asia.australia.fill", "Explore companies on the globe", "See companies in India as pins on a map, and jobs taken straight from each company's own careers page."),
                          ("sparkles", "Jobs matched to your resume", "Upload a resume and get ranked jobs, each with a plain reason for the score."),
                          ("checklist", "Track every application", "Apply on the company's site, then keep each application and interview in one place.")]
    var body: some View {
        VStack(spacing: 0) {
            HStack { Spacer(); CgButton("Skip", kind: .text, block: false) { finish(.access) } }
            TabView(selection: $page) {
                ForEach(slides.indices, id: \.self) { i in
                    VStack(spacing: Space.s3) {
                        Spacer()
                        Image(systemName: slides[i].0).font(.system(size: 60)).foregroundStyle(Cg.accent).frame(width: 140, height: 140).background(Circle().fill(Cg.accentSoft))
                        Text(slides[i].1).font(.cgTitle).foregroundStyle(Cg.text).multilineTextAlignment(.center).padding(.top, Space.s6)
                        Text(slides[i].2).font(.cgBody).foregroundStyle(Cg.text2).multilineTextAlignment(.center)
                        Spacer()
                    }.padding(.horizontal, Space.s2).tag(i)
                }
            }.tabViewStyle(.page(indexDisplayMode: .never))
            HStack(spacing: 6) { ForEach(slides.indices, id: \.self) { i in Capsule().fill(i == page ? Cg.accent : Cg.line).frame(width: i == page ? 22 : 8, height: 8) } }.padding(.vertical, Space.s4).animation(.easeOut(duration: 0.2), value: page)
            if page < slides.count - 1 { CgButton("Next") { withAnimation { page += 1 } } } else { CgButton("Get started") { finish(.access) } }
            CgButton("I already have an account", kind: .text) { finish(.login) }
        }.padding(Space.s6).background(Cg.bg.ignoresSafeArea())
    }
    private func finish(_ r: Root) { app.welcomed = true; app.go(r) }
}

/// S04 step 1: one access-code field; nothing else works without it.
struct AccessScreen: View {
    @EnvironmentObject var app: AppState
    @EnvironmentObject var session: Session
    @State private var code = ""
    @State private var busy = false
    @State private var error = ""
    var body: some View {
        AuthPage {
            Text("STEP 1 OF 2").font(.cgCaption).foregroundStyle(Cg.accent)
            Text("Enter your access code").font(.cgTitle).foregroundStyle(Cg.text)
            Text("CareerGlobe is invite-only. Use the code you were given, like CG-7K4P-2QXM.").font(.cgBody).foregroundStyle(Cg.text2)
            CgField("Access code", text: Binding(get: { code }, set: { code = String($0.uppercased().prefix(16)) }), mono: true, caps: .characters)
            if !error.isEmpty { Banner(error, .err) }
            CgButton(busy ? "Checking…" : "Continue", enabled: !busy && code.trimmingCharacters(in: .whitespaces).count >= 8) {
                error = ""; busy = true
                Task {
                    do {
                        let t: Ticket = try await app.api.post("/v1/access/verify", ["code": code.trimmingCharacters(in: .whitespaces), "device_id": app.api.deviceId], auth: false)
                        session.ticket = t.ticket
                        if session.user != nil { await app.routeAfterSignIn() } else { app.push(.signup) }
                    } catch let e { self.error = session.message(e) }
                    busy = false
                }
            }
            Text("Already have an account? Log in — returning members never re-enter a code.").font(.cgCaption).foregroundStyle(Cg.text3)
            CgButton("Log in", kind: .text) { app.go(.login) }
        }
    }
}

/// Shared by sign-up (S04 step 2) and log in (S05): Google, Apple, email and password.
struct CredentialsScreen: View {
    var signup: Bool, removed: Bool
    @EnvironmentObject var app: AppState
    @EnvironmentObject var session: Session
    @State private var email = ""
    @State private var password = ""
    @State private var agree = false
    @State private var busy = false
    @State private var error = ""
    @State private var apple = AppleSignIn()
    @State private var google = GoogleSignIn()

    var body: some View {
        AuthPage {
            if removed {
                Text("Your access has been removed").font(.cgTitle).foregroundStyle(Cg.rejected)
                Text("The invite code for this account was revoked. Contact the person who invited you.").font(.cgBody).foregroundStyle(Cg.text2)
            } else {
                BrandMark(size: 48)
                if signup { Text("STEP 2 OF 2 · CODE ACCEPTED").font(.cgCaption).foregroundStyle(Cg.accent) }
                Text(signup ? "Create your account" : "Welcome back").font(.cgTitle).foregroundStyle(Cg.text)
                if !session.available { Banner("Sign-in is not set up on this server yet.", .warn) }
                CgButton("Continue with Google", kind: .secondary, enabled: !busy, icon: "g.circle") { run { if Config.firebaseKey.isEmpty { session.devGoogle() } else { try await session.signInGoogle(idToken: try await google.run()) } } }
                CgButton("Continue with Apple", kind: .secondary, enabled: !busy, icon: "apple.logo") { run { if Config.firebaseKey.isEmpty { session.devApple() } else { let (t, n) = try await apple.run(); try await session.signInApple(identityToken: t, nonce: n) } } }
                HStack(spacing: 10) { Rectangle().fill(Cg.line).frame(height: 1); Text(signup ? "or with email" : "or").font(.cgCaption).foregroundStyle(Cg.text3); Rectangle().fill(Cg.line).frame(height: 1) }
                CgField("Email", text: $email, keyboard: .emailAddress)
                CgField("Password", text: $password, secure: true)
                if !signup { HStack { Spacer(); CgButton("Forgot password?", kind: .text, block: false) { app.push(.reset) } } }
                if signup {
                    HStack(alignment: .top, spacing: 10) {
                        Button { agree.toggle() } label: { Image(systemName: agree ? "checkmark.square.fill" : "square").font(.system(size: 22)).foregroundStyle(agree ? Cg.accent : Cg.text3) }.accessibilityLabel("Agree to the Terms and Privacy Policy")
                        (Text("I agree to the ") + Text("Terms").bold().foregroundColor(Cg.accent) + Text(" and ") + Text("Privacy Policy").bold().foregroundColor(Cg.accent) + Text(".")).font(.cgBody).foregroundStyle(Cg.text2)
                            .onTapGesture { app.push(.legal("terms")) }
                    }
                }
                if !error.isEmpty { Banner(error, .err) }
                CgButton(busy ? (signup ? "Creating…" : "Logging in…") : (signup ? "Create account" : "Log in"), enabled: !busy && !email.isEmpty && !password.isEmpty) {
                    if signup && !agree { error = "Agree to the Terms and Privacy Policy to continue."; return }
                    run { if signup { try await session.signUpEmail(email, password) } else { try await session.signInEmail(email, password) } }
                }
                CgButton(signup ? "Already have an account? Log in" : "New here? Enter an access code", kind: .text) { app.go(signup ? .login : .access) }
            }
        }
        .onAppear { if removed { session.signOut() } }
    }

    private func run(_ block: @escaping () async throws -> Void) {
        error = ""; busy = true
        Task {
            do { try await block(); await app.routeAfterSignIn() } catch let e { self.error = session.message(e) }
            busy = false
        }
    }
}

/// S06: resend with a timer; continue once verified.
struct VerifyEmailScreen: View {
    @EnvironmentObject var app: AppState
    @EnvironmentObject var session: Session
    @State private var wait = 60
    @State private var error = ""
    private let timer = Timer.publish(every: 1, on: .main, in: .common).autoconnect()
    var body: some View {
        AuthPage {
            VStack(spacing: Space.s4) {
                Image(systemName: "envelope.badge").font(.system(size: 40)).foregroundStyle(Cg.accent).frame(width: 88, height: 88).background(RoundedRectangle(cornerRadius: 28).fill(Cg.accentSoft))
                Text("Check your inbox").font(.cgTitle).foregroundStyle(Cg.text)
                Text("We sent a link to \(session.user?.email ?? "your email"). Open it to finish signing up.").font(.cgBody).foregroundStyle(Cg.text2).multilineTextAlignment(.center)
            }.frame(maxWidth: .infinity)
            if !error.isEmpty { Banner(error, .err) }
            CgButton("I've verified my email") {
                Task { do { try await session.reloadUser(); if session.user?.emailVerified == true { await app.routeAfterSignIn() } else { error = "Not verified yet. Open the link in the email first." } } catch let e { self.error = session.message(e) } }
            }
            CgButton(wait > 0 ? "Resend in 0:\(String(format: "%02d", wait))" : "Resend email", kind: .secondary, enabled: wait == 0) {
                Task { do { try await session.resendVerification(); wait = 60 } catch let e { self.error = session.message(e) } }
            }
        }.onReceive(timer) { _ in if wait > 0 { wait -= 1 } }
    }
}

/// S07: the answer never reveals whether an account exists.
struct ResetScreen: View {
    @EnvironmentObject var app: AppState
    @EnvironmentObject var session: Session
    @State private var email = ""
    @State private var sent = false
    var body: some View {
        AuthPage {
            CgButton("← Log in", kind: .text, block: false) { app.pop() }
            Text("Reset your password").font(.cgTitle).foregroundStyle(Cg.text)
            Text("Enter your account email and we'll send a reset link.").font(.cgBody).foregroundStyle(Cg.text2)
            CgField("Email", text: $email, keyboard: .emailAddress)
            CgButton("Send reset link", enabled: !email.isEmpty) { Task { try? await session.resetPassword(email); sent = true } }
            if sent { Banner("If an account exists for this email, a link is on its way.") }
        }
    }
}
