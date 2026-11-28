import SwiftUI

enum BtnKind { case primary, secondary, text, danger }

/// Pill button, 48 pt tall, with instant press feedback.
struct CgButton: View {
    var title: String, kind: BtnKind = .primary, enabled = true, loading = false, icon: String? = nil, block = true
    var action: () -> Void
    init(_ title: String, kind: BtnKind = .primary, enabled: Bool = true, loading: Bool = false, icon: String? = nil, block: Bool = true, action: @escaping () -> Void) {
        self.title = title; self.kind = kind; self.enabled = enabled; self.loading = loading; self.icon = icon; self.block = block; self.action = action
    }
    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if loading { ProgressView().tint(fg) }
                else {
                    if let icon { Image(systemName: icon).font(.system(size: 15, weight: .semibold)) }
                    Text(title).font(.cgBodyStrong)
                }
            }
            .foregroundStyle(fg).frame(maxWidth: block ? .infinity : nil, minHeight: 48).padding(.horizontal, 20)
            .background(Capsule().fill(bg))
            .overlay(Capsule().stroke(border, lineWidth: 1))
        }
        .buttonStyle(PressStyle())
        .disabled(!enabled || loading).opacity(enabled ? 1 : 0.5)
    }
    private var fg: Color { switch kind { case .primary: return Cg.onAccent; case .secondary: return Cg.text; case .danger: return Cg.rejected; case .text: return Cg.accent } }
    private var bg: Color { switch kind { case .primary: return Cg.accent; case .secondary, .danger: return Cg.surface; case .text: return .clear } }
    private var border: Color { switch kind { case .secondary, .danger: return Cg.line; default: return .clear } }
}

struct PressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.scaleEffect(configuration.isPressed ? 0.97 : 1).opacity(configuration.isPressed ? 0.85 : 1).animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}

/// Labelled single-line field, 52 pt tall, rounded 12, 1 pt border.
struct CgField: View {
    var label: String, text: Binding<String>, placeholder = "", secure = false, mono = false, multiline = false
    var keyboard: UIKeyboardType = .default, caps: TextInputAutocapitalization = .never
    init(_ label: String, text: Binding<String>, placeholder: String = "", secure: Bool = false, mono: Bool = false, multiline: Bool = false, keyboard: UIKeyboardType = .default, caps: TextInputAutocapitalization = .never) {
        self.label = label; self.text = text; self.placeholder = placeholder; self.secure = secure; self.mono = mono; self.multiline = multiline; self.keyboard = keyboard; self.caps = caps
    }
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if !label.isEmpty { Text(label).font(.cgCaption).foregroundStyle(Cg.text2) }
            Group {
                if secure { SecureField(placeholder, text: text) }
                else if multiline { TextField(placeholder, text: text, axis: .vertical).lineLimit(3...8) }
                else { TextField(placeholder, text: text) }
            }
            .font(mono ? .cgHeading : .cgBody).foregroundStyle(Cg.text).keyboardType(keyboard).textInputAutocapitalization(caps).autocorrectionDisabled()
            .padding(.horizontal, 16).padding(.vertical, 14).frame(minHeight: multiline ? 96 : 52, alignment: multiline ? .topLeading : .leading)
            .background(RoundedRectangle(cornerRadius: Radius.md).fill(Cg.surface))
            .overlay(RoundedRectangle(cornerRadius: Radius.md).stroke(Cg.line, lineWidth: 1))
        }
    }
}

/// A selectable pill, used for filters and tags.
struct CgChip: View {
    var text: String, selected = false, icon: String? = nil, action: (() -> Void)? = nil
    init(_ text: String, selected: Bool = false, icon: String? = nil, action: (() -> Void)? = nil) { self.text = text; self.selected = selected; self.icon = icon; self.action = action }
    var body: some View {
        let content = HStack(spacing: 6) {
            if let icon { Image(systemName: icon).font(.system(size: 12, weight: .semibold)) }
            Text(text).font(.manrope(13, .semibold))
        }
        .foregroundStyle(selected ? Cg.accentStrong : Cg.text).padding(.horizontal, 14).padding(.vertical, 8)
        .background(Capsule().fill(selected ? Cg.accentSoft : Cg.surface))
        .overlay(Capsule().stroke(selected ? Cg.accent : Cg.line, lineWidth: 1))
        if let action { Button(action: action) { content }.buttonStyle(PressStyle()) } else { content }
    }
}

