import SwiftUI

/// What the sheet shows: the company preview, a list of companies at one address, filters, search, or the list in view.
struct GlobePanel: View {
    @EnvironmentObject var app: AppState
    @ObservedObject var vm: GlobeViewModel
    var controller: MapController
    @Binding var snap: Int
    var onFly: (Double, Double) -> Void
    var onPick: (Pin) -> Void

    var body: some View {
        if vm.panel == .filters { FiltersPanel(vm: vm, controller: controller) { vm.panel = .list; vm.reload(); snap = 1 } }
        else if vm.panel == .search { SearchPanel(vm: vm) { la, lo in vm.closeSearch(); snap = 1; onFly(la, lo) } }
        else if let p = vm.selected { Preview(vm: vm, p: p) { vm.close() } }
        else if vm.clusterList != nil { ClusterList(vm: vm, onPick: onPick) }
        else { CompaniesInView(vm: vm) }
    }
}

private struct CompaniesInView: View {
    @EnvironmentObject var app: AppState
    @ObservedObject var vm: GlobeViewModel
    var body: some View {
        Segments(options: [("matches", "Best match"), ("nearest", "Nearest")], selected: vm.sortBy) { vm.setSort($0) }
        if vm.inView.isEmpty { Text("No companies in this part of the map. Move or zoom out, or clear a filter.").font(.cgBody).foregroundStyle(Cg.text2).padding(.vertical, 16) }
        ForEach(vm.inView) { c in
            Button { app.push(.company(c.id)) } label: {
                HStack(spacing: 12) {
                    LogoView(url: c.logoUrl, name: c.name, size: 44)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(c.name).font(.cgBodyStrong).foregroundStyle(Cg.text).lineLimit(1)
                        Text([c.city, "\(c.openJobs) open", c.distanceKm.map(km)].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · ")).font(.cgCaption).foregroundStyle(Cg.text3).lineLimit(1)
                    }
                    Spacer()
                    if c.matches > 0 { Text("\(c.matches)").font(.cgNumeric).foregroundStyle(Cg.accent) }
                }.padding(.vertical, 8).contentShape(Rectangle())
            }.buttonStyle(.plain)
        }
    }
}

private struct ClusterList: View {
    @ObservedObject var vm: GlobeViewModel
    var onPick: (Pin) -> Void
    var body: some View {
        if let list = vm.clusterList {
            HStack { Text("\(list.count) companies here").font(.cgHeading).foregroundStyle(Cg.text); Spacer(); Button { vm.clusterList = nil } label: { Image(systemName: "xmark").foregroundStyle(Cg.text2) }.accessibilityLabel("Close list") }
            ForEach(list) { p in
                Button { onPick(p) } label: {
                    HStack(spacing: 12) {
                        LogoView(url: p.logoUrl, name: p.name, size: 40)
                        VStack(alignment: .leading) { Text(p.name).font(.cgBodyStrong).foregroundStyle(Cg.text); Text("\(p.openJobs) open").font(.cgCaption).foregroundStyle(Cg.text3) }
                        Spacer(); Text("\(p.matches)").font(.cgNumeric).foregroundStyle(Cg.accent)
                    }.padding(.vertical, 8).contentShape(Rectangle())
                }.buttonStyle(.plain)
            }
        }
    }
}

