import SwiftUI
import MapLibre

/// S18: facts, offices on a small map, and the open jobs with your scores (filters are applied by the server).
struct CompanyScreen: View {
    var id: Int64
    @EnvironmentObject var app: AppState
    @Environment(\.openURL) private var openURL
    @State private var c: CompanyDetail?
    @State private var error = ""
    @State private var f = Filters()
    @State private var city = ""
    @State private var allCities: [String] = []
    @State private var showAll = false
    // Remote roles sit in their own tab; a remote job is drawn at the headquarters.
    @State private var remoteTab = false
    @State private var reporting = false
    @State private var report = ""
    @State private var reported = false

    private var filtering: Bool { !f.employment.isEmpty || !f.exp.isEmpty || f.minSalaryLpa > 0 || !city.isEmpty }

    var body: some View {
        DetailPage {
            if !error.isEmpty { Banner(error, .err) }
            else if let co = c { content(co) }
            else { SkeletonCards(count: 3) }
        }
        .task(id: id) {
            c = nil; error = ""; f = Filters(); city = ""
            do { let r: CompanyDetail = try await app.api.get("/v1/companies/\(id)"); c = r; allCities = Array(Set(r.locations.compactMap(\.city))).sorted() }
            catch let e as ApiError { error = e.status == 404 ? "This company is not in CareerGlobe." : "Could not load the company." } catch { self.error = "Could not load the company." }
        }
        .task(id: "\(f.employment)|\(f.exp)|\(f.minSalaryLpa)|\(city)") {
            guard let cur = c else { return }
            showAll = false
            let q: [String: Any?] = ["city": city]
            if let r: CompanyDetail = try? await app.api.get("/v1/companies/\(id)", q.merging(f.jobTypeQuery(), uniquingKeysWith: { a, _ in a })) { var n = cur; n.openJobs = r.openJobs; n.openTotal = r.openTotal; c = n }
        }
    }

    @ViewBuilder private func content(_ co: CompanyDetail) -> some View {
        HStack(spacing: 16) {
            LogoView(url: co.logoUrl, name: co.name, size: 64)
            VStack(alignment: .leading, spacing: 2) {
                Text(co.name).font(.cgTitle).foregroundStyle(Cg.text)
                Text([co.industry, co.type?.capitalized, co.sizeBand, co.stage].compactMap { $0 }.joined(separator: " · ")).font(.cgBody).foregroundStyle(Cg.text2)
            }
            Spacer()
            Button { toggleSave(co) } label: { Image(systemName: co.saved ? "bookmark.fill" : "bookmark").foregroundStyle(co.saved ? Cg.onAccent : Cg.text2).frame(width: 44, height: 44).background(Circle().fill(co.saved ? Cg.accent : Cg.surface)).overlay(Circle().stroke(co.saved ? Cg.accent : Cg.line, lineWidth: 1)) }
                .buttonStyle(PressStyle()).accessibilityLabel(co.saved ? "Saved" : "Save company")
        }
        if let d = co.description, !d.isEmpty { Text(d).font(.cgBody).foregroundStyle(Cg.text2) }
        HStack(spacing: 8) {
            if let w = co.website, let u = URL(string: w) { CgChip("Website", icon: "arrow.up.right.square") { openURL(u) } }
            if let w = co.careersUrl, let u = URL(string: w) { CgChip("Careers page", icon: "arrow.up.right.square") { openURL(u) } }
        }
        Text("Careers page last checked \(ago(co.lastCheckedAt).isEmpty ? "not yet" : ago(co.lastCheckedAt))").font(.cgCaption).foregroundStyle(Cg.text3)

        if !co.locations.isEmpty {
            Text("Offices in India").font(.cgHeading).foregroundStyle(Cg.text)
            OfficeMap(points: co.locations.map { ($0.lat, $0.lon) }).frame(height: 200).clipShape(RoundedRectangle(cornerRadius: Radius.lg)).overlay(RoundedRectangle(cornerRadius: Radius.lg).stroke(Cg.line, lineWidth: 1))
            FlowLayout { ForEach(co.locations) { l in CgChip("\(l.city ?? l.state ?? "")\(l.isHq ? " · HQ" : "")\(l.geoPrecision == "office" ? "" : l.geoPrecision == "area" ? " · \(l.placeName ?? "area")" : " (approx.)")", icon: "mappin") } }
        }

        let remoteCount = co.openJobs.filter { $0.workMode == "remote" }.count
        let jobs = co.openJobs.filter { ($0.workMode == "remote") == remoteTab }, shown = showAll ? jobs : Array(jobs.prefix(20))
        Text("Open jobs (\(filtering ? "\(co.openJobs.count) of \(co.openTotal > 0 ? co.openTotal : co.openJobs.count)" : "\(co.openJobs.count)"))").font(.cgHeading).foregroundStyle(Cg.text)
        HStack(spacing: 8) {
            CgChip("At an office (\(co.openJobs.count - remoteCount))", selected: !remoteTab) { remoteTab = false }
            CgChip("Remote (\(remoteCount))", selected: remoteTab) { remoteTab = true }
        }
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(EMPLOYMENT) { t in CgChip(t.label, selected: f.employment.contains(t.id)) { f.employment = f.employment.contains(t.id) ? f.employment.filter { $0 != t.id } : f.employment + [t.id] } }
                ForEach(allCities.prefix(8), id: \.self) { ct in CgChip(ct, selected: city == ct) { city = city == ct ? "" : ct } }
                ForEach(EXPERIENCE) { b in CgChip(b.label, selected: f.exp == b.id) { f.exp = f.exp == b.id ? "" : b.id } }
                ForEach(SALARY_LPA, id: \.self) { n in CgChip("₹\(n)+ LPA", selected: f.minSalaryLpa == n) { f.minSalaryLpa = f.minSalaryLpa == n ? 0 : n } }
                if filtering { CgChip("Clear filters") { f = Filters(); city = "" } }
            }
        }
        if shown.isEmpty { EmptyStateView(title: filtering ? "No jobs match these filters" : remoteTab ? "No remote jobs right now" : "No open jobs right now", text: filtering ? "Try a different type, location or experience, or clear the filters." : "Save this company and we'll tell you when it posts something new.", icon: "shippingbox") }
        // Grouped by category, best-scoring group first.
        let groups = Dictionary(grouping: shown) { $0.category ?? "Other" }.sorted { a, b in
            let ma = a.value.map { $0.score ?? 0 }.max() ?? 0, mb = b.value.map { $0.score ?? 0 }.max() ?? 0
            return ma != mb ? ma > mb : a.value.count > b.value.count
        }
        ForEach(groups, id: \.key) { cat, list in
            Text("\(cat.uppercased()) · \(list.count)").font(.cgCaption).foregroundStyle(Cg.text2)
            ForEach(list) { j in Button { app.push(.job(j.id)) } label: { JobCard(job: JobCardData(jobId: j.id, title: j.title, cities: j.cities, workMode: j.workMode, firstSeen: j.firstSeen, score: j.score, employmentType: j.employmentType, yearsMin: j.yearsMin, yearsMax: j.yearsMax, salaryMin: j.salaryMin, salaryMax: j.salaryMax)) }.buttonStyle(.plain) }
        }
        if jobs.count > shown.count { CgButton("Show all \(jobs.count)", kind: .secondary) { showAll = true } }

        if reported { Banner("Thanks. We'll check it.", .ok) }
        else if reporting {
            CgField("", text: $report, placeholder: "What's wrong? e.g. wrong city, not hiring in India", multiline: true)
            HStack { CgButton("Send", enabled: !report.trimmingCharacters(in: .whitespaces).isEmpty, block: false) { Task { _ = try? await app.api.raw("POST", "/v1/reports", body: ["company_id": co.id, "message": report.trimmingCharacters(in: .whitespaces)]); reported = true; reporting = false } }
                     CgButton("Cancel", kind: .text, block: false) { reporting = false } }
        } else { CgButton("Report wrong info", kind: .text, icon: "flag", block: false) { reporting = true } }
    }

    private func toggleSave(_ co: CompanyDetail) {
        let now = !co.saved; c?.saved = now
        Task { do { if now { let _: Empty = try await app.api.put("/v1/companies/\(co.id)/save") } else { try await app.api.delete("/v1/companies/\(co.id)/save") } } catch { c?.saved = !now } }
    }
}

