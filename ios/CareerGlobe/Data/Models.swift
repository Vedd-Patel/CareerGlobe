import Foundation

// Shapes of the API's answers (api/openapi.yaml), read leniently (see D).

struct Onboarding: Decodable, Hashable {
    var hasResume = false, profileConfirmed = false, hasPreferences = false
    init() {}
    init(from decoder: Decoder) throws { let c = try D(decoder); hasResume = c.b("has_resume"); profileConfirmed = c.b("profile_confirmed"); hasPreferences = c.b("has_preferences") }
}

struct Me: Decodable {
    var userId: Int64 = 0; var name: String?; var email: String?; var isAdmin = false; var joinedAt: String?
    var onboarding = Onboarding(); var unreadNotifications = 0; var newMatches = 0
    init() {}
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        userId = c.l("user_id"); name = c.so("name"); email = c.so("email"); isAdmin = c.b("is_admin"); joinedAt = c.so("joined_at")
        onboarding = c.obj("onboarding") ?? Onboarding(); unreadNotifications = c.i("unread_notifications"); newMatches = c.i("new_matches")
    }
}

struct MetaCity: Decodable, Hashable {
    var city = "", state: String?, companies = 0
    init(from decoder: Decoder) throws { let c = try D(decoder); city = c.s("city"); state = c.so("state"); companies = c.i("companies") }
}
struct Meta: Decodable {
    var categories: [String] = [], seniority: [String] = [], cities: [MetaCity] = []
    var companies = 0, openJobs = 0; var lastCrawlAt: String?, policyVersion: String?
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        categories = c.arr("categories"); seniority = c.arr("seniority"); cities = c.arr("cities")
        companies = c.i("companies"); openJobs = c.i("open_jobs"); lastCrawlAt = c.so("last_crawl_at"); policyVersion = c.so("policy_version")
    }
}

struct Ticket: Decodable { var ticket = ""; init(from decoder: Decoder) throws { ticket = try D(decoder).s("ticket") } }

struct MatchReasons: Decodable, Hashable {
    var summary = "", skillsHave: [String] = [], skillsMissing: [String] = [], fewSkills = false
    var seniorityInfo = "", location = ""; var parts: [String: Double] = [:]
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        summary = c.s("summary"); skillsHave = c.arr("skills_have"); skillsMissing = c.arr("skills_missing"); fewSkills = c.b("few_skills")
        location = c.s("location"); parts = c.dict("parts")
        struct Sen: Decodable { var info = ""; init(from decoder: Decoder) throws { info = try D(decoder).s("info") } }
        seniorityInfo = (c.obj("seniority") as Sen?)?.info ?? ""
    }
}

struct MatchCard: Decodable, Identifiable, Hashable {
    var jobId: Int64 = 0, title = "", category: String?, cities: [String] = [], workMode: String?, postedAt: String?, firstSeen: String?
    var companyId: Int64 = 0, companyName = "", logoUrl: String?, employmentType: String?, yearsMin: Int?, yearsMax: Int?
    var salaryMin: Int64?, salaryMax: Int64?, score = 0, reasons: MatchReasons?, isNew = false, saved = false
    var id: Int64 { jobId }
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        jobId = c.l("job_id"); title = c.s("title"); category = c.so("category"); cities = c.arr("cities"); workMode = c.so("work_mode")
        postedAt = c.so("posted_at"); firstSeen = c.so("first_seen"); companyId = c.l("company_id"); companyName = c.s("company_name")
        logoUrl = c.so("logo_url"); employmentType = c.so("employment_type"); yearsMin = c.io("years_min"); yearsMax = c.io("years_max")
        salaryMin = c.lo("salary_min"); salaryMax = c.lo("salary_max"); score = c.i("score"); reasons = c.obj("reasons"); isNew = c.b("new"); saved = c.b("saved")
    }
}
struct MatchList: Decodable { var items: [MatchCard] = []; init(from decoder: Decoder) throws { items = try D(decoder).arr("items") } }