extension View {
    /// Flat bordered card.
    func cgCard(padding: CGFloat = Space.s4) -> some View {
        self.padding(padding).frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: Radius.lg).fill(Cg.surface))
            .overlay(RoundedRectangle(cornerRadius: Radius.lg).stroke(Cg.line, lineWidth: 1))
    }
}

enum BannerKind { case err, warn, ok, info }
struct Banner: View {
    var text: String, kind: BannerKind = .info
    init(_ text: String, _ kind: BannerKind = .info) { self.text = text; self.kind = kind }
    var body: some View {
        let (bg, fg): (Color, Color) = { switch kind { case .err: return (Cg.rejectedSoft, Cg.rejected); case .warn: return (Cg.interviewSoft, Cg.interview); case .ok: return (Cg.offerSoft, Cg.offer); case .info: return (Cg.appliedSoft, Cg.applied) } }()
        Text(text).font(.cgBody).foregroundStyle(fg).padding(Space.s3).frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: Radius.md).fill(bg))
    }
}

/// Company logo from its own site, falling back to a lettered badge (also while loading and on error).
struct LogoView: View {
    var url: String? = nil
    var name: String
    var size: CGFloat = 44
    var body: some View {
        let shape = RoundedRectangle(cornerRadius: size * 0.24)
        let badge = ZStack { shape.fill(Cg.accentSoft); Text(String(name.trimmingCharacters(in: .whitespaces).prefix(1)).uppercased()).font(.manrope(size * 0.4, .semibold)).foregroundStyle(Cg.accentStrong) }
        Group {
            if let url, let u = URL(string: url), !url.isEmpty {
                AsyncImage(url: u) { phase in
                    if let img = phase.image { img.resizable().scaledToFit().padding(size * 0.1).background(Color.white).clipShape(shape).overlay(shape.stroke(Cg.line, lineWidth: 1)) }
                    else { badge }
                }
            } else { badge }
        }.frame(width: size, height: size)
    }
}

/// Match score ring: arc in the score's band colour with the number inside.
struct ScoreRing: View {
    var score: Int, size: CGFloat = 48
    var body: some View {
        ZStack {
            Circle().stroke(Cg.line, lineWidth: 4)
            Circle().trim(from: 0, to: CGFloat(min(max(score, 0), 100)) / 100).stroke(Cg.score(score), style: StrokeStyle(lineWidth: 4, lineCap: .round)).rotationEffect(.degrees(-90))
            Text("\(score)").font(.manrope(size * 0.32, .bold)).foregroundStyle(Cg.score(score))
        }.frame(width: size, height: size)
    }
}

struct StatusPill: View {
    var status: String
    var body: some View {
        Text(statusLabel(status)).font(.cgCaption).foregroundStyle(Cg.status(status)).padding(.horizontal, 10).padding(.vertical, 4).background(Capsule().fill(Cg.statusSoft(status)))
    }
}

struct Skeleton: View {
    var height: CGFloat = 16, width: CGFloat? = nil
    @State private var on = false
    var body: some View {
        RoundedRectangle(cornerRadius: Radius.sm).fill(Cg.skeleton).frame(width: width, height: height).frame(maxWidth: width == nil ? .infinity : nil, alignment: .leading)
            .opacity(on ? 1 : 0.55).onAppear { withAnimation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true)) { on = true } }
    }
}
struct SkeletonCards: View {
    var count = 4
    var body: some View {
        VStack(spacing: Space.s3) {
            ForEach(0..<count, id: \.self) { _ in
                VStack(alignment: .leading, spacing: 10) {
                    HStack(spacing: 12) { RoundedRectangle(cornerRadius: 10).fill(Cg.skeleton).frame(width: 44, height: 44); VStack(alignment: .leading, spacing: 8) { Skeleton(width: 160); Skeleton(height: 12, width: 100) } }
                    Skeleton(height: 12)
                }.cgCard()
            }
        }
    }
}

