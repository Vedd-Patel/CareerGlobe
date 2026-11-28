package com.careerglobe.app.map

import com.careerglobe.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// The light map is OpenFreeMap's positron style. Its dark style is nearly black, so it is fetched and
// every fill, line and background colour is lifted into a warm grey-brown (the same treatment as the web
// app, see web/src/lib/map/style.ts). Water, parks, buildings and each road class get fixed colours so they
// read apart at a glance, and labels are bright with a dark outline.

private const val LIGHT_STYLE = "https://tiles.openfreemap.org/styles/positron"
private const val DARK_STYLE = "https://tiles.openfreemap.org/styles/dark"

/** A style URL, or the lifted dark style as JSON. */
sealed interface MapStyleSource {
    data class Url(val url: String) : MapStyleSource
    data class Json(val json: String) : MapStyleSource
}

private val COLOR_KEYS = setOf("background-color", "fill-color", "fill-outline-color", "line-color", "fill-extrusion-color", "circle-color", "text-halo-color")

private val DARK_PAINT: Map<String, Map<String, String>> = mapOf(
    "background" to mapOf("background-color" to "#2e2b28"),
    "landuse_residential" to mapOf("fill-color" to "#35312d"),
    "landcover_wood" to mapOf("fill-color" to "#35493a"),
    "landuse_park" to mapOf("fill-color" to "#3b5640"),
    "water" to mapOf("fill-color" to "#1f6fb8"),
    "waterway" to mapOf("line-color" to "#3d8fd6"),
    "building" to mapOf("fill-color" to "#47423c"),
    "highway_path" to mapOf("line-color" to "#6d655c"),
    "highway_minor" to mapOf("line-color" to "#7b736a"),
    "highway_major_casing" to mapOf("line-color" to "#2b2825"),
    "highway_major_inner" to mapOf("line-color" to "#a39a8e"),
    "highway_major_subtle" to mapOf("line-color" to "#8c8478"),
    "highway_motorway_casing" to mapOf("line-color" to "#2b2825"),
    "highway_motorway_inner" to mapOf("line-color" to "#d9a35b"),
    "highway_motorway_subtle" to mapOf("line-color" to "#9a7a4a"),
    "railway" to mapOf("line-color" to "#6a6259"),
    "boundary_state" to mapOf("line-color" to "#8a8176"),
    "boundary_country_z0-4" to mapOf("line-color" to "#a39a8e"),
    "boundary_country_z5-" to mapOf("line-color" to "#a39a8e")
)

private const val LABEL_TEXT = "#f6f1e7"
private val LABEL_COLORS = listOf(
    Regex("^water") to "#7fd0ff", Regex("^highway_name") to "#e9c98f",
    Regex("^place_(state|country)") to "#ffd479", Regex("^place_(city|town)") to "#ffffff"
)

/** [h 0-360, s 0-1, l 0-1, a] for "#abc", "rgb()", "rgba()", "hsl()", "hsla()", or null. */
internal fun parseColor(input: String): DoubleArray? {
    val v = input.trim().lowercase()
    val rgba: DoubleArray = Regex("^#([0-9a-f]{3,8})$").find(v)?.let { m ->
        var h = m.groupValues[1]
        if (h.length == 3 || h.length == 4) h = h.map { "$it$it" }.joinToString("")
        if (h.length != 6 && h.length != 8) return null
        doubleArrayOf(
            h.substring(0, 2).toInt(16) / 255.0, h.substring(2, 4).toInt(16) / 255.0, h.substring(4, 6).toInt(16) / 255.0,
            if (h.length == 8) h.substring(6, 8).toInt(16) / 255.0 else 1.0
        )
    } ?: Regex("^rgba?\\(([^)]+)\\)$").find(v)?.let { m ->
        val n = m.groupValues[1].split(Regex("[\\s,/]+")).filter { it.isNotEmpty() }
            .map { x -> if (x.endsWith("%")) x.dropLast(1).toDoubleOrNull()?.let { it / 100 * 255 } else x.toDoubleOrNull() }
        if (n.size < 3 || n.any { it == null }) return null
        doubleArrayOf(n[0]!! / 255, n[1]!! / 255, n[2]!! / 255, if (n.size > 3) n[3]!!.let { if (it > 1) it / 255 else it } else 1.0)
    } ?: Regex("^hsla?\\(([^)]+)\\)$").find(v)?.let { m ->
        val n = m.groupValues[1].split(Regex("[\\s,/]+")).filter { it.isNotEmpty() }.map { it.removeSuffix("%").toDoubleOrNull() }
        if (n.size < 3 || n.any { it == null }) return null
        return doubleArrayOf(((n[0]!! % 360) + 360) % 360, n[1]!! / 100, n[2]!! / 100, if (n.size > 3) n[3]!! else 1.0)
    } ?: return null
    val (r, g, b) = rgba
    val a = rgba[3]
    val mx = max(r, max(g, b)); val mn = min(r, min(g, b)); val l = (mx + mn) / 2; val d = mx - mn
    if (d == 0.0) return doubleArrayOf(0.0, 0.0, l, a)
    val sat = d / (1 - abs(2 * l - 1))
    val hue = when (mx) { r -> (g - b) / d + (if (g < b) 6 else 0); g -> (b - r) / d + 2; else -> (r - g) / d + 4 }
    return doubleArrayOf(hue * 60, sat, l, a)
}

