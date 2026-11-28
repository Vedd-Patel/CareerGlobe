import SwiftUI

/// S14 Globe home, S15 company preview, S16 filters, S17 search: the map limited to the chosen region.
struct GlobeScreen: View {
    @EnvironmentObject var app: AppState
    @StateObject private var vm: GlobeViewModel
    @StateObject private var controller = MapController()
    @StateObject private var markers = MarkerModel()
    @State private var style: MapStyleSource?
    @State private var snap = 0
    @State private var size = CGSize.zero
    @State private var locator = LocationProvider()
    @Environment(\.colorScheme) private var scheme

    init(app: AppState) { _vm = StateObject(wrappedValue: GlobeViewModel(app: app)) }

    var body: some View {
        let region = Region.byId(app.region)
        GeometryReader { geo in
            ZStack {
                CgMapView(controller: controller, region: region, style: style, topInset: 150, bottomInset: 130).ignoresSafeArea(edges: .top)
                overlay(geo)
                topBar
                zoomButtons(geo)
                if vm.firstVisit { hint }
                BottomSheet(snap: $snap, handle: { Text(vm.selected?.name ?? "\(vm.inView.count) \(vm.inView.count == 1 ? "company" : "companies") in view").font(.cgCaption).foregroundStyle(Cg.text2).padding(.bottom, 10) }) {
                    GlobePanel(vm: vm, controller: controller, snap: $snap, onFly: { la, lo in controller.flyTo(la, lo, zoom: 10, bottom: sheetBottom(geo)) }, onPick: pick)
                }
            }
            .onAppear { size = geo.size }
            .onChange(of: geo.size) { _, s in size = s }
        }
        .background(Cg.bg.ignoresSafeArea())
        .task(id: scheme) { style = await MapStyles.source(dark: (app.colorScheme ?? scheme) == .dark) }
        .task {
            controller.onIdle = { if let b = controller.bounds(), let c = controller.center() { vm.onView(b, c) } }
        }
        .onChange(of: controller.tick) { _, _ in refreshMarkers() }
        .onChange(of: vm.pins) { _, _ in refreshMarkers() }
        .onChange(of: vm.selected?.companyId) { _, _ in refreshMarkers() }
        .onChange(of: controller.ready) { _, r in if r { controller.onIdle() } }
    }

    private func sheetBottom(_ geo: GeometryProxy) -> CGFloat { sheetVisible(max(snap, 1), geo.size.height) }

    private func refreshMarkers() {
        markers.update(pins: vm.pins, hideCompany: vm.selected?.companyId, size: size, radius: 46) { controller.project($0.lat, $0.lon) }
    }

    private func pick(_ p: Pin) {
        vm.select(p)
        if snap == 0 { snap = 1 }
        controller.flyTo(p.lat, p.lon, zoom: max(controller.zoom, 16), bottom: sheetVisible(1, size.height), duration: 1.2)
    }

    private func openGroup(_ members: [Pin]) {
        if members.count == 1 { return pick(members[0]) }
        let w = members.map(\.lon).min()!, e = members.map(\.lon).max()!, s = members.map(\.lat).min()!, n = members.map(\.lat).max()!
        if max(e - w, n - s) < 1e-4 || controller.zoom >= 14 { vm.showCluster(members); if snap == 0 { snap = 1 } }
        else { controller.fit(west: w, south: s, east: e, north: n, pad: 110) }
    }

    private func overlay(_ geo: GeometryProxy) -> some View {
        ZStack {
            MarkerLayer(model: markers, onTap: openGroup)
            if let p = vm.selected {
                let loc = vm.detail?.locations.first { $0.id == p.locationId }
                if let o = controller.project(loc?.lat ?? p.lat, loc?.lon ?? p.lon) { AddressPin(pin: p, x: o.x, y: o.y, precision: loc?.geoPrecision ?? "city", placeName: loc?.placeName) }
            }
            if let (la, lo) = vm.userPos, let o = controller.project(la, lo) { YouAreHere(x: o.x, y: o.y) }
        }
        .id(controller.tick)
    }

