package com.careerglobe.app.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.careerglobe.app.LocalApp
import com.careerglobe.app.data.ApiError
import com.careerglobe.app.data.EMPLOYMENT
import com.careerglobe.app.data.EXPERIENCE
import com.careerglobe.app.data.Filters
import com.careerglobe.app.data.Meta
import com.careerglobe.app.data.MatchList
import com.careerglobe.app.data.SALARY_LPA
import com.careerglobe.app.data.jsonOf
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.ui.Banner
import com.careerglobe.app.ui.BannerKind
import com.careerglobe.app.ui.BtnKind
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.CgChip
import com.careerglobe.app.ui.EmptyState
import com.careerglobe.app.ui.JobCard
import com.careerglobe.app.ui.Segments
import com.careerglobe.app.ui.SkeletonCards
import com.careerglobe.app.ui.TabPage
import com.careerglobe.app.ui.toCard
import kotlinx.coroutines.launch

private const val PAGE = 30

/** S19: ranked jobs with the one-line reason; sort, filters, pull to refresh (the refresh button). */
@Composable
fun MatchesScreen(onJob: (Long) -> Unit, onProfile: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var sort by remember { mutableStateOf("best") }
    var type by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var f by remember { mutableStateOf(Filters()) }
    val items = remember { mutableStateListOf<com.careerglobe.app.data.MatchCard>() }
    var loading by remember { mutableStateOf(true) }
    var more by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var categories by remember { mutableStateOf(listOf<String>()) }

    suspend fun load(append: Boolean) {
        loading = !append; error = ""
        try {
            val res = app.api.get<MatchList>("/v1/matches", mapOf("sort" to sort, "remote" to f.remote, "type" to type, "category" to category,
                "limit" to PAGE, "offset" to if (append) items.size else 0) + f.jobTypeQuery())
            if (!append) items.clear()
            items.addAll(res.items); more = res.items.size == PAGE
        } catch (e: ApiError) { error = e.message } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = "Could not load matches." }
        loading = false
    }
    LaunchedEffect(sort, type, category, f) { load(false) }
    LaunchedEffect(Unit) { categories = runCatching { app.api.get<Meta>("/v1/meta").categories }.getOrDefault(emptyList()) }

    TabPage(
        "Your matches",
        actions = {
            Icon(Icons.Rounded.Refresh, "Refresh", Modifier.clickable { scope.launch { load(false) } }.padding(end = 12.dp), tint = Cg.colors.text2)
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(0.5f)) { Segments(listOf("best" to "Best match", "newest" to "Newest"), sort, { sort = it }) }
        },
        header = {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CgChip("Remote", f.remote, { f = f.copy(remote = !f.remote) })
                CgChip("Product", type == "product", { type = if (type == "product") "" else "product" })
                CgChip("Service", type == "service", { type = if (type == "service") "" else "service" })
                EMPLOYMENT.forEach { t -> CgChip(t.label, t.id in f.employment, { f = f.copy(employment = if (t.id in f.employment) f.employment - t.id else f.employment + t.id) }) }
                EXPERIENCE.forEach { b -> CgChip(b.label, f.exp == b.id, { f = f.copy(exp = if (f.exp == b.id) "" else b.id) }) }
                SALARY_LPA.forEach { n -> CgChip("₹$n+ LPA", f.minSalaryLpa == n, { f = f.copy(minSalaryLpa = if (f.minSalaryLpa == n) 0 else n) }) }
                categories.forEach { c -> CgChip(c, category == c, { category = if (category == c) "" else c }) }
            }
        }
    ) {
        when {
            error.isNotEmpty() -> Banner(error, BannerKind.Err)
            loading -> SkeletonCards(5)
            items.isEmpty() -> EmptyState("No matches yet", "Matches are worked out each night after the crawl. Add more skills or widen your locations to see more.", Icons.Rounded.AutoAwesome,
                action = { CgButton("Edit profile", onProfile, kind = BtnKind.Secondary, block = false) })
            else -> {
                items.forEachIndexed { i, m ->
                    JobCard(m.toCard(), { onJob(m.jobId) }, onSave = {
                        if (!m.saved) scope.launch {
                            runCatching { app.api.raw("POST", "/v1/applications", body = jsonOf("job_id" to m.jobId, "status" to "saved")) }.onSuccess { items[i] = m.copy(saved = true) }
                        }
                    })
                }
                if (more) CgButton("Show more", { scope.launch { load(true) } }, kind = BtnKind.Secondary)
            }
        }
    }
}
