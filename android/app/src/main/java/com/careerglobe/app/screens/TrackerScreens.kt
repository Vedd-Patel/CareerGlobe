package com.careerglobe.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.unit.dp
import com.careerglobe.app.LocalApp
import com.careerglobe.app.data.ApiError
import com.careerglobe.app.data.AppStats
import com.careerglobe.app.data.ApplicationCard
import com.careerglobe.app.data.ApplicationDetail
import com.careerglobe.app.data.ApplicationList
import com.careerglobe.app.data.jsonOf
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Radius
import com.careerglobe.app.ui.Banner
import com.careerglobe.app.ui.BannerKind
import com.careerglobe.app.ui.BtnKind
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.CgCard
import com.careerglobe.app.ui.CgChip
import com.careerglobe.app.ui.CgField
import com.careerglobe.app.ui.DetailPage
import com.careerglobe.app.ui.EmptyState
import com.careerglobe.app.ui.Logo
import com.careerglobe.app.ui.SectionTitle
import com.careerglobe.app.ui.SkeletonCards
import com.careerglobe.app.ui.StatusPill
import com.careerglobe.app.ui.TabPage
import com.careerglobe.app.ui.statusLabel
import com.careerglobe.app.util.ago
import com.careerglobe.app.util.shortDate
import com.careerglobe.app.util.timeOfDay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val COLUMNS = listOf("saved", "applied", "interview", "offer", "rejected", "withdrawn")

/** S23 tracker board (segmented tabs with counts; each card has a menu to move it) and S25 stats. */
@Composable
fun TrackerScreen(onApplication: (Long) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<ApplicationCard>?>(null) }
    var stats by remember { mutableStateOf(AppStats()) }
    var error by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("saved") }

    LaunchedEffect(Unit) {
        try { items = app.api.get<ApplicationList>("/v1/applications").items; stats = app.api.get("/v1/applications/stats") }
        catch (e: ApiError) { error = e.message } catch (e: Exception) { error = "Could not load your tracker." }
    }
    fun move(c: ApplicationCard, to: String) {
        if (c.status == to) return
        val from = c.status
        items = items?.map { if (it.id == c.id) it.copy(status = to) else it }
        scope.launch {
            try { app.api.patch<kotlinx.serialization.json.JsonElement>("/v1/applications/${c.id}", jsonOf("status" to to)); stats = app.api.get("/v1/applications/stats") }
            catch (e: Exception) { items = items?.map { if (it.id == c.id) it.copy(status = from) else it }; error = "Could not move the card. Try again." }
        }
    }
    fun count(s: String) = when (s) { "saved" -> stats.saved; "applied" -> stats.applied; "interview" -> stats.interview; "offer" -> stats.offer; "rejected" -> stats.rejected; else -> stats.withdrawn }

    TabPage("Tracker", header = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf("saved", "applied", "interview", "offer").forEach { s ->
                Column { Text("${count(s)}", style = Cg.type.numeric, color = Cg.colors.status(s)); Text(statusLabel(s), style = Cg.type.caption, color = Cg.colors.text3) }
            }
            Column { Text(stats.responseRate?.let { "${Math.round(it * 100)}%" } ?: "–", style = Cg.type.numeric, color = Cg.colors.text); Text("Response", style = Cg.type.caption, color = Cg.colors.text3) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            COLUMNS.forEach { s -> CgChip("${statusLabel(s)} ${count(s)}", tab == s, { tab = s }) }
        }
    }) {
        val list = items
        when {
            error.isNotEmpty() -> Banner(error, BannerKind.Err)
            list == null -> SkeletonCards(4)
            list.none { it.status == tab } -> EmptyState(
                if (list.isEmpty()) "Nothing tracked yet" else "Nothing in ${statusLabel(tab)}",
                if (list.isEmpty()) "Save a job or mark one as applied and it appears here." else "Move a card here from its menu.", Icons.Rounded.ViewKanban
            )
            else -> list.filter { it.status == tab }.forEach { c -> TrackerCard(c, onOpen = { onApplication(c.id) }, onMove = { move(c, it) }) }
        }
    }
}

