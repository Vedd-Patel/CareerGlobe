import Foundation

/// Filter state for the globe and matches (S14 chips, S16 sheet), turned into API query parameters.
struct Filters: Equatable {
    var category = "", type = "", posted = "", exp = ""
    var remote = false, hiring = false, matches = false
    var employment: [String] = []
    var minSalaryLpa = 0

    var activeCount: Int {
        [!category.isEmpty, remote, !type.isEmpty, !posted.isEmpty, hiring, matches, !employment.isEmpty, !exp.isEmpty, minSalaryLpa > 0].filter { $0 }.count
    }

    func jobTypeQuery() -> [String: Any?] {
        let band = EXPERIENCE.first { $0.id == exp }
        return [
            "employment": employment.joined(separator: ","),
            "exp_min": band.map { String($0.min) } ?? "", "exp_max": band.map { String($0.max) } ?? "",
            "min_salary": minSalaryLpa > 0 ? String(minSalaryLpa * 100_000) : ""
        ]
    }
    func query() -> [String: Any?] {
        var q: [String: Any?] = ["category": category, "remote": remote, "type": type, "posted": posted, "hiring": hiring, "matches": matches]
        q.merge(jobTypeQuery()) { a, _ in a }
        return q
    }
}

struct Choice: Identifiable, Hashable { let id: String, label: String }
struct Band: Identifiable, Hashable { let id: String, label: String, min: Int, max: Int }

let EMPLOYMENT = [Choice(id: "intern", label: "Internship"), Choice(id: "full_time", label: "Full-time"), Choice(id: "part_time", label: "Part-time"), Choice(id: "contract", label: "Contract")]
/// A job passes a band when the years it asks for meet it (or it asks for none).
let EXPERIENCE = [Band(id: "fresher", label: "Fresher", min: 0, max: 1), Band(id: "1-3", label: "1–3 years", min: 1, max: 3), Band(id: "3-5", label: "3–5 years", min: 3, max: 5),
                  Band(id: "5-8", label: "5–8 years", min: 5, max: 8), Band(id: "8+", label: "8+ years", min: 8, max: 60)]
let SALARY_LPA = [5, 10, 15, 25, 40]
let CATEGORIES = ["Software Engineering", "Hardware & Semiconductor", "Design", "Product", "Data & AI", "QA & Testing", "DevOps & IT", "Sales", "Marketing", "Operations", "Finance", "Customer Support"]

/// Pin class: matching jobs > hiring > not hiring.
func pinKind(matches: Int, openJobs: Int) -> String { matches > 0 ? "match" : openJobs > 0 ? "hiring" : "idle" }
