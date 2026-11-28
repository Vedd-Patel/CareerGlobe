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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.careerglobe.app.BuildConfig
import com.careerglobe.app.LocalApp
import com.careerglobe.app.data.ApiError
import com.careerglobe.app.data.Consents
import com.careerglobe.app.data.Meta
import com.careerglobe.app.data.Profile
import com.careerglobe.app.data.ResumeInfo
import com.careerglobe.app.data.CATEGORIES
import com.careerglobe.app.data.jsonOf
import com.careerglobe.app.map.Regions
import com.careerglobe.app.push.registerPush
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.ui.Banner
import com.careerglobe.app.ui.BannerKind
import com.careerglobe.app.ui.BtnKind
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.CgCard
import com.careerglobe.app.ui.CgChip
import com.careerglobe.app.ui.CgField
import com.careerglobe.app.ui.ChipEditor
import com.careerglobe.app.ui.ChipFlow
import com.careerglobe.app.ui.DetailPage
import com.careerglobe.app.ui.Label
import com.careerglobe.app.ui.Segments
import com.careerglobe.app.ui.SectionTitle
import com.careerglobe.app.ui.SkeletonCards
import com.careerglobe.app.ui.SwitchRow
import com.careerglobe.app.ui.TabPage
import com.careerglobe.app.ui.YearsStepper
import com.careerglobe.app.util.shortDate
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.ExperimentalLayoutApi

private val BANDS = listOf("Intern", "Fresher", "Junior", "Mid", "Senior", "Lead+")

/** S28: what matching uses (skills, titles, experience, city), the stored resume and the job preferences, all editable. */
@Composable
fun ProfileScreen(onInbox: () -> Unit, onSettings: () -> Unit, onReplaceResume: () -> Unit, unread: Int) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val account by app.session.account.collectAsState()
    val user by app.session.user.collectAsState()
    var ready by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var skills by remember { mutableStateOf(listOf<String>()) }
    var titles by remember { mutableStateOf(listOf<String>()) }
    var education by remember { mutableStateOf(listOf<String>()) }
    var years by remember { mutableStateOf(0.0) }
    var city by remember { mutableStateOf("") }
    var resume by remember { mutableStateOf(ResumeInfo()) }
    var categories by remember { mutableStateOf(listOf<String>()) }
    var cities by remember { mutableStateOf(listOf<String>()) }
    var seniority by remember { mutableStateOf(listOf<String>()) }
    var anywhere by remember { mutableStateOf(false) }
    var remoteOk by remember { mutableStateOf(true) }
    var minLpa by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val p = app.api.get<Profile>("/v1/profile"); val r = app.api.get<ResumeInfo>("/v1/resume"); val pr = app.prefsRepo.load(true)
            skills = p.skills; titles = p.titles; education = p.education; years = p.yearsExp ?: 0.0; city = p.currentCity ?: ""; resume = r
            categories = pr.categories; cities = pr.cities; seniority = pr.seniority; anywhere = pr.anywhere; remoteOk = pr.remoteOk
            minLpa = pr.minSalary?.takeIf { it > 0 }?.let { (it / 100000.0).toString().removeSuffix(".0") } ?: ""
            ready = true
        } catch (e: ApiError) { error = e.message } catch (e: Exception) { error = "Could not load your profile." }
    }
    val name = account.me?.name ?: user?.name ?: user?.email ?: "Your profile"

    TabPage("Profile", actions = {
        Box { Icon(Icons.Rounded.Inbox, "Inbox", Modifier.size(28.dp).clickable(onClick = onInbox), tint = Cg.colors.text2)
            if (unread > 0) Box(Modifier.align(Alignment.TopEnd).size(10.dp).clip(CircleShape).background(Cg.colors.accent)) }
        Icon(Icons.Rounded.Settings, "Settings", Modifier.padding(start = 12.dp).size(28.dp).clickable(onClick = onSettings), tint = Cg.colors.text2)
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(Cg.colors.accentSoft), contentAlignment = Alignment.Center) {
                Text(name.trim().split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifEmpty { "?" }, style = Cg.type.heading, color = Cg.colors.accentStrong)
            }
            Column(Modifier.weight(1f)) {
                Text(name, style = Cg.type.title, color = Cg.colors.text)
                Text("${account.me?.email ?: user?.email ?: ""} · joined ${shortDate(account.me?.joinedAt)}", style = Cg.type.caption, color = Cg.colors.text3)
            }
        }
        when {
            error.isNotEmpty() -> Banner(error, BannerKind.Err)
            !ready -> SkeletonCards(3)
            else -> {
                CgCard {
                    Text("Resume", style = Cg.type.heading, color = Cg.colors.text)
                    Text(if (resume.uploaded) "${resume.originalName ?: "resume"} · ${resume.sizeBytes / 1024} KB · added ${shortDate(resume.uploadedAt)}" else "No resume yet. Matching stays off until you add one.", style = Cg.type.body, color = Cg.colors.text2)
                    CgButton(if (resume.uploaded) "Replace resume" else "Upload resume", onReplaceResume, kind = BtnKind.Secondary, block = false)
                }
                ChipEditor("Skills", skills, { skills = it }, "Add a skill")
                ChipEditor("Job titles", titles, { titles = it }, "Add a title", max = 10)
                ChipEditor("Education", education, { education = it }, "Add a degree or school")
                Label("Years of experience"); YearsStepper(years) { years = it }
                CgField("Current city", city, { city = it })
                SectionTitle("What you're looking for")
                Label("Role categories")
                ChipFlow { CATEGORIES.forEach { c -> CgChip(c, c in categories, { categories = if (c in categories) categories - c else categories + c }) } }
                ChipEditor("Cities", cities, { cities = it }, "Add a city")
                Label("Level")
                ChipFlow { BANDS.forEach { b -> CgChip(b, b in seniority, { seniority = if (b in seniority) seniority - b else seniority + b }) } }
                SwitchRow("Open to remote", "Include remote jobs anywhere in India", remoteOk) { remoteOk = it }
                SwitchRow("Anywhere in India", "Show every city, best fits first", anywhere) { anywhere = it }
                CgField("Minimum salary (₹ LPA, optional)", minLpa, { minLpa = it.filter { ch -> ch.isDigit() || ch == '.' } }, modifier = Modifier.fillMaxWidth(0.55f))
                if (saved.isNotEmpty()) Banner(saved, BannerKind.Ok)
                CgButton("Save changes", {
                    busy = true; error = ""; saved = ""
                    scope.launch {
                        try {
                            app.api.put<kotlinx.serialization.json.JsonElement>("/v1/profile", jsonOf("skills" to skills, "titles" to titles, "education" to education, "years_exp" to years, "current_city" to city.ifBlank { null }))
                            val n = minLpa.toDoubleOrNull()
                            app.prefsRepo.save { it.copy(categories = categories, cities = cities, anywhere = anywhere, remoteOk = remoteOk, seniority = seniority, minSalary = if (n != null && n > 0) Math.round(n * 100000) else null) }
                            saved = "Saved. Matches update tonight."
                        } catch (e: ApiError) { error = e.message } catch (e: Exception) { error = "Could not save." }
                        busy = false
                    }
                }, enabled = !busy, loading = busy)
            }
        }
    }
}

