import SwiftUI

private let BANDS = ["Intern", "Fresher", "Junior", "Mid", "Senior", "Lead+"]

/// S28: what matching uses (skills, titles, experience, city), the stored resume and the job preferences, all editable.
struct ProfileScreen: View {
    @EnvironmentObject var app: AppState
    @EnvironmentObject var session: Session
    @State private var ready = false
    @State private var error = ""
    @State private var skills: [String] = []
    @State private var titles: [String] = []
    @State private var education: [String] = []
    @State private var years = 0.0
    @State private var city = ""
    @State private var resume = ResumeInfo()
    @State private var categories: [String] = []
    @State private var cities: [String] = []
    @State private var seniority: [String] = []
    @State private var anywhere = false
    @State private var remoteOk = true
    @State private var minLpa = ""
    @State private var saved = ""
    @State private var busy = false

    var body: some View {
        let name = session.me?.name ?? session.user?.name ?? session.user?.email ?? "Your profile"
        TabPage(title: "Profile", actions: {
            Button { app.push(.inbox) } label: { Image(systemName: "tray").foregroundStyle(Cg.text2).overlay(alignment: .topTrailing) { if (session.me?.unreadNotifications ?? 0) > 0 { Circle().fill(Cg.accent).frame(width: 10, height: 10).offset(x: 4, y: -2) } } }.accessibilityLabel("Inbox").padding(.trailing, 12)
            Button { app.push(.settings) } label: { Image(systemName: "gearshape").foregroundStyle(Cg.text2) }.accessibilityLabel("Settings")
        }, header: { EmptyView() }) {
            HStack(spacing: 14) {
                Text(name.split(separator: " ").prefix(2).compactMap { $0.first.map(String.init) }.joined().uppercased()).font(.cgHeading).foregroundStyle(Cg.accentStrong).frame(width: 56, height: 56).background(Circle().fill(Cg.accentSoft))
                VStack(alignment: .leading) { Text(name).font(.cgTitle).foregroundStyle(Cg.text); Text("\(session.me?.email ?? session.user?.email ?? "") · joined \(shortDate(session.me?.joinedAt))").font(.cgCaption).foregroundStyle(Cg.text3) }
            }
            if !error.isEmpty { Banner(error, .err) }
            else if !ready { SkeletonCards(count: 3) }
            else {
                VStack(alignment: .leading, spacing: 8) {
                    Text("Resume").font(.cgHeading).foregroundStyle(Cg.text)
                    Text(resume.uploaded ? "\(resume.originalName ?? "resume") · \(resume.sizeBytes / 1024) KB · added \(shortDate(resume.uploadedAt))" : "No resume yet. Matching stays off until you add one.").font(.cgBody).foregroundStyle(Cg.text2)
                    CgButton(resume.uploaded ? "Replace resume" : "Upload resume", kind: .secondary, block: false) { app.go(.onbResume) }
                }.cgCard()
                ChipEditor(label: "Skills", items: $skills, placeholder: "Add a skill")
                ChipEditor(label: "Job titles", items: $titles, placeholder: "Add a title", max: 10)
                ChipEditor(label: "Education", items: $education, placeholder: "Add a degree or school")
                SectionLabel(text: "Years of experience"); YearsStepper(years: $years)
                CgField("Current city", text: $city, caps: .words)
                Text("What you're looking for").font(.cgHeading).foregroundStyle(Cg.text)
                SectionLabel(text: "Role categories")
                FlowLayout { ForEach(CATEGORIES, id: \.self) { c in CgChip(c, selected: categories.contains(c)) { categories = categories.contains(c) ? categories.filter { $0 != c } : categories + [c] } } }
                ChipEditor(label: "Cities", items: $cities, placeholder: "Add a city")
                SectionLabel(text: "Level")
                FlowLayout { ForEach(BANDS, id: \.self) { b in CgChip(b, selected: seniority.contains(b)) { seniority = seniority.contains(b) ? seniority.filter { $0 != b } : seniority + [b] } } }
                SwitchRow(title: "Open to remote", hint: "Include remote jobs anywhere in India", isOn: $remoteOk)
                SwitchRow(title: "Anywhere in India", hint: "Show every city, best fits first", isOn: $anywhere)
                CgField("Minimum salary (₹ LPA, optional)", text: $minLpa, keyboard: .decimalPad).frame(maxWidth: 220)
                if !saved.isEmpty { Banner(saved, .ok) }
                CgButton("Save changes", enabled: !busy, loading: busy) { save() }
            }
        }
        .task { await load() }
    }

