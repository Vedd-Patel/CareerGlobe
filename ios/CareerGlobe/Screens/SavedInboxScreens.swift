import SwiftUI

/// S26: companies you follow and jobs saved to the tracker.
struct SavedScreen: View {
    @EnvironmentObject var app: AppState
    @State private var tab = "companies"
    @State private var companies: [SavedCompany]?
    @State private var jobs: [ApplicationCard]?
    @State private var error = ""

    var body: some View {
        TabPage(title: "Saved", actions: { EmptyView() }, header: {
            Segments(options: [("companies", "Companies \(companies.map { "\($0.count)" } ?? "")"), ("jobs", "Jobs \(jobs.map { "\($0.count)" } ?? "")")], selected: tab) { tab = $0 }
        }) {
            if !error.isEmpty { Banner(error, .err) }
            else if let cs = companies, let js = jobs {
                if tab == "companies" {
                    if cs.isEmpty { EmptyStateView(title: "No saved companies", text: "Save a company from the globe and we'll tell you when it posts a matching role.", icon: "bookmark") }
                    ForEach(cs) { c in
                        HStack(spacing: 14) {
                            Button { app.push(.company(c.id)) } label: { HStack(spacing: 14) { LogoView(url: c.logoUrl, name: c.name, size: 44); VStack(alignment: .leading) { Text(c.name).font(.cgHeading).foregroundStyle(Cg.text); Text("\(c.openJobs) open jobs").font(.cgCaption).foregroundStyle(Cg.text3) }; Spacer() } }.buttonStyle(.plain)
                            Button { Task { try? await app.api.delete("/v1/companies/\(c.id)/save"); companies = companies?.filter { $0.id != c.id } } } label: { Image(systemName: "bookmark.fill").foregroundStyle(Cg.onAccent).frame(width: 40, height: 40).background(Circle().fill(Cg.accent)) }.accessibilityLabel("Unsave \(c.name)")
                        }.cgCard()
                    }
                } else {
                    if js.isEmpty { EmptyStateView(title: "No saved jobs", text: "Tap the bookmark on a job and it lands here and in your tracker.", icon: "bookmark") }
                    ForEach(js) { j in Button { app.push(.job(j.jobId)) } label: { JobCard(job: JobCardData(jobId: j.jobId, title: j.title, companyName: j.companyName, logoUrl: j.logoUrl, cities: j.cities, workMode: j.workMode, firstSeen: j.updatedAt, saved: true, closed: j.jobStatus == "closed")) }.buttonStyle(.plain) }
                }
            } else { SkeletonCards(count: 4) }
        }
        .task {
            do { let c: SavedCompanies = try await app.api.get("/v1/saved/companies"); let a: ApplicationList = try await app.api.get("/v1/applications"); companies = c.items; jobs = a.items.filter { $0.status == "saved" } }
            catch let e as ApiError { error = e.message } catch { self.error = "Could not load saved items." }
        }
    }
}

private func notificationIcon(_ k: String) -> String { switch k { case "matches": return "sparkles"; case "saved_company": return "bookmark.fill"; case "reminder": return "calendar"; default: return "bell.fill" } }

/// S27: notifications, newest first.
struct InboxScreen: View {
    @EnvironmentObject var app: AppState
    @State private var items: [AppNotification]?
    @State private var error = ""

    var body: some View {
        DetailPage(title: "Inbox") {
            if !error.isEmpty { Banner(error, .err) }
            else if let list = items {
                if list.isEmpty { EmptyStateView(title: "You're all caught up", text: "New matches, saved-company alerts and reminders show up here.", icon: "bell") }
                if list.contains(where: { $0.readAt == nil }) {
                    CgButton("Mark all read", kind: .text, block: false) { Task { _ = try? await app.api.raw("POST", "/v1/notifications/read", body: [String: Any]()); let now = ISO8601DateFormatter().string(from: Date()); items = list.map { var n = $0; n.readAt = n.readAt ?? now; return n } } }
                }
                ForEach(list) { n in
                    Button { open(n) } label: {
                        HStack(alignment: .top, spacing: 12) {
                            Image(systemName: notificationIcon(n.kind)).foregroundStyle(Cg.accent).frame(width: 40, height: 40).background(Circle().fill(Cg.accentSoft))
                            VStack(alignment: .leading, spacing: 2) {
                                Text(n.title).font(n.readAt == nil ? .cgBodyStrong : .cgBody).foregroundStyle(Cg.text)
                                Text(n.body).font(.cgBody).foregroundStyle(Cg.text2)
                                Text(ago(n.createdAt)).font(.cgCaption).foregroundStyle(Cg.text3)
                            }
                            Spacer()
                            if n.readAt == nil { Circle().fill(Cg.accent).frame(width: 10, height: 10).padding(.top, 6) }
                        }.cgCard()
                    }.buttonStyle(.plain)
                }
            } else { SkeletonCards(count: 4) }
        }
        .task { do { let l: NotificationList = try await app.api.get("/v1/notifications"); items = l.items } catch let e as ApiError { error = e.message } catch { self.error = "Could not load notifications." } }
    }

    private func open(_ n: AppNotification) {
        if n.readAt == nil, let i = items?.firstIndex(where: { $0.id == n.id }) {
            items?[i].readAt = ISO8601DateFormatter().string(from: Date())
            Task { _ = try? await app.api.raw("POST", "/v1/notifications/read", body: ["id": n.id]) }
        }
        if let l = n.link { app.openLink(l) }
    }
}
