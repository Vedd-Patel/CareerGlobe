import SwiftUI

enum Panel { case list, filters, search }

/// State of the Globe tab (S14–S17): pins in view, the companies list, the picked company and its openings.
@MainActor
final class GlobeViewModel: ObservableObject {
    @Published var filters = Filters()
    @Published var pins: [Pin] = []
    @Published var inView: [CompanyRow] = []
    @Published var updated: String?
    @Published var selected: Pin?
    @Published var detail: CompanyDetail?
    @Published var clusterList: [Pin]?
    @Published var sortBy = "matches"
    @Published var userPos: (Double, Double)?
    @Published var error = ""
    @Published var panel = Panel.list
    @Published var savedIds: Set<Int64> = []
    @Published var liveCount: Int?
    @Published var query = ""
    @Published var results: SearchResults?
    @Published var recent: [String]
    @Published var firstVisit: Bool

    private let app: AppState
    private var view: (Bounds, (Double, Double))?
    private var loadTask: Task<Void, Never>?, detailTask: Task<Void, Never>?, searchTask: Task<Void, Never>?, countTask: Task<Void, Never>?

    init(app: AppState) {
        self.app = app; recent = app.recent; firstVisit = !app.hintSeen
        Task { if let s: SavedCompanies = try? await app.api.get("/v1/saved/companies") { savedIds = Set(s.items.map(\.id)) } }
    }

    /// The map moved: remember where, then load what is in view (after a short pause).
    func onView(_ b: Bounds, _ c: (Double, Double)) {
        view = (b, c)
        loadTask?.cancel()
        loadTask = Task { try? await Task.sleep(for: .milliseconds(250)); if !Task.isCancelled { await load() } }
    }
    func reload() { loadTask?.cancel(); loadTask = Task { await load() } }

    private func load() async {
        guard let (b, c) = view else { return }
        // A wider box than the screen, so panning shows pins at once.
        let padLon = (b.east - b.west) * 0.5, padLat = (b.north - b.south) * 0.5
        let wide: [String: Any?] = ["west": max(-180, b.west - padLon), "east": min(180, b.east + padLon), "south": max(-90, b.south - padLat), "north": min(90, b.north + padLat)]
        let near = userPos ?? c
        do {
            let g: PinsResponse = try await app.api.get("/v1/globe", wide.merging(["zoom": 14], uniquingKeysWith: { a, _ in a }).merging(filters.query(), uniquingKeysWith: { a, _ in a }))
            let q: [String: Any?] = ["west": b.west, "south": b.south, "east": b.east, "north": b.north, "limit": 40, "lat": String(format: "%.5f", near.0), "lon": String(format: "%.5f", near.1), "sort": sortBy]
            let list: CompanyList = try await app.api.get("/v1/companies/in-view", q.merging(filters.query(), uniquingKeysWith: { a, _ in a }))
            error = ""; updated = g.updatedAt; pins = g.mode == "pins" ? g.items : []; inView = list.items
        } catch is CancellationError {} catch let e as ApiError { if e.code != "offline" || inView.isEmpty { error = e.message } } catch { self.error = "Could not load the map." }
    }

    func setFilters(_ f: Filters, reload doReload: Bool = true) {
        filters = f
        if let s = selected { loadDetail(s) }
        if doReload { reload() }
    }
    func setSort(_ s: String) { sortBy = s; reload() }

    func select(_ p: Pin) { clusterList = nil; selected = p; detail = nil; panel = .list; loadDetail(p) }
    func close() { selected = nil; detail = nil }
    func showCluster(_ list: [Pin]) {
        clusterList = list.sorted { $0.matches != $1.matches ? $0.matches > $1.matches : $0.openJobs > $1.openJobs }
        selected = nil; detail = nil; panel = .list
    }

    private func loadDetail(_ p: Pin) {
        detailTask?.cancel()
        detailTask = Task { if let d: CompanyDetail = try? await app.api.get("/v1/companies/\(p.companyId)", filters.query()), selected?.companyId == p.companyId, !Task.isCancelled { detail = d } }
    }

    func toggleSave(_ id: Int64) {
        let saved = savedIds.contains(id)
        if saved { savedIds.remove(id) } else { savedIds.insert(id) }
        Task { do { if saved { try await app.api.delete("/v1/companies/\(id)/save") } else { let _: Empty = try await app.api.put("/v1/companies/\(id)/save") } }
               catch { if saved { savedIds.insert(id) } else { savedIds.remove(id) } } }
    }

    func dismissHint() { firstVisit = false; app.hintSeen = true }

    func refreshCount(_ b: Bounds?) {
        guard let b else { return }
        countTask?.cancel()
        countTask = Task {
            try? await Task.sleep(for: .milliseconds(250)); if Task.isCancelled { return }
            let q: [String: Any?] = ["west": b.west, "south": b.south, "east": b.east, "north": b.north, "zoom": 14]
            if let g: PinsResponse = try? await app.api.get("/v1/globe", q.merging(filters.query(), uniquingKeysWith: { a, _ in a })) { liveCount = Set(g.items.map(\.companyId)).count }
        }
    }

    func onQuery(_ q: String) {
        query = q; searchTask?.cancel()
        let text = q.trimmingCharacters(in: .whitespaces)
        if text.count < 2 { results = nil; return }
        searchTask = Task {
            try? await Task.sleep(for: .milliseconds(200)); if Task.isCancelled { return }
            if let r: SearchResults = try? await app.api.get("/v1/search", ["q": text]) {
                results = r
                if r.companies.count + r.jobs.count + r.cities.count > 0 { recent = ([text] + recent.filter { $0.caseInsensitiveCompare(text) != .orderedSame }).prefix(6).map { $0 }; app.recent = recent }
            }
        }
    }
    func closeSearch() { panel = .list; query = ""; results = nil }
}

/// The openings in the picked pin's city. A job with no city, or in a city that has no pin of its own,
/// belongs to headquarters. With filters on, an empty list means none match.
func openingsHere(_ d: CompanyDetail, _ p: Pin) -> [OpenJob] {
    let city = (p.city ?? "").lowercased()
    let pinned = Set(d.locations.map { ($0.city ?? "").lowercased() })
    return d.openJobs.filter { j in
        let cities = j.cities.map { $0.lowercased() }
        return cities.contains(city) || (p.isHq && (cities.isEmpty || !cities.contains(where: { pinned.contains($0) })))
    }
}
