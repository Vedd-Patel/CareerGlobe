package com.careerglobe.app.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.careerglobe.app.LocalApp
import com.careerglobe.app.data.ApiError
import com.careerglobe.app.data.CompanyDetail
import com.careerglobe.app.data.EMPLOYMENT
import com.careerglobe.app.data.EXPERIENCE
import com.careerglobe.app.data.Filters
import com.careerglobe.app.data.SALARY_LPA
import com.careerglobe.app.data.jsonOf
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.GlobeColors
import com.careerglobe.app.theme.Radius
import com.careerglobe.app.ui.Banner
import com.careerglobe.app.ui.BannerKind
import com.careerglobe.app.ui.BtnKind
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.CgChip
import com.careerglobe.app.ui.CgField
import com.careerglobe.app.ui.DetailPage
import com.careerglobe.app.ui.EmptyState
import com.careerglobe.app.ui.JobCard
import com.careerglobe.app.ui.JobCardData
import com.careerglobe.app.ui.Logo
import com.careerglobe.app.ui.SectionTitle
import com.careerglobe.app.ui.SkeletonCards
import com.careerglobe.app.util.ago
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** S18: facts, offices on a small map, and the open jobs with your scores (filters are applied by the server). */
@Composable
fun CompanyScreen(id: Long, onBack: () -> Unit, onJob: (Long) -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var c by remember { mutableStateOf<CompanyDetail?>(null) }
    var error by remember { mutableStateOf("") }
    var f by remember { mutableStateOf(Filters()) }
    var city by remember { mutableStateOf("") }
    var allCities by remember { mutableStateOf(listOf<String>()) }
    var showAll by remember { mutableStateOf(false) }
    // Remote roles sit in their own tab; a remote job is drawn at the headquarters.
    var remoteTab by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf("") }
    var reported by remember { mutableStateOf(false) }
    val filtering = f.employment.isNotEmpty() || f.exp.isNotEmpty() || f.minSalaryLpa > 0 || city.isNotEmpty()

    LaunchedEffect(id) {
        c = null; error = ""; f = Filters(); city = ""
        try {
            val r = app.api.get<CompanyDetail>("/v1/companies/$id"); c = r
            allCities = r.locations.mapNotNull { it.city }.distinct().sorted()
        } catch (e: ApiError) { error = if (e.status == 404) "This company is not in CareerGlobe." else "Could not load the company." } catch (e: Exception) { error = "Could not load the company." }
    }
    LaunchedEffect(f, city) {
        val cur = c ?: return@LaunchedEffect
        showAll = false
        runCatching { app.api.get<CompanyDetail>("/v1/companies/$id", f.jobTypeQuery() + mapOf("city" to city)) }
            .onSuccess { r -> c = cur.copy(openJobs = r.openJobs, openTotal = r.openTotal) }
    }

    DetailPage("Back", onBack) {
        val co = c
        when {
            error.isNotEmpty() -> Banner(error, BannerKind.Err)
            co == null -> SkeletonCards(3)
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Logo(co.logoUrl, co.name, 64.dp)
                    Column(Modifier.weight(1f)) {
                        Text(co.name, style = Cg.type.title, color = Cg.colors.text)
                        Text(listOfNotNull(co.industry, co.type?.replaceFirstChar { it.uppercase() }, co.sizeBand, co.stage).joinToString(" · "), style = Cg.type.body, color = Cg.colors.text2)
                    }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(if (co.saved) Cg.colors.accent else Cg.colors.surface).border(1.dp, if (co.saved) Cg.colors.accent else Cg.colors.line, CircleShape)
                            .clickable {
                                val now = !co.saved; c = co.copy(saved = now)
                                scope.launch { runCatching { if (now) app.api.put<kotlinx.serialization.json.JsonElement>("/v1/companies/${co.id}/save") else app.api.delete("/v1/companies/${co.id}/save") }.onFailure { c = co } }
                            }, contentAlignment = Alignment.Center
                    ) { Icon(if (co.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (co.saved) "Saved" else "Save company", tint = if (co.saved) Cg.colors.onAccent else Cg.colors.text2) }
                }
                co.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = Cg.type.body, color = Cg.colors.text2) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    co.website?.takeIf { it.isNotBlank() }?.let { u -> CgChip("Website", false, { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }, leading = Icons.AutoMirrored.Rounded.OpenInNew) }
                    co.careersUrl?.takeIf { it.isNotBlank() }?.let { u -> CgChip("Careers page", false, { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }, leading = Icons.AutoMirrored.Rounded.OpenInNew) }
                }
                Text("Careers page last checked ${ago(co.lastCheckedAt).ifEmpty { "not yet" }}", style = Cg.type.caption, color = Cg.colors.text3)

                if (co.locations.isNotEmpty()) {
                    SectionTitle("Offices in India")
                    OfficeMap(co.locations.map { it.lat to it.lon }, Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(Radius.lg)).border(1.dp, Cg.colors.line, RoundedCornerShape(Radius.lg)))
                    com.careerglobe.app.ui.ChipFlow {
                        co.locations.forEach { l -> CgChip("${l.city ?: l.state ?: ""}${if (l.isHq) " · HQ" else ""}${when (l.geoPrecision) { "office" -> ""; "area" -> " · ${l.placeName ?: "area"}"; else -> " (approx.)" }}", false, leading = Icons.Rounded.Place) }
                    }
                }

                val remoteCount = co.openJobs.count { it.workMode == "remote" }
                val jobs = co.openJobs.filter { (it.workMode == "remote") == remoteTab }
                val shown = if (showAll) jobs else jobs.take(20)
                SectionTitle("Open jobs (${if (filtering) "${co.openJobs.size} of ${co.openTotal.takeIf { it > 0 } ?: co.openJobs.size}" else co.openJobs.size})")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CgChip("At an office (${co.openJobs.size - remoteCount})", !remoteTab, { remoteTab = false })
                    CgChip("Remote ($remoteCount)", remoteTab, { remoteTab = true })
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EMPLOYMENT.forEach { t -> CgChip(t.label, t.id in f.employment, { f = f.copy(employment = if (t.id in f.employment) f.employment - t.id else f.employment + t.id) }) }
                    allCities.take(8).forEach { ct -> CgChip(ct, city == ct, { city = if (city == ct) "" else ct }) }
                    EXPERIENCE.forEach { b -> CgChip(b.label, f.exp == b.id, { f = f.copy(exp = if (f.exp == b.id) "" else b.id) }) }
                    SALARY_LPA.forEach { n -> CgChip("₹$n+ LPA", f.minSalaryLpa == n, { f = f.copy(minSalaryLpa = if (f.minSalaryLpa == n) 0 else n) }) }
                    if (filtering) CgChip("Clear filters", false, { f = Filters(); city = "" })
                }
                if (shown.isEmpty()) EmptyState(
                    if (filtering) "No jobs match these filters" else if (remoteTab) "No remote jobs right now" else "No open jobs right now",
                    if (filtering) "Try a different type, location or experience, or clear the filters." else "Save this company and we'll tell you when it posts something new.", Icons.Rounded.Inventory2
                )
                // Grouped by category, best-scoring group first.
                shown.groupBy { it.category ?: "Other" }.entries.sortedWith(compareByDescending<Map.Entry<String, List<com.careerglobe.app.data.OpenJob>>> { e -> e.value.maxOf { it.score ?: 0 } }.thenByDescending { it.value.size }).forEach { (cat, list) ->
                    Text("${cat.uppercase()} · ${list.size}", style = Cg.type.caption, color = Cg.colors.text2)
                    list.forEach { j -> JobCard(JobCardData(j.id, j.title, "", null, j.cities, j.workMode, j.firstSeen, j.score, null, false, false, false, j.employmentType, j.yearsMin, j.yearsMax, j.salaryMin, j.salaryMax), { onJob(j.id) }) }
                }
                if (jobs.size > shown.size) CgButton("Show all ${jobs.size}", { showAll = true }, kind = BtnKind.Secondary)

                when {
                    reported -> Banner("Thanks. We'll check it.", BannerKind.Ok)
                    reporting -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CgField("", report, { report = it.take(2000) }, placeholder = "What's wrong? e.g. wrong city, not hiring in India", singleLine = false, minHeight = 96.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CgButton("Send", { scope.launch { runCatching { app.api.raw("POST", "/v1/reports", body = jsonOf("company_id" to co.id, "message" to report.trim())) }; reported = true; reporting = false } }, block = false, enabled = report.isNotBlank())
                            CgButton("Cancel", { reporting = false }, kind = BtnKind.Text, block = false)
                        }
                    }
                    else -> CgButton("Report wrong info", { reporting = true }, kind = BtnKind.Text, block = false, icon = Icons.Rounded.Flag)
                }
            }
        }
    }
}

