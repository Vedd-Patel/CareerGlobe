package com.careerglobe.app.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.careerglobe.app.data.CATEGORIES
import com.careerglobe.app.data.CompanyRow
import com.careerglobe.app.data.EMPLOYMENT
import com.careerglobe.app.data.EXPERIENCE
import com.careerglobe.app.data.Filters
import com.careerglobe.app.data.Pin
import com.careerglobe.app.data.SALARY_LPA
import com.careerglobe.app.map.MapController
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.ui.BtnKind
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.CgChip
import com.careerglobe.app.ui.ChipFlow
import com.careerglobe.app.ui.Label
import com.careerglobe.app.ui.Logo
import com.careerglobe.app.ui.ScoreRing
import com.careerglobe.app.ui.Segments
import com.careerglobe.app.ui.Skeleton
import com.careerglobe.app.ui.SwitchRow
import com.careerglobe.app.util.ago
import com.careerglobe.app.util.km

/** What the sheet shows: the company preview, a list of companies at one address, filters, search, or the list in view. */
@Composable
fun ColumnScope.GlobePanel(
    vm: GlobeViewModel, onCompany: (Long) -> Unit, onJob: (Long) -> Unit, controller: MapController, snap: Int, setSnap: (Int) -> Unit,
    onFly: (Double, Double) -> Unit, onPick: (Pin) -> Unit, onClose: () -> Unit
) {
    when {
        vm.panel == Panel.Filters -> FiltersPanel(vm, controller) { vm.panel = Panel.List; vm.reload(); setSnap(1) }
        vm.panel == Panel.Search -> SearchPanel(vm, onCompany, onJob) { la, lo -> vm.closeSearch(); setSnap(1); onFly(la, lo) } 
        vm.selected != null -> Preview(vm, vm.selected!!, onCompany, onJob, onClose)
        vm.clusterList != null -> ClusterList(vm, onPick)
        else -> CompaniesInView(vm, onCompany)
    }
}

@Composable
private fun CompaniesInView(vm: GlobeViewModel, onCompany: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 24.dp)) {
        Segments(listOf("matches" to "Best match", "nearest" to "Nearest"), vm.sortBy, { vm.setSort(it) })
        if (vm.inView.isEmpty()) Text("No companies in this part of the map. Move or zoom out, or clear a filter.", style = Cg.type.body, color = Cg.colors.text2, modifier = Modifier.padding(vertical = 16.dp))
        vm.inView.forEach { c -> CompanyRowItem(c) { onCompany(c.id) } }
    }
}

@Composable
private fun CompanyRowItem(c: CompanyRow, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Logo(c.logoUrl, c.name, 44.dp)
        Column(Modifier.weight(1f)) {
            Text(c.name, style = Cg.type.bodyStrong, color = Cg.colors.text, maxLines = 1)
            Text(listOfNotNull(c.city, "${c.openJobs} open", c.distanceKm?.let { km(it) }).joinToString(" · "), style = Cg.type.caption, color = Cg.colors.text3, maxLines = 1)
        }
        if (c.matches > 0) Text("${c.matches}", style = Cg.type.numeric, color = Cg.colors.accent)
    }
}

@Composable
private fun ClusterList(vm: GlobeViewModel, onPick: (Pin) -> Unit) {
    val list = vm.clusterList ?: return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${list.size} companies here", style = Cg.type.heading, color = Cg.colors.text, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.Close, "Close list", Modifier.size(28.dp).clickable { vm.closeCluster() }, tint = Cg.colors.text2)
        }
        list.forEach { p ->
            Row(Modifier.fillMaxWidth().clickable { onPick(p) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Logo(p.logoUrl, p.name, 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = Cg.type.bodyStrong, color = Cg.colors.text)
                    Text("${p.openJobs} open", style = Cg.type.caption, color = Cg.colors.text3)
                }
                Text("${p.matches}", style = Cg.type.numeric, color = Cg.colors.accent)
            }
        }
    }
}