struct EmptyStateView<Action: View>: View {
    var title: String, text: String, icon: String
    @ViewBuilder var action: () -> Action
    var body: some View {
        VStack(spacing: Space.s3) {
            Image(systemName: icon).font(.system(size: 26, weight: .semibold)).foregroundStyle(Cg.accent).frame(width: 64, height: 64).background(Circle().fill(Cg.accentSoft))
            Text(title).font(.cgHeading).foregroundStyle(Cg.text).multilineTextAlignment(.center)
            Text(text).font(.cgBody).foregroundStyle(Cg.text2).multilineTextAlignment(.center)
            action()
        }.frame(maxWidth: .infinity).padding(Space.s8)
    }
}
extension EmptyStateView where Action == EmptyView {
    init(title: String, text: String, icon: String) { self.init(title: title, text: text, icon: icon, action: { EmptyView() }) }
}

/// Wraps its children onto new lines.
struct FlowLayout: Layout {
    var spacing: CGFloat = 8
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize { layout(proposal.width ?? 0, subviews).size }
    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (i, p) in layout(bounds.width, subviews).points.enumerated() { subviews[i].place(at: CGPoint(x: bounds.minX + p.x, y: bounds.minY + p.y), proposal: .unspecified) }
    }
    private func layout(_ width: CGFloat, _ subviews: Subviews) -> (points: [CGPoint], size: CGSize) {
        var pts: [CGPoint] = [], x: CGFloat = 0, y: CGFloat = 0, rowH: CGFloat = 0, maxX: CGFloat = 0
        for s in subviews {
            let sz = s.sizeThatFits(.unspecified)
            if x + sz.width > width && x > 0 { x = 0; y += rowH + spacing; rowH = 0 }
            pts.append(CGPoint(x: x, y: y)); x += sz.width + spacing; rowH = max(rowH, sz.height); maxX = max(maxX, x - spacing)
        }
        return (pts, CGSize(width: maxX, height: y + rowH))
    }
}

/// A segmented control: one option selected, like the web app's `.segs`.
struct Segments: View {
    var options: [(String, String)], selected: String, onSelect: (String) -> Void
    var body: some View {
        HStack(spacing: 0) {
            ForEach(options, id: \.0) { id, label in
                Button { onSelect(id) } label: {
                    Text(label).font(.manrope(13, .semibold)).foregroundStyle(id == selected ? Cg.text : Cg.text2).frame(maxWidth: .infinity, minHeight: 36)
                        .background(Capsule().fill(id == selected ? Cg.surface : .clear))
                }.buttonStyle(PressStyle())
            }
        }.padding(3).background(Capsule().fill(Cg.raised))
    }
}

struct SectionLabel: View { var text: String; var body: some View { Text(text.uppercased()).font(.cgCaption).foregroundStyle(Cg.text2).padding(.top, 8) } }

/// A settings-style row with a title, a hint and a switch.
struct SwitchRow: View {
    var title: String, hint: String, isOn: Binding<Bool>
    var body: some View {
        Toggle(isOn: isOn) { VStack(alignment: .leading, spacing: 2) { Text(title).font(.cgBodyStrong).foregroundStyle(Cg.text); Text(hint).font(.cgCaption).foregroundStyle(Cg.text3) } }
            .tint(Cg.accent).cgCard()
    }
}

