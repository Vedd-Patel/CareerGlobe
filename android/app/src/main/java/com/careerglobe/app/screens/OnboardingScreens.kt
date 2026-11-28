package com.careerglobe.app.screens

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.careerglobe.app.LocalApp
import com.careerglobe.app.data.ApiError
import com.careerglobe.app.data.Meta
import com.careerglobe.app.data.Profile
import com.careerglobe.app.data.jsonOf
import com.careerglobe.app.push.registerPush
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Radius
import com.careerglobe.app.theme.Space
import com.careerglobe.app.ui.Banner
import com.careerglobe.app.ui.BannerKind
import com.careerglobe.app.ui.BtnKind
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.CgCard
import com.careerglobe.app.ui.CgChip
import com.careerglobe.app.ui.CgField
import com.careerglobe.app.ui.ChipEditor
import com.careerglobe.app.ui.SwitchRow
import com.careerglobe.app.ui.YearsStepper
import kotlinx.coroutines.launch

private const val STEPS = 6

/** Progress bar on top, "Step n of 6", then the screen. */
@Composable
private fun OnboardingPage(step: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Cg.colors.bg).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = Space.s5, vertical = Space.s6),
        verticalArrangement = Arrangement.spacedBy(Space.s4)
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Cg.colors.line)) {
            Box(Modifier.fillMaxWidth(step / STEPS.toFloat()).height(4.dp).background(Cg.colors.accent))
        }
        Text("Step $step of $STEPS", style = Cg.type.caption, color = Cg.colors.text3)
        content()
    }
}

private const val CONSENT = "I agree to share my resume and profile details with CareerGlobe so it can find more relevant, better-matched jobs for me. I have read the Privacy Policy."

private fun readName(ctx: Context, uri: Uri): String =
    ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (c.moveToFirst() && i >= 0) c.getString(i) else null
    } ?: "resume"

/** S08: pick a PDF or DOCX (5 MB), tick the consent, upload. */
@Composable
fun ResumeScreen(onUploaded: () -> Unit, onSkip: () -> Unit, onLegal: (String) -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var name by remember { mutableStateOf("") }
    var size by remember { mutableStateOf(0L) }
    var consent by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        error = ""
        if (u != null) {
            val n = readName(ctx, u)
            val bytes = ctx.contentResolver.openInputStream(u)?.use { it.available().toLong() } ?: 0L
            if (!Regex(".*\\.(pdf|docx)$", RegexOption.IGNORE_CASE).matches(n)) error = "Only PDF and DOCX files are accepted."
            else if (bytes > 5L * 1024 * 1024) error = "The file must be a PDF or DOCX up to 5 MB."
            else { uri = u; name = n; size = bytes }
        }
    }
    OnboardingPage(1) {
        Text("Upload your resume", style = Cg.type.title, color = Cg.colors.text)
        Text("We read your skills, titles and experience to rank jobs for you. You'll check everything on the next screen.", style = Cg.type.body, color = Cg.colors.text2)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg)).background(Cg.colors.surface)
                .border(BorderStroke(1.5.dp, if (uri != null) Cg.colors.accent else Cg.colors.line), RoundedCornerShape(Radius.lg))
                .clickable(enabled = !uploading) { picker.launch(arrayOf("application/pdf", "application/vnd.openxmlformats-officedocument.wordprocessingml.document")) }
                .padding(Space.s8),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s2)
        ) {
            Icon(Icons.Rounded.UploadFile, null, Modifier.size(34.dp), tint = Cg.colors.accent)
            Text(if (uploading) "Reading your resume…" else if (uri != null) name else "Choose a file", style = Cg.type.heading, color = Cg.colors.text, textAlign = TextAlign.Center)
            Text("PDF or DOCX · up to 5 MB", style = Cg.type.caption, color = Cg.colors.text3)
        }
        if (error.isNotEmpty()) Banner(error, BannerKind.Err)
        Row(verticalAlignment = Alignment.Top) {
            Checkbox(consent, { consent = it }, colors = CheckboxDefaults.colors(checkedColor = Cg.colors.accent))
            Column {
                Text(CONSENT, style = Cg.type.body, color = Cg.colors.text2)
                Text("Read the Privacy Policy", style = Cg.type.caption, color = Cg.colors.accent, modifier = Modifier.clickable { onLegal("privacy") })
            }
        }
        CgButton("Upload", {
            val u = uri ?: return@CgButton
            uploading = true; error = ""
            scope.launch {
                try {
                    val bytes = ctx.contentResolver.openInputStream(u)!!.use { it.readBytes() }
                    val mime = if (name.endsWith(".pdf", true)) "application/pdf" else "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    val res = app.api.upload("/v1/resume", name, mime, bytes, mapOf("consent" to "true"))
                    app.draft.value = app.api.decode<Profile>(res)
                    onUploaded()
                } catch (e: ApiError) { error = e.message } catch (e: Exception) { error = "Couldn't read this file — try a text PDF." }
                uploading = false
            }
        }, enabled = uri != null && consent && !uploading, loading = uploading)
        CgButton("Skip for now — matching stays off", { app.prefs.onboardingSkipped = true; onSkip() }, kind = BtnKind.Text)
    }
}