    private func load() async {
        do {
            let p: Profile = try await app.api.get("/v1/profile"), r: ResumeInfo = try await app.api.get("/v1/resume"), pr = try await app.prefs.load(force: true)
            skills = p.skills; titles = p.titles; education = p.education; years = p.yearsExp ?? 0; city = p.currentCity ?? ""; resume = r
            categories = pr.categories; cities = pr.cities; seniority = pr.seniority; anywhere = pr.anywhere; remoteOk = pr.remoteOk
            if let m = pr.minSalary, m > 0 { let v = Double(m) / 100000; minLpa = v.truncatingRemainder(dividingBy: 1) == 0 ? String(Int(v)) : String(v) }
            ready = true
        } catch let e as ApiError { error = e.message } catch { self.error = "Could not load your profile." }
    }

    private func save() {
        busy = true; error = ""; saved = ""
        Task {
            do {
                try await app.api.raw("PUT", "/v1/profile", body: ["skills": skills, "titles": titles, "education": education, "years_exp": years, "current_city": city.isEmpty ? NSNull() : city as Any])
                let n = Double(minLpa)
                try await app.prefs.save { $0.categories = categories; $0.cities = cities; $0.anywhere = anywhere; $0.remoteOk = remoteOk; $0.seniority = seniority; $0.minSalary = (n ?? 0) > 0 ? Int64((n! * 100000).rounded()) : nil }
                saved = "Saved. Matches update tonight."
            } catch let e as ApiError { error = e.message } catch { self.error = "Could not save." }
            busy = false
        }
    }
}

/// S29: region, theme, daily push, consents, log out, delete account.
struct SettingsScreen: View {
    @EnvironmentObject var app: AppState
    @EnvironmentObject var session: Session
    @State private var pushOn = false
    @State private var pushTime = "08:00"
    @State private var consents = Consents()
    @State private var note = ""
    @State private var error = ""
    @State private var confirm = ""
    @State private var showDelete = false
    @State private var deleting = false
    @State private var region = ""
    @State private var meta: Meta?

    var body: some View {
        DetailPage(title: "Profile") {
            Text("Settings").font(.cgTitle).foregroundStyle(Cg.text)
            if !error.isEmpty { Banner(error, .err) }
            Text("Region").font(.cgHeading).foregroundStyle(Cg.text)
            Text("The map opens on this region and shows only that part of the world.").font(.cgCaption).foregroundStyle(Cg.text3)
            FlowLayout { ForEach(Region.all) { r in CgChip(r.name, selected: r.id == region) { region = r.id; app.region = r.id } } }
            Text("Appearance").font(.cgHeading).foregroundStyle(Cg.text)
            Segments(options: [("system", "System"), ("light", "Light"), ("dark", "Dark")], selected: app.themeMode) { t in app.themeMode = t; Task { _ = try? await app.prefs.save { $0.theme = t } } }
            Text("Notifications").font(.cgHeading).foregroundStyle(Cg.text)
            SwitchRow(title: "Daily new matches", hint: "One push a day, only when there's something new.", isOn: Binding(get: { pushOn }, set: { setPush($0) }))
            if pushOn {
                CgField("Time (IST, hh:mm)", text: $pushTime, keyboard: .numbersAndPunctuation).frame(maxWidth: 200)
                CgButton("Save time", kind: .secondary, block: false) { Task { do { try await app.prefs.save { $0.pushTime = pushTime } } catch { self.error = "Could not save the time." } } }
            }
            if !note.isEmpty { Banner(note, .warn) }
            Text("Privacy").font(.cgHeading).foregroundStyle(Cg.text)
            ForEach(consents.items, id: \.policyVersion) { Text("Resume processing consent (policy \($0.policyVersion)) given \(shortDate($0.acceptedAt)).").font(.cgBody).foregroundStyle(Cg.text2) }
            if !consents.consentText.isEmpty { Text(consents.consentText).font(.cgCaption).foregroundStyle(Cg.text3) }
            HStack(spacing: 8) { CgChip("Privacy notice") { app.push(.legal("privacy")) }; CgChip("Terms") { app.push(.legal("terms")) } }
            Text("About and data sources").font(.cgHeading).foregroundStyle(Cg.text)
            Text("Jobs are read from each company's own careers page, nightly, and shown as found with a link to the company's posting. \(meta.map { "\($0.companies) companies, \($0.openJobs) open jobs." } ?? "")").font(.cgBody).foregroundStyle(Cg.text2)
            Text("Version \(Config.version)").font(.cgCaption).foregroundStyle(Cg.text3)
            CgButton("Log out", kind: .secondary) { Task { _ = try? await app.api.raw("DELETE", "/v1/push-tokens", body: ["token": app.pushToken ?? ""]); session.signOut(); app.go(.login) } }
            if !showDelete { CgButton("Delete my account", kind: .danger) { showDelete = true } }
            else {
                VStack(alignment: .leading, spacing: 10) {
                    Text("This permanently deletes your account, resume, profile, matches and tracker.").font(.cgBody).foregroundStyle(Cg.text2)
                    CgField("Type DELETE to confirm", text: $confirm, caps: .characters)
                    CgButton("Delete everything", kind: .danger, enabled: confirm == "DELETE" && !deleting, loading: deleting) {
                        deleting = true
                        Task {
                            do { try await app.api.delete("/v1/account", ["confirm": "DELETE"]); session.signOut(); app.go(.login) }
                            catch let e as ApiError { error = e.message; deleting = false } catch { self.error = "Could not delete the account."; deleting = false }
                        }
                    }
                }.cgCard()
            }
        }
        .task {
            region = app.region
            if let p = try? await app.prefs.load(force: true) { pushOn = p.pushEnabled; pushTime = p.pushTime; if p.theme != app.themeMode { app.themeMode = p.theme } }
            if let c: Consents = try? await app.api.get("/v1/consents") { consents = c }
            meta = try? await app.api.get("/v1/meta")
        }
    }

