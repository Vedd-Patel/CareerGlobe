package com.careerglobe.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Shapes of the API's answers (api/openapi.yaml). Every field has a default so a missing or
// null value never crashes the app.

@Serializable data class Onboarding(
    @SerialName("has_resume") val hasResume: Boolean = false,
    @SerialName("profile_confirmed") val profileConfirmed: Boolean = false,
    @SerialName("has_preferences") val hasPreferences: Boolean = false
)

@Serializable data class Me(
    @SerialName("user_id") val userId: Long = 0,
    val name: String? = null,
    val email: String? = null,
    @SerialName("is_admin") val isAdmin: Boolean = false,
    @SerialName("joined_at") val joinedAt: String? = null,
    val onboarding: Onboarding = Onboarding(),
    @SerialName("unread_notifications") val unreadNotifications: Int = 0,
    @SerialName("new_matches") val newMatches: Int = 0
)

@Serializable data class MetaCity(val city: String = "", val state: String? = null, val companies: Int = 0)

@Serializable data class Meta(
    val categories: List<String> = emptyList(),
    val seniority: List<String> = emptyList(),
    val cities: List<MetaCity> = emptyList(),
    val companies: Int = 0,
    @SerialName("open_jobs") val openJobs: Int = 0,
    @SerialName("last_crawl_at") val lastCrawlAt: String? = null,
    @SerialName("policy_version") val policyVersion: String? = null
)

@Serializable data class Ticket(val ticket: String = "")

@Serializable data class MatchReasonsSeniority(
    val job: String = "", val you: String = "", val fit: String = "", val info: String = ""
)

@Serializable data class MatchReasons(
    val summary: String = "",
    @SerialName("skills_have") val skillsHave: List<String> = emptyList(),
    @SerialName("skills_missing") val skillsMissing: List<String> = emptyList(),
    @SerialName("few_skills") val fewSkills: Boolean = false,
    val seniority: MatchReasonsSeniority? = null,
    val location: String = "",
    val parts: Map<String, Double> = emptyMap()
)

@Serializable data class MatchCard(
    @SerialName("job_id") val jobId: Long = 0,
    val title: String = "",
    val category: String? = null,
    val cities: List<String> = emptyList(),
    @SerialName("work_mode") val workMode: String? = null,
    @SerialName("posted_at") val postedAt: String? = null,
    @SerialName("first_seen") val firstSeen: String? = null,
    @SerialName("company_id") val companyId: Long = 0,
    @SerialName("company_name") val companyName: String = "",
    @SerialName("logo_url") val logoUrl: String? = null,
    @SerialName("employment_type") val employmentType: String? = null,
    @SerialName("years_min") val yearsMin: Int? = null,
    @SerialName("years_max") val yearsMax: Int? = null,
    @SerialName("salary_min") val salaryMin: Long? = null,
    @SerialName("salary_max") val salaryMax: Long? = null,
    val score: Int = 0,
    val reasons: MatchReasons? = null,
    val new: Boolean = false,
    val saved: Boolean = false
)

@Serializable data class MatchList(val items: List<MatchCard> = emptyList())

@Serializable data class Pin(
    @SerialName("company_id") val companyId: Long = 0,
    val name: String = "",
    val slug: String = "",
    val type: String? = null,
    @SerialName("logo_url") val logoUrl: String? = null,
    @SerialName("location_id") val locationId: Long = 0,
    val city: String? = null,
    val state: String? = null,
    @SerialName("is_hq") val isHq: Boolean = false,
    val address: String? = null,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    @SerialName("open_jobs") val openJobs: Int = 0,
    val matches: Int = 0
)

@Serializable data class Cluster(
    val lat: Double = 0.0, val lon: Double = 0.0,
    val companies: Int = 0,
    @SerialName("open_jobs") val openJobs: Int = 0,
    val matches: Int = 0,
    @SerialName("top_company_id") val topCompanyId: Long = 0
)

