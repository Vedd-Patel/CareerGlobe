package com.careerglobe.app.map

import org.junit.Assert.assertEquals
import org.junit.Test

class ClusteringTest {
    private fun p(key: String, x: Float, y: Float, open: Int = 1, matches: Int = 0) = ClusterPoint(key, x, y, open, matches)

    @Test fun nearbyPinsShareOneBubbleLedByTheBestPin() {
        val g = clusterPoints(listOf(p("a", 0f, 0f, 3, 0), p("b", 10f, 10f, 5, 2), p("c", 400f, 400f)), 46f)
        assertEquals(2, g.size)
        assertEquals("b", g[0].seed)            // most matches leads
        assertEquals(setOf("a", "b"), g[0].members.toSet())
    }

    @Test fun pinsFarApartStaySeparate() {
        assertEquals(3, clusterPoints(listOf(p("a", 0f, 0f), p("b", 100f, 0f), p("c", 0f, 100f)), 46f).size)
    }

    @Test fun sameInputGivesSameLeaders() {
        val pts = listOf(p("x", 0f, 0f, 2), p("y", 5f, 5f, 2), p("z", 8f, 1f, 2))
        assertEquals(clusterPoints(pts, 46f), clusterPoints(pts.reversed(), 46f))
    }

    @Test fun compactNumbers() {
        assertEquals("950", compact(950)); assertEquals("1.2k", compact(1240)); assertEquals("2k", compact(2000)); assertEquals("12k", compact(12400))
    }
}
