package com.careerglobe.app.map

import android.graphics.PointF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.careerglobe.app.screens.Bounds
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

/** Talks to the map: where things are on screen, and moving the camera. `tick` changes on every camera frame. */
@Stable
class MapController {
    var map by mutableStateOf<MapLibreMap?>(null)
    var ready by mutableStateOf(false)
    var tick by mutableIntStateOf(0)
    var onIdle: () -> Unit = {}
    var homeZoom = 0.0

    fun project(lat: Double, lon: Double): Offset? {
        val m = map ?: return null
        val p: PointF = m.projection.toScreenLocation(LatLng(lat, lon))
        return Offset(p.x, p.y)
    }

    fun bounds(): Bounds? {
        val r = map?.projection?.visibleRegion?.latLngBounds ?: return null
        return Bounds(r.longitudeWest, r.latitudeSouth, r.longitudeEast, r.latitudeNorth)
    }

    fun center(): Pair<Double, Double>? = map?.cameraPosition?.target?.let { it.latitude to it.longitude }
    fun zoom(): Double = map?.cameraPosition?.zoom ?: 0.0

    /** Fly to a point, leaving `bottomPx` of the screen free for the sheet. */
    fun flyTo(lat: Double, lon: Double, zoom: Double, bottomPx: Int = 0, ms: Int = 900) {
        val m = map ?: return
        val cam = CameraPosition.Builder().target(LatLng(lat, lon)).zoom(zoom).padding(0.0, 0.0, 0.0, bottomPx.toDouble()).build()
        m.animateCamera(CameraUpdateFactory.newCameraPosition(cam), ms)
    }

    fun fit(west: Double, south: Double, east: Double, north: Double, padPx: Int, maxZoom: Double = 15.0) {
        val m = map ?: return
        val b = LatLngBounds.Builder().include(LatLng(south, west)).include(LatLng(north, east)).build()
        val cam = m.getCameraForLatLngBounds(b, intArrayOf(padPx, padPx, padPx, padPx)) ?: return
        val z = minOf(cam.zoom, maxZoom)
        m.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(cam).zoom(z).build()), 650)
    }

    fun setBottomPadding(px: Int) { map?.setPadding(0, 0, 0, px) }
}

/**
 * The map, centred on and limited to a region (India): the camera starts with the whole region in view, cannot
 * zoom out past it and cannot be dragged outside it, so only that part of the world is ever shown.
 */
@Composable
fun CgMap(
    controller: MapController, region: Region, style: MapStyleSource?, topPaddingPx: Int, bottomPaddingPx: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember { MapView(context) }
    var size by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    DisposableEffect(lifecycle, mapView) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        // The view is created after ON_CREATE has already fired for this screen.
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) mapView.onCreate(null)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStart()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onResume()
        onDispose {
            lifecycle.removeObserver(obs)
            mapView.onPause(); mapView.onStop(); mapView.onDestroy()
            controller.map = null; controller.ready = false
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            controller.map = m
            m.uiSettings.apply { isRotateGesturesEnabled = false; isTiltGesturesEnabled = false; isCompassEnabled = false; isLogoEnabled = false; isAttributionEnabled = true }
            m.setMaxZoomPreference(19.0)
            m.addOnCameraMoveListener { controller.tick++ }
            m.addOnCameraIdleListener { controller.tick++; controller.onIdle() }
        }
    }

    LaunchedEffect(controller.map, style) {
        val m = controller.map ?: return@LaunchedEffect
        val s = style ?: return@LaunchedEffect
        val builder = when (s) { is MapStyleSource.Url -> Style.Builder().fromUri(s.url); is MapStyleSource.Json -> Style.Builder().fromJson(s.json) }
        m.setStyle(builder) { controller.ready = true }
    }

    // Start with the whole region in view (and keep it the minimum zoom) once the map has a size.
    LaunchedEffect(controller.map, region, topPaddingPx, bottomPaddingPx, size) {
        val m = controller.map ?: return@LaunchedEffect
        if (size.width == 0 || size.height == 0) return@LaunchedEffect
        val b = LatLngBounds.Builder().include(LatLng(region.south, region.west)).include(LatLng(region.north, region.east)).build()
        val pad = 24
        val cam = m.getCameraForLatLngBounds(b, intArrayOf(pad, topPaddingPx, pad, bottomPaddingPx)) ?: return@LaunchedEffect
        m.setLatLngBoundsForCameraTarget(
            LatLngBounds.Builder().include(LatLng(region.south - 1, region.west - 1)).include(LatLng(region.north + 1, region.east + 1)).build()
        )
        m.setMinZoomPreference((cam.zoom - 0.3).coerceAtLeast(2.0))
        controller.homeZoom = cam.zoom
        m.moveCamera(CameraUpdateFactory.newCameraPosition(cam))
        controller.tick++
    }

    AndroidView({ mapView }, modifier.onSizeChanged { size = it })
}
