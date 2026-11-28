package com.careerglobe.app.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import com.careerglobe.app.App
import com.careerglobe.app.LocalApp
import com.careerglobe.app.data.Pin
import com.careerglobe.app.map.CgMap
import com.careerglobe.app.map.MapController
import com.careerglobe.app.map.MapStyleSource
import com.careerglobe.app.map.MarkerLayer
import com.careerglobe.app.map.MarkerModel
import com.careerglobe.app.map.AddressPin
import com.careerglobe.app.map.YouAreHere
import com.careerglobe.app.map.Regions
import com.careerglobe.app.map.mapStyle
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Radius
import com.careerglobe.app.ui.Banner
import com.careerglobe.app.ui.BannerKind
import com.careerglobe.app.ui.BottomSheet
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.CgChip
import com.careerglobe.app.util.updatedLabel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.maplibre.android.camera.CameraUpdateFactory

/** S14 Globe home, S15 company preview, S16 filters, S17 search: the map limited to the chosen region. */
@Composable
fun GlobeScreen(onCompany: (Long) -> Unit, onJob: (Long) -> Unit) {
    val app = LocalApp.current
    val vm: GlobeViewModel = viewModel(factory = viewModelFactory { initializer { GlobeViewModel(app) } })
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val controller = remember { MapController() }
    val markers = remember { MarkerModel() }
    val region = Regions.byId(app.prefs.region)
    val dark = Cg.colors.dark
    var style by remember { mutableStateOf<MapStyleSource?>(null) }
    var snap by remember { mutableIntStateOf(0) }
    var box by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    LaunchedEffect(dark) { style = mapStyle(dark) }

    val topPx = with(density) { 150.dp.roundToPx() }
    val bottomPx = with(density) { 130.dp.roundToPx() }
    val sheetPx = with(density) { (com.careerglobe.app.ui.sheetVisibleDp(snap.coerceAtLeast(1), box.height / density.density).dp).roundToPx() }

    // Where the map is -> what to load; clustering runs on every frame.
    controller.onIdle = {
        val b = controller.bounds(); val c = controller.center()
        if (b != null && c != null) vm.onView(b, c)
    }
    val radiusPx = with(density) { 46.dp.toPx() }
    val tick = controller.tick
    LaunchedEffect(tick, vm.pins, vm.selected?.companyId, box) {
        markers.update(vm.pins, vm.selected?.companyId, box.width, box.height, radiusPx) { p -> controller.project(p.lat, p.lon) }
    }
    LaunchedEffect(controller.ready) { if (controller.ready) controller.onIdle() }

    fun pick(p: Pin) {
        vm.select(p)
        if (snap == 0) snap = 1
        controller.flyTo(p.lat, p.lon, maxOf(controller.zoom(), 16.0), sheetPx, 1200)
    }

    fun openGroup(members: List<Pin>) {
        if (members.size == 1) return pick(members[0])
        val w = members.minOf { it.lon }; val e = members.maxOf { it.lon }; val s = members.minOf { it.lat }; val n = members.maxOf { it.lat }
        if (maxOf(e - w, n - s) < 1e-4 || controller.zoom() >= 14) { vm.showCluster(members); if (snap == 0) snap = 1 }
        else controller.fit(w, s, e, n, with(density) { 110.dp.roundToPx() })
    }

    fun locate() {
        scope.launch {
            try {
                val loc = LocationServices.getFusedLocationProviderClient(ctx)
                    .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token).await()
                if (loc == null) { vm.error = "Your phone could not find your location."; return@launch }
                vm.error = ""
                vm.userPos = loc.latitude to loc.longitude
                controller.flyTo(loc.latitude, loc.longitude, 13.5, sheetPx)
            } catch (e: Exception) { vm.error = "Your phone could not find your location. Check that location is on." }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) locate() else vm.error = "Location is blocked for this app. Allow it in Settings, then try again."
    }
    fun nearMe() {
        val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
        if (granted) locate() else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    Box(Modifier.fillMaxSize().background(Cg.colors.bg).onSizeChanged { box = it }) {
        CgMap(controller, region, style, topPx, bottomPx, Modifier.fillMaxSize())

        Box(Modifier.fillMaxSize()) {
            MarkerLayer(markers) { m -> openGroup(m.members) }
            vm.selected?.let { p ->
                val loc = vm.detail?.locations?.firstOrNull { it.id == p.locationId }
                val o = controller.project(loc?.lat ?: p.lat, loc?.lon ?: p.lon)
                if (o != null) { controller.tick.let { }; AddressPin(p, o.x, o.y, loc?.geoPrecision ?: "city", loc?.placeName) }
            }
            vm.userPos?.let { (la, lo) -> controller.project(la, lo)?.let { YouAreHere(it.x, it.y) } }
        }

        // Search, filters, chips
        Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(Radius.pill)).background(Cg.colors.surface.copy(alpha = 0.94f))
                        .border(1.dp, Cg.colors.line, RoundedCornerShape(Radius.pill)).clickable { vm.panel = Panel.Search; snap = 2 }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Search, null, tint = Cg.colors.text3)
                    Text("Companies, jobs, cities", style = Cg.type.body, color = Cg.colors.text3)
                }
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Cg.colors.surface.copy(alpha = 0.94f)).border(1.dp, Cg.colors.line, CircleShape)
                        .clickable { vm.panel = Panel.Filters; vm.refreshCount(controller.bounds()); snap = 2 },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Tune, "Filters, ${vm.filters.activeCount} on", tint = Cg.colors.text)
                    if (vm.filters.activeCount > 0) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp).clip(CircleShape).background(Cg.colors.accent), contentAlignment = Alignment.Center) {
                        Text("${vm.filters.activeCount}", style = Cg.type.caption.copy(fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp)), color = Cg.colors.onAccent)
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val f = vm.filters
                CgChip("Near me", false, { nearMe() }, leading = Icons.Rounded.MyLocation)
                CgChip("Matches only", f.matches, { vm.setFilters(f.copy(matches = !f.matches)) })
                CgChip("Remote", f.remote, { vm.setFilters(f.copy(remote = !f.remote)) })
                CgChip("Internships", "intern" in f.employment, { vm.setFilters(f.copy(employment = f.employment.toggle("intern"))) })
                CgChip("Full-time", "full_time" in f.employment, { vm.setFilters(f.copy(employment = f.employment.toggle("full_time"))) })
                CgChip("Software", f.category == "Software Engineering", { vm.setFilters(f.copy(category = if (f.category == "Software Engineering") "" else "Software Engineering")) })
                CgChip("Product", f.type == "product", { vm.setFilters(f.copy(type = if (f.type == "product") "" else "product")) })
                CgChip("Hiring now", f.hiring, { vm.setFilters(f.copy(hiring = !f.hiring)) })
            }
            vm.updated?.let { Text(updatedLabel(it), style = Cg.type.caption, color = Cg.colors.text2,
                modifier = Modifier.clip(RoundedCornerShape(Radius.pill)).background(Cg.colors.surface.copy(alpha = 0.94f)).border(1.dp, Cg.colors.line, RoundedCornerShape(Radius.pill)).padding(horizontal = 12.dp, vertical = 5.dp)) }
            if (vm.error.isNotEmpty()) Banner(vm.error, BannerKind.Err)
        }

        // Zoom buttons
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).padding(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((icon, dz) in listOf(Icons.Rounded.Add to 1.0, Icons.Rounded.Remove to -1.0)) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(Cg.colors.surface.copy(alpha = 0.94f)).border(1.dp, Cg.colors.line, CircleShape)
                    .clickable { controller.map?.animateCamera(CameraUpdateFactory.zoomBy(dz), 300) }, contentAlignment = Alignment.Center) {
                    Icon(icon, if (dz > 0) "Zoom in" else "Zoom out", tint = Cg.colors.text)
                }
            }
        }

        if (vm.firstVisit) {
            Column(
                Modifier.align(Alignment.Center).padding(32.dp).clip(RoundedCornerShape(Radius.xl)).background(Cg.colors.surface).border(1.dp, Cg.colors.line, RoundedCornerShape(Radius.xl)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Pinch to zoom, drag to move", style = Cg.type.heading, color = Cg.colors.text)
                Text("Green pins have jobs that match you. Tap a pin to see the company.", style = Cg.type.body, color = Cg.colors.text2)
                CgButton("Got it", { vm.dismissHint() }, block = false)
            }
        }

        BottomSheet(
            snap, { snap = it },
            handle = {
                Text(
                    vm.selected?.name ?: "${vm.inView.size} ${if (vm.inView.size == 1) "company" else "companies"} in view",
                    style = Cg.type.caption, color = Cg.colors.text2, modifier = Modifier.padding(bottom = 10.dp)
                )
            }
        ) {
            GlobePanel(vm, onCompany, onJob, controller, snap, setSnap = { snap = it }, onFly = { la, lo -> controller.flyTo(la, lo, 10.0, sheetPx) }, onPick = ::pick,
                onClose = { vm.close(); controller.setBottomPadding(0) })
        }
    }
}

private fun List<String>.toggle(id: String) = if (id in this) this - id else this + id