/// A small non-interactive map with one pin per office.
struct OfficeMap: UIViewRepresentable {
    var points: [(Double, Double)]
    @Environment(\.colorScheme) private var scheme
    @EnvironmentObject var app: AppState

    func makeCoordinator() -> Coordinator { Coordinator() }
    func makeUIView(context: Context) -> MLNMapView {
        let m = MLNMapView(frame: .zero)
        m.isUserInteractionEnabled = false; m.logoView.isHidden = true; m.attributionButton.isHidden = true; m.compassView.isHidden = true
        m.styleURL = MapStyles.light
        let pins = points.map { p -> MLNPointAnnotation in let a = MLNPointAnnotation(); a.coordinate = CLLocationCoordinate2D(latitude: p.0, longitude: p.1); return a }
        m.addAnnotations(pins)
        if pins.count == 1 { m.setCenter(pins[0].coordinate, zoomLevel: 6, animated: false) }
        else if pins.count > 1 { m.showAnnotations(pins, edgePadding: UIEdgeInsets(top: 40, left: 40, bottom: 40, right: 40), animated: false) }
        m.delegate = context.coordinator
        Task { @MainActor in
            let dark = (app.colorScheme ?? scheme) == .dark
            if dark { switch await MapStyles.source(dark: true) { case .url(let u), .file(let u): m.styleURL = u } }
        }
        return m
    }
    func updateUIView(_ m: MLNMapView, context: Context) {}
    final class Coordinator: NSObject, MLNMapViewDelegate {
        func mapView(_ mapView: MLNMapView, viewFor annotation: MLNAnnotation) -> MLNAnnotationView? {
            let v = MLNAnnotationView(frame: CGRect(x: 0, y: 0, width: 16, height: 16))
            v.backgroundColor = UIColor(Cg.pinMatch); v.layer.cornerRadius = 8; v.layer.borderWidth = 2; v.layer.borderColor = UIColor.white.cgColor
            return v
        }
    }
}
