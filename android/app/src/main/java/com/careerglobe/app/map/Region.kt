package com.careerglobe.app.map

/**
 * A region the map is centred on and limited to. Choosing a region zooms the map to it and keeps the camera
 * inside it, so only that part of the world is shown. India is the only region today; add more here.
 */
data class Region(val id: String, val name: String, val west: Double, val south: Double, val east: Double, val north: Double) {
    val centerLat get() = (south + north) / 2
    val centerLon get() = (west + east) / 2
}

object Regions {
    val India = Region("in", "India", 67.5, 6.0, 98.0, 37.5)
    val all = listOf(India)
    fun byId(id: String?) = all.firstOrNull { it.id == id } ?: India
}
