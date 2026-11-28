import SwiftUI

/// S19: ranked jobs with the one-line reason; sort, filters, pull to refresh.
struct MatchesScreen: View {
    @EnvironmentObject var app: AppState
    @State private var sort = "best"
    @State private var type = ""
    @State private var category = ""
    @State private var f = Filters()
    @State private var items: [MatchCard] = []
    @State private var loading = true
    @State private var more = false
    @State private var error = ""
    @State private var categories: [String] = []
    private let page = 30

    var body: some View {
        TabPage(title: "Your matches", actions: {
            Button { Task { await load(false) } } label: { Image(systemName: "arrow.clockwise").foregroundStyle(Cg.text2).padding(.trailing, 12) }.accessibilityLabel("Refresh")
            Segments(options: [("best", "Best match"), ("newest", "Newest")], selected: sort) { sort = $0 }.frame(width: 190)
        }, header: {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    CgChip("Remote", selected: f.remote) { f.remote.toggle() }
                    CgChip("Product", selected: type == "product") { type = type == "product" ? "" : "product" }
                    CgChip("Service", selected: type == "service") { type = type == "service" ? "" : "service" }
                    ForEach(EMPLOYMENT) { t in CgChip(t.label, selected: f.employment.contains(t.id)) { f.employment = f.employment.contains(t.id) ? f.employment.filter { $0 != t.id } : f.employment + [t.id] } }
                    ForEach(EXPERIENCE) { b in CgChip(b.label, selected: f.exp == b.id) { f.exp = f.exp == b.id ? "" : b.id } }
                    ForEach(SALARY_LPA, id: \.self) { n in CgChip("₹\(n)+ LPA", selected: f.minSalaryLpa == n) { f.minSalaryLpa = f.minSalaryLpa == n ? 0 : n } }
                    ForEach(categories, id: \.self) { c in CgChip(c, selected: category == c) { category = category == c ? "" : c } }
                }
            }
        }) {
            if !error.isEmpty { Banner(error, .err) }
            else if loading { SkeletonCards(count: 5) }
            else if items.isEmpty {
                EmptyStateView(title: "No matches yet", text: "Matches are worked out each night after the crawl. Add more skills or widen your locations to see more.", icon: "sparkles") { CgButton("Edit profile", kind: .secondary, block: false) { NotificationCenter.default.post(name: .cgOpenProfileTab, object: nil) } }
            } else {
                ForEach(items) { m in
                    Button { app.push(.job(m.jobId)) } label: { JobCard(job: JobCardData(m)) { save(m) } }.buttonStyle(.plain)
                }
                if more { CgButton("Show more", kind: .secondary) { Task { await load(true) } } }
            }
        }
        .task(id: "\(sort)|\(type)|\(category)|\(f.remote)|\(f.employment)|\(f.exp)|\(f.minSalaryLpa)") { await load(false) }
        .task { if let m: Meta = try? await app.api.get("/v1/meta") { categories = m.categories } }
    }

    private func load(_ append: Bool) async {
        loading = !append; error = ""
        do {
            let q: [String: Any?] = ["sort": sort, "remote": f.remote, "type": type, "category": category, "limit": page, "offset": append ? items.count : 0]
            let res: MatchList = try await app.api.get("/v1/matches", q.merging(f.jobTypeQuery(), uniquingKeysWith: { a, _ in a }))
            items = append ? items + res.items : res.items; more = res.items.count == page
        } catch is CancellationError {} catch let e as ApiError { error = e.message } catch { self.error = "Could not load matches." }
        loading = false
    }

    private func save(_ m: MatchCard) {
        guard !m.saved, let i = items.firstIndex(where: { $0.jobId == m.jobId }) else { return }
        Task { if (try? await app.api.raw("POST", "/v1/applications", body: ["job_id": m.jobId, "status": "saved"])) != nil { items[i].saved = true } }
    }
}

extension Notification.Name { static let cgOpenProfileTab = Notification.Name("cgOpenProfileTab") }
