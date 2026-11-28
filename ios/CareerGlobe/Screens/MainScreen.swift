import SwiftUI

private let TABS: [(String, String)] = [("Globe", "globe.asia.australia"), ("Matches", "sparkles"), ("Tracker", "rectangle.split.3x1"), ("Saved", "bookmark"), ("Profile", "person")]

/// The five tabs from the spec: Globe, Matches, Tracker, Saved, Profile.
struct MainScreen: View {
    @EnvironmentObject var app: AppState
    #if DEBUG
    @State private var tab = UserDefaults.standard.integer(forKey: "cg.startTab") // launch with -cg.startTab N to open a tab for screenshots
    #else
    @State private var tab = 0
    #endif
    var body: some View {
        VStack(spacing: 0) {
            Group {
                switch tab {
                case 0: GlobeScreen(app: app)
                case 1: MatchesScreen()
                case 2: TrackerScreen()
                case 3: SavedScreen()
                default: ProfileScreen()
                }
            }.frame(maxWidth: .infinity, maxHeight: .infinity)
            Rectangle().fill(Cg.line).frame(height: 1)
            HStack(spacing: 0) {
                ForEach(TABS.indices, id: \.self) { i in
                    Button { tab = i } label: {
                        VStack(spacing: 3) { Image(systemName: TABS[i].1).font(.system(size: 20, weight: .regular)); Text(TABS[i].0).font(.cgCaption) }
                            .foregroundStyle(i == tab ? Cg.accent : Cg.text3).frame(maxWidth: .infinity, minHeight: 56)
                    }.buttonStyle(.plain).accessibilityLabel(TABS[i].0).accessibilityAddTraits(i == tab ? .isSelected : [])
                }
            }.background(Cg.surface)
        }.background(Cg.bg.ignoresSafeArea())
        .onReceive(NotificationCenter.default.publisher(for: .cgOpenProfileTab)) { _ in tab = 4 }
    }
}

