package com.careerglobe.app.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careerglobe.app.App
import com.careerglobe.app.data.ApiError
import com.careerglobe.app.data.CompanyDetail
import com.careerglobe.app.data.CompanyList
import com.careerglobe.app.data.CompanyRow
import com.careerglobe.app.data.Filters
import com.careerglobe.app.data.OpenJob
import com.careerglobe.app.data.Pin
import com.careerglobe.app.data.PinsResponse
import com.careerglobe.app.data.SavedCompanies
import com.careerglobe.app.data.SearchResults
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Panel { List, Filters, Search }

data class Bounds(val west: Double, val south: Double, val east: Double, val north: Double)

/** State of the Globe tab (S14–S17): pins in view, the companies list, the picked company and its openings. */
class GlobeViewModel(private val app: App) : ViewModel() {
    var filters by mutableStateOf(Filters()); private set
    var pins by mutableStateOf<List<Pin>>(emptyList()); private set
    var inView by mutableStateOf<List<CompanyRow>>(emptyList()); private set
    var updated by mutableStateOf<String?>(null); private set
    var selected by mutableStateOf<Pin?>(null); private set
    var detail by mutableStateOf<CompanyDetail?>(null); private set
    var clusterList by mutableStateOf<List<Pin>?>(null); private set
    var sortBy by mutableStateOf("matches"); private set
    var userPos by mutableStateOf<Pair<Double, Double>?>(null)
    var error by mutableStateOf("")
    var panel by mutableStateOf(Panel.List)
    var savedIds by mutableStateOf<Set<Long>>(emptySet()); private set
    var liveCount by mutableStateOf<Int?>(null); private set
    var query by mutableStateOf(""); private set
    var results by mutableStateOf<SearchResults?>(null); private set
    var recent by mutableStateOf(app.prefs.recent); private set
    var firstVisit by mutableStateOf(!app.prefs.hintSeen); private set

    private var view: Pair<Bounds, Pair<Double, Double>>? = null
    private var loadJob: Job? = null
    private var detailJob: Job? = null
    private var searchJob: Job? = null
    private var countJob: Job? = null

    init {
        viewModelScope.launch { runCatching { savedIds = app.api.get<SavedCompanies>("/v1/saved/companies").items.map { it.id }.toSet() } }
    }

    /** The map moved: remember where, then load what is in view (after a short pause). */
    fun onView(bounds: Bounds, center: Pair<Double, Double>) {
        view = bounds to center
        loadJob?.cancel()
        loadJob = viewModelScope.launch { delay(250); load() }
    }

    fun reload() { loadJob?.cancel(); loadJob = viewModelScope.launch { load() } }

    private suspend fun load() {
        val (b, c) = view ?: return
        // A wider box than the screen, so panning shows pins at once.
        val padLon = (b.east - b.west) * 0.5
        val padLat = (b.north - b.south) * 0.5
        val wide = mapOf(
            "west" to (b.west - padLon).coerceAtLeast(-180.0), "east" to (b.east + padLon).coerceAtMost(180.0),
            "south" to (b.south - padLat).coerceAtLeast(-90.0), "north" to (b.north + padLat).coerceAtMost(90.0)
        )
        val near = (userPos ?: c).let { mapOf("lat" to "%.5f".format(it.first), "lon" to "%.5f".format(it.second), "sort" to sortBy) }
        try {
            val g = app.api.get<PinsResponse>("/v1/globe", wide + mapOf("zoom" to 14) + filters.toQuery())
            val list = app.api.get<CompanyList>(
                "/v1/companies/in-view",
                mapOf("west" to b.west, "south" to b.south, "east" to b.east, "north" to b.north, "limit" to 40) + filters.toQuery() + near
            )
            error = ""
            updated = g.updatedAt
            pins = if (g.mode == "pins") g.items else emptyList()
            inView = list.items
        } catch (e: ApiError) { error = e.message } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = "Could not load the map." }
    }

    fun setFilters(f: Filters, reload: Boolean = true) {
        filters = f
        selected?.let { loadDetail(it) }
        if (reload) reload()
    }

    fun setSort(s: String) { sortBy = s; reload() }

    fun select(p: Pin) {
        clusterList = null; selected = p; detail = null; panel = Panel.List
        loadDetail(p)
    }

    fun close() { selected = null; detail = null }
    fun showCluster(list: List<Pin>) { clusterList = list.sortedWith(compareByDescending<Pin> { it.matches }.thenByDescending { it.openJobs }); selected = null; detail = null; panel = Panel.List }
    fun closeCluster() { clusterList = null }

    private fun loadDetail(p: Pin) {
        detailJob?.cancel()
        detailJob = viewModelScope.launch {
            try { val d = app.api.get<CompanyDetail>("/v1/companies/${p.companyId}", filters.toQuery()); if (selected?.companyId == p.companyId) detail = d }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { /* the counts above still show */ }
        }
    }

    fun toggleSave(id: Long) {
        val saved = id in savedIds
        savedIds = if (saved) savedIds - id else savedIds + id
        viewModelScope.launch {
            try { if (saved) app.api.delete("/v1/companies/$id/save") else app.api.put<kotlinx.serialization.json.JsonElement>("/v1/companies/$id/save") }
            catch (_: Exception) { savedIds = if (saved) savedIds + id else savedIds - id }
        }
    }

    fun dismissHint() { firstVisit = false; app.prefs.hintSeen = true }

    // ---- filters sheet: a live count of companies that would show ----
    fun refreshCount(bounds: Bounds?) {
        val b = bounds ?: return
        countJob?.cancel()
        countJob = viewModelScope.launch {
            delay(250)
            liveCount = runCatching {
                app.api.get<PinsResponse>("/v1/globe", mapOf("west" to b.west, "south" to b.south, "east" to b.east, "north" to b.north, "zoom" to 14) + filters.toQuery())
                    .items.map { it.companyId }.toSet().size
            }.getOrNull()
        }
    }

    // ---- search ----
    fun onQuery(q: String) {
        query = q
        searchJob?.cancel()
        val text = q.trim()
        if (text.length < 2) { results = null; return }
        searchJob = viewModelScope.launch {
            delay(200)
            try {
                val r = app.api.get<SearchResults>("/v1/search", mapOf("q" to text))
                results = r
                if (r.companies.size + r.jobs.size + r.cities.size > 0) remember(text)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { results = null }
        }
    }

    private fun remember(text: String) {
        recent = (listOf(text) + recent.filter { !it.equals(text, true) }).take(6)
        app.prefs.recent = recent
    }

    fun closeSearch() { panel = Panel.List; query = ""; results = null }
}

/**
 * The openings in the picked pin's city. A job with no city, or in a city that has no pin of its own,
 * belongs to headquarters. With filters on, an empty list means none match.
 */
fun openingsHere(d: CompanyDetail, p: Pin): List<OpenJob> {
    val city = (p.city ?: "").lowercase()
    val pinned = d.locations.map { (it.city ?: "").lowercase() }.toSet()
    return d.openJobs.filter { j ->
        val cities = j.cities.map { it.lowercase() }
        city in cities || (p.isHq && (cities.isEmpty() || cities.none { it in pinned }))
    }
}