private struct Preview: View {
    @EnvironmentObject var app: AppState
    @ObservedObject var vm: GlobeViewModel
    var p: Pin
    var onClose: () -> Void
    var body: some View {
        let d = vm.detail
        let here = d.map { openingsHere($0, p) }
        let filtered = vm.filters.activeCount > 0
        let saved = vm.savedIds.contains(p.companyId)
        HStack(spacing: 14) {
            LogoView(url: p.logoUrl, name: p.name, size: 56)
            VStack(alignment: .leading, spacing: 2) {
                Text(p.name).font(.cgTitle).foregroundStyle(Cg.text)
                HStack(spacing: 8) { if let t = p.type { Text(t.capitalized).font(.cgCaption).foregroundStyle(Cg.saved) }; Text(p.city ?? "").font(.cgCaption).foregroundStyle(Cg.text3) }
            }
            Spacer()
            Button(action: onClose) { Image(systemName: "xmark").foregroundStyle(Cg.text2) }.accessibilityLabel("Close preview")
        }
        HStack(spacing: 28) {
            VStack(alignment: .leading) { Text("\(here?.count ?? p.openJobs)").font(.manrope(24, .heavy)).foregroundStyle(Cg.text); Text(filtered ? "matching jobs" : "open jobs").font(.cgCaption).foregroundStyle(Cg.text3) }
            VStack(alignment: .leading) { Text("\(here?.filter { ($0.score ?? 0) >= 60 }.count ?? p.matches)").font(.manrope(24, .heavy)).foregroundStyle(Cg.accent); Text("your matches").font(.cgCaption).foregroundStyle(Cg.text3) }
        }
        if let d {
            let loc = d.locations.first { $0.id == p.locationId }
            if let a = loc?.address { Text(a).font(.cgBody).foregroundStyle(Cg.text) }
            Text(loc?.geoPrecision == "office" ? "Pinned at the office." : loc?.geoPrecision == "area" ? "Pinned in \(loc?.placeName ?? "the area"): the exact building is not on file." : "Pinned at the centre of \(loc?.city ?? "the city"): the exact office position is not on file yet.").font(.cgCaption).foregroundStyle(Cg.text3)
            SectionLabel(text: "Openings" + (p.city.map { " in \($0)" } ?? ""))
            if (here ?? []).isEmpty { Text(filtered ? "No openings here match your filters." : "No open roles right now.").font(.cgBody).foregroundStyle(Cg.text2) }
            ForEach(Array((here ?? []).prefix(6))) { j in
                Button { app.push(.job(j.id)) } label: {
                    HStack(spacing: 12) {
                        ScoreRing(score: j.score ?? 0, size: 40)
                        VStack(alignment: .leading, spacing: 2) { Text(j.title).font(.cgBodyStrong).foregroundStyle(Cg.text).lineLimit(2).multilineTextAlignment(.leading); Text((Array(j.cities.prefix(2)) + [ago(j.firstSeen)]).filter { !$0.isEmpty }.joined(separator: " · ")).font(.cgCaption).foregroundStyle(Cg.text3) }
                        Spacer()
                    }.padding(.vertical, 6).contentShape(Rectangle())
                }.buttonStyle(.plain)
            }
            if (here?.count ?? 0) > 6 || d.openTotal > (here?.count ?? 0) {
                CgButton(filtered ? "See all \(d.openTotal) openings at \(p.name)" : "See all \(here?.count ?? 0) openings at \(p.name)", kind: .text) { app.push(.company(p.companyId)) }
            }
        } else { Skeleton(height: 120) }
        HStack(spacing: 10) {
            CgButton(saved ? "Saved" : "Save", kind: .secondary, icon: saved ? "bookmark.fill" : "bookmark", block: true) { vm.toggleSave(p.companyId) }
            CgButton("View company") { app.push(.company(p.companyId)) }.frame(maxWidth: .infinity).layoutPriority(1)
        }
    }
}

private struct FiltersPanel: View {
    @ObservedObject var vm: GlobeViewModel
    var controller: MapController
    var apply: () -> Void
    var body: some View {
        let f = vm.filters
        let set: (Filters) -> Void = { n in vm.setFilters(n, reload: false); vm.refreshCount(controller.bounds()) }
        HStack { Text("Filters").font(.cgTitle).foregroundStyle(Cg.text); Spacer(); CgButton("Reset", kind: .text, block: false) { set(Filters()) } }
        SectionLabel(text: "Role category")
        FlowLayout { ForEach(CATEGORIES, id: \.self) { c in CgChip(c, selected: f.category == c) { var n = f; n.category = f.category == c ? "" : c; set(n) } } }
        SectionLabel(text: "Job type")
        FlowLayout { ForEach(EMPLOYMENT) { t in CgChip(t.label, selected: f.employment.contains(t.id)) { var n = f; n.employment = f.employment.contains(t.id) ? f.employment.filter { $0 != t.id } : f.employment + [t.id]; set(n) } } }
        SectionLabel(text: "Years of experience")
        FlowLayout {
            CgChip("Any", selected: f.exp.isEmpty) { var n = f; n.exp = ""; set(n) }
            ForEach(EXPERIENCE) { b in CgChip(b.label, selected: f.exp == b.id) { var n = f; n.exp = b.id; set(n) } }
        }
        Text("Jobs that do not state the years they want are always shown.").font(.cgCaption).foregroundStyle(Cg.text3)
        SectionLabel(text: "Minimum salary (LPA)")
        FlowLayout {
            CgChip("Any", selected: f.minSalaryLpa == 0) { var n = f; n.minSalaryLpa = 0; set(n) }
            ForEach(SALARY_LPA, id: \.self) { s in CgChip("₹\(s)+", selected: f.minSalaryLpa == s) { var n = f; n.minSalaryLpa = s; set(n) } }
        }
        if f.minSalaryLpa > 0 { Text("Only jobs that list a salary are shown: most postings do not.").font(.cgCaption).foregroundStyle(Cg.text3) }
        SectionLabel(text: "Work mode")
        Segments(options: [("any", "Any"), ("remote", "Remote")], selected: f.remote ? "remote" : "any") { var n = f; n.remote = $0 == "remote"; set(n) }
        SectionLabel(text: "Company")
        Segments(options: [("", "Any"), ("product", "Product"), ("service", "Service")], selected: f.type) { var n = f; n.type = $0; set(n) }
        SectionLabel(text: "Posted within")
        Segments(options: [("", "Any"), ("24h", "24h"), ("7d", "7 days"), ("30d", "30 days")], selected: f.posted) { var n = f; n.posted = $0; set(n) }
        SwitchRow(title: "Matches only", hint: "Companies with jobs that fit your profile", isOn: Binding(get: { vm.filters.matches }, set: { var n = vm.filters; n.matches = $0; set(n) }))
        CgButton(vm.liveCount.map { "Show \($0) \($0 == 1 ? "company" : "companies")" } ?? "Show companies", action: apply)
    }
}