@Composable
private fun Preview(vm: GlobeViewModel, p: Pin, onCompany: (Long) -> Unit, onJob: (Long) -> Unit, onClose: () -> Unit) {
    val d = vm.detail
    val here = d?.let { openingsHere(it, p) }
    val filtered = vm.filters.activeCount > 0
    val saved = p.companyId in vm.savedIds
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Logo(p.logoUrl, p.name, 56.dp)
            Column(Modifier.weight(1f)) {
                Text(p.name, style = Cg.type.title, color = Cg.colors.text)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    p.type?.let { Text(it.replaceFirstChar { c -> c.uppercase() }, style = Cg.type.caption, color = Cg.colors.saved) }
                    Text(p.city ?: "", style = Cg.type.caption, color = Cg.colors.text3)
                }
            }
            Icon(Icons.Rounded.Close, "Close preview", Modifier.size(28.dp).clickable(onClick = onClose), tint = Cg.colors.text2)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column { Text("${here?.size ?: p.openJobs}", style = Cg.type.numeric.copy(fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp)), color = Cg.colors.text); Text(if (filtered) "matching jobs" else "open jobs", style = Cg.type.caption, color = Cg.colors.text3) }
            Column { Text("${here?.count { (it.score ?: 0) >= 60 } ?: p.matches}", style = Cg.type.numeric.copy(fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp)), color = Cg.colors.accent); Text("your matches", style = Cg.type.caption, color = Cg.colors.text3) }
        }
        if (d != null) {
            val loc = d.locations.firstOrNull { it.id == p.locationId }
            loc?.address?.let { Text(it, style = Cg.type.body, color = Cg.colors.text) }
            Text(
                when (loc?.geoPrecision) {
                    "office" -> "Pinned at the office."
                    "area" -> "Pinned in ${loc.placeName ?: "the area"}: the exact building is not on file."
                    else -> "Pinned at the centre of ${loc?.city ?: "the city"}: the exact office position is not on file yet."
                },
                style = Cg.type.caption, color = Cg.colors.text3
            )
            Label("Openings${p.city?.let { " in $it" } ?: ""}")
            if (here.isNullOrEmpty()) Text(if (filtered) "No openings here match your filters." else "No open roles right now.", style = Cg.type.body, color = Cg.colors.text2)
            here?.take(6)?.forEach { j ->
                Row(Modifier.fillMaxWidth().clickable { onJob(j.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ScoreRing(j.score ?: 0, 40.dp)
                    Column(Modifier.weight(1f)) {
                        Text(j.title, style = Cg.type.bodyStrong, color = Cg.colors.text, maxLines = 2)
                        Text((j.cities.take(2) + ago(j.firstSeen)).filter { it.isNotEmpty() }.joinToString(" · "), style = Cg.type.caption, color = Cg.colors.text3)
                    }
                }
            }
            if ((here?.size ?: 0) > 6 || d.openTotal > (here?.size ?: 0)) {
                CgButton(if (filtered) "See all ${d.openTotal} openings at ${p.name}" else "See all ${here?.size ?: 0} openings at ${p.name}", { onCompany(p.companyId) }, kind = BtnKind.Text)
            }
        } else Skeleton(height = 120.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CgButton(if (saved) "Saved" else "Save", { vm.toggleSave(p.companyId) }, Modifier.weight(1f), BtnKind.Secondary, icon = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, block = false)
            CgButton("View company", { onCompany(p.companyId) }, Modifier.weight(2f), block = false)
        }
    }
}