struct Pin: Decodable, Identifiable, Hashable {
    var companyId: Int64 = 0, name = "", slug = "", type: String?, logoUrl: String?, locationId: Int64 = 0
    var city: String?, state: String?, isHq = false, address: String?, lat = 0.0, lon = 0.0, openJobs = 0, matches = 0
    var id: Int64 { locationId }
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        companyId = c.l("company_id"); name = c.s("name"); slug = c.s("slug"); type = c.so("type"); logoUrl = c.so("logo_url"); locationId = c.l("location_id")
        city = c.so("city"); state = c.so("state"); isHq = c.b("is_hq"); address = c.so("address"); lat = c.d("lat"); lon = c.d("lon")
        openJobs = c.i("open_jobs"); matches = c.i("matches")
    }
}
struct PinsResponse: Decodable {
    var mode = "pins", items: [Pin] = [], updatedAt: String?
    init(from decoder: Decoder) throws { let c = try D(decoder); mode = c.s("mode", "pins"); items = c.arr("items"); updatedAt = c.so("updated_at") }
}

struct CompanyRef: Decodable, Hashable, Identifiable {
    var id: Int64 = 0, name = "", slug = "", type: String?, logoUrl: String?
    init() {}
    init(from decoder: Decoder) throws { let c = try D(decoder); id = c.l("id"); name = c.s("name"); slug = c.s("slug"); type = c.so("type"); logoUrl = c.so("logo_url") }
}
struct CompanyRow: Decodable, Identifiable, Hashable {
    var id: Int64 = 0, name = "", slug = "", type: String?, logoUrl: String?, city: String?, address: String?, openJobs = 0, matches = 0, distanceKm: Double?
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        id = c.l("id"); name = c.s("name"); slug = c.s("slug"); type = c.so("type"); logoUrl = c.so("logo_url"); city = c.so("city"); address = c.so("address")
        openJobs = c.i("open_jobs"); matches = c.i("matches"); distanceKm = c.dopt("distance_km")
    }
}
struct CompanyList: Decodable { var items: [CompanyRow] = []; init(from decoder: Decoder) throws { items = try D(decoder).arr("items") } }
struct SavedCompany: Decodable, Identifiable, Hashable {
    var id: Int64 = 0, name = "", logoUrl: String?, openJobs = 0
    init(from decoder: Decoder) throws { let c = try D(decoder); id = c.l("id"); name = c.s("name"); logoUrl = c.so("logo_url"); openJobs = c.i("open_jobs") }
}
struct SavedCompanies: Decodable { var items: [SavedCompany] = []; init(from decoder: Decoder) throws { items = try D(decoder).arr("items") } }

struct SearchCity: Decodable, Hashable { var city: String?, companies = 0, lat = 0.0, lon = 0.0
    init(from decoder: Decoder) throws { let c = try D(decoder); city = c.so("city"); companies = c.i("companies"); lat = c.d("lat"); lon = c.d("lon") } }
struct JobRef: Decodable, Identifiable, Hashable {
    var id: Int64 = 0, title = "", cities: [String] = [], workMode: String?, companyId: Int64 = 0, companyName = "", logoUrl: String?, score: Int?
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        id = c.l("id"); title = c.s("title"); cities = c.arr("cities"); workMode = c.so("work_mode"); companyId = c.l("company_id")
        companyName = c.s("company_name"); logoUrl = c.so("logo_url"); score = c.io("score")
    }
}
struct SearchResults: Decodable {
    var companies: [CompanyRef] = [], jobs: [JobRef] = [], cities: [SearchCity] = []
    init(from decoder: Decoder) throws { let c = try D(decoder); companies = c.arr("companies"); jobs = c.arr("jobs"); cities = c.arr("cities") }
}

