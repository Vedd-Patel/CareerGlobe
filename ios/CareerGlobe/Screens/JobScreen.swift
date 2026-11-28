import SwiftUI

private let PARTS: [(String, String, Double)] = [("skills", "Skills", 45), ("role", "Role", 20), ("seniority", "Seniority", 15), ("location", "Location", 15), ("freshness", "Freshness", 5)]

/// Mirrors api/internal/match: with too few skills listed, the skill points move to role and seniority.
private func maxOf(_ key: String, _ few: Bool) -> Double {
    if !few { return PARTS.first { $0.0 == key }!.2 }
    switch key { case "skills": return 0; case "role": return 20 + 45.0 * 20 / 35; case "seniority": return 15 + 45.0 * 15 / 35; default: return PARTS.first { $0.0 == key }!.2 }
}

/// S20 job detail with the match breakdown, S21 "Did you apply?" on return, S22 closed job with similar jobs.
struct JobScreen: View {
    var id: Int64
    @EnvironmentObject var app: AppState
    @Environment(\.openURL) private var openURL
    @Environment(\.scenePhase) private var phase
    @State private var job: JobDetail?
    @State private var error = ""
    @State private var ask = false
    @State private var leftAt: Date?
    @State private var reporting = false
    @State private var report = ""
    @State private var reported = false

    var body: some View {
        DetailPage(content: {
            if !error.isEmpty { Banner(error, .err) }
            else if let j = job { detail(j) }
            else { SkeletonCards(count: 3) }
        }, bottom: {
            if let j = job, j.status == "open" {
                HStack(spacing: 10) {
                    CgButton("Apply on company site", icon: "arrow.up.right.square") { leftAt = Date(); if let u = URL(string: j.applyUrl) { openURL(u) } }.frame(maxWidth: .infinity).layoutPriority(2)
                    CgButton(j.application != nil ? "In tracker" : "Save", kind: .secondary, enabled: j.application == nil, icon: j.application != nil ? "bookmark.fill" : "bookmark") { Task { try? await setStatus("saved") } }.frame(maxWidth: .infinity)
                }.padding(16).background(Cg.surface)
            }
        })
        .task(id: id) {
            job = nil; error = ""
            do { job = try await app.api.get("/v1/jobs/\(id)"); if job?.match != nil { _ = try? await app.api.raw("POST", "/v1/matches/\(id)/seen") } }
            catch let e as ApiError { error = e.status == 404 ? "This job is not in CareerGlobe." : "Could not load the job." } catch { self.error = "Could not load the job." }
        }
        // Coming back to the app after opening the company's page asks once (S21).
        .onChange(of: phase) { _, p in
            guard p == .active, let t = leftAt, let j = job else { return }
            let st = j.application?.status
            if Date().timeIntervalSince(t) > 3, j.application?.dontAsk != true, st != "applied", st != "interview", st != "offer" { ask = true }
            leftAt = nil
        }
        .sheet(isPresented: $ask) { askSheet.presentationDetents([.height(320)]) }
    }

