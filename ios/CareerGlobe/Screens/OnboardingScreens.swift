import SwiftUI
import UniformTypeIdentifiers
import UserNotifications

/// Progress bar on top, "Step n of 6", then the screen.
private struct OnboardingPage<Content: View>: View {
    var step: Int
    @ViewBuilder var content: () -> Content
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.s4) {
                GeometryReader { g in ZStack(alignment: .leading) { Capsule().fill(Cg.line); Capsule().fill(Cg.accent).frame(width: g.size.width * CGFloat(step) / 6) } }.frame(height: 4)
                Text("Step \(step) of 6").font(.cgCaption).foregroundStyle(Cg.text3)
                content()
            }.padding(.horizontal, Space.s5).padding(.vertical, Space.s6).frame(maxWidth: .infinity, alignment: .leading)
        }.background(Cg.bg.ignoresSafeArea()).scrollDismissesKeyboard(.interactively)
    }
}

private let CONSENT = "I agree to share my resume and profile details with CareerGlobe so it can find more relevant, better-matched jobs for me. I have read the Privacy Policy."

/// S08: pick a PDF or DOCX (5 MB), tick the consent, upload.
struct ResumeScreen: View {
    @EnvironmentObject var app: AppState
    @State private var file: URL?
    @State private var name = ""
    @State private var picking = false
    @State private var consent = false
    @State private var uploading = false
    @State private var error = ""
    var body: some View {
        OnboardingPage(step: 1) {
            Text("Upload your resume").font(.cgTitle).foregroundStyle(Cg.text)
            Text("We read your skills, titles and experience to rank jobs for you. You'll check everything on the next screen.").font(.cgBody).foregroundStyle(Cg.text2)
            Button { picking = true } label: {
                VStack(spacing: 8) {
                    Image(systemName: "arrow.up.doc").font(.system(size: 32)).foregroundStyle(Cg.accent)
                    Text(uploading ? "Reading your resume…" : (file != nil ? name : "Choose a file")).font(.cgHeading).foregroundStyle(Cg.text).multilineTextAlignment(.center)
                    Text("PDF or DOCX · up to 5 MB").font(.cgCaption).foregroundStyle(Cg.text3)
                }.frame(maxWidth: .infinity).padding(Space.s8).background(RoundedRectangle(cornerRadius: Radius.lg).fill(Cg.surface))
                    .overlay(RoundedRectangle(cornerRadius: Radius.lg).stroke(file != nil ? Cg.accent : Cg.line, lineWidth: 1.5))
            }.buttonStyle(PressStyle()).disabled(uploading)
            if !error.isEmpty { Banner(error, .err) }
            HStack(alignment: .top, spacing: 10) {
                Button { consent.toggle() } label: { Image(systemName: consent ? "checkmark.square.fill" : "square").font(.system(size: 22)).foregroundStyle(consent ? Cg.accent : Cg.text3) }.accessibilityLabel("Consent")
                VStack(alignment: .leading, spacing: 4) {
                    Text(CONSENT).font(.cgBody).foregroundStyle(Cg.text2)
                    Button("Read the Privacy Policy") { app.push(.legal("privacy")) }.font(.cgCaption).foregroundStyle(Cg.accent)
                }
            }
            CgButton("Upload", enabled: file != nil && consent && !uploading, loading: uploading) { upload() }
            CgButton("Skip for now — matching stays off", kind: .text) { app.onboardingSkipped = true; app.go(.onbRoles) }
        }
        .fileImporter(isPresented: $picking, allowedContentTypes: [.pdf, UTType(filenameExtension: "docx") ?? .data]) { result in
            error = ""
            guard case .success(let u) = result else { return }
            let ok = u.pathExtension.lowercased() == "pdf" || u.pathExtension.lowercased() == "docx"
            let size = (try? u.resourceValues(forKeys: [.fileSizeKey]).fileSize) ?? 0
            if !ok { error = "Only PDF and DOCX files are accepted." } else if size > 5 * 1024 * 1024 { error = "The file must be a PDF or DOCX up to 5 MB." } else { file = u; name = u.lastPathComponent }
        }
    }
    private func upload() {
        guard let u = file else { return }
        uploading = true; error = ""
        Task {
            do {
                let scoped = u.startAccessingSecurityScopedResource(); defer { if scoped { u.stopAccessingSecurityScopedResource() } }
                let data = try Data(contentsOf: u)
                let mime = u.pathExtension.lowercased() == "pdf" ? "application/pdf" : "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                app.draft = try await app.api.upload("/v1/resume", fileName: u.lastPathComponent, mime: mime, data: data, fields: ["consent": "true"])
                app.go(.onbReview)
            } catch let e as ApiError { error = e.message } catch { self.error = "Couldn't read this file — try a text PDF." }
            uploading = false
        }
    }
}

