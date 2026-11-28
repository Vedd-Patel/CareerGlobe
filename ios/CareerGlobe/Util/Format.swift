import Foundation

private let isoFull: ISO8601DateFormatter = { let f = ISO8601DateFormatter(); f.formatOptions = [.withInternetDateTime, .withFractionalSeconds]; return f }()
private let isoPlain = ISO8601DateFormatter()
func parseDate(_ iso: String?) -> Date? { guard let s = iso, !s.isEmpty else { return nil }; return isoFull.date(from: s) ?? isoPlain.date(from: s) }

/// "5 minutes ago", "yesterday", "3 days ago", "2 months ago".
func ago(_ iso: String?, now: Date = Date()) -> String {
    guard let t = parseDate(iso) else { return "" }
    let s = t.timeIntervalSince(now), a = abs(s)
    func unit(_ n: Int, _ one: String, _ many: String) -> String { s < 0 ? "\(n) \(n == 1 ? one : many) ago" : "in \(n) \(n == 1 ? one : many)" }
    if a < 60 { return "just now" }
    if a < 3600 { return unit(Int((a / 60).rounded()), "minute", "minutes") }
    if a < 86400 { return unit(Int((a / 3600).rounded()), "hour", "hours") }
    if a < 86400 * 2 { return s < 0 ? "yesterday" : "tomorrow" }
    if a < 86400 * 30 { return unit(Int((a / 86400).rounded()), "day", "days") }
    return unit(max(1, Int((a / (86400 * 30)).rounded())), "month", "months")
}

private func fmt(_ pattern: String) -> DateFormatter { let f = DateFormatter(); f.locale = Locale(identifier: "en_IN"); f.dateFormat = pattern; return f }
func shortDate(_ iso: String?) -> String { parseDate(iso).map { fmt("d MMM").string(from: $0) } ?? "" }
func timeOfDay(_ iso: String?) -> String { parseDate(iso).map { fmt("h:mm a").string(from: $0) } ?? "" }
func updatedLabel(_ iso: String?) -> String {
    guard let d = parseDate(iso) else { return "" }
    return Calendar.current.isDateInToday(d) ? "Updated today \(timeOfDay(iso))" : "Updated \(shortDate(iso))"
}

/// "₹18–24 LPA" from annual rupees, or "" when the posting states none.
func salary(_ min: Int64?, _ max: Int64?) -> String {
    func lpa(_ v: Int64) -> String { v % 100000 == 0 ? String(v / 100000) : String(format: "%.1f", Double(v) / 100000) }
    if let a = min, a > 0, let b = max, b > 0 { return "₹\(lpa(a))–\(lpa(b)) LPA" }
    if let a = min, a > 0 { return "From ₹\(lpa(a)) LPA" }
    if let b = max, b > 0 { return "Up to ₹\(lpa(b)) LPA" }
    return ""
}
func workMode(_ m: String?) -> String { m == "remote" ? "Remote" : m == "hybrid" ? "Hybrid" : m == "onsite" ? "On-site" : "" }
func employmentLabel(_ t: String?) -> String { switch t { case "intern": return "Internship"; case "full_time": return "Full-time"; case "part_time": return "Part-time"; case "contract": return "Contract"; default: return "" } }
/// "2–4 yrs", "3+ yrs", "Fresher", or "" when the job names none.
func yearsLabel(_ min: Int?, _ max: Int?) -> String {
    if min == nil && max == nil { return "" }
    if (max ?? min ?? 0) <= 1 && (min ?? 0) == 0 { return "Fresher" }
    if let a = min, let b = max, a != b { return "\(a)–\(b) yrs" }
    if let a = min, (max == nil || max! >= 60) { return "\(a)+ yrs" }
    return "\(min ?? max ?? 0) yrs"
}
func km(_ d: Double) -> String { d < 1 ? "\(Int((d * 1000).rounded())) m" : d < 10 ? String(format: "%.1f km", d) : "\(Int(d.rounded())) km" }
func statusLabel(_ s: String) -> String { ["saved": "Saved", "applied": "Applied", "interview": "Interview", "offer": "Offer", "rejected": "Rejected", "withdrawn": "Withdrawn"][s] ?? s.capitalized }