/** A small non-interactive map with one pin per office. */
@Composable
fun OfficeMap(points: List<Pair<Double, Double>>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dark = Cg.colors.dark
    var style by remember { mutableStateOf<com.careerglobe.app.map.MapStyleSource?>(null) }
    LaunchedEffect(dark) { style = com.careerglobe.app.map.mapStyle(dark) }
    val mapView = remember { MapView(context) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle, mapView) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            when (e) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> mapView.onStart(); androidx.lifecycle.Lifecycle.Event.ON_RESUME -> mapView.onResume()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> mapView.onPause(); androidx.lifecycle.Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> {}
            }
        }
        mapView.onCreate(null); mapView.onStart(); mapView.onResume()
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs); mapView.onPause(); mapView.onStop(); mapView.onDestroy() }
    }
    var tick by remember { mutableStateOf(0) }
    var map by remember { mutableStateOf<org.maplibre.android.maps.MapLibreMap?>(null) }
    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            m.uiSettings.setAllGesturesEnabled(false); m.uiSettings.isCompassEnabled = false; m.uiSettings.isLogoEnabled = false; m.uiSettings.isAttributionEnabled = false
            m.addOnCameraIdleListener { tick++ }
            map = m
        }
    }
    LaunchedEffect(map, style, points) {
        val m = map ?: return@LaunchedEffect; val s = style ?: return@LaunchedEffect
        val b = when (s) { is com.careerglobe.app.map.MapStyleSource.Url -> Style.Builder().fromUri(s.url); is com.careerglobe.app.map.MapStyleSource.Json -> Style.Builder().fromJson(s.json) }
        m.setStyle(b) {
            if (points.size == 1) m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(points[0].first, points[0].second), 6.0))
            else {
                val bb = LatLngBounds.Builder(); points.forEach { bb.include(LatLng(it.first, it.second)) }
                m.moveCamera(CameraUpdateFactory.newLatLngBounds(bb.build(), 60))
            }
            tick++
        }
    }
    Box(modifier) {
        AndroidView({ mapView }, Modifier.fillMaxSize())
        tick.let { }
        points.forEach { (la, lo) ->
            val o = map?.projection?.toScreenLocation(LatLng(la, lo))
            if (o != null) Box(
                Modifier.layout { mm, cc -> val p = mm.measure(cc); layout(p.width, p.height) { p.place((o.x - p.width / 2f).toInt(), (o.y - p.height / 2f).toInt()) } }
                    .size(16.dp).clip(CircleShape).background(GlobeColors.pinStroke).padding(2.dp).clip(CircleShape).background(GlobeColors.pinMatch)
            )
        }
    }
}