@Serializable data class PinsResponse(
    val mode: String = "pins",
    val items: List<Pin> = emptyList(),
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable data class CompanyRef(
    val id: Long = 0, val name: String = "", val slug: String = "", val type: String? = null,
    @SerialName("logo_url") val logoUrl: String? = null
)

@Serializable data class CompanyRow(
    val id: Long = 0, val name: String = "", val slug: String = "", val type: String? = null,
    @SerialName("logo_url") val logoUrl: String? = null,
    val city: String? = null, val address: String? = null,
    @SerialName("open_jobs") val openJobs: Int = 0,
    val matches: Int = 0,
    @SerialName("distance_km") val distanceKm: Double? = null
)

@Serializable data class SavedCompany(
    val id: Long = 0, val name: String = "", val slug: String = "", val type: String? = null,
    @SerialName("logo_url") val logoUrl: String? = null,
    @SerialName("open_jobs") val openJobs: Int = 0
)

@Serializable data class SavedCompanies(val items: List<SavedCompany> = emptyList())

@Serializable data class SearchCity(val city: String? = null, val companies: Int = 0, val lat: Double = 0.0, val lon: Double = 0.0)

@Serializable data class SearchResults(
    val companies: List<CompanyRef> = emptyList(),
    val jobs: List<JobRef> = emptyList(),
    val cities: List<SearchCity> = emptyList()
)

@Serializable data class CompanyList(val items: List<CompanyRow> = emptyList())

@Serializable data class CompanyLocation(
    val id: Long = 0, val city: String? = null, val state: String? = null, val country: String = "",
    @SerialName("is_hq") val isHq: Boolean = false,
    @SerialName("geo_approximate") val geoApproximate: Boolean = false,
    val address: String? = null, val lat: Double = 0.0, val lon: Double = 0.0,
    /** office = the building, area = its tech park, city = the city centre */
    @SerialName("geo_precision") val geoPrecision: String = "city",
    @SerialName("place_name") val placeName: String? = null
)

@Serializable data class OpenJob(
    val id: Long = 0, val title: String = "",
    val category: String? = null, @SerialName("category_2") val category2: String? = null,
    val seniority: String? = null,
    val cities: List<String> = emptyList(),
    @SerialName("work_mode") val workMode: String? = null,
    @SerialName("first_seen") val firstSeen: String? = null,
    @SerialName("employment_type") val employmentType: String? = null,
    @SerialName("years_min") val yearsMin: Int? = null,
    @SerialName("years_max") val yearsMax: Int? = null,
    @SerialName("salary_min") val salaryMin: Long? = null,
    @SerialName("salary_max") val salaryMax: Long? = null,
    val score: Int? = null
)

@Serializable data class CompanyDetail(
    val id: Long = 0, val name: String = "", val slug: String = "",
    val website: String? = null,
    @SerialName("logo_url") val logoUrl: String? = null,
    val type: String? = null, val stage: String? = null,
    @SerialName("size_band") val sizeBand: String? = null,
    val industry: String? = null, val description: String? = null,
    @SerialName("careers_url") val careersUrl: String? = null,
    @SerialName("last_checked_at") val lastCheckedAt: String? = null,
    val saved: Boolean = false,
    val locations: List<CompanyLocation> = emptyList(),
    @SerialName("open_jobs") val openJobs: List<OpenJob> = emptyList(),
    @SerialName("open_total") val openTotal: Int = 0
)

@Serializable data class JobApplicationRef(
    val id: Long = 0, val status: String = "saved",
    @SerialName("dont_ask") val dontAsk: Boolean = false
)

@Serializable data class JobMatch(val score: Int = 0, val reasons: MatchReasons? = null)

@Serializable data class JobRef(
    val id: Long = 0, val title: String = "", val cities: List<String> = emptyList(),
    @SerialName("work_mode") val workMode: String? = null,
    @SerialName("company_id") val companyId: Long = 0,
    @SerialName("company_name") val companyName: String = "",
    @SerialName("logo_url") val logoUrl: String? = null,
    val score: Int? = null
)

@Serializable data class JobDetail(
    val id: Long = 0, val title: String = "",
    val category: String? = null, val seniority: String? = null,
    @SerialName("description_excerpt") val descriptionExcerpt: String = "",
    val cities: List<String> = emptyList(),
    @SerialName("work_mode") val workMode: String? = null,
    @SerialName("salary_min") val salaryMin: Long? = null,
    @SerialName("salary_max") val salaryMax: Long? = null,
    @SerialName("apply_url") val applyUrl: String = "",
    @SerialName("posted_at") val postedAt: String? = null,
    @SerialName("first_seen") val firstSeen: String? = null,
    @SerialName("last_verified") val lastVerified: String? = null,
    @SerialName("closed_at") val closedAt: String? = null,
    val status: String = "open",
    val company: CompanyRef = CompanyRef(),
    val match: JobMatch? = null,
    val application: JobApplicationRef? = null,
    val similar: List<JobRef> = emptyList()
)

@Serializable data class Application(
    val id: Long = 0, @SerialName("job_id") val jobId: Long = 0, val status: String = "saved",
    @SerialName("dont_ask") val dontAsk: Boolean = false
)

@Serializable data class ApplicationCard(
    val id: Long = 0, @SerialName("job_id") val jobId: Long = 0,
    val status: String = "saved",
    @SerialName("applied_at") val appliedAt: String? = null,
    val notes: String = "",
    @SerialName("next_step") val nextStep: String? = null,
    @SerialName("next_step_at") val nextStepAt: String? = null,
    @SerialName("dont_ask") val dontAsk: Boolean = false,
    @SerialName("updated_at") val updatedAt: String? = null,
    val title: String = "",
    @SerialName("job_status") val jobStatus: String = "open",
    @SerialName("job_closed_at") val jobClosedAt: String? = null,
    val cities: List<String> = emptyList(),
    @SerialName("work_mode") val workMode: String? = null,
    @SerialName("apply_url") val applyUrl: String? = null,
    @SerialName("company_id") val companyId: Long = 0,
    @SerialName("company_name") val companyName: String = "",
    @SerialName("logo_url") val logoUrl: String? = null
)

@Serializable data class ApplicationDetail(
    val application: ApplicationCard = ApplicationCard(),
    val events: List<ApplicationEvent> = emptyList(),
    val rounds: List<InterviewRound> = emptyList()
)

@Serializable data class AppStats(
    val saved: Int = 0, val applied: Int = 0, val interview: Int = 0, val offer: Int = 0, val rejected: Int = 0, val withdrawn: Int = 0,
    @SerialName("response_rate") val responseRate: Double? = null
)

@Serializable data class ResumeInfo(
    val uploaded: Boolean = false,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("size_bytes") val sizeBytes: Long = 0,
    @SerialName("uploaded_at") val uploadedAt: String? = null,
    @SerialName("parsed_at") val parsedAt: String? = null,
    @SerialName("consent_text") val consentText: String = ""
)

@Serializable data class ConsentItem(
    @SerialName("policy_version") val policyVersion: String = "", @SerialName("accepted_at") val acceptedAt: String? = null
)

@Serializable data class Consents(
    @SerialName("consent_text") val consentText: String = "", val items: List<ConsentItem> = emptyList()
)

@Serializable data class ApplicationEvent(
    val id: Long = 0, @SerialName("from_status") val fromStatus: String? = null,
    @SerialName("to_status") val toStatus: String = "", val at: String? = null, val note: String? = null
)

@Serializable data class InterviewRound(
    val id: Long = 0, val at: String? = null, val kind: String = "", val notes: String = ""
)

@Serializable data class ApplicationList(val items: List<ApplicationCard> = emptyList())

@Serializable data class Profile(
    val skills: List<String> = emptyList(), val titles: List<String> = emptyList(),
    @SerialName("years_exp") val yearsExp: Double? = null,
    @SerialName("current_city") val currentCity: String? = null,
    val education: List<String> = emptyList(),
    @SerialName("confirmed_at") val confirmedAt: String? = null
)

@Serializable data class Preferences(
    val categories: List<String> = emptyList(), val cities: List<String> = emptyList(),
    val anywhere: Boolean = false, @SerialName("remote_ok") val remoteOk: Boolean = true,
    val seniority: List<String> = emptyList(),
    @SerialName("min_salary") val minSalary: Long? = null,
    @SerialName("push_time") val pushTime: String = "08:00",
    @SerialName("push_enabled") val pushEnabled: Boolean = false,
    val theme: String = "light",
    val saved: Boolean = false
)

@Serializable data class Notification(
    val id: Long = 0, val kind: String = "system", val title: String = "", val body: String = "",
    val link: String? = null, @SerialName("created_at") val createdAt: String? = null,
    @SerialName("read_at") val readAt: String? = null
)

@Serializable data class NotificationList(val items: List<Notification> = emptyList())