struct CompanyLocation: Decodable, Hashable, Identifiable {
    var id: Int64 = 0, city: String?, state: String?, isHq = false, geoApproximate = false, address: String?, lat = 0.0, lon = 0.0
    /// office = the building, area = its tech park, city = the city centre
    var geoPrecision = "city", placeName: String?
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        id = c.l("id"); city = c.so("city"); state = c.so("state"); isHq = c.b("is_hq"); geoApproximate = c.b("geo_approximate"); address = c.so("address"); lat = c.d("lat"); lon = c.d("lon")
        geoPrecision = c.s("geo_precision", "city"); placeName = c.so("place_name")
    }
}
struct OpenJob: Decodable, Identifiable, Hashable {
    var id: Int64 = 0, title = "", category: String?, seniority: String?, cities: [String] = [], workMode: String?, firstSeen: String?
    var employmentType: String?, yearsMin: Int?, yearsMax: Int?, salaryMin: Int64?, salaryMax: Int64?, score: Int?
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        id = c.l("id"); title = c.s("title"); category = c.so("category"); seniority = c.so("seniority"); cities = c.arr("cities"); workMode = c.so("work_mode")
        firstSeen = c.so("first_seen"); employmentType = c.so("employment_type"); yearsMin = c.io("years_min"); yearsMax = c.io("years_max")
        salaryMin = c.lo("salary_min"); salaryMax = c.lo("salary_max"); score = c.io("score")
    }
}
struct CompanyDetail: Decodable {
    var id: Int64 = 0, name = "", slug = "", website: String?, logoUrl: String?, type: String?, stage: String?, sizeBand: String?, industry: String?
    var description: String?, careersUrl: String?, lastCheckedAt: String?, saved = false
    var locations: [CompanyLocation] = [], openJobs: [OpenJob] = [], openTotal = 0
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        id = c.l("id"); name = c.s("name"); slug = c.s("slug"); website = c.so("website"); logoUrl = c.so("logo_url"); type = c.so("type"); stage = c.so("stage")
        sizeBand = c.so("size_band"); industry = c.so("industry"); description = c.so("description"); careersUrl = c.so("careers_url")
        lastCheckedAt = c.so("last_checked_at"); saved = c.b("saved"); locations = c.arr("locations"); openJobs = c.arr("open_jobs"); openTotal = c.i("open_total")
    }
}

struct JobApplicationRef: Decodable, Hashable {
    var id: Int64 = 0, status = "saved", dontAsk = false
    init(id: Int64, status: String, dontAsk: Bool) { self.id = id; self.status = status; self.dontAsk = dontAsk }
    init(from decoder: Decoder) throws { let c = try D(decoder); id = c.l("id"); status = c.s("status", "saved"); dontAsk = c.b("dont_ask") }
}
struct JobMatch: Decodable { var score = 0, reasons: MatchReasons?
    init(from decoder: Decoder) throws { let c = try D(decoder); score = c.i("score"); reasons = c.obj("reasons") } }
struct JobDetail: Decodable {
    var id: Int64 = 0, title = "", category: String?, seniority: String?, descriptionExcerpt = "", cities: [String] = [], workMode: String?
    var salaryMin: Int64?, salaryMax: Int64?, applyUrl = "", postedAt: String?, firstSeen: String?, lastVerified: String?, closedAt: String?
    var status = "open", company = CompanyRef(), match: JobMatch?, application: JobApplicationRef?, similar: [JobRef] = []
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        id = c.l("id"); title = c.s("title"); category = c.so("category"); seniority = c.so("seniority"); descriptionExcerpt = c.s("description_excerpt")
        cities = c.arr("cities"); workMode = c.so("work_mode"); salaryMin = c.lo("salary_min"); salaryMax = c.lo("salary_max"); applyUrl = c.s("apply_url")
        postedAt = c.so("posted_at"); firstSeen = c.so("first_seen"); lastVerified = c.so("last_verified"); closedAt = c.so("closed_at")
        status = c.s("status", "open"); company = c.obj("company") ?? CompanyRef(); match = c.obj("match"); application = c.obj("application"); similar = c.arr("similar")
    }
}

struct ApplicationCard: Decodable, Identifiable, Hashable {
    var id: Int64 = 0, jobId: Int64 = 0, status = "saved", appliedAt: String?, notes = "", nextStep: String?, nextStepAt: String?, dontAsk = false
    var updatedAt: String?, title = "", jobStatus = "open", jobClosedAt: String?, cities: [String] = [], workMode: String?, applyUrl: String?
    var companyId: Int64 = 0, companyName = "", logoUrl: String?
    init() {}
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        id = c.l("id"); jobId = c.l("job_id"); status = c.s("status", "saved"); appliedAt = c.so("applied_at"); notes = c.s("notes"); nextStep = c.so("next_step")
        nextStepAt = c.so("next_step_at"); dontAsk = c.b("dont_ask"); updatedAt = c.so("updated_at"); title = c.s("title"); jobStatus = c.s("job_status", "open")
        jobClosedAt = c.so("job_closed_at"); cities = c.arr("cities"); workMode = c.so("work_mode"); applyUrl = c.so("apply_url")
        companyId = c.l("company_id"); companyName = c.s("company_name"); logoUrl = c.so("logo_url")
    }
}
struct ApplicationList: Decodable { var items: [ApplicationCard] = []; init(from decoder: Decoder) throws { items = try D(decoder).arr("items") } }
struct ApplicationEvent: Decodable, Identifiable, Hashable { var id: Int64 = 0, toStatus = "", at: String?, note: String?
    init(from decoder: Decoder) throws { let c = try D(decoder); id = c.l("id"); toStatus = c.s("to_status"); at = c.so("at"); note = c.so("note") } }
