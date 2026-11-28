package com.careerglobe.app.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.careerglobe.app.LocalApp
import com.careerglobe.app.data.Application
import com.careerglobe.app.data.ApiError
import com.careerglobe.app.data.JobApplicationRef
import com.careerglobe.app.data.JobDetail
import com.careerglobe.app.data.jsonOf
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Radius
import com.careerglobe.app.ui.Banner
import com.careerglobe.app.ui.BannerKind
import com.careerglobe.app.ui.BtnKind
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.CgCard
import com.careerglobe.app.ui.CgField
import com.careerglobe.app.ui.ChipFlow
import com.careerglobe.app.ui.DetailPage
import com.careerglobe.app.ui.JobCard
import com.careerglobe.app.ui.JobCardData
import com.careerglobe.app.ui.Logo
import com.careerglobe.app.ui.ScoreRing
import com.careerglobe.app.ui.SectionTitle
import com.careerglobe.app.ui.SkeletonCards
import com.careerglobe.app.ui.StatusPill
import com.careerglobe.app.util.ago
import com.careerglobe.app.util.salary
import com.careerglobe.app.util.shortDate
import com.careerglobe.app.util.workMode
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

private val PARTS = listOf(Triple("skills", "Skills", 45.0), Triple("role", "Role", 20.0), Triple("seniority", "Seniority", 15.0), Triple("location", "Location", 15.0), Triple("freshness", "Freshness", 5.0))

/** Mirrors api/internal/match: with too few skills listed, the skill points move to role and seniority. */
private fun maxOf(key: String, few: Boolean): Double = when {
    !few -> PARTS.first { it.first == key }.third
    key == "skills" -> 0.0
    key == "role" -> 20 + 45.0 * 20 / 35
    key == "seniority" -> 15 + 45.0 * 15 / 35
    else -> PARTS.first { it.first == key }.third
}

