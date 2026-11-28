import SwiftUI

/// The window: a root screen with pushed screens on top.
struct RootView: View {
    @EnvironmentObject var app: AppState
    var body: some View {
        NavigationStack(path: $app.path) {
            rootContent
                .navigationBarHidden(true)
                .navigationDestination(for: Route.self) { r in destination(r).navigationBarHidden(true) }
        }
        .background(Cg.bg.ignoresSafeArea())
    }

    @ViewBuilder private var rootContent: some View {
        switch app.root {
        case .splash: SplashScreen()
        case .welcome: WelcomeScreen()
        case .access: AccessScreen()
        case .login: CredentialsScreen(signup: false, removed: false)
        case .removed: CredentialsScreen(signup: false, removed: true)
        case .verify: VerifyEmailScreen()
        case .onbResume: ResumeScreen()
        case .onbReview: ReviewScreen()
        case .onbRoles: RolesScreen()
        case .onbLocations: LocationsScreen()
        case .onbLevel: LevelScreen()
        case .onbNotify: NotificationsScreen()
        case .main: MainScreen()
        }
    }

    @ViewBuilder private func destination(_ r: Route) -> some View {
        switch r {
        case .signup: CredentialsScreen(signup: true, removed: false)
        case .reset: ResetScreen()
        case .verify: VerifyEmailScreen()
        case .onbReview: ReviewScreen()
        case .onbRoles: RolesScreen()
        case .onbLocations: LocationsScreen()
        case .onbLevel: LevelScreen()
        case .onbNotify: NotificationsScreen()
        case .company(let id): CompanyScreen(id: id)
        case .job(let id): JobScreen(id: id)
        case .application(let id): ApplicationScreen(id: id)
        case .inbox: InboxScreen()
        case .settings: SettingsScreen()
        case .legal(let k): LegalScreen(kind: k)
        }
    }
}

/// A scrolling page with a back button and a title, for pushed screens.
struct DetailPage<Content: View, Bottom: View>: View {
    @EnvironmentObject var app: AppState
    var title: String = "Back"
    @ViewBuilder var content: () -> Content
    @ViewBuilder var bottom: () -> Bottom
    var body: some View {
        VStack(spacing: 0) {
            HStack { Button { app.pop() } label: { HStack(spacing: 6) { Image(systemName: "chevron.left").font(.system(size: 16, weight: .semibold)); Text(title).font(.cgBodyStrong) }.foregroundStyle(Cg.text).padding(8) }; Spacer() }.padding(.horizontal, 8)
            PageScroll(content: content)
            bottom()
        }.background(Cg.bg.ignoresSafeArea())
    }
}
extension DetailPage where Bottom == EmptyView {
    init(title: String = "Back", @ViewBuilder content: @escaping () -> Content) { self.title = title; self.content = content; self.bottom = { EmptyView() } }
}

/// A tab page: a title row (with optional actions and header) over a scrolling list.
struct TabPage<Actions: View, Header: View, Content: View>: View {
    var title: String
    @ViewBuilder var actions: () -> Actions
    @ViewBuilder var header: () -> Header
    @ViewBuilder var content: () -> Content
    var body: some View {
        VStack(spacing: 0) {
            VStack(alignment: .leading, spacing: Space.s2) {
                HStack { Text(title).font(.cgTitle).foregroundStyle(Cg.text); Spacer(); actions() }
                header()
            }.padding(.horizontal, Space.s4).padding(.vertical, Space.s2).frame(maxWidth: .infinity, alignment: .leading).background(.ultraThinMaterial)
            PageScroll(spacing: Space.s3, content: content)
        }.background(Cg.bg.ignoresSafeArea())
    }
}
