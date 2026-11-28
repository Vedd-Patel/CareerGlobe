package com.careerglobe.app.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Values copied from docs/designs/tokens.json (v2). Change them there first.

/** The palette for one theme. Status colours and their soft backgrounds are keyed by application status. */
data class CgColors(
    val bg: Color, val surface: Color, val raised: Color, val line: Color,
    val text: Color, val text2: Color, val text3: Color,
    val accent: Color, val accentStrong: Color, val accentSoft: Color, val onAccent: Color,
    val saved: Color, val applied: Color, val interview: Color, val offer: Color, val rejected: Color, val withdrawn: Color,
    val savedSoft: Color, val appliedSoft: Color, val interviewSoft: Color, val offerSoft: Color, val rejectedSoft: Color, val withdrawnSoft: Color,
    val skeleton: Color, val dark: Boolean
) {
    fun status(s: String): Color = when (s) {
        "saved" -> saved; "applied" -> applied; "interview" -> interview
        "offer" -> offer; "rejected" -> rejected; else -> withdrawn
    }
    fun statusSoft(s: String): Color = when (s) {
        "saved" -> savedSoft; "applied" -> appliedSoft; "interview" -> interviewSoft
        "offer" -> offerSoft; "rejected" -> rejectedSoft; else -> withdrawnSoft
    }
    /** Match score colour bands: 80+ accent, 60+ blue, otherwise grey. */
    fun score(n: Int): Color = if (n >= 80) accent else if (n >= 60) applied else withdrawn
}

val LightColors = CgColors(
    bg = Color(0xFFF4F5F2), surface = Color(0xFFFFFFFF), raised = Color(0xFFEFF1EC), line = Color(0xFFE1E4DD),
    text = Color(0xFF1B1F1C), text2 = Color(0xFF4D554F), text3 = Color(0xFF5E665F),
    accent = Color(0xFF1B7A4B), accentStrong = Color(0xFF13603A), accentSoft = Color(0xFFE2F2E7), onAccent = Color(0xFFFFFFFF),
    saved = Color(0xFF5A6CF0), applied = Color(0xFF2F6FE0), interview = Color(0xFFB86A0B),
    offer = Color(0xFF1B7A4B), rejected = Color(0xFFC2374F), withdrawn = Color(0xFF6A7287),
    savedSoft = Color(0xFFE6E9FF), appliedSoft = Color(0xFFE2ECFD), interviewSoft = Color(0xFFFDEFD9),
    offerSoft = Color(0xFFE2F2E7), rejectedSoft = Color(0xFFFBE3E8), withdrawnSoft = Color(0xFFEDEFEB),
    skeleton = Color(0xFFE6E9E3), dark = false
)

val DarkColors = CgColors(
    bg = Color(0xFF1E1E1E), surface = Color(0xFF252526), raised = Color(0xFF2D2D30), line = Color(0xFF3C3C3C),
    text = Color(0xFFE4E4E4), text2 = Color(0xFFB4B4B4), text3 = Color(0xFF9A9A9A),
    accent = Color(0xFF3794FF), accentStrong = Color(0xFF75BEFF), accentSoft = Color(0xFF1B3350), onAccent = Color(0xFF0A1A2B),
    saved = Color(0xFF8C9BFF), applied = Color(0xFF6EA0FF), interview = Color(0xFFF2B45C),
    offer = Color(0xFF5CC98A), rejected = Color(0xFFF07A8F), withdrawn = Color(0xFF9AA3BA),
    savedSoft = Color(0xFF232B55), appliedSoft = Color(0xFF1B2C52), interviewSoft = Color(0xFF3A2C14),
    offerSoft = Color(0xFF1F3A2A), rejectedSoft = Color(0xFF3D1C25), withdrawnSoft = Color(0xFF2E2E2E),
    skeleton = Color(0xFF303030), dark = true
)

/** Map colours (tokens "globe"). */
object GlobeColors {
    val pinMatch = Color(0xFF1F9D5C)
    val pinHiring = Color(0xFFEE8A1F)
    val pinIdle = Color(0xFF98A199)
    val cluster = Color(0xFF1B7A4B)
    val clusterText = Color(0xFFFFFFFF)
    val pinStroke = Color(0xFFFFFFFF)
}

object Space { val s1 = 4.dp; val s2 = 8.dp; val s3 = 12.dp; val s4 = 16.dp; val s5 = 20.dp; val s6 = 24.dp; val s8 = 32.dp; val s10 = 40.dp; val s12 = 48.dp }
object Radius { val xs = 6.dp; val sm = 8.dp; val md = 12.dp; val lg = 16.dp; val xl = 24.dp; val sheet = 20.dp; val pill = 999.dp }
object Sizes { val touchMin = 44.dp; val button = 48.dp; val input = 52.dp }
