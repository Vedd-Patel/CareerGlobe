package com.careerglobe.app.nav

import com.careerglobe.app.data.Me

/** Screen routes. The numbers match docs/SPEC.md (S01–S30). */
object Routes {
    const val Splash = "splash"                  // S02
    const val Welcome = "welcome"                // S03
    const val Access = "access"                  // S04 step 1
    const val Signup = "signup"                  // S04 step 2
    const val Login = "login"                    // S05
    const val Verify = "verify"                  // S06
    const val Reset = "reset"                    // S07
    const val OnbResume = "onboarding/resume"    // S08
    const val OnbReview = "onboarding/review"    // S09
    const val OnbRoles = "onboarding/roles"      // S10
    const val OnbLocations = "onboarding/locations" // S11
    const val OnbLevel = "onboarding/level"      // S12
    const val OnbNotify = "onboarding/notifications" // S13
    const val Main = "main"                      // tabs: Globe S14, Matches S19, Tracker S23, Saved S26, Profile S28
    const val Search = "search"                  // S17
    const val Company = "company/{id}"           // S18
    const val Job = "job/{id}"                   // S20, S22
    const val Application = "application/{id}"   // S24
    const val Inbox = "inbox"                    // S27
    const val Settings = "settings"              // S29
    const val Legal = "legal/{kind}"             // Terms and Privacy
    fun company(id: Long) = "company/$id"
    fun job(id: Long) = "job/$id"
    fun application(id: Long) = "application/$id"
    fun legal(kind: String) = "legal/$kind"
    fun login(removed: Boolean = false) = if (removed) "login?removed=1" else "login"
}

/** The first onboarding screen still to do, or null when onboarding is done or skipped (same rule as the web app). */
fun nextOnboarding(me: Me?, skipped: Boolean): String? {
    val o = me?.onboarding ?: return null
    if (!o.hasResume && !skipped) return Routes.OnbResume
    if (o.hasResume && !o.profileConfirmed) return Routes.OnbReview
    if (!o.hasPreferences) return Routes.OnbRoles
    return null
}