@Composable
private fun TrackerCard(c: ApplicationCard, onOpen: () -> Unit, onMove: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    CgCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Logo(c.logoUrl, c.companyName, 40.dp)
            Column(Modifier.weight(1f)) {
                Text(c.title, style = Cg.type.bodyStrong, color = Cg.colors.text, maxLines = 2)
                Text(c.companyName, style = Cg.type.caption, color = Cg.colors.text3)
            }
            Box {
                Icon(Icons.Rounded.MoreVert, "Move ${c.title}", Modifier.size(28.dp).clickable { menu = true }, tint = Cg.colors.text2)
                DropdownMenu(menu, { menu = false }) {
                    COLUMNS.forEach { s -> DropdownMenuItem({ Text(if (s == c.status) "${statusLabel(s)} ✓" else "Move to ${statusLabel(s)}") }, { menu = false; onMove(s) }) }
                }
            }
        }
        if (c.jobStatus == "closed") Text("Job closed", style = Cg.type.caption, color = Cg.colors.rejected)
        c.nextStep?.takeIf { it.isNotEmpty() }?.let { Text("Next: $it${c.nextStepAt?.let { d -> " · ${shortDate(d)}" } ?: ""}", style = Cg.type.caption, color = Cg.colors.text2) }
        Text(ago(c.updatedAt), style = Cg.type.caption, color = Cg.colors.text3)
    }
}

private val localFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private fun toIso(local: String): String? = runCatching { LocalDateTime.parse(local.trim(), localFmt).atZone(ZoneId.systemDefault()).toInstant().toString() }.getOrNull()
private fun toLocal(iso: String?): String = iso?.let { runCatching { java.time.Instant.parse(it).atZone(ZoneId.systemDefault()).format(localFmt) }.getOrNull() } ?: ""