    @ViewBuilder private func detail(_ j: JobDetail) -> some View {
        if j.status == "closed" { Banner("This job closed on \(shortDate(j.closedAt)). It no longer appears on \(j.company.name)'s careers page.", .warn) }
        VStack(alignment: .leading, spacing: 8) {
            Button { app.push(.company(j.company.id)) } label: { HStack(spacing: 12) { LogoView(url: j.company.logoUrl, name: j.company.name, size: 44); Text(j.company.name).font(.cgHeading).foregroundStyle(Cg.text) } }.buttonStyle(.plain)
            Text(j.title).font(.cgTitle).foregroundStyle(Cg.text)
            Text([j.cities.joined(separator: ", "), workMode(j.workMode), j.seniority ?? "", salary(j.salaryMin, j.salaryMax)].filter { !$0.isEmpty }.joined(separator: " · ")).font(.cgBody).foregroundStyle(Cg.text2)
            Text("Posted \(ago(j.postedAt ?? j.firstSeen)) · Last checked \(ago(j.lastVerified))").font(.cgCaption).foregroundStyle(Cg.text3)
            if let a = j.application { StatusPill(status: a.status) }
        }
        if let m = j.match {
            let r = m.reasons
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 14) { ScoreRing(score: m.score, size: 64); VStack(alignment: .leading) { Text("Why it matches").font(.cgHeading).foregroundStyle(Cg.text); Text(r?.summary ?? "").font(.cgBody).foregroundStyle(Cg.text2) } }
                ForEach(PARTS, id: \.0) { key, label, _ in
                    let got = r?.parts[key] ?? 0, mx = maxOf(key, r?.fewSkills == true)
                    VStack(spacing: 4) {
                        HStack { Text(label).font(.cgCaption).foregroundStyle(Cg.text); Spacer(); Text(mx > 0 ? "\(Int(got.rounded())) / \(Int(mx.rounded()))" : "not scored").font(.cgCaption).foregroundStyle(Cg.text3) }
                        GeometryReader { g in ZStack(alignment: .leading) { Capsule().fill(Cg.line); Capsule().fill(Cg.accent).frame(width: mx > 0 ? g.size.width * min(1, got / mx) : 0) } }.frame(height: 6)
                    }
                }
                if let have = r?.skillsHave, !have.isEmpty { FlowLayout { ForEach(have, id: \.self) { skill($0, true) } } }
                if let miss = r?.skillsMissing, !miss.isEmpty { FlowLayout { ForEach(miss, id: \.self) { skill($0, false) } } }
                if let i = r?.seniorityInfo, !i.isEmpty { Text(i).font(.cgCaption).foregroundStyle(Cg.text2) }
                if let l = r?.location, !l.isEmpty { Text(l).font(.cgCaption).foregroundStyle(Cg.text2) }
                if r?.fewSkills == true { Text("This listing names few skills, so the score leans on role and level.").font(.cgCaption).foregroundStyle(Cg.text3) }
            }.cgCard()
        }
        if !j.descriptionExcerpt.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                Text("About the role").font(.cgHeading).foregroundStyle(Cg.text)
                Text(j.descriptionExcerpt).font(.cgBody).foregroundStyle(Cg.text2)
                CgButton("Read the full listing", kind: .text, icon: "arrow.up.right.square", block: false) { if let u = URL(string: j.applyUrl) { openURL(u) } }
            }
        }
        if !j.similar.isEmpty {
            Text(j.status == "closed" ? "Similar open jobs" : "Similar jobs").font(.cgHeading).foregroundStyle(Cg.text)
            ForEach(j.similar) { s in Button { app.push(.job(s.id)) } label: { JobCard(job: JobCardData(jobId: s.id, title: s.title, companyName: s.companyName, logoUrl: s.logoUrl, cities: s.cities, workMode: s.workMode, score: s.score)) }.buttonStyle(.plain) }
        }
        if reported { Banner("Thanks. We'll check it.", .ok) }
        else if reporting {
            CgField("", text: $report, placeholder: "What's wrong with this listing?", multiline: true)
            HStack { CgButton("Send", enabled: !report.trimmingCharacters(in: .whitespaces).isEmpty, block: false) { Task { _ = try? await app.api.raw("POST", "/v1/reports", body: ["job_id": j.id, "company_id": j.company.id, "message": report.trimmingCharacters(in: .whitespaces)]); reported = true; reporting = false } }
                     CgButton("Cancel", kind: .text, block: false) { reporting = false } }
        } else { CgButton("Report wrong info", kind: .text, icon: "flag", block: false) { reporting = true } }
        Color.clear.frame(height: 8)
    }

    private func skill(_ t: String, _ have: Bool) -> some View {
        Text(t).font(.cgCaption).foregroundStyle(have ? Cg.accentStrong : Cg.text2).padding(.horizontal, 12).padding(.vertical, 5).background(Capsule().fill(have ? Cg.accentSoft : Cg.raised))
    }

    private var askSheet: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Did you apply?").font(.cgTitle).foregroundStyle(Cg.text)
            Text("\(job?.title ?? "") at \(job?.company.name ?? ""). We'll add it to your tracker.").font(.cgBody).foregroundStyle(Cg.text2)
            CgButton("Yes, I applied") { ask = false; Task { try? await setStatus("applied") } }
            CgButton("Not yet", kind: .secondary) { ask = false }
            CgButton("Don't ask for this job", kind: .text) { ask = false; Task { await dontAsk() } }
        }.padding(20).frame(maxHeight: .infinity, alignment: .top).background(Cg.surface)
    }

    private func setStatus(_ status: String) async throws {
        guard let j = job else { return }
        let a: AppRef = try await app.api.post("/v1/applications", ["job_id": j.id, "status": status])
        job?.application = JobApplicationRef(id: a.id, status: a.status, dontAsk: a.dontAsk)
    }
    private func dontAsk() async {
        if job?.application == nil { try? await setStatus("saved") }
        if let aid = job?.application?.id { try? await app.api.patch("/v1/applications/\(aid)", ["dont_ask": true]); job?.application?.dontAsk = true }
    }
}