/// Editable chips: tap ✕ to remove, type and press return to add.
struct ChipEditor: View {
    var label: String, items: Binding<[String]>, placeholder: String, max = 100
    @State private var text = ""
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(label.uppercased()).font(.cgCaption).foregroundStyle(Cg.text2)
            FlowLayout { ForEach(items.wrappedValue, id: \.self) { it in
                HStack(spacing: 4) { Text(it).font(.manrope(13, .semibold)); Button { items.wrappedValue.removeAll { $0 == it } } label: { Image(systemName: "xmark").font(.system(size: 11, weight: .bold)) }.accessibilityLabel("Remove \(it)") }
                    .foregroundStyle(Cg.accentStrong).padding(.leading, 12).padding(.trailing, 8).padding(.vertical, 6).background(Capsule().fill(Cg.accentSoft))
            } }
            HStack {
                TextField(placeholder, text: $text).font(.cgBody).submitLabel(.done).onSubmit(add)
                Button(action: add) { Image(systemName: "plus").foregroundStyle(Cg.accent) }.accessibilityLabel("Add")
            }.padding(.horizontal, 14).frame(minHeight: 48).background(RoundedRectangle(cornerRadius: Radius.md).fill(Cg.surface)).overlay(RoundedRectangle(cornerRadius: Radius.md).stroke(Cg.line, lineWidth: 1))
        }
    }
    private func add() {
        let t = text.trimmingCharacters(in: .whitespaces)
        if !t.isEmpty, !items.wrappedValue.contains(where: { $0.caseInsensitiveCompare(t) == .orderedSame }), items.wrappedValue.count < max { items.wrappedValue.append(t) }
        text = ""
    }
}

/// Years stepper: − and + step by whole years; the middle number can also be typed.
struct YearsStepper: View {
    @Binding var years: Double
    @State private var text = ""
    var body: some View {
        HStack(spacing: 12) {
            stepper("minus", "Fewer years") { years = Swift.max(0, years.rounded(.up) - 1) }
            TextField("0", text: $text).keyboardType(.decimalPad).multilineTextAlignment(.center).font(.cgNumeric).frame(width: 84, height: 48)
                .background(RoundedRectangle(cornerRadius: Radius.md).fill(Cg.surface)).overlay(RoundedRectangle(cornerRadius: Radius.md).stroke(Cg.line, lineWidth: 1))
                .onChange(of: text) { _, v in if let d = Double(v) { years = (min(60, Swift.max(0, d)) * 10).rounded() / 10 } }
            stepper("plus", "More years") { years = min(60, years.rounded(.down) + 1) }
            Text(years == 1 ? "year" : "years").font(.cgBody).foregroundStyle(Cg.text2)
        }
        .onAppear { text = fmt(years) }.onChange(of: years) { _, v in if Double(text) != v { text = fmt(v) } }
    }
    private func fmt(_ v: Double) -> String { v.truncatingRemainder(dividingBy: 1) == 0 ? String(Int(v)) : String(v) }
    private func stepper(_ icon: String, _ label: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) { Image(systemName: icon).font(.system(size: 16, weight: .bold)).foregroundStyle(Cg.text).frame(width: 48, height: 48).background(Circle().fill(Cg.surface)).overlay(Circle().stroke(Cg.line, lineWidth: 1)) }
            .buttonStyle(PressStyle()).accessibilityLabel(label)
    }
}

/// The CareerGlobe dot: light lime to forest green.
struct BrandMark: View {
    var size: CGFloat = 64
    var body: some View { Circle().fill(RadialGradient(colors: [Color(hex: 0xA6E35A), Color(hex: 0x1B7A4B)], center: .center, startRadius: 0, endRadius: size / 1.6)).frame(width: size, height: size) }
}

/// A page with a scrolling column and the app background.
struct PageScroll<Content: View>: View {
    var spacing: CGFloat = Space.s4
    @ViewBuilder var content: () -> Content
    var body: some View {
        ScrollView { VStack(alignment: .leading, spacing: spacing) { content() }.padding(.horizontal, Space.s4).padding(.vertical, Space.s2).frame(maxWidth: .infinity, alignment: .leading) }
            .background(Cg.bg.ignoresSafeArea())
    }
}