/** S09: edit the parsed profile; "Looks good" confirms it. */
@Composable
fun ReviewScreen(onConfirmed: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var skills by remember { mutableStateOf(listOf<String>()) }
    var titles by remember { mutableStateOf(listOf<String>()) }
    var years by remember { mutableStateOf(0.0) }
    var city by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val p = app.draft.value ?: runCatching { app.api.get<Profile>("/v1/profile") }.getOrNull() ?: Profile()
        skills = p.skills; titles = p.titles; years = p.yearsExp ?: 0.0; city = p.currentCity ?: ""
        loaded = true
    }
    OnboardingPage(2) {
        Text("Does this look right?", style = Cg.type.title, color = Cg.colors.text)
        Text("Parsers make mistakes. Fix anything before we match.", style = Cg.type.body, color = Cg.colors.text2)
        if (loaded) {
            ChipEditor("Skills", skills, { skills = it }, "Add a skill")
            ChipEditor("Job titles", titles, { titles = it }, "Add a title", max = 10)
            Text("YEARS OF EXPERIENCE", style = Cg.type.caption, color = Cg.colors.text2)
            YearsStepper(years) { years = it }
            CgField("Current city", city, { city = it })
        }
        if (error.isNotEmpty()) Banner(error, BannerKind.Err)
        CgButton("Looks good", {
            busy = true; error = ""
            scope.launch {
                try {
                    app.api.put<kotlinx.serialization.json.JsonElement>("/v1/profile", jsonOf("skills" to skills, "titles" to titles, "years_exp" to years, "current_city" to city.ifBlank { null }, "confirm" to true))
                    app.session.loadMe(); onConfirmed()
                } catch (e: ApiError) { error = e.message } catch (e: Exception) { error = "Something went wrong." }
                busy = false
            }
        }, enabled = loaded && !busy, loading = busy)
    }
}

private val ROLE_TILES: List<Triple<String, String, ImageVector>> = listOf(
    Triple("Software Engineering", "Software Engineering", Icons.Rounded.Code),
    Triple("Hardware & Semiconductor", "Hardware & Semiconductor (VLSI, embedded)", Icons.Rounded.Memory),
    Triple("Design", "Design (UI/UX)", Icons.Rounded.Brush),
    Triple("Product", "Product", Icons.Rounded.Inventory2),
    Triple("Data & AI", "Data & AI", Icons.Rounded.BarChart),
    Triple("QA & Testing", "QA & Testing", Icons.Rounded.BugReport),
    Triple("DevOps & IT", "DevOps & IT", Icons.Rounded.Dns),
    Triple("Recruiting/HR", "Recruiting/HR", Icons.Rounded.Groups),
    Triple("Sales", "Sales", Icons.Rounded.CurrencyRupee),
    Triple("Marketing", "Marketing", Icons.Rounded.Campaign),
    Triple("Operations", "Operations", Icons.Rounded.LocalShipping),
    Triple("Finance", "Finance", Icons.Rounded.BarChart),
    Triple("Customer Support", "Customer Support", Icons.Rounded.Headset),
    Triple("Legal", "Legal", Icons.Rounded.Gavel),
    Triple("Other", "Other", Icons.Rounded.MoreHoriz)
)

/** S10: multi-select tiles, two per row. */
@Composable
fun RolesScreen(onNext: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var chosen by remember { mutableStateOf(listOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { chosen = runCatching { app.prefsRepo.load().categories }.getOrDefault(emptyList()) }
    OnboardingPage(3) {
        Text("What roles do you want?", style = Cg.type.title, color = Cg.colors.text)
        ROLE_TILES.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (value, label, icon) ->
                    val on = value in chosen
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(Radius.md)).background(if (on) Cg.colors.accentSoft else Cg.colors.surface)
                            .border(1.dp, if (on) Cg.colors.accent else Cg.colors.line, RoundedCornerShape(Radius.md))
                            .clickable { chosen = if (on) chosen - value else chosen + value }.padding(14.dp).height(76.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Icon(icon, null, tint = Cg.colors.accent)
                        Text(label, style = Cg.type.bodyStrong.copy(fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp), lineHeight = androidx.compose.ui.unit.TextUnit(17f, androidx.compose.ui.unit.TextUnitType.Sp)), color = Cg.colors.text)
                    }
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
        CgButton("Continue" + if (chosen.isNotEmpty()) " · ${chosen.size} selected" else "", {
            busy = true
            scope.launch { runCatching { app.prefsRepo.save { it.copy(categories = chosen) } }; busy = false; onNext() }
        }, enabled = !busy)
    }
}

private val POPULAR = listOf("Bengaluru", "Pune", "Hyderabad", "Mumbai", "Delhi", "Gurugram", "Noida", "Chennai")