    private var topBar: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                Button { vm.panel = .search; snap = 2 } label: {
                    HStack(spacing: 10) { Image(systemName: "magnifyingglass").foregroundStyle(Cg.text3); Text("Companies, jobs, cities").font(.cgBody).foregroundStyle(Cg.text3); Spacer() }
                        .padding(.horizontal, 16).frame(height: 48).background(Capsule().fill(Cg.surface.opacity(0.94))).overlay(Capsule().stroke(Cg.line, lineWidth: 1))
                }.buttonStyle(PressStyle())
                Button { vm.panel = .filters; vm.refreshCount(controller.bounds()); snap = 2 } label: {
                    Image(systemName: "slider.horizontal.3").foregroundStyle(Cg.text).frame(width: 48, height: 48).background(Circle().fill(Cg.surface.opacity(0.94))).overlay(Circle().stroke(Cg.line, lineWidth: 1))
                        .overlay(alignment: .topTrailing) { if vm.filters.activeCount > 0 { Text("\(vm.filters.activeCount)").font(.manrope(10, .bold)).foregroundStyle(Cg.onAccent).frame(width: 16, height: 16).background(Circle().fill(Cg.accent)).offset(x: -2, y: 4) } }
                }.buttonStyle(PressStyle()).accessibilityLabel("Filters, \(vm.filters.activeCount) on")
            }
            ScrollView(.horizontal, showsIndicators: false) {
                let f = vm.filters
                HStack(spacing: 8) {
                    CgChip("Near me", icon: "location") { nearMe() }
                    CgChip("Matches only", selected: f.matches) { var n = f; n.matches.toggle(); vm.setFilters(n) }
                    CgChip("Remote", selected: f.remote) { var n = f; n.remote.toggle(); vm.setFilters(n) }
                    CgChip("Internships", selected: f.employment.contains("intern")) { var n = f; n.employment = toggled(n.employment, "intern"); vm.setFilters(n) }
                    CgChip("Full-time", selected: f.employment.contains("full_time")) { var n = f; n.employment = toggled(n.employment, "full_time"); vm.setFilters(n) }
                    CgChip("Software", selected: f.category == "Software Engineering") { var n = f; n.category = f.category == "Software Engineering" ? "" : "Software Engineering"; vm.setFilters(n) }
                    CgChip("Product", selected: f.type == "product") { var n = f; n.type = f.type == "product" ? "" : "product"; vm.setFilters(n) }
                    CgChip("Hiring now", selected: f.hiring) { var n = f; n.hiring.toggle(); vm.setFilters(n) }
                }
            }
            if let u = vm.updated { Text(updatedLabel(u)).font(.cgCaption).foregroundStyle(Cg.text2).padding(.horizontal, 12).padding(.vertical, 5).background(Capsule().fill(Cg.surface.opacity(0.94))).overlay(Capsule().stroke(Cg.line, lineWidth: 1)) }
            if !vm.error.isEmpty { Banner(vm.error, .err) }
        }
        .padding(.horizontal, 16).padding(.top, 8).frame(maxHeight: .infinity, alignment: .top)
    }

    private func zoomButtons(_ geo: GeometryProxy) -> some View {
        VStack(spacing: 8) {
            ForEach([("plus", 1.0), ("minus", -1.0)], id: \.0) { icon, dz in
                Button { controller.zoomBy(dz) } label: { Image(systemName: icon).font(.system(size: 16, weight: .bold)).foregroundStyle(Cg.text).frame(width: 44, height: 44).background(Circle().fill(Cg.surface.opacity(0.94))).overlay(Circle().stroke(Cg.line, lineWidth: 1)) }
                    .buttonStyle(PressStyle()).accessibilityLabel(dz > 0 ? "Zoom in" : "Zoom out")
            }
        }.frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .trailing).padding(.trailing, 12).padding(.bottom, 140)
    }

    private var hint: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Pinch to zoom, drag to move").font(.cgHeading).foregroundStyle(Cg.text)
            Text("Green pins have jobs that match you. Tap a pin to see the company.").font(.cgBody).foregroundStyle(Cg.text2)
            CgButton("Got it", block: false) { vm.dismissHint() }
        }.padding(20).background(RoundedRectangle(cornerRadius: Radius.xl).fill(Cg.surface)).overlay(RoundedRectangle(cornerRadius: Radius.xl).stroke(Cg.line, lineWidth: 1)).padding(32)
    }

    private func nearMe() {
        Task {
            do {
                let l = try await locator.current()
                vm.error = ""; vm.userPos = (l.coordinate.latitude, l.coordinate.longitude)
                controller.flyTo(l.coordinate.latitude, l.coordinate.longitude, zoom: 13.5, bottom: sheetVisible(max(snap, 1), size.height))
            } catch let e as ApiError { vm.error = e.message } catch { vm.error = "Your phone could not find your location. Check that location is on." }
        }
    }
    private func toggled(_ a: [String], _ id: String) -> [String] { a.contains(id) ? a.filter { $0 != id } : a + [id] }
}