/** S20 job detail with the match breakdown, S21 "Did you apply?" on return, S22 closed job with similar jobs. */
@Composable
fun JobScreen(id: Long, onBack: () -> Unit, onCompany: (Long) -> Unit, onJob: (Long) -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<JobDetail?>(null) }
    var error by remember { mutableStateOf("") }
    var ask by remember { mutableStateOf(false) }
    var leftAt by remember { mutableLongStateOf(0L) }
    var reporting by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf("") }
    var reported by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        job = null; error = ""
        try {
            job = app.api.get<JobDetail>("/v1/jobs/$id")
            if (job?.match != null) runCatching { app.api.raw("POST", "/v1/matches/$id/seen") }
        } catch (e: ApiError) { error = if (e.status == 404) "This job is not in CareerGlobe." else "Could not load the job." } catch (e: Exception) { error = "Could not load the job." }
    }

    // Coming back to the app after opening the company's page asks once (S21).
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, job) {
        val obs = LifecycleEventObserver { _, e ->
            val j = job
            if (e == Lifecycle.Event.ON_RESUME && leftAt != 0L && j != null) {
                val st = j.application?.status
                if (System.currentTimeMillis() - leftAt > 3000 && j.application?.dontAsk != true && st != "applied" && st != "interview" && st != "offer") ask = true
                leftAt = 0
            }
        }
        lifecycle.addObserver(obs); onDispose { lifecycle.removeObserver(obs) }
    }

    suspend fun setStatus(status: String) {
        val j = job ?: return
        val a = app.api.post<Application>("/v1/applications", jsonOf("job_id" to j.id, "status" to status))
        job = j.copy(application = JobApplicationRef(a.id, a.status, a.dontAsk))
    }

    val j = job
    DetailPage("Back", onBack, bottomBar = {
        if (j != null && j.status == "open") Row(
            Modifier.fillMaxWidth().background(Cg.colors.surface).padding(16.dp).navigationBarsPadding(), horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CgButton("Apply on company site", {
                leftAt = System.currentTimeMillis()
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(j.applyUrl)))
            }, Modifier.weight(2f), icon = Icons.AutoMirrored.Rounded.OpenInNew, block = false)
            CgButton(if (j.application != null) "In tracker" else "Save", { scope.launch { runCatching { setStatus("saved") } } }, Modifier.weight(1f), BtnKind.Secondary,
                enabled = j.application == null, icon = if (j.application != null) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, block = false)
        }
    }) {
        when {
            error.isNotEmpty() -> Banner(error, BannerKind.Err)
            j == null -> SkeletonCards(3)
            else -> {
                if (j.status == "closed") Banner("This job closed on ${shortDate(j.closedAt)}. It no longer appears on ${j.company.name}'s careers page.", BannerKind.Warn)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.clickable { onCompany(j.company.id) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Logo(j.company.logoUrl, j.company.name, 44.dp)
                        Text(j.company.name, style = Cg.type.heading, color = Cg.colors.text)
                    }
                    Text(j.title, style = Cg.type.title, color = Cg.colors.text)
                    Text(listOf(j.cities.joinToString(", "), workMode(j.workMode), j.seniority ?: "", salary(j.salaryMin, j.salaryMax)).filter { it.isNotEmpty() }.joinToString(" · "), style = Cg.type.body, color = Cg.colors.text2)
                    Text("Posted ${ago(j.postedAt ?: j.firstSeen)} · Last checked ${ago(j.lastVerified)}", style = Cg.type.caption, color = Cg.colors.text3)
                    j.application?.let { StatusPill(it.status) }
                }
                j.match?.let { m ->
                    val r = m.reasons
                    CgCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            ScoreRing(m.score, 64.dp)
                            Column { Text("Why it matches", style = Cg.type.heading, color = Cg.colors.text); Text(r?.summary ?: "", style = Cg.type.body, color = Cg.colors.text2) }
                        }
                        PARTS.forEach { (key, label, _) ->
                            val got = r?.parts?.get(key) ?: 0.0
                            val mx = maxOf(key, r?.fewSkills == true)
                            Column(Modifier.padding(top = 6.dp)) {
                                Row(Modifier.fillMaxWidth()) {
                                    Text(label, style = Cg.type.caption, color = Cg.colors.text, modifier = Modifier.weight(1f))
                                    Text(if (mx > 0) "${got.roundToInt()} / ${mx.roundToInt()}" else "not scored", style = Cg.type.caption, color = Cg.colors.text3)
                                }
                                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Cg.colors.line)) {
                                    Box(Modifier.fillMaxWidth(if (mx > 0) min(1.0, got / mx).toFloat() else 0f).height(6.dp).background(Cg.colors.accent))
                                }
                            }
                        }
                        if (!r?.skillsHave.isNullOrEmpty()) ChipFlow { r!!.skillsHave.forEach { Skill(it, true) } }
                        if (!r?.skillsMissing.isNullOrEmpty()) ChipFlow { r!!.skillsMissing.forEach { Skill(it, false) } }
                        r?.seniority?.info?.takeIf { it.isNotEmpty() }?.let { Text(it, style = Cg.type.caption, color = Cg.colors.text2) }
                        r?.location?.takeIf { it.isNotEmpty() }?.let { Text(it, style = Cg.type.caption, color = Cg.colors.text2) }
                        if (r?.fewSkills == true) Text("This listing names few skills, so the score leans on role and level.", style = Cg.type.caption, color = Cg.colors.text3)
                    }
                }
                if (j.descriptionExcerpt.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle("About the role")
                    Text(j.descriptionExcerpt, style = Cg.type.body, color = Cg.colors.text2)
                    CgButton("Read the full listing", { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(j.applyUrl))) }, kind = BtnKind.Text, block = false, icon = Icons.AutoMirrored.Rounded.OpenInNew)
                }
                if (j.similar.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(if (j.status == "closed") "Similar open jobs" else "Similar jobs")
                    j.similar.forEach { s -> JobCard(JobCardData(s.id, s.title, s.companyName, s.logoUrl, s.cities, s.workMode, null, s.score), { onJob(s.id) }) }
                }
                when {
                    reported -> Banner("Thanks. We'll check it.", BannerKind.Ok)
                    reporting -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CgField("", report, { report = it.take(2000) }, placeholder = "What's wrong with this listing?", singleLine = false, minHeight = 96.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CgButton("Send", { scope.launch { runCatching { app.api.raw("POST", "/v1/reports", body = jsonOf("job_id" to j.id, "company_id" to j.company.id, "message" to report.trim())) }; reported = true; reporting = false } }, block = false, enabled = report.isNotBlank())
                            CgButton("Cancel", { reporting = false }, kind = BtnKind.Text, block = false)
                        }
                    }
                    else -> CgButton("Report wrong info", { reporting = true }, kind = BtnKind.Text, block = false, icon = Icons.Rounded.Flag)
                }
            }
        }
    }

    if (ask && j != null) AskApplied(j, onAnswer = { applied, dontAsk ->
        ask = false
        scope.launch {
            runCatching {
                if (applied) setStatus("applied")
                else if (dontAsk) {
                    if (job?.application == null) setStatus("saved")
                    job?.application?.id?.let { app.api.patch<kotlinx.serialization.json.JsonElement>("/v1/applications/$it", jsonOf("dont_ask" to true)); job = job?.copy(application = job?.application?.copy(dontAsk = true)) }
                }
            }
        }
    }, onDismiss = { ask = false })
}

@Composable
private fun Skill(text: String, have: Boolean) {
    val c = Cg.colors
    Text(text, style = Cg.type.caption, color = if (have) c.accentStrong else c.text2,
        modifier = Modifier.clip(RoundedCornerShape(Radius.pill)).background(if (have) c.accentSoft else c.raised).padding(horizontal = 12.dp, vertical = 5.dp))
}

/** S21: shown when the member returns from the company's site. */
@Composable
private fun AskApplied(job: JobDetail, onAnswer: (applied: Boolean, dontAsk: Boolean) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(Radius.xl)).background(Cg.colors.surface).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Did you apply?", style = Cg.type.title, color = Cg.colors.text)
            Text("${job.title} at ${job.company.name}. We'll add it to your tracker.", style = Cg.type.body, color = Cg.colors.text2)
            CgButton("Yes, I applied", { onAnswer(true, false) })
            CgButton("Not yet", { onAnswer(false, false) }, kind = BtnKind.Secondary)
            CgButton("Don't ask for this job", { onAnswer(false, true) }, kind = BtnKind.Text)
        }
    }
}