/** Neutrals become a warm grey, tinted colours keep their hue; everything gets lighter. */
internal fun liftColor(input: String, boost: Double = 0.0): String {
    val c = parseColor(input) ?: return input
    val (h, s, l, a) = c.toList()
    val neutral = s < 0.2
    val hue = if (neutral) 32.0 else h
    val sat = if (neutral) 0.07 else s * 0.8
    val light = min(0.9, (if (neutral) 0.2 else 0.22) + l * 0.55 + boost)
    return "hsla(%.0f, %.0f%%, %.1f%%, %s)".format(hue, sat * 100, light * 100, a)
}

private fun liftValue(v: JsonElement, boost: Double): JsonElement = when (v) {
    is JsonPrimitive -> if (v.isString) JsonPrimitive(liftColor(v.content, boost)) else v
    is JsonArray -> JsonArray(v.mapIndexed { i, x -> if (i == 0 && x is JsonPrimitive && x.isString) x else liftValue(x, boost) })
    is JsonObject -> JsonObject(v.mapValues { (k, x) -> if (k == "stops" && x is JsonArray) JsonArray(x.map { s -> if (s is JsonArray && s.size == 2) JsonArray(listOf(s[0], liftValue(s[1], boost))) else s }) else liftValue(x, boost) })
    else -> v
}

/** The style with every colour lifted and the fixed colours for water, roads, parks and labels applied. */
internal fun liftStyle(style: JsonObject): JsonObject {
    val layers = (style["layers"] as? JsonArray ?: JsonArray(emptyList())).map { el ->
        val layer = el.jsonObject
        val id = layer["id"]?.jsonPrimitive?.content ?: ""
        val type = layer["type"]?.jsonPrimitive?.content ?: ""
        val paint = layer["paint"] as? JsonObject ?: return@map el
        val next = paint.toMutableMap()
        for (k in paint.keys) if (k in COLOR_KEYS) next[k] = liftValue(paint[k]!!, if (k == "line-color") 0.1 else 0.0)
        DARK_PAINT[id]?.forEach { (k, v) -> next[k] = JsonPrimitive(v) }
        if (type == "symbol" && next["text-color"] is JsonPrimitive) {
            next["text-color"] = JsonPrimitive(LABEL_COLORS.firstOrNull { it.first.containsMatchIn(id) }?.second ?: LABEL_TEXT)
            next["text-halo-color"] = JsonPrimitive(if (id.startsWith("water")) "#0f3556" else "#1a1816")
            next["text-halo-width"] = JsonPrimitive(1.6)
        }
        JsonObject(layer + ("paint" to JsonObject(next)))
    }
    return JsonObject(style + ("layers" to JsonArray(layers)))
}

private val http = OkHttpClient()

/** The style for the theme. A configured MAP_STYLE_URL always wins; the dark one falls back to the plain URL. */
suspend fun mapStyle(dark: Boolean): MapStyleSource {
    if (BuildConfig.MAP_STYLE_URL.isNotEmpty()) return MapStyleSource.Url(BuildConfig.MAP_STYLE_URL)
    if (!dark) return MapStyleSource.Url(LIGHT_STYLE)
    return try {
        val text = withContext(Dispatchers.IO) {
            http.newCall(Request.Builder().url(DARK_STYLE).build()).execute().use { check(it.isSuccessful); it.body.string() }
        }
        MapStyleSource.Json(Json.encodeToString(JsonObject.serializer(), liftStyle(Json.parseToJsonElement(text).jsonObject)))
    } catch (e: Exception) {
        MapStyleSource.Url(DARK_STYLE)
    }
}
