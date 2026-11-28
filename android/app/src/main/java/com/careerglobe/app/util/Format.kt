package com.careerglobe.app.util

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val IN = Locale.forLanguageTag("en-IN")

private fun parse(iso: String?): ZonedDateTime? =
    iso?.takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it).atZone(ZoneId.systemDefault()) }.getOrNull() }

/** "5 minutes ago", "yesterday", "3 days ago", "2 months ago". */
fun ago(iso: String?, now: Instant = Instant.now()): String {
    val t = parse(iso) ?: return ""
    val s = (t.toInstant().epochSecond - now.epochSecond).toDouble()
    val a = abs(s)
    fun unit(n: Int, one: String, many: String) = if (s < 0) "${n} ${if (n == 1) one else many} ago" else "in $n ${if (n == 1) one else many}"
    return when {
        a < 60 -> "just now"
        a < 3600 -> unit((a / 60).roundToInt(), "minute", "minutes")
        a < 86400 -> unit((a / 3600).roundToInt(), "hour", "hours")
        a < 86400 * 2 -> if (s < 0) "yesterday" else "tomorrow"
        a < 86400 * 30 -> unit((a / 86400).roundToInt(), "day", "days")
        else -> unit((a / (86400 * 30)).roundToInt().coerceAtLeast(1), "month", "months")
    }
}

fun shortDate(iso: String?): String = parse(iso)?.format(DateTimeFormatter.ofPattern("d MMM", IN)) ?: ""
fun timeOfDay(iso: String?): String = parse(iso)?.format(DateTimeFormatter.ofPattern("h:mm a", IN)) ?: ""

/** "Updated today 6:00 AM" or "Updated 22 Oct". */
fun updatedLabel(iso: String?): String {
    val t = parse(iso) ?: return ""
    return if (t.toLocalDate() == ZonedDateTime.now().toLocalDate()) "Updated today ${timeOfDay(iso)}" else "Updated ${shortDate(iso)}"
}

/** "₹18–24 LPA" from annual rupees, or "" when the posting states none. */
fun salary(min: Long?, max: Long?): String {
    fun lpa(v: Long) = if (v % 100000 == 0L) (v / 100000).toString() else "%.1f".format(v / 100000.0)
    return when {
        min != null && min > 0 && max != null && max > 0 -> "₹${lpa(min)}–${lpa(max)} LPA"
        min != null && min > 0 -> "From ₹${lpa(min)} LPA"
        max != null && max > 0 -> "Up to ₹${lpa(max)} LPA"
        else -> ""
    }
}

fun workMode(m: String?): String = when (m) { "remote" -> "Remote"; "hybrid" -> "Hybrid"; "onsite" -> "On-site"; else -> "" }

fun employmentLabel(t: String?): String = when (t) {
    "intern" -> "Internship"; "full_time" -> "Full-time"; "part_time" -> "Part-time"; "contract" -> "Contract"; else -> ""
}

/** "2–4 yrs", "3+ yrs", "Fresher", or "" when the job names none. */
fun yearsLabel(min: Int?, max: Int?): String = when {
    min == null && max == null -> ""
    (max ?: min ?: 0) <= 1 && (min ?: 0) == 0 -> "Fresher"
    min != null && max != null && min != max -> "$min–$max yrs"
    min != null && (max == null || max >= 60) -> "$min+ yrs"
    else -> "${min ?: max} yrs"
}

fun km(d: Double): String = if (d < 1) "${(d * 1000).roundToInt()} m" else if (d < 10) "%.1f km".format(d) else "${d.roundToInt()} km"