/// S09: edit the parsed profile; "Looks good" confirms it.
struct ReviewScreen: View {
    @EnvironmentObject var app: AppState
    @State private var skills: [String] = []
    @State private var titles: [String] = []
    @State private var years = 0.0
    @State private var city = ""
    @State private var loaded = false
    @State private var busy = false
    @State private var error = ""
    var body: some View {
        OnboardingPage(step: 2) {
            Text("Does this look right?").font(.cgTitle).foregroundStyle(Cg.text)
            Text("Parsers make mistakes. Fix anything before we match.").font(.cgBody).foregroundStyle(Cg.text2)
            if loaded {
                ChipEditor(label: "Skills", items: $skills, placeholder: "Add a skill")
                ChipEditor(label: "Job titles", items: $titles, placeholder: "Add a title", max: 10)
                SectionLabel(text: "Years of experience"); YearsStepper(years: $years)
                CgField("Current city", text: $city, caps: .words)
            }
            if !error.isEmpty { Banner(error, .err) }
            CgButton("Looks good", enabled: loaded && !busy, loading: busy) {
                busy = true; error = ""
                Task {
                    do {
                        try await app.api.raw("PUT", "/v1/profile", body: ["skills": skills, "titles": titles, "years_exp": years, "current_city": city.isEmpty ? NSNull() : city as Any, "confirm": true])
                        await app.session.loadMe(); app.go(.onbRoles)
                    } catch let e as ApiError { error = e.message } catch { self.error = "Something went wrong." }
                    busy = false
                }
            }
        }
        .task {
            var draft = app.draft
            if draft == nil { draft = try? await app.api.get("/v1/profile") }
            let p = draft ?? Profile()
            skills = p.skills; titles = p.titles; years = p.yearsExp ?? 0; city = p.currentCity ?? ""; loaded = true
        }
    }
}

private let ROLE_TILES: [(String, String, String)] = [
    ("Software Engineering", "Software Engineering", "chevron.left.forwardslash.chevron.right"), ("Hardware & Semiconductor", "Hardware & Semiconductor (VLSI, embedded)", "cpu"),
    ("Design", "Design (UI/UX)", "paintbrush"), ("Product", "Product", "shippingbox"), ("Data & AI", "Data & AI", "chart.bar"), ("QA & Testing", "QA & Testing", "ladybug"),
    ("DevOps & IT", "DevOps & IT", "server.rack"), ("Recruiting/HR", "Recruiting/HR", "person.3"), ("Sales", "Sales", "indianrupeesign"), ("Marketing", "Marketing", "megaphone"),
    ("Operations", "Operations", "truck.box"), ("Finance", "Finance", "chart.line.uptrend.xyaxis"), ("Customer Support", "Customer Support", "headphones"), ("Legal", "Legal", "scalemass"), ("Other", "Other", "ellipsis")
]

/// S10: multi-select tiles, two per row.
struct RolesScreen: View {
    @EnvironmentObject var app: AppState
    @State private var chosen: [String] = []
    @State private var busy = false
    var body: some View {
        OnboardingPage(step: 3) {
            Text("What roles do you want?").font(.cgTitle).foregroundStyle(Cg.text)
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                ForEach(ROLE_TILES, id: \.0) { value, label, icon in
                    let on = chosen.contains(value)
                    Button { chosen = on ? chosen.filter { $0 != value } : chosen + [value] } label: {
                        VStack(alignment: .leading, spacing: 10) {
                            Image(systemName: icon).font(.system(size: 18, weight: .semibold)).foregroundStyle(Cg.accent)
                            Text(label).font(.manrope(13, .bold)).foregroundStyle(Cg.text).multilineTextAlignment(.leading)
                        }.frame(maxWidth: .infinity, minHeight: 76, alignment: .topLeading).padding(14)
                            .background(RoundedRectangle(cornerRadius: Radius.md).fill(on ? Cg.accentSoft : Cg.surface)).overlay(RoundedRectangle(cornerRadius: Radius.md).stroke(on ? Cg.accent : Cg.line, lineWidth: 1))
                    }.buttonStyle(PressStyle()).accessibilityAddTraits(on ? .isSelected : [])
                }
            }
            CgButton("Continue" + (chosen.isEmpty ? "" : " · \(chosen.count) selected"), enabled: !busy) {
                busy = true
                Task { _ = try? await app.prefs.save { $0.categories = chosen }; busy = false; app.go(.onbLocations) }
            }
        }
        .task { chosen = (try? await app.prefs.load().categories) ?? [] }
    }
}

private let POPULAR = ["Bengaluru", "Pune", "Hyderabad", "Mumbai", "Delhi", "Gurugram", "Noida", "Chennai"]