struct InterviewRound: Decodable, Identifiable, Hashable { var id: Int64 = 0, at: String?, kind = "", notes = ""
    init(from decoder: Decoder) throws { let c = try D(decoder); id = c.l("id"); at = c.so("at"); kind = c.s("kind"); notes = c.s("notes") } }
struct ApplicationDetail: Decodable {
    var application = ApplicationCard(), events: [ApplicationEvent] = [], rounds: [InterviewRound] = []
    init(from decoder: Decoder) throws { let c = try D(decoder); application = c.obj("application") ?? ApplicationCard(); events = c.arr("events"); rounds = c.arr("rounds") }
}
struct AppStats: Decodable {
    var saved = 0, applied = 0, interview = 0, offer = 0, rejected = 0, withdrawn = 0, responseRate: Double?
    init() {}
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        saved = c.i("saved"); applied = c.i("applied"); interview = c.i("interview"); offer = c.i("offer"); rejected = c.i("rejected"); withdrawn = c.i("withdrawn"); responseRate = c.dopt("response_rate")
    }
    func count(_ s: String) -> Int { switch s { case "saved": return saved; case "applied": return applied; case "interview": return interview; case "offer": return offer; case "rejected": return rejected; default: return withdrawn } }
}
struct AppRef: Decodable { var id: Int64 = 0, status = "saved", dontAsk = false
    init(from decoder: Decoder) throws { let c = try D(decoder); id = c.l("id"); status = c.s("status", "saved"); dontAsk = c.b("dont_ask") } }

struct Profile: Decodable {
    var skills: [String] = [], titles: [String] = [], yearsExp: Double?, currentCity: String?, education: [String] = [], confirmedAt: String?
    init() {}
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        skills = c.arr("skills"); titles = c.arr("titles"); yearsExp = c.dopt("years_exp"); currentCity = c.so("current_city"); education = c.arr("education"); confirmedAt = c.so("confirmed_at")
    }
}
struct Preferences: Decodable {
    var categories: [String] = [], cities: [String] = [], anywhere = false, remoteOk = true, seniority: [String] = []
    var minSalary: Int64?, pushTime = "08:00", pushEnabled = false, theme = "light", saved = false
    init() {}
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        categories = c.arr("categories"); cities = c.arr("cities"); anywhere = c.b("anywhere"); remoteOk = c.b("remote_ok", true); seniority = c.arr("seniority")
        minSalary = c.lo("min_salary"); pushTime = c.s("push_time", "08:00"); pushEnabled = c.b("push_enabled"); theme = c.s("theme", "light"); saved = c.b("saved")
    }
}
struct AppNotification: Decodable, Identifiable, Hashable {
    var id: Int64 = 0, kind = "system", title = "", body = "", link: String?, createdAt: String?, readAt: String?
    init(from decoder: Decoder) throws {
        let c = try D(decoder)
        id = c.l("id"); kind = c.s("kind", "system"); title = c.s("title"); body = c.s("body"); link = c.so("link"); createdAt = c.so("created_at"); readAt = c.so("read_at")
    }
}
struct NotificationList: Decodable { var items: [AppNotification] = []; init(from decoder: Decoder) throws { items = try D(decoder).arr("items") } }
struct ResumeInfo: Decodable {
    var uploaded = false, originalName: String?, sizeBytes: Int64 = 0, uploadedAt: String?, consentText = ""
    init() {}
    init(from decoder: Decoder) throws { let c = try D(decoder); uploaded = c.b("uploaded"); originalName = c.so("original_name"); sizeBytes = c.l("size_bytes"); uploadedAt = c.so("uploaded_at"); consentText = c.s("consent_text") }
}
struct ConsentItem: Decodable, Hashable { var policyVersion = "", acceptedAt: String?
    init(from decoder: Decoder) throws { let c = try D(decoder); policyVersion = c.s("policy_version"); acceptedAt = c.so("accepted_at") } }
struct Consents: Decodable {
    var consentText = "", items: [ConsentItem] = []
    init() {}
    init(from decoder: Decoder) throws { let c = try D(decoder); consentText = c.s("consent_text"); items = c.arr("items") }
}
