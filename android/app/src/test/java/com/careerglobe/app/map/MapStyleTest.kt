package com.careerglobe.app.map

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapStyleTest {
    @Test fun parsesHexRgbAndHsl() {
        assertEquals(0.0, parseColor("#000")!![2], 1e-9)
        assertEquals(1.0, parseColor("#ffffff")!![2], 1e-9)
        assertEquals(0.5, parseColor("hsl(0, 0%, 50%)")!![2], 1e-9)
        assertEquals(12.0 / 255, parseColor("rgb(12,12,12)")!![2], 1e-9)
        assertNotNull(parseColor("rgba(60,60,60,0.8)"))
    }

    @Test fun liftingMakesBlackLighterAndKeepsAlpha() {
        val out = liftColor("rgba(0,0,0,0.5)")
        val c = parseColor(out)!!
        assertTrue(c[2] > 0.15)
        assertEquals(0.5, c[3], 1e-9)
    }

    @Test fun unknownColoursAreLeftAlone() {
        assertEquals("not-a-colour", liftColor("not-a-colour"))
    }

    @Test fun waterGetsItsOwnBlueAndLabelsBecomeBright() {
        val style = Json.parseToJsonElement(
            """{"layers":[{"id":"water","type":"fill","paint":{"fill-color":"rgb(27,27,29)"}},
               {"id":"place_city","type":"symbol","paint":{"text-color":"rgb(101,101,101)"}}]}"""
        ).jsonObject
        val layers = liftStyle(style)["layers"]!!.jsonArray
        assertEquals("#1f6fb8", layers[0].jsonObject["paint"]!!.jsonObject["fill-color"]!!.jsonPrimitive.content)
        assertEquals("#ffffff", layers[1].jsonObject["paint"]!!.jsonObject["text-color"]!!.jsonPrimitive.content)
    }
}