/** S24: status, timeline, interview rounds, notes, next step with a date. */
@Composable
fun ApplicationScreen(id: Long, onBack: () -> Unit, onJob: (Long) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var d by remember { mutableStateOf<ApplicationDetail?>(null) }
    var error by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var notesSaved by remember { mutableStateOf(true) }
    var nextStep by remember { mutableStateOf("") }
    var nextAt by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var roundKind by remember { mutableStateOf("Technical") }
    var roundAt by remember { mutableStateOf("") }
    var roundNotes by remember { mutableStateOf("") }
    var statusMenu by remember { mutableStateOf(false) }

    suspend fun load() {
        try {
            val r = app.api.get<ApplicationDetail>("/v1/applications/$id"); d = r
            notes = r.application.notes; nextStep = r.application.nextStep ?: ""; nextAt = toLocal(r.application.nextStepAt)
        } catch (e: ApiError) { error = if (e.status == 404) "This application is not in your tracker." else "Could not load it." } catch (e: Exception) { error = "Could not load it." }
    }
    LaunchedEffect(id) { load() }
    // Notes save by themselves a moment after typing stops.
    LaunchedEffect(notes) {
        if (d == null || notes == d?.application?.notes) return@LaunchedEffect
        notesSaved = false; kotlinx.coroutines.delay(800)
        runCatching { app.api.patch<kotlinx.serialization.json.JsonElement>("/v1/applications/$id", jsonOf("notes" to notes)) }.onSuccess { notesSaved = true }
    }

    DetailPage("Tracker", onBack) {
        val x = d
        when {
            error.isNotEmpty() -> Banner(error, BannerKind.Err)
            x == null -> SkeletonCards(3)
            else -> {
                val a = x.application
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Logo(a.logoUrl, a.companyName, 48.dp)
                    Column(Modifier.weight(1f)) { Text(a.title, style = Cg.type.heading, color = Cg.colors.text); Text(a.companyName, style = Cg.type.body, color = Cg.colors.text2) }
                }
                if (a.jobStatus == "closed") Banner("This job is no longer on the company's careers page.", BannerKind.Warn)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box {
                        Row(Modifier.clickable { statusMenu = true }, verticalAlignment = Alignment.CenterVertically) { StatusPill(a.status); Text("  Change", style = Cg.type.caption, color = Cg.colors.accent) }
                        DropdownMenu(statusMenu, { statusMenu = false }) {
                            COLUMNS.forEach { s -> DropdownMenuItem({ Text(statusLabel(s)) }, { statusMenu = false; scope.launch { runCatching { app.api.patch<kotlinx.serialization.json.JsonElement>("/v1/applications/$id", jsonOf("status" to s)) }; load() } }) }
                        }
                    }
                    CgButton("View job", { onJob(a.jobId) }, kind = BtnKind.Text, block = false)
                }

                SectionTitle("Next step")
                CgField("What's next?", nextStep, { nextStep = it }, placeholder = "e.g. Send portfolio")
                CgField("When (yyyy-mm-dd hh:mm, optional)", nextAt, { nextAt = it }, placeholder = "2026-12-01 10:00")
                CgButton("Save next step", {
                    scope.launch {
                        runCatching {
                            if (nextStep.isBlank()) app.api.patch<kotlinx.serialization.json.JsonElement>("/v1/applications/$id", jsonOf("clear_next_step" to true))
                            else {
                                val body = mutableListOf<Pair<String, Any?>>("next_step" to nextStep.trim())
                                toIso(nextAt)?.let { body.add("next_step_at" to it) }
                                app.api.patch<kotlinx.serialization.json.JsonElement>("/v1/applications/$id", jsonOf(*body.toTypedArray()))
                            }
                        }
                        load()
                    }
                }, kind = BtnKind.Secondary)

                SectionTitle("Interview rounds")
                x.rounds.forEach { r ->
                    CgCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(r.kind, style = Cg.type.bodyStrong, color = Cg.colors.text); Text("${shortDate(r.at)} · ${timeOfDay(r.at)}", style = Cg.type.caption, color = Cg.colors.text3) }
                            Icon(Icons.Rounded.Delete, "Delete round", Modifier.size(24.dp).clickable { scope.launch { runCatching { app.api.delete("/v1/applications/$id/rounds/${r.id}") }; load() } }, tint = Cg.colors.text3)
                        }
                        if (r.notes.isNotEmpty()) Text(r.notes, style = Cg.type.body, color = Cg.colors.text2)
                    }
                }
                if (adding) CgCard {
                    CgField("Type", roundKind, { roundKind = it })
                    CgField("When (yyyy-mm-dd hh:mm)", roundAt, { roundAt = it }, placeholder = "2026-12-01 10:00")
                    CgField("Notes", roundNotes, { roundNotes = it }, singleLine = false, minHeight = 80.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CgButton("Add round", {
                            val iso = toIso(roundAt) ?: return@CgButton
                            scope.launch { runCatching { app.api.raw("POST", "/v1/applications/$id/rounds", body = jsonOf("at" to iso, "kind" to roundKind.trim(), "notes" to roundNotes)) }; adding = false; roundNotes = ""; roundAt = ""; load() }
                        }, block = false, enabled = toIso(roundAt) != null && roundKind.isNotBlank())
                        CgButton("Cancel", { adding = false }, kind = BtnKind.Text, block = false)
                    }
                } else CgButton("Add a round", { adding = true }, kind = BtnKind.Secondary, icon = Icons.Rounded.Add)

                SectionTitle("Notes")
                CgField("", notes, { notes = it.take(5000) }, singleLine = false, minHeight = 120.dp, placeholder = "Anything worth remembering")
                Text(if (notesSaved) "Saved" else "Saving…", style = Cg.type.caption, color = Cg.colors.text3)

                SectionTitle("Timeline")
                x.events.forEach { e ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(Cg.colors.status(e.toStatus)))
                        Text("${statusLabel(e.toStatus)} · ${shortDate(e.at)}${e.note?.takeIf { it.isNotEmpty() }?.let { " · $it" } ?: ""}", style = Cg.type.body, color = Cg.colors.text2)
                    }
                }
                CgButton("Remove from tracker", {
                    scope.launch { runCatching { app.api.delete("/v1/applications/$id") }; onBack() }
                }, kind = BtnKind.Danger)
            }
        }
    }
}
