import SwiftUI

/// One bubble or pin on screen. `enterFrom`/`leaveTo` are offsets to the bubble it split from or merged into.
struct MarkerUI: Identifiable {
    var key: String, x: CGFloat, y: CGFloat, members: [Pin]
    var enterFrom = CGSize.zero, leaving = false, leaveTo = CGSize.zero
    var id: String { key + (leaving ? "-gone" : "") }
}

/// Pins are clustered on screen on every camera frame: bubbles show their total open jobs, merge into a
/// neighbour as you zoom out and slide back out as you zoom in (like stops on a transit map).
@MainActor
final class MarkerModel: ObservableObject {
    @Published private(set) var items: [MarkerUI] = []
    private var live: [String: MarkerUI] = [:]
    private var owner: [String: String] = [:]
    private var leaving: [String: MarkerUI] = [:]
    private var current: [MarkerUI] = []

    func update(pins: [Pin], hideCompany: Int64?, size: CGSize, radius: CGFloat, project: (Pin) -> CGPoint?) {
        var byKey: [String: Pin] = [:], screen: [String: ClusterPoint] = [:]
        for p in pins { byKey[String(p.locationId)] = p }
        for p in pins where p.companyId != hideCompany {
            guard let o = project(p), o.x > -120, o.y > -120, o.x < size.width + 120, o.y < size.height + 120 else { continue }
            screen[String(p.locationId)] = ClusterPoint(key: String(p.locationId), x: o.x, y: o.y, open: p.openJobs, matches: p.matches)
        }
        let groups = clusterPoints(Array(screen.values), radius: radius)
        var nextOwner: [String: String] = [:]
        for g in groups { for m in g.members { nextOwner[m] = g.seed } }
        var seen = Set<String>(), next: [MarkerUI] = []
        for g in groups {
            seen.insert(g.seed)
            let me = screen[g.seed]!
            let members = g.members.compactMap { byKey[$0] }
            var enter = CGSize.zero
            if let prev = live[g.seed] { enter = prev.enterFrom }
            else if let from = owner[g.seed], from != g.seed, let par = screen[from] { enter = CGSize(width: par.x - me.x, height: par.y - me.y) }
            let ui = MarkerUI(key: g.seed, x: me.x, y: me.y, members: members, enterFrom: enter)
            live[g.seed] = ui; leaving[g.seed] = nil; next.append(ui)
        }
        // Bubbles that merged slide into the one that absorbed them, then go.
        for k in Array(live.keys) where !seen.contains(k) {
            let old = live.removeValue(forKey: k)!
            let to = screen[nextOwner[k] ?? ""]
            var gone = MarkerUI(key: k, x: old.x, y: old.y, members: old.members, leaving: true)
            if let to { gone.leaveTo = CGSize(width: to.x - old.x, height: to.y - old.y) }
            leaving[k] = gone
            Task { try? await Task.sleep(for: .milliseconds(320)); if leaving[k]?.key == gone.key { leaving[k] = nil; publish(nil) } }
        }
        owner = nextOwner
        publish(next)
    }
    private func publish(_ next: [MarkerUI]?) { if let next { current = next }; items = current + Array(leaving.values) }
    func clear() { live = [:]; leaving = [:]; owner = [:]; current = []; items = [] }
}

/// Draws the model's bubbles and pins over the map.
struct MarkerLayer: View {
    @ObservedObject var model: MarkerModel
    var onTap: ([Pin]) -> Void
    var body: some View { ZStack { ForEach(model.items) { m in MarkerView(m: m, onTap: onTap) } }.allowsHitTesting(true) }
}