/// S11: city search with chips, remote toggle, anywhere in India.
struct LocationsScreen: View {
    @EnvironmentObject var app: AppState
    @State private var cities: [String] = []
    @State private var all: [String] = []
    @State private var q = ""
    @State private var remote = true
    @State private var anywhere = false
    var body: some View {
        let suggestions = q.count < 2 ? [] : Array(Array(Set(POPULAR + all)).sorted().filter { $0.lowercased().hasPrefix(q.lowercased()) && !cities.contains($0) }.prefix(6))
        OnboardingPage(step: 4) {
            Text("Where do you want to work?").font(.cgTitle).foregroundStyle(Cg.text)
            HStack(spacing: 8) { Image(systemName: "magnifyingglass").foregroundStyle(Cg.text3); TextField("Search a city", text: $q).font(.cgBody) }
                .padding(.horizontal, 14).frame(height: 48).background(RoundedRectangle(cornerRadius: Radius.md).fill(Cg.surface)).overlay(RoundedRectangle(cornerRadius: Radius.md).stroke(Cg.line, lineWidth: 1))
            if !suggestions.isEmpty { FlowLayout { ForEach(suggestions, id: \.self) { s in CgChip("+ \(s)") { toggle(s); q = "" } } } }
            FlowLayout { ForEach(Array(NSOrderedSet(array: cities + POPULAR)) as? [String] ?? [], id: \.self) { c in CgChip(cities.contains(c) ? "\(c) ✕" : c, selected: cities.contains(c)) { toggle(c) } } }
            SwitchRow(title: "Open to remote", hint: "Include remote jobs anywhere in India", isOn: $remote)
            SwitchRow(title: "Anywhere in India", hint: "Show every city, best fits first", isOn: $anywhere)
            CgButton("Continue") { Task { _ = try? await app.prefs.save { $0.cities = cities; $0.remoteOk = remote; $0.anywhere = anywhere }; app.go(.onbLevel) } }
        }
        .task {
            if let p = try? await app.prefs.load() { cities = p.cities; remote = p.remoteOk; anywhere = p.anywhere }
            if let m: Meta = try? await app.api.get("/v1/meta") { all = m.cities.map(\.city).filter { !$0.isEmpty } }
        }
    }
    private func toggle(_ c: String) { cities = cities.contains(c) ? cities.filter { $0 != c } : cities + [c] }
}

private let BANDS = ["Intern", "Fresher", "Junior", "Mid", "Senior", "Lead+"]

/// S12: seniority chips and an optional minimum salary in ₹ LPA.
struct LevelScreen: View {
    @EnvironmentObject var app: AppState
    @State private var chosen: [String] = []
    @State private var lpa = ""
    var body: some View {
        OnboardingPage(step: 5) {
            Text("Your level").font(.cgTitle).foregroundStyle(Cg.text)
            Text("Pick the levels you're open to.").font(.cgBody).foregroundStyle(Cg.text2)
            FlowLayout { ForEach(BANDS, id: \.self) { b in CgChip(b, selected: chosen.contains(b)) { chosen = chosen.contains(b) ? chosen.filter { $0 != b } : chosen + [b] } } }
            CgField("Minimum salary · optional (₹ LPA per year)", text: $lpa, keyboard: .decimalPad).frame(maxWidth: 220)
            Text("Only filters jobs that state a salary. Jobs without one still show.").font(.cgCaption).foregroundStyle(Cg.text3)
            CgButton("Continue") {
                let n = Double(lpa)
                Task { _ = try? await app.prefs.save { $0.seniority = chosen; $0.minSalary = (n ?? 0) > 0 ? Int64((n! * 100000).rounded()) : nil }; app.go(.onbNotify) }
            }
        }
        .task { if let p = try? await app.prefs.load() { chosen = p.seniority; if let m = p.minSalary, m > 0 { let v = Double(m) / 100000; lpa = v.truncatingRemainder(dividingBy: 1) == 0 ? String(Int(v)) : String(v) } } }
    }
}

/// S13: explain the 8 AM push; Allow or Not now.
struct NotificationsScreen: View {
    @EnvironmentObject var app: AppState
    @State private var note = ""
    var body: some View {
        OnboardingPage(step: 6) {
            VStack(spacing: Space.s4) {
                Image(systemName: "bell.fill").font(.system(size: 44)).foregroundStyle(Cg.accent).frame(width: 96, height: 96).background(RoundedRectangle(cornerRadius: 30).fill(Cg.accentSoft))
                Text("New matches at 8 AM").font(.cgTitle).foregroundStyle(Cg.text)
                Text("One quiet push each morning, only when there is something new for you. Never more than one a day.").font(.cgBody).foregroundStyle(Cg.text2).multilineTextAlignment(.center)
            }.frame(maxWidth: .infinity).padding(.top, Space.s8)
            if !note.isEmpty { Banner(note, .warn); CgButton("Continue", kind: .secondary) { app.go(.main) } }
            CgButton("Allow notifications") { finish(true) }
            CgButton("Not now", kind: .text) { finish(false) }
        }
    }
    private func finish(_ allow: Bool) {
        Task {
            _ = try? await app.prefs.save { $0.pushEnabled = allow }
            if allow {
                let granted = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound])) ?? false
                if granted { UIApplication.shared.registerForRemoteNotifications() } else { note = "Notifications are blocked. You can allow them later in Settings." }
            }
            await app.session.loadMe()
            if note.isEmpty { app.go(.main) }
        }
    }
}