/// A job card: score ring, title, company line, tags for type, experience and pay, the one-line reason.
struct JobCardData: Identifiable {
    var jobId: Int64, title: String, companyName = "", logoUrl: String? = nil, cities: [String] = [], workMode: String? = nil, firstSeen: String? = nil
    var score: Int? = nil, reason: String? = nil, isNew = false, saved = false, closed = false
    var employmentType: String? = nil, yearsMin: Int? = nil, yearsMax: Int? = nil, salaryMin: Int64? = nil, salaryMax: Int64? = nil
    var id: Int64 { jobId }
    init(jobId: Int64, title: String, companyName: String = "", logoUrl: String? = nil, cities: [String] = [], workMode: String? = nil, firstSeen: String? = nil, score: Int? = nil, reason: String? = nil, isNew: Bool = false, saved: Bool = false, closed: Bool = false, employmentType: String? = nil, yearsMin: Int? = nil, yearsMax: Int? = nil, salaryMin: Int64? = nil, salaryMax: Int64? = nil) {
        self.jobId = jobId; self.title = title; self.companyName = companyName; self.logoUrl = logoUrl; self.cities = cities; self.workMode = workMode; self.firstSeen = firstSeen; self.score = score; self.reason = reason; self.isNew = isNew; self.saved = saved; self.closed = closed; self.employmentType = employmentType; self.yearsMin = yearsMin; self.yearsMax = yearsMax; self.salaryMin = salaryMin; self.salaryMax = salaryMax
    }
    init(_ m: MatchCard) { self.init(jobId: m.jobId, title: m.title, companyName: m.companyName, logoUrl: m.logoUrl, cities: m.cities, workMode: m.workMode, firstSeen: m.firstSeen, score: m.score, reason: m.reasons?.summary, isNew: m.isNew, saved: m.saved, employmentType: m.employmentType, yearsMin: m.yearsMin, yearsMax: m.yearsMax, salaryMin: m.salaryMin, salaryMax: m.salaryMax) }
}

struct JobCard: View {
    var job: JobCardData, onSave: (() -> Void)? = nil
    var body: some View {
        let whereText = (Array(job.cities.prefix(2)) + [workMode(job.workMode)]).filter { !$0.isEmpty }.joined(separator: " · ")
        let tags = [employmentLabel(job.employmentType), yearsLabel(job.yearsMin, job.yearsMax), salary(job.salaryMin, job.salaryMax)].filter { !$0.isEmpty }
        HStack(alignment: .top, spacing: 12) {
            if let s = job.score { ScoreRing(score: s, size: 44) }
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 8) {
                    Text(job.title).font(.manrope(16, .semibold)).foregroundStyle(Cg.text).lineLimit(2)
                    if job.isNew { Text("NEW").font(.manrope(10, .bold)).foregroundStyle(Cg.onAccent).padding(.horizontal, 6).padding(.vertical, 2).background(RoundedRectangle(cornerRadius: Radius.xs).fill(Cg.accent)) }
                }
                HStack(spacing: 8) {
                    if !job.companyName.isEmpty { LogoView(url: job.logoUrl, name: job.companyName, size: 20) }
                    Text([job.companyName, whereText.isEmpty ? "India" : whereText, ago(job.firstSeen)].filter { !$0.isEmpty }.joined(separator: " · ")).font(.cgCaption).foregroundStyle(Cg.text2).lineLimit(1)
                }
                if !tags.isEmpty { FlowLayout(spacing: 6) { ForEach(tags, id: \.self) { t in Text(t).font(.manrope(11, .semibold)).foregroundStyle(Cg.text2).padding(.horizontal, 8).padding(.vertical, 2).background(RoundedRectangle(cornerRadius: 6).fill(Cg.raised)).overlay(RoundedRectangle(cornerRadius: 6).stroke(Cg.line.opacity(0.7), lineWidth: 1)) } } }
                if let r = job.reason, !r.isEmpty { Text(r).font(.cgCaption).foregroundStyle(Cg.text3) }
            }
            Spacer(minLength: 0)
            if let onSave {
                Button(action: onSave) { Image(systemName: job.saved ? "bookmark.fill" : "bookmark").foregroundStyle(job.saved ? Cg.accent : Cg.text2).frame(width: 40, height: 40).background(Circle().fill(job.saved ? Cg.accentSoft : Cg.surface)).overlay(Circle().stroke(job.saved ? .clear : Cg.line, lineWidth: 1)) }
                    .buttonStyle(PressStyle()).accessibilityLabel(job.saved ? "Saved" : "Save job")
            }
        }.cgCard().opacity(job.closed ? 0.7 : 1)
    }
}