    private func setPush(_ on: Bool) {
        note = ""; pushOn = on
        Task {
            do {
                try await app.prefs.save { $0.pushEnabled = on; $0.pushTime = pushTime }
                if on {
                    let ok = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound])) ?? false
                    if ok { UIApplication.shared.registerForRemoteNotifications() } else { note = "Notifications are blocked. You can allow them in Settings." }
                }
            } catch let e as ApiError { error = e.message } catch { self.error = "Could not save." }
        }
    }
}

/// Terms and Privacy Policy, the same text as the web app.
struct LegalScreen: View {
    var kind: String
    var body: some View {
        let terms = kind == "terms"
        DetailPage {
            Text(terms ? "Terms" : "Privacy Policy").font(.cgDisplay).foregroundStyle(Cg.text)
            Text(terms ? "Draft to review before the first friend signs up" : "Version 2026-10-01 · draft to review before the first friend signs up").font(.cgCaption).foregroundStyle(Cg.text3)
            ForEach(Array(lines(terms).enumerated()), id: \.offset) { _, l in
                if !terms && ["What we collect and why", "How long we keep it", "Your rights (DPDP Act, 2023)", "Jobs and companies"].contains(l) { Text(l).font(.cgHeading).foregroundStyle(Cg.text) }
                else { Text(l).font(.cgBody).foregroundStyle(Cg.text2) }
            }
        }
    }
    private func lines(_ terms: Bool) -> [String] {
        terms ? ["CareerGlobe is a free, private, invite-only service. Do not share your access code.",
                 "Jobs are shown as found on each company's careers page. We do not guarantee that a job is still open, accurate or a fit; always apply on the company's own site.",
                 "Match scores are estimates from your profile and the job text, with their reasons shown. They are not advice.",
                 "We may remove access for misuse. You can ask for your data to be erased at any time (see the Privacy Policy)."]
        : ["What we collect and why",
           "Account: your name and email from your sign-in provider, and the invite code you used, to keep CareerGlobe private.",
           "Resume and profile: the file you upload, and the skills, job titles, experience and city read from it and confirmed by you, to rank jobs for you. The file is encrypted (AES-256-GCM) and never sold or shared.",
           "Preferences and tracker: the roles, cities and level you choose, and the jobs you save or apply to.",
           "Consent: the date, time and policy version of your consent to upload a resume.",
           "Devices: a push token if you allow notifications.",
           "How long we keep it",
           "Resumes and profiles are deleted 12 months after your last login, after one email warning. Crawl logs are kept 90 days.",
           "Your rights (DPDP Act, 2023)",
           "You can withdraw consent and ask for your data to be erased from Settings, or by writing to the privacy contact on the web app's Privacy Policy page; requests are handled within 7 days.",
           "Jobs and companies",
           "Jobs are read from each company's own careers page and shown as found, credited to the company, with a link to the full posting. Companies can ask to be removed through the same contact."]
    }
}
