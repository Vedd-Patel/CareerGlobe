package com.careerglobe.app.map

import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.careerglobe.app.data.Pin
import com.careerglobe.app.data.pinKind
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.GlobeColors
import com.careerglobe.app.ui.Logo
import kotlin.math.roundToInt

/** One bubble or pin on screen. `enterFrom`/`leaveTo` are offsets (px) to the bubble it split from or merged into. */
class MarkerUi(
    val key: String, val x: Float, val y: Float, val members: List<Pin>,
    val enterFrom: Offset = Offset.Zero, val leaving: Boolean = false, val leaveTo: Offset = Offset.Zero, val grew: Boolean = false
)

/**
 * Pins are clustered on screen on every camera frame: bubbles show their total open jobs, merge into a
 * neighbour as you zoom out and slide back out as you zoom in (like stops on a transit map).
 */
class MarkerModel {
    var items by mutableStateOf<List<MarkerUi>>(emptyList()); private set
    private val live = LinkedHashMap<String, MarkerUi>()
    private val signature = HashMap<String, String>()
    private var owner = HashMap<String, String>()
    private val leaving = LinkedHashMap<String, MarkerUi>()
    private val handler = Handler(Looper.getMainLooper())

    fun update(pins: List<Pin>, hideCompanyId: Long?, width: Int, height: Int, radiusPx: Float, project: (Pin) -> Offset?) {
        val byKey = pins.associateBy { it.locationId.toString() }
        val screen = HashMap<String, ClusterPoint>()
        for (p in pins) {
            if (p.companyId == hideCompanyId) continue
            val o = project(p) ?: continue
            if (o.x < -120 || o.y < -120 || o.x > width + 120 || o.y > height + 120) continue
            screen[p.locationId.toString()] = ClusterPoint(p.locationId.toString(), o.x, o.y, p.openJobs, p.matches)
        }
        val groups = clusterPoints(screen.values.toList(), radiusPx)
        val nextOwner = HashMap<String, String>()
        for (g in groups) for (m in g.members) nextOwner[m] = g.seed
        val seen = HashSet<String>()
        val next = ArrayList<MarkerUi>()
        for (g in groups) {
            seen.add(g.seed)
            val me = screen[g.seed]!!
            val members = g.members.mapNotNull { byKey[it] }
            val sig = "${members.size}|${members.sumOf { it.openJobs }}"
            val prev = live[g.seed]
            val enter = if (prev == null) {
                val from = owner[g.seed]
                val par = if (from != null && from != g.seed) screen[from] else null
                if (par != null) Offset(par.x - me.x, par.y - me.y) else Offset.Zero
            } else prev.enterFrom
            val grew = prev != null && signature[g.seed]?.let { !it.startsWith("${members.size}|") } == true
            signature[g.seed] = sig
            val ui = MarkerUi(g.seed, me.x, me.y, members, enter, grew = grew)
            live[g.seed] = ui
            leaving.remove(g.seed)
            next.add(ui)
        }
        // Bubbles that merged slide into the one that absorbed them, then go.
        for (k in live.keys.toList()) {
            if (k in seen) continue
            val old = live.remove(k)!!
            signature.remove(k)
            val to = screen[nextOwner[k] ?: ""]
            val gone = MarkerUi(k, old.x, old.y, old.members, leaving = true, leaveTo = if (to != null) Offset(to.x - old.x, to.y - old.y) else Offset.Zero)
            leaving[k] = gone
            handler.postDelayed({ if (leaving[k] === gone) { leaving.remove(k); publish(next = null) } }, 320)
        }
        owner = nextOwner
        publish(next)
    }

    private var current: List<MarkerUi> = emptyList()
    private fun publish(next: List<MarkerUi>?) {
        if (next != null) current = next
        items = current + leaving.values
    }

    fun clear() { live.clear(); leaving.clear(); signature.clear(); owner.clear(); current = emptyList(); items = emptyList() }
}

private fun compactCount(n: Int) = compact(n)

/** Draws the model's bubbles and pins over the map. */
@Composable
fun MarkerLayer(model: MarkerModel, onTap: (MarkerUi) -> Unit) {
    for (m in model.items) androidx.compose.runtime.key(m.key + if (m.leaving) "-gone" else "") { MarkerView(m, onTap) }
}

