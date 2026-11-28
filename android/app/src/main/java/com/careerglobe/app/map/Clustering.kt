package com.careerglobe.app.map

/** A pin projected to the screen. */
data class ClusterPoint(val key: String, val x: Float, val y: Float, val open: Int, val matches: Int)

data class Group(val seed: String, val members: List<String>)

/**
 * Screen-space clustering for the map: pins closer than `radius` pixels share one bubble. It runs on every
 * camera frame, so bubbles merge into their totals as you zoom out and split as you zoom in.
 * Points are visited best first (most matches, then most open jobs, then key) so the same pin keeps leading
 * its bubble from frame to frame.
 */
fun clusterPoints(points: List<ClusterPoint>, radius: Float): List<Group> {
    val order = points.sortedWith(compareByDescending<ClusterPoint> { it.matches }.thenByDescending { it.open }.thenBy { it.key })
    val taken = HashSet<String>()
    val r2 = radius * radius
    val groups = ArrayList<Group>()
    for (seed in order) {
        if (!taken.add(seed.key)) continue
        val members = arrayListOf(seed.key)
        for (p in order) {
            if (p.key in taken) continue
            val dx = p.x - seed.x
            val dy = p.y - seed.y
            if (dx * dx + dy * dy <= r2) { taken.add(p.key); members.add(p.key) }
        }
        groups.add(Group(seed.key, members))
    }
    return groups
}

/** 950 -> "950", 1240 -> "1.2k", 12400 -> "12k". */
fun compact(n: Int): String =
    if (n < 1000) n.toString() else if (n < 10000) "%.1fk".format(n / 1000.0).replace(".0k", "k") else "${Math.round(n / 1000.0)}k"

/** Bubble size class from its company count. */
fun clusterDp(companies: Int): Int = if (companies >= 100) 62 else if (companies >= 10) 46 else 34
