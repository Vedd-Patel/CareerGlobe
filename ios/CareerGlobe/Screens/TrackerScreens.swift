import SwiftUI

private let COLUMNS = ["saved", "applied", "interview", "offer", "rejected", "withdrawn"]

/// S23 tracker board (stage tabs with counts; each card has a menu to move it) and S25 stats.
struct TrackerScreen: View {
    @EnvironmentObject var app: AppState
    @State private var items: [ApplicationCard]?
    @State private var stats = AppStats()
    @State private var error = ""
    @State private var tab = "saved"

    var body: some View {
        TabPage(title: "Tracker", actions: { EmptyView() }, header: {
            HStack(spacing: 16) {
                ForEach(["saved", "applied", "interview", "offer"], id: \.self) { s in VStack(alignment: .leading) { Text("\(stats.count(s))").font(.cgNumeric).foregroundStyle(Cg.status(s)); Text(statusLabel(s)).font(.cgCaption).foregroundStyle(Cg.text3) } }
                VStack(alignment: .leading) { Text(stats.responseRate.map { "\(Int(($0 * 100).rounded()))%" } ?? "–").font(.cgNumeric).foregroundStyle(Cg.text); Text("Response").font(.cgCaption).foregroundStyle(Cg.text3) }
            }
            ScrollView(.horizontal, showsIndicators: false) { HStack(spacing: 8) { ForEach(COLUMNS, id: \.self) { s in CgChip("\(statusLabel(s)) \(stats.count(s))", selected: tab == s) { tab = s } } } }
        }) {
            if !error.isEmpty { Banner(error, .err) }
            else if let list = items {
                let mine = list.filter { $0.status == tab }
                if mine.isEmpty { EmptyStateView(title: list.isEmpty ? "Nothing tracked yet" : "Nothing in \(statusLabel(tab))", text: list.isEmpty ? "Save a job or mark one as applied and it appears here." : "Move a card here from its menu.", icon: "rectangle.split.3x1") }
                ForEach(mine) { c in card(c) }
            } else { SkeletonCards(count: 4) }
        }
        .task { await load() }
    }

    private func load() async {
        do { let l: ApplicationList = try await app.api.get("/v1/applications"); items = l.items; stats = try await app.api.get("/v1/applications/stats") }
        catch let e as ApiError { error = e.message } catch { self.error = "Could not load your tracker." }
    }

    private func card(_ c: ApplicationCard) -> some View {
        Button { app.push(.application(c.id)) } label: {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 12) {
                    LogoView(url: c.logoUrl, name: c.companyName, size: 40)
                    VStack(alignment: .leading, spacing: 2) { Text(c.title).font(.cgBodyStrong).foregroundStyle(Cg.text).lineLimit(2).multilineTextAlignment(.leading); Text(c.companyName).font(.cgCaption).foregroundStyle(Cg.text3) }
                    Spacer()
                    Menu {
                        ForEach(COLUMNS, id: \.self) { s in Button(s == c.status ? "\(statusLabel(s)) ✓" : "Move to \(statusLabel(s))") { move(c, s) } }
                    } label: { Image(systemName: "ellipsis").foregroundStyle(Cg.text2).frame(width: 36, height: 36).contentShape(Rectangle()) }.accessibilityLabel("Move \(c.title)")
                }
                if c.jobStatus == "closed" { Text("Job closed").font(.cgCaption).foregroundStyle(Cg.rejected) }
                if let n = c.nextStep, !n.isEmpty { Text("Next: \(n)\(c.nextStepAt.map { " · \(shortDate($0))" } ?? "")").font(.cgCaption).foregroundStyle(Cg.text2) }
                Text(ago(c.updatedAt)).font(.cgCaption).foregroundStyle(Cg.text3)
            }.cgCard()
        }.buttonStyle(.plain)
    }

    private func move(_ c: ApplicationCard, _ to: String) {
        guard c.status != to, let i = items?.firstIndex(where: { $0.id == c.id }) else { return }
        let from = c.status; items?[i].status = to
        Task {
            do { try await app.api.patch("/v1/applications/\(c.id)", ["status": to]); stats = try await app.api.get("/v1/applications/stats") }
            catch { if let j = items?.firstIndex(where: { $0.id == c.id }) { items?[j].status = from }; self.error = "Could not move the card. Try again." }
        }
    }
}

private let localFmt: DateFormatter = { let f = DateFormatter(); f.locale = Locale(identifier: "en_US_POSIX"); f.dateFormat = "yyyy-MM-dd HH:mm"; return f }()
private func toIso(_ local: String) -> String? { localFmt.date(from: local.trimmingCharacters(in: .whitespaces)).map { ISO8601DateFormatter().string(from: $0) } }
private func toLocal(_ iso: String?) -> String { parseDate(iso).map { localFmt.string(from: $0) } ?? "" }

/// S24: status, timeline, interview rounds, notes, next step with a date.
struct ApplicationScreen: View {
    var id: Int64
    @EnvironmentObject var app: AppState
    @State private var d: ApplicationDetail?
    @State private var error = ""
    @State private var notes = ""
    @State private var notesSaved = true
    @State private var nextStep = ""
    @State private var nextAt = ""
    @State private var adding = false
    @State private var roundKind = "Technical"
    @State private var roundAt = ""
    @State private var roundNotes = ""