private struct MarkerView: View {
    var m: MarkerUI, onTap: ([Pin]) -> Void
    @State private var t: CGFloat
    init(m: MarkerUI, onTap: @escaping ([Pin]) -> Void) { self.m = m; self.onTap = onTap; _t = State(initialValue: m.leaving ? 1 : 0) }
    var body: some View {
        let total = m.members.reduce(0) { $0 + $1.openJobs }, matches = m.members.reduce(0) { $0 + $1.matches }
        let travel = m.leaving ? m.leaveTo : m.enterFrom
        Button { onTap(m.members) } label: {
            Group {
                if m.members.count == 1 {
                    let p = m.members[0]
                    let col = pinKind(matches: p.matches, openJobs: p.openJobs) == "match" ? Cg.pinMatch : pinKind(matches: p.matches, openJobs: p.openJobs) == "hiring" ? Cg.pinHiring : Cg.pinIdle
                    Circle().fill(col).frame(width: 12, height: 12).padding(2).background(Circle().fill(.white))
                } else {
                    let d = clusterSize(m.members.count)
                    Text(compact(total)).font(.manrope(d >= 62 ? 16 : 13, .bold)).foregroundStyle(.white)
                        .frame(width: d, height: d).background(Circle().fill(matches > 0 ? Cg.cluster : total > 0 ? Cg.pinHiring : Cg.pinIdle)).overlay(Circle().stroke(.white, lineWidth: 2))
                }
            }.frame(width: 44, height: 44).contentShape(Rectangle()).frame(minWidth: 62, minHeight: 62)
        }
        .buttonStyle(PressStyle()).disabled(m.leaving)
        .accessibilityLabel(m.members.count == 1 ? "\(m.members[0].name), \(m.members[0].openJobs) open jobs, \(m.members[0].matches) matches" : "\(m.members.count) companies, \(total) open jobs. Zoom in.")
        .scaleEffect(0.6 + 0.4 * t).opacity(Double(t)).offset(x: travel.width * (1 - t), y: travel.height * (1 - t))
        .position(x: m.x, y: m.y)
        .onAppear { withAnimation(.timingCurve(0.2, 0.7, 0.2, 1, duration: 0.3)) { t = m.leaving ? 0 : 1 } }
        .onChange(of: m.leaving) { _, gone in withAnimation(.easeOut(duration: 0.3)) { t = gone ? 0 : 1 } }
    }
}

/// The picked company: a pin whose tip is the office position, with a small label above it.
struct AddressPin: View {
    var pin: Pin, x: CGFloat, y: CGFloat, precision: String, placeName: String?
    private var approximate: Bool { precision != "office" }
    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 8) {
                if let u = pin.logoUrl, !u.isEmpty { LogoView(url: u, name: pin.name, size: 22) }
                VStack(alignment: .leading, spacing: 0) {
                    Text(pin.name).font(.manrope(13, .bold)).foregroundStyle(Cg.text).lineLimit(1)
                    Text("\(pin.openJobs) open · \(precision == "office" ? "office" : precision == "area" ? (placeName ?? "area") : "city centre")").font(.manrope(11, .semibold)).foregroundStyle(Cg.text2)
                }
            }.padding(.horizontal, 10).padding(.vertical, 6).background(RoundedRectangle(cornerRadius: 14).fill(Cg.surface.opacity(0.94))).overlay(RoundedRectangle(cornerRadius: 14).stroke(Cg.line, lineWidth: 1))
            Image(systemName: "mappin.circle.fill").font(.system(size: 30)).foregroundStyle(approximate ? Cg.pinIdle : Cg.cluster, .white)
        }
        .fixedSize().position(x: x, y: y - 28)
    }
}

/// The member's own position (the blue dot).
struct YouAreHere: View {
    var x: CGFloat, y: CGFloat
    var body: some View {
        Circle().fill(Color(hex: 0x2F6FE0, alpha: 0.2)).frame(width: 22, height: 22).overlay(Circle().fill(.white).frame(width: 12, height: 12).overlay(Circle().fill(Color(hex: 0x2F6FE0)).frame(width: 8, height: 8))).position(x: x, y: y)
    }
}
