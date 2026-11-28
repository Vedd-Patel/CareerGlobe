package com.careerglobe.app.data

/** Filter state for the globe and matches (S14 chips, S16 sheet), turned into API query parameters. */
data class Filters(
    val category: String = "",
    val remote: Boolean = false,
    val type: String = "",            // "", "product", "service"
    val posted: String = "",          // "", "24h", "7d", "30d"
    val hiring: Boolean = false,
    val matches: Boolean = false,
    val employment: List<String> = emptyList(),
    val exp: String = "",             // an EXPERIENCE id, "" = any
    val minSalaryLpa: Int = 0         // lakh rupees a year, 0 = any
) {
    val activeCount: Int
        get() = listOf(category.isNotEmpty(), remote, type.isNotEmpty(), posted.isNotEmpty(), hiring, matches,
            employment.isNotEmpty(), exp.isNotEmpty(), minSalaryLpa > 0).count { it }

    /** The job-level filters (type, experience, salary); off ones are "". */
    fun jobTypeQuery(): Map<String, Any?> {
        val band = EXPERIENCE.find { it.id == exp }
        return mapOf(
            "employment" to employment.joinToString(","),
            "exp_min" to band?.min?.toString().orEmpty(),
            "exp_max" to band?.max?.toString().orEmpty(),
            "min_salary" to if (minSalaryLpa > 0) (minSalaryLpa * 100_000L).toString() else ""
        )
    }

    fun toQuery(): Map<String, Any?> =
        mapOf("category" to category, "remote" to remote, "type" to type, "posted" to posted, "hiring" to hiring, "matches" to matches) + jobTypeQuery()
}

data class Choice(val id: String, val label: String)
data class Band(val id: String, val label: String, val min: Int, val max: Int)

val EMPLOYMENT = listOf(Choice("intern", "Internship"), Choice("full_time", "Full-time"), Choice("part_time", "Part-time"), Choice("contract", "Contract"))

/** A job passes a band when the years it asks for meet it (or it asks for none). */
val EXPERIENCE = listOf(
    Band("fresher", "Fresher", 0, 1), Band("1-3", "1–3 years", 1, 3), Band("3-5", "3–5 years", 3, 5),
    Band("5-8", "5–8 years", 5, 8), Band("8+", "8+ years", 8, 60)
)

val SALARY_LPA = listOf(5, 10, 15, 25, 40)

val CATEGORIES = listOf(
    "Software Engineering", "Hardware & Semiconductor", "Design", "Product", "Data & AI", "QA & Testing",
    "DevOps & IT", "Sales", "Marketing", "Operations", "Finance", "Customer Support"
)

/** Pin class: matching jobs > hiring > not hiring. */
fun pinKind(matches: Int, openJobs: Int): String = if (matches > 0) "match" else if (openJobs > 0) "hiring" else "idle"
