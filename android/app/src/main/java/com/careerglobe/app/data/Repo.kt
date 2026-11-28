package com.careerglobe.app.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Preferences are saved with one PUT; the screens S10–S13 and S28/S29 edit parts of the same object. */
class PrefsRepo(private val api: Api) {
    private var cached: Preferences? = null

    suspend fun load(force: Boolean = false): Preferences {
        if (force || cached == null) cached = api.get<Preferences>("/v1/preferences")
        return cached!!
    }

    suspend fun save(change: (Preferences) -> Preferences): Preferences {
        val next = change(load())
        val body = jsonOf(
            "categories" to next.categories, "cities" to next.cities, "anywhere" to next.anywhere,
            "remote_ok" to next.remoteOk, "seniority" to next.seniority, "min_salary" to next.minSalary,
            "push_time" to next.pushTime, "push_enabled" to next.pushEnabled, "theme" to next.theme
        )
        cached = api.put<Preferences>("/v1/preferences", body)
        return cached!!
    }
}

/** The parsed resume draft handed from the upload screen to the review screen. */
class DraftHolder { var value: Profile? = null }
