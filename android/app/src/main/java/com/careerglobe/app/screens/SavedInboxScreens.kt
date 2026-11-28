package com.careerglobe.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Notifications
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.careerglobe.app.LocalApp
import com.careerglobe.app.data.ApiError
import com.careerglobe.app.data.ApplicationCard
import com.careerglobe.app.data.ApplicationList
import com.careerglobe.app.data.Notification
import com.careerglobe.app.data.NotificationList
import com.careerglobe.app.data.SavedCompanies
import com.careerglobe.app.data.SavedCompany
import com.careerglobe.app.data.jsonOf
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.ui.Banner
import com.careerglobe.app.ui.BannerKind
import com.careerglobe.app.ui.BtnKind
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.CgCard
import com.careerglobe.app.ui.DetailPage
import com.careerglobe.app.ui.EmptyState
import com.careerglobe.app.ui.JobCard
import com.careerglobe.app.ui.JobCardData
import com.careerglobe.app.ui.Logo
import com.careerglobe.app.ui.Segments
import com.careerglobe.app.ui.SkeletonCards
import com.careerglobe.app.ui.TabPage
import com.careerglobe.app.util.ago
import kotlinx.coroutines.launch

/** S26: companies you follow and jobs saved to the tracker. */
@Composable
fun SavedScreen(onCompany: (Long) -> Unit, onJob: (Long) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("companies") }
    var companies by remember { mutableStateOf<List<SavedCompany>?>(null) }
    var jobs by remember { mutableStateOf<List<ApplicationCard>?>(null) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        try {
            companies = app.api.get<SavedCompanies>("/v1/saved/companies").items
            jobs = app.api.get<ApplicationList>("/v1/applications").items.filter { it.status == "saved" }
        } catch (e: ApiError) { error = e.message } catch (e: Exception) { error = "Could not load saved items." }
    }
    TabPage("Saved", header = {
        Segments(listOf("companies" to "Companies ${companies?.size ?: ""}", "jobs" to "Jobs ${jobs?.size ?: ""}"), tab, { tab = it })
    }) {
        when {
            error.isNotEmpty() -> Banner(error, BannerKind.Err)
            companies == null || jobs == null -> SkeletonCards(4)
            tab == "companies" -> {
                if (companies!!.isEmpty()) EmptyState("No saved companies", "Save a company from the globe and we'll tell you when it posts a matching role.", Icons.Rounded.BookmarkBorder)
                companies!!.forEach { c ->
                    CgCard(onClick = { onCompany(c.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Logo(c.logoUrl, c.name, 44.dp)
                            Column(Modifier.weight(1f)) { Text(c.name, style = Cg.type.heading, color = Cg.colors.text); Text("${c.openJobs} open jobs", style = Cg.type.caption, color = Cg.colors.text3) }
                            Box(Modifier.size(40.dp).clip(CircleShape).background(Cg.colors.accent).clickable {
                                scope.launch { runCatching { app.api.delete("/v1/companies/${c.id}/save") }; companies = companies?.filter { it.id != c.id } }
                            }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Bookmark, "Unsave ${c.name}", tint = Cg.colors.onAccent) }
                        }
                    }
                }
            }
            else -> {
                if (jobs!!.isEmpty()) EmptyState("No saved jobs", "Tap the bookmark on a job and it lands here and in your tracker.", Icons.Rounded.BookmarkBorder)
                jobs!!.forEach { j -> JobCard(JobCardData(j.jobId, j.title, j.companyName, j.logoUrl, j.cities, j.workMode, j.updatedAt, null, null, false, true, j.jobStatus == "closed"), { onJob(j.jobId) }) }
            }
        }
    }
}

private fun iconFor(kind: String): ImageVector = when (kind) { "matches" -> Icons.Rounded.AutoAwesome; "saved_company" -> Icons.Rounded.Bookmark; "reminder" -> Icons.Rounded.CalendarMonth; else -> Icons.Rounded.Notifications }

/** S27: notifications, newest first. */
@Composable
fun InboxScreen(onBack: () -> Unit, onLink: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<Notification>?>(null) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        try { items = app.api.get<NotificationList>("/v1/notifications").items } catch (e: ApiError) { error = e.message } catch (e: Exception) { error = "Could not load notifications." }
    }
    DetailPage("Inbox", onBack) {
        val list = items
        when {
            error.isNotEmpty() -> Banner(error, BannerKind.Err)
            list == null -> SkeletonCards(4)
            list.isEmpty() -> EmptyState("You're all caught up", "New matches, saved-company alerts and reminders show up here.", Icons.Rounded.Notifications)
            else -> {
                if (list.any { it.readAt == null }) CgButton("Mark all read", {
                    scope.launch { runCatching { app.api.raw("POST", "/v1/notifications/read", body = jsonOf()) }; val now = java.time.Instant.now().toString(); items = list.map { it.copy(readAt = it.readAt ?: now) } }
                }, kind = BtnKind.Text, block = false)
                list.forEach { n ->
                    CgCard(onClick = {
                        if (n.readAt == null) { items = list.map { if (it.id == n.id) it.copy(readAt = java.time.Instant.now().toString()) else it }; scope.launch { runCatching { app.api.raw("POST", "/v1/notifications/read", body = jsonOf("id" to n.id)) } } }
                        n.link?.let(onLink)
                    }) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background(Cg.colors.accentSoft), contentAlignment = Alignment.Center) { Icon(iconFor(n.kind), null, tint = Cg.colors.accent) }
                            Column(Modifier.weight(1f)) {
                                Text(n.title, style = if (n.readAt == null) Cg.type.bodyStrong else Cg.type.body, color = Cg.colors.text)
                                Text(n.body, style = Cg.type.body, color = Cg.colors.text2)
                                Text(ago(n.createdAt), style = Cg.type.caption, color = Cg.colors.text3)
                            }
                            if (n.readAt == null) Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(Cg.colors.accent))
                        }
                    }
                }
            }
        }
    }
}