@Composable
private fun MarkerView(m: MarkerUi, onTap: (MarkerUi) -> Unit) {
    val density = LocalDensity.current
    val t = remember { Animatable(if (m.leaving) 1f else 0f) }
    LaunchedEffect(m.leaving) { t.animateTo(if (m.leaving) 0f else 1f, tween(300)) }
    val total = m.members.sumOf { it.openJobs }
    val matches = m.members.sumOf { it.matches }
    val single = m.members.size == 1
    val hit = 44.dp
    val hitPx = with(density) { hit.toPx() }
    val travel = if (m.leaving) m.leaveTo else m.enterFrom
    Box(
        Modifier
            .layout { measurable, c ->
                val p = measurable.measure(c)
                layout(p.width, p.height) { p.place((m.x - p.width / 2f).roundToInt(), (m.y - p.height / 2f).roundToInt()) }
            }
            .graphicsLayer {
                val k = 1f - t.value
                translationX = travel.x * k; translationY = travel.y * k
                alpha = t.value; scaleX = 0.6f + 0.4f * t.value; scaleY = scaleX
            }
            .size(maxOf(hit, 62.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = !m.leaving) { onTap(m) },
        contentAlignment = Alignment.Center
    ) {
        if (single) {
            val p = m.members[0]
            val col = when (pinKind(p.matches, p.openJobs)) { "match" -> GlobeColors.pinMatch; "hiring" -> GlobeColors.pinHiring; else -> GlobeColors.pinIdle }
            Box(Modifier.size(16.dp).clip(CircleShape).background(GlobeColors.pinStroke).padding(2.dp).clip(CircleShape).background(col))
        } else {
            val d = clusterDp(m.members.size)
            val col = if (matches > 0) GlobeColors.cluster else if (total > 0) GlobeColors.pinHiring else GlobeColors.pinIdle
            Box(Modifier.size(d.dp).clip(CircleShape).background(GlobeColors.pinStroke).padding(2.dp).clip(CircleShape).background(col), contentAlignment = Alignment.Center) {
                Text(compactCount(total), color = GlobeColors.clusterText, fontSize = if (d >= 62) 16.sp else 13.sp, style = Cg.type.bodyStrong.copy(fontSize = if (d >= 62) 16.sp else 13.sp))
            }
        }
    }
}

/** The picked company: a pin whose tip is the office position, with a small label above it. */
@Composable
fun AddressPin(p: Pin, x: Float, y: Float, precision: String, placeName: String?, modifier: Modifier = Modifier) {
    val approximate = precision != "office"
    val c = Cg.colors
    Column(
        modifier.layout { measurable, cons ->
            val pl = measurable.measure(cons)
            layout(pl.width, pl.height) { pl.place((x - pl.width / 2f).roundToInt(), (y - pl.height).roundToInt()) }
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(14.dp)).background(c.surface.copy(alpha = 0.94f)).border(1.dp, c.line, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!p.logoUrl.isNullOrBlank()) { Logo(p.logoUrl, p.name, 22.dp); Box(Modifier.size(6.dp)) }
            Column {
                Text(p.name, style = Cg.type.bodyStrong.copy(fontSize = 13.sp, lineHeight = 16.sp), color = c.text)
                Text("${p.openJobs} open · ${when (precision) { "office" -> "office"; "area" -> placeName ?: "area"; else -> "city centre" }}", style = Cg.type.caption.copy(fontSize = 11.sp), color = c.text2)
            }
        }
        Canvas(Modifier.size(width = 22.dp, height = 28.dp)) {
            val col = if (approximate) GlobeColors.pinIdle else GlobeColors.cluster
            drawCircle(col, radius = size.width / 2.2f, center = Offset(size.width / 2, size.width / 2))
            drawCircle(Color.White, radius = size.width / 5f, center = Offset(size.width / 2, size.width / 2))
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * 0.14f, size.width * 0.72f); lineTo(size.width / 2, size.height); lineTo(size.width * 0.86f, size.width * 0.72f); close()
            }
            drawPath(path, col)
        }
    }
}

/** The member's own position (the blue dot). */
@Composable
fun YouAreHere(x: Float, y: Float) {
    Box(
        Modifier.layout { m, c -> val p = m.measure(c); layout(p.width, p.height) { p.place((x - p.width / 2f).roundToInt(), (y - p.height / 2f).roundToInt()) } }
            .size(22.dp).clip(CircleShape).background(Color(0x332F6FE0)),
        contentAlignment = Alignment.Center
    ) { Box(Modifier.size(12.dp).clip(CircleShape).background(Color.White).padding(2.dp).clip(CircleShape).background(Color(0xFF2F6FE0))) }
}