@Composable
private fun FiltersPanel(vm: GlobeViewModel, controller: MapController, apply: () -> Unit) {
    val f = vm.filters
    fun set(n: Filters) { vm.setFilters(n, reload = false); vm.refreshCount(controller.bounds()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 32.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Filters", style = Cg.type.title, color = Cg.colors.text, modifier = Modifier.weight(1f))
            CgButton("Reset", { set(Filters()) }, kind = BtnKind.Text, block = false)
        }
        Label("Role category")
        ChipFlow { CATEGORIES.forEach { c -> CgChip(c, f.category == c, { set(f.copy(category = if (f.category == c) "" else c)) }) } }
        Label("Job type")
        ChipFlow { EMPLOYMENT.forEach { t -> CgChip(t.label, t.id in f.employment, { set(f.copy(employment = if (t.id in f.employment) f.employment - t.id else f.employment + t.id)) }) } }
        Label("Years of experience")
        ChipFlow {
            CgChip("Any", f.exp.isEmpty(), { set(f.copy(exp = "")) })
            EXPERIENCE.forEach { b -> CgChip(b.label, f.exp == b.id, { set(f.copy(exp = b.id)) }) }
        }
        Text("Jobs that do not state the years they want are always shown.", style = Cg.type.caption, color = Cg.colors.text3)
        Label("Minimum salary (LPA)")
        ChipFlow {
            CgChip("Any", f.minSalaryLpa == 0, { set(f.copy(minSalaryLpa = 0)) })
            SALARY_LPA.forEach { n -> CgChip("₹$n+", f.minSalaryLpa == n, { set(f.copy(minSalaryLpa = n)) }) }
        }
        if (f.minSalaryLpa > 0) Text("Only jobs that list a salary are shown: most postings do not.", style = Cg.type.caption, color = Cg.colors.text3)
        Label("Work mode")
        Segments(listOf("any" to "Any", "remote" to "Remote"), if (f.remote) "remote" else "any", { set(f.copy(remote = it == "remote")) })
        Label("Company")
        Segments(listOf("" to "Any", "product" to "Product", "service" to "Service"), f.type, { set(f.copy(type = it)) })
        Label("Posted within")
        Segments(listOf("" to "Any", "24h" to "24h", "7d" to "7 days", "30d" to "30 days"), f.posted, { set(f.copy(posted = it)) })
        SwitchRow("Matches only", "Companies with jobs that fit your profile", f.matches) { set(f.copy(matches = it)) }
        CgButton(vm.liveCount?.let { "Show $it ${if (it == 1) "company" else "companies"}" } ?: "Show companies", apply)
    }
}

@Composable
private fun SearchPanel(vm: GlobeViewModel, onCompany: (Long) -> Unit, onJob: (Long) -> Unit, onCity: (Double, Double) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val r = vm.results
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 32.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                com.careerglobe.app.ui.CgField("", vm.query, { vm.onQuery(it) }, placeholder = "Companies, jobs, cities", modifier = Modifier.focusRequester(focus))
            }
            CgButton("Cancel", { vm.closeSearch() }, kind = BtnKind.Text, block = false)
        }
        if (r == null && vm.recent.isNotEmpty()) {
            Label("Recent")
            ChipFlow { vm.recent.forEach { s -> CgChip(s, false, { vm.onQuery(s) }) } }
        }
        if (r != null) {
            if (r.cities.isNotEmpty()) Label("Cities")
            r.cities.forEach { c ->
                Row(Modifier.fillMaxWidth().clickable { onCity(c.lat, c.lon) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Place, null, tint = Cg.colors.accent)
                    Column { Text(c.city ?: "", style = Cg.type.bodyStrong, color = Cg.colors.text); Text("${c.companies} companies", style = Cg.type.caption, color = Cg.colors.text3) }
                }
            }
            if (r.companies.isNotEmpty()) Label("Companies")
            r.companies.forEach { c ->
                Row(Modifier.fillMaxWidth().clickable { onCompany(c.id) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Logo(c.logoUrl, c.name, 40.dp)
                    Column { Text(c.name, style = Cg.type.bodyStrong, color = Cg.colors.text); Text(c.type ?: "", style = Cg.type.caption, color = Cg.colors.text3) }
                }
            }
            if (r.jobs.isNotEmpty()) Label("Jobs")
            r.jobs.forEach { j ->
                Row(Modifier.fillMaxWidth().clickable { onJob(j.id) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Logo(j.logoUrl, j.companyName, 40.dp)
                    Column(Modifier.weight(1f)) { Text(j.title, style = Cg.type.bodyStrong, color = Cg.colors.text, maxLines = 2); Text("${j.companyName} · ${j.cities.take(2).joinToString(", ")}", style = Cg.type.caption, color = Cg.colors.text3) }
                }
            }
            if (r.cities.isEmpty() && r.companies.isEmpty() && r.jobs.isEmpty()) Text("Nothing found for \"${vm.query}\".", style = Cg.type.body, color = Cg.colors.text2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp))
        }
    }
}