/** S11: city search with chips, remote toggle, anywhere in India. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocationsScreen(onNext: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var cities by remember { mutableStateOf(listOf<String>()) }
    var all by remember { mutableStateOf(listOf<String>()) }
    var q by remember { mutableStateOf("") }
    var remote by remember { mutableStateOf(true) }
    var anywhere by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        runCatching { app.prefsRepo.load() }.getOrNull()?.let { cities = it.cities; remote = it.remoteOk; anywhere = it.anywhere }
        all = runCatching { app.api.get<Meta>("/v1/meta").cities.map { it.city }.filter { it.isNotBlank() } }.getOrDefault(emptyList())
    }
    val suggestions = if (q.length < 2) emptyList() else (POPULAR + all).distinct().filter { it.startsWith(q, true) && it !in cities }.take(6)
    fun toggle(c: String) { cities = if (c in cities) cities - c else cities + c }
    OnboardingPage(4) {
        Text("Where do you want to work?", style = Cg.type.title, color = Cg.colors.text)
        Row(
            Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(Radius.md)).background(Cg.colors.surface).border(1.dp, Cg.colors.line, RoundedCornerShape(Radius.md)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.Search, null, tint = Cg.colors.text3)
            androidx.compose.foundation.text.BasicTextField(
                q, { q = it }, Modifier.weight(1f), singleLine = true, textStyle = Cg.type.body.copy(color = Cg.colors.text),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Cg.colors.accent),
                decorationBox = { inner -> if (q.isEmpty()) Text("Search a city", style = Cg.type.body, color = Cg.colors.text3); inner() }
            )
        }
        if (suggestions.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            suggestions.forEach { s -> CgChip("+ $s", false, { toggle(s); q = "" }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (cities + POPULAR).distinct().forEach { c -> CgChip(if (c in cities) "$c ✕" else c, c in cities, { toggle(c) }) }
        }
        SwitchRow("Open to remote", "Include remote jobs anywhere in India", remote) { remote = it }
        SwitchRow("Anywhere in India", "Show every city, best fits first", anywhere) { anywhere = it }
        CgButton("Continue", { scope.launch { runCatching { app.prefsRepo.save { it.copy(cities = cities, remoteOk = remote, anywhere = anywhere) } }; onNext() } })
    }
}

private val BANDS = listOf("Intern", "Fresher", "Junior", "Mid", "Senior", "Lead+")

/** S12: seniority chips and an optional minimum salary in ₹ LPA. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LevelScreen(onNext: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var chosen by remember { mutableStateOf(listOf<String>()) }
    var lpa by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        runCatching { app.prefsRepo.load() }.getOrNull()?.let { p ->
            chosen = p.seniority
            lpa = p.minSalary?.takeIf { it > 0 }?.let { (it / 100000.0).toString().removeSuffix(".0") } ?: ""
        }
    }
    OnboardingPage(5) {
        Text("Your level", style = Cg.type.title, color = Cg.colors.text)
        Text("Pick the levels you're open to.", style = Cg.type.body, color = Cg.colors.text2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BANDS.forEach { b -> CgChip(b, b in chosen, { chosen = if (b in chosen) chosen - b else chosen + b }) }
        }
        CgField("Minimum salary · optional (₹ LPA per year)", lpa, { lpa = it.filter { ch -> ch.isDigit() || ch == '.' } }, keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(0.55f))
        Text("Only filters jobs that state a salary. Jobs without one still show.", style = Cg.type.caption, color = Cg.colors.text3)
        CgButton("Continue", {
            val n = lpa.toDoubleOrNull()
            scope.launch { runCatching { app.prefsRepo.save { it.copy(seniority = chosen, minSalary = if (n != null && n > 0) Math.round(n * 100000) else null) } }; onNext() }
        })
    }
}

/** S13: explain the 8 AM push; Allow or Not now. */
@Composable
fun NotificationsScreen(onDone: () -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    fun finish(allow: Boolean) = scope.launch {
        runCatching { app.prefsRepo.save { it.copy(pushEnabled = allow) } }
        if (allow) note = registerPush(ctx, app.api)
        app.session.loadMe()
        if (note.isEmpty()) onDone()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) finish(true) else { scope.launch { runCatching { app.prefsRepo.save { it.copy(pushEnabled = false) } } }; note = "Notifications are blocked. You can allow them later in Settings." }
    }
    OnboardingPage(6) {
        Column(Modifier.fillMaxWidth().padding(top = Space.s8), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            Box(Modifier.size(96.dp).clip(RoundedCornerShape(30.dp)).background(Cg.colors.accentSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Notifications, null, Modifier.size(44.dp), tint = Cg.colors.accent)
            }
            Text("New matches at 8 AM", style = Cg.type.title, color = Cg.colors.text)
            Text("One quiet push each morning, only when there is something new for you. Never more than one a day.", style = Cg.type.body, color = Cg.colors.text2, textAlign = TextAlign.Center)
        }
        if (note.isNotEmpty()) { Banner(note, BannerKind.Warn); CgButton("Continue", onDone, kind = BtnKind.Secondary) }
        CgButton("Allow notifications", {
            if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else finish(true)
        })
        CgButton("Not now", { finish(false) }, kind = BtnKind.Text)
    }
}