/** S29: region, theme, daily push, consents, log out, delete account. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onLegal: (String) -> Unit, onSignedOut: () -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pushOn by remember { mutableStateOf(false) }
    var pushTime by remember { mutableStateOf("08:00") }
    var consents by remember { mutableStateOf(Consents()) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var region by remember { mutableStateOf(app.prefs.region) }
    var meta by remember { mutableStateOf<Meta?>(null) }

    LaunchedEffect(Unit) {
        runCatching { app.prefsRepo.load(true) }.getOrNull()?.let { p ->
            pushOn = p.pushEnabled; pushTime = p.pushTime
            if (p.theme != app.themeMode) { app.themeMode = p.theme; app.prefs.theme = p.theme }
        }
        runCatching { consents = app.api.get("/v1/consents") }
        runCatching { meta = app.api.get<Meta>("/v1/meta") }
    }
    fun setTheme(t: String) { app.themeMode = t; app.prefs.theme = t; scope.launch { runCatching { app.prefsRepo.save { it.copy(theme = t) } } } }

    DetailPage("Profile", onBack) {
        Text("Settings", style = Cg.type.title, color = Cg.colors.text)
        if (error.isNotEmpty()) Banner(error, BannerKind.Err)

        SectionTitle("Region")
        Text("The map opens on this region and shows only that part of the world.", style = Cg.type.caption, color = Cg.colors.text3)
        ChipFlow { Regions.all.forEach { r -> CgChip(r.name, r.id == region, { region = r.id; app.prefs.region = r.id }) } }

        SectionTitle("Appearance")
        Segments(listOf("system" to "System", "light" to "Light", "dark" to "Dark"), app.themeMode, { setTheme(it) })

        SectionTitle("Notifications")
        SwitchRow("Daily new matches", "One push a day, only when there's something new.", pushOn) { on ->
            note = ""; pushOn = on
            scope.launch {
                try { app.prefsRepo.save { it.copy(pushEnabled = on, pushTime = pushTime) }; if (on) note = registerPush(ctx, app.api) }
                catch (e: ApiError) { error = e.message } catch (e: Exception) { error = "Could not save." }
            }
        }
        if (pushOn) CgField("Time (IST, hh:mm)", pushTime, { pushTime = it.take(5) }, modifier = Modifier.fillMaxWidth(0.5f))
        if (pushOn) CgButton("Save time", { scope.launch { runCatching { app.prefsRepo.save { it.copy(pushTime = pushTime) } }.onFailure { error = "Could not save the time." } } }, kind = BtnKind.Secondary, block = false)
        if (note.isNotEmpty()) Banner(note, BannerKind.Warn)

        SectionTitle("Privacy")
        consents.items.forEach { Text("Resume processing consent (policy ${it.policyVersion}) given ${shortDate(it.acceptedAt)}.", style = Cg.type.body, color = Cg.colors.text2) }
        if (consents.consentText.isNotEmpty()) Text(consents.consentText, style = Cg.type.caption, color = Cg.colors.text3)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { CgChip("Privacy notice", false, { onLegal("privacy") }); CgChip("Terms", false, { onLegal("terms") }) }

        SectionTitle("About and data sources")
        Text("Jobs are read from each company's own careers page, nightly, and shown as found with a link to the company's posting. ${meta?.let { "${it.companies} companies, ${it.openJobs} open jobs." } ?: ""}", style = Cg.type.body, color = Cg.colors.text2)
        Text("Version ${BuildConfig.VERSION_NAME}", style = Cg.type.caption, color = Cg.colors.text3)

        CgButton("Log out", { scope.launch { runCatching { app.api.raw("DELETE", "/v1/push-tokens", body = jsonOf("token" to "")) }; app.session.signOut(); onSignedOut() } }, kind = BtnKind.Secondary)

        if (!showDelete) CgButton("Delete my account", { showDelete = true }, kind = BtnKind.Danger)
        else CgCard {
            Text("This permanently deletes your account, resume, profile, matches and tracker.", style = Cg.type.body, color = Cg.colors.text2)
            CgField("Type DELETE to confirm", confirm, { confirm = it })
            CgButton("Delete everything", {
                deleting = true
                scope.launch {
                    try { app.api.delete("/v1/account", jsonOf("confirm" to "DELETE")); app.session.signOut(); onSignedOut() }
                    catch (e: ApiError) { error = e.message; deleting = false } catch (e: Exception) { error = "Could not delete the account."; deleting = false }
                }
            }, kind = BtnKind.Danger, enabled = confirm == "DELETE" && !deleting, loading = deleting)
        }
    }
}

/** Terms and Privacy Policy, the same text as the web app. */
@Composable
fun LegalScreen(kind: String, onBack: () -> Unit) {
    val terms = kind == "terms"
    DetailPage("Back", onBack) {
        Text(if (terms) "Terms" else "Privacy Policy", style = Cg.type.display, color = Cg.colors.text)
        Text(if (terms) "Draft to review before the first friend signs up" else "Version 2026-10-01 · draft to review before the first friend signs up", style = Cg.type.caption, color = Cg.colors.text3)
        val lines = if (terms) listOf(
            "CareerGlobe is a free, private, invite-only service. Do not share your access code.",
            "Jobs are shown as found on each company's careers page. We do not guarantee that a job is still open, accurate or a fit; always apply on the company's own site.",
            "Match scores are estimates from your profile and the job text, with their reasons shown. They are not advice.",
            "We may remove access for misuse. You can ask for your data to be erased at any time (see the Privacy Policy)."
        ) else listOf(
            "What we collect and why",
            "Account: your name and email from your sign-in provider, and the invite code you used, to keep CareerGlobe private.",
            "Resume and profile: the file you upload, and the skills, job titles, experience and city read from it and confirmed by you, to rank jobs for you. The file is encrypted (AES-256-GCM) and never sold or shared.",
            "Preferences and tracker: the roles, cities and level you choose, and the jobs you save or apply to.",
            "Consent: the date, time and policy version of your consent to upload a resume.",
            "Devices: a push token if you allow notifications.",
            "How long we keep it",
            "Resumes and profiles are deleted 12 months after your last login, after one email warning. Crawl logs are kept 90 days.",
            "Your rights (DPDP Act, 2023)",
            "You can withdraw consent and ask for your data to be erased from Settings, or by writing to the privacy contact on the web app's Privacy Policy page; requests are handled within 7 days.",
            "Jobs and companies",
            "Jobs are read from each company's own careers page and shown as found, credited to the company, with a link to the full posting. Companies can ask to be removed through the same contact."
        )
        lines.forEach { l -> if (!terms && l in setOf("What we collect and why", "How long we keep it", "Your rights (DPDP Act, 2023)", "Jobs and companies")) SectionTitle(l) else Text(l, style = Cg.type.body, color = Cg.colors.text2) }
    }
}