private struct SearchPanel: View {
    @EnvironmentObject var app: AppState
    @ObservedObject var vm: GlobeViewModel
    var onCity: (Double, Double) -> Void
    @FocusState private var focused: Bool
    var body: some View {
        HStack(spacing: 8) {
            CgField("", text: Binding(get: { vm.query }, set: { vm.onQuery($0) }), placeholder: "Companies, jobs, cities", caps: .never).focused($focused)
            CgButton("Cancel", kind: .text, block: false) { vm.closeSearch() }
        }.onAppear { focused = true }
        if vm.results == nil, !vm.recent.isEmpty { SectionLabel(text: "Recent"); FlowLayout { ForEach(vm.recent, id: \.self) { s in CgChip(s) { vm.onQuery(s) } } } }
        if let r = vm.results {
            if !r.cities.isEmpty { SectionLabel(text: "Cities") }
            ForEach(r.cities, id: \.self) { c in
                Button { onCity(c.lat, c.lon) } label: { HStack(spacing: 12) { Image(systemName: "mappin.circle").foregroundStyle(Cg.accent); VStack(alignment: .leading) { Text(c.city ?? "").font(.cgBodyStrong).foregroundStyle(Cg.text); Text("\(c.companies) companies").font(.cgCaption).foregroundStyle(Cg.text3) }; Spacer() }.padding(.vertical, 8).contentShape(Rectangle()) }.buttonStyle(.plain)
            }
            if !r.companies.isEmpty { SectionLabel(text: "Companies") }
            ForEach(r.companies) { c in
                Button { app.push(.company(c.id)) } label: { HStack(spacing: 12) { LogoView(url: c.logoUrl, name: c.name, size: 40); VStack(alignment: .leading) { Text(c.name).font(.cgBodyStrong).foregroundStyle(Cg.text); Text(c.type ?? "").font(.cgCaption).foregroundStyle(Cg.text3) }; Spacer() }.padding(.vertical, 8).contentShape(Rectangle()) }.buttonStyle(.plain)
            }
            if !r.jobs.isEmpty { SectionLabel(text: "Jobs") }
            ForEach(r.jobs) { j in
                Button { app.push(.job(j.id)) } label: { HStack(spacing: 12) { LogoView(url: j.logoUrl, name: j.companyName, size: 40); VStack(alignment: .leading) { Text(j.title).font(.cgBodyStrong).foregroundStyle(Cg.text).lineLimit(2).multilineTextAlignment(.leading); Text("\(j.companyName) · \(j.cities.prefix(2).joined(separator: ", "))").font(.cgCaption).foregroundStyle(Cg.text3) }; Spacer() }.padding(.vertical, 8).contentShape(Rectangle()) }.buttonStyle(.plain)
            }
            if r.cities.isEmpty && r.companies.isEmpty && r.jobs.isEmpty { Text("Nothing found for \"\(vm.query)\".").font(.cgBody).foregroundStyle(Cg.text2).frame(maxWidth: .infinity).padding(16) }
        }
    }
}