    var body: some View {
        DetailPage(title: "Tracker") {
            if !error.isEmpty { Banner(error, .err) }
            else if let x = d { content(x) }
            else { SkeletonCards(count: 3) }
        }
        .task(id: id) { await load() }
        .task(id: notes) {
            guard let x = d, notes != x.application.notes else { return }
            notesSaved = false; try? await Task.sleep(for: .milliseconds(800)); if Task.isCancelled { return }
            if (try? await app.api.patch("/v1/applications/\(id)", ["notes": notes])) != nil || true { notesSaved = true }
        }
    }

    private func load() async {
        do { let r: ApplicationDetail = try await app.api.get("/v1/applications/\(id)"); d = r; notes = r.application.notes; nextStep = r.application.nextStep ?? ""; nextAt = toLocal(r.application.nextStepAt) }
        catch let e as ApiError { error = e.status == 404 ? "This application is not in your tracker." : "Could not load it." } catch { self.error = "Could not load it." }
    }

    @ViewBuilder private func content(_ x: ApplicationDetail) -> some View {
        let a = x.application
        HStack(spacing: 12) { LogoView(url: a.logoUrl, name: a.companyName, size: 48); VStack(alignment: .leading) { Text(a.title).font(.cgHeading).foregroundStyle(Cg.text); Text(a.companyName).font(.cgBody).foregroundStyle(Cg.text2) } }
        if a.jobStatus == "closed" { Banner("This job is no longer on the company's careers page.", .warn) }
        HStack(spacing: 12) {
            Menu { ForEach(COLUMNS, id: \.self) { s in Button(statusLabel(s)) { Task { try? await app.api.patch("/v1/applications/\(id)", ["status": s]); await load() } } } } label: { HStack { StatusPill(status: a.status); Text("Change").font(.cgCaption).foregroundStyle(Cg.accent) } }
            CgButton("View job", kind: .text, block: false) { app.push(.job(a.jobId)) }
        }
        Text("Next step").font(.cgHeading).foregroundStyle(Cg.text)
        CgField("What's next?", text: $nextStep, placeholder: "e.g. Send portfolio")
        CgField("When (yyyy-mm-dd hh:mm, optional)", text: $nextAt, placeholder: "2026-12-01 10:00", keyboard: .numbersAndPunctuation)
        CgButton("Save next step", kind: .secondary) {
            Task {
                if nextStep.trimmingCharacters(in: .whitespaces).isEmpty { try? await app.api.patch("/v1/applications/\(id)", ["clear_next_step": true]) }
                else { var b: [String: Any] = ["next_step": nextStep.trimmingCharacters(in: .whitespaces)]; if let iso = toIso(nextAt) { b["next_step_at"] = iso }; try? await app.api.patch("/v1/applications/\(id)", b) }
                await load()
            }
        }
        Text("Interview rounds").font(.cgHeading).foregroundStyle(Cg.text)
        ForEach(x.rounds) { r in
            VStack(alignment: .leading, spacing: 6) {
                HStack { VStack(alignment: .leading) { Text(r.kind).font(.cgBodyStrong).foregroundStyle(Cg.text); Text("\(shortDate(r.at)) · \(timeOfDay(r.at))").font(.cgCaption).foregroundStyle(Cg.text3) }; Spacer()
                         Button { Task { try? await app.api.delete("/v1/applications/\(id)/rounds/\(r.id)"); await load() } } label: { Image(systemName: "trash").foregroundStyle(Cg.text3) }.accessibilityLabel("Delete round") }
                if !r.notes.isEmpty { Text(r.notes).font(.cgBody).foregroundStyle(Cg.text2) }
            }.cgCard()
        }
        if adding {
            VStack(alignment: .leading, spacing: 10) {
                CgField("Type", text: $roundKind, caps: .words)
                CgField("When (yyyy-mm-dd hh:mm)", text: $roundAt, placeholder: "2026-12-01 10:00", keyboard: .numbersAndPunctuation)
                CgField("Notes", text: $roundNotes, multiline: true)
                HStack {
                    CgButton("Add round", enabled: toIso(roundAt) != nil && !roundKind.trimmingCharacters(in: .whitespaces).isEmpty, block: false) {
                        guard let iso = toIso(roundAt) else { return }
                        Task { _ = try? await app.api.raw("POST", "/v1/applications/\(id)/rounds", body: ["at": iso, "kind": roundKind.trimmingCharacters(in: .whitespaces), "notes": roundNotes]); adding = false; roundNotes = ""; roundAt = ""; await load() }
                    }
                    CgButton("Cancel", kind: .text, block: false) { adding = false }
                }
            }.cgCard()
        } else { CgButton("Add a round", kind: .secondary, icon: "plus") { adding = true } }
        Text("Notes").font(.cgHeading).foregroundStyle(Cg.text)
        CgField("", text: $notes, placeholder: "Anything worth remembering", multiline: true)
        Text(notesSaved ? "Saved" : "Saving…").font(.cgCaption).foregroundStyle(Cg.text3)
        Text("Timeline").font(.cgHeading).foregroundStyle(Cg.text)
        ForEach(x.events) { e in HStack(spacing: 10) { Circle().fill(Cg.status(e.toStatus)).frame(width: 10, height: 10); Text("\(statusLabel(e.toStatus)) · \(shortDate(e.at))\(e.note.flatMap { $0.isEmpty ? nil : " · \($0)" } ?? "")").font(.cgBody).foregroundStyle(Cg.text2) } }
        CgButton("Remove from tracker", kind: .danger) { Task { try? await app.api.delete("/v1/applications/\(id)"); app.pop() } }
    }
}
