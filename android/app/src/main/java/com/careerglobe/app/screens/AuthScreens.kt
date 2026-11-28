package com.careerglobe.app.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.careerglobe.app.LocalApp
import com.careerglobe.app.data.ApiError
import com.careerglobe.app.data.Ticket
import com.careerglobe.app.data.jsonOf
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Radius
import com.careerglobe.app.theme.Space
import com.careerglobe.app.ui.Banner
import com.careerglobe.app.ui.BannerKind
import com.careerglobe.app.ui.BtnKind
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.CgField
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The CareerGlobe dot: light lime to forest green. */
@Composable
fun BrandMark(size: androidx.compose.ui.unit.Dp = 64.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFA6E35A), Color(0xFF1B7A4B)))))
}

@Composable
private fun AuthPage(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Cg.colors.bg).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = Space.s6, vertical = Space.s8),
        verticalArrangement = Arrangement.spacedBy(Space.s4)
    ) { content() }
}

/** S02: the logo for under a second, then on to the right place. */
@Composable
fun SplashScreen(onDone: (member: Boolean) -> Unit) {
    val app = LocalApp.current
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        val signedIn = app.session.user.value != null
        val member = signedIn && app.session.loadMe().state == com.careerglobe.app.auth.AccountState.Member
        delay((800 - (System.currentTimeMillis() - start)).coerceAtLeast(0))
        onDone(member)
    }
    Box(Modifier.fillMaxSize().background(Cg.colors.bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            BrandMark(96.dp)
            Text("CareerGlobe", style = Cg.type.title, color = Cg.colors.text)
        }
    }
}

private data class Slide(val icon: ImageVector, val title: String, val body: String)

/** S03: three slides, Skip and Get started. */
@Composable
fun WelcomeScreen(onFinish: () -> Unit, onHaveAccount: () -> Unit) {
    val slides = listOf(
        Slide(Icons.Rounded.Public, "Explore companies on the globe", "See companies in India as pins on a map, and jobs taken straight from each company's own careers page."),
        Slide(Icons.Rounded.AutoAwesome, "Jobs matched to your resume", "Upload a resume and get ranked jobs, each with a plain reason for the score."),
        Slide(Icons.Rounded.Checklist, "Track every application", "Apply on the company's site, then keep each application and interview in one place.")
    )
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Cg.colors.bg).statusBarsPadding().navigationBarsPadding().padding(Space.s6)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            CgButton("Skip", onFinish, kind = BtnKind.Text, block = false)
        }
        HorizontalPager(pager, Modifier.weight(1f)) { i ->
            Column(Modifier.fillMaxSize().padding(horizontal = Space.s2), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(140.dp).clip(CircleShape).background(Cg.colors.accentSoft), contentAlignment = Alignment.Center) {
                    Icon(slides[i].icon, null, Modifier.size(64.dp), tint = Cg.colors.accent)
                }
                Spacer(Modifier.height(Space.s8))
                Text(slides[i].title, style = Cg.type.title, color = Cg.colors.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(Space.s3))
                Text(slides[i].body, style = Cg.type.body, color = Cg.colors.text2, textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = Space.s4), horizontalArrangement = Arrangement.Center) {
            repeat(slides.size) { i ->
                Box(Modifier.padding(3.dp).size(if (pager.currentPage == i) 22.dp else 8.dp, 8.dp).clip(CircleShape)
                    .background(if (pager.currentPage == i) Cg.colors.accent else Cg.colors.line))
            }
        }
        if (pager.currentPage < slides.lastIndex) CgButton("Next", { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } })
        else CgButton("Get started", onFinish)
        CgButton("I already have an account", onHaveAccount, kind = BtnKind.Text)
    }
}

/** S04 step 1: one access-code field; nothing else works without it. */
@Composable
fun AccessScreen(onLogin: () -> Unit, onCodeAccepted: () -> Unit, onLinked: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val user by app.session.user.collectAsState()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    AuthPage {
        Text("STEP 1 OF 2", style = Cg.type.caption, color = Cg.colors.accent)
        Text("Enter your access code", style = Cg.type.title, color = Cg.colors.text)
        Text("CareerGlobe is invite-only. Use the code you were given, like CG-7K4P-2QXM.", style = Cg.type.body, color = Cg.colors.text2)
        CgField("Access code", code, { code = it.uppercase().take(16) }, mono = true,
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii))
        if (error.isNotEmpty()) Banner(error, BannerKind.Err)
        CgButton(if (busy) "Checking…" else "Continue", {
            error = ""; busy = true
            scope.launch {
                try {
                    val t = app.api.post<Ticket>("/v1/access/verify", jsonOf("code" to code.trim(), "device_id" to app.api.deviceId), auth = false)
                    app.session.ticket = t.ticket
                    if (user != null) onLinked() else onCodeAccepted()
                } catch (e: ApiError) { error = e.message } catch (e: Exception) { error = "Something went wrong." }
                busy = false
            }
        }, enabled = !busy && code.trim().length >= 8)
        Text("Already have an account? Log in — returning members never re-enter a code.", style = Cg.type.caption, color = Cg.colors.text3)
        CgButton("Log in", onLogin, kind = BtnKind.Text)
    }
}

/** Shared by sign-up (S04 step 2) and log in (S05): Google, Apple, email and password. */
@Composable
fun CredentialsScreen(signup: Boolean, onDone: suspend () -> Unit, onSwitch: () -> Unit, onForgot: () -> Unit, onLegal: (String) -> Unit, removed: Boolean = false) {
    val app = LocalApp.current
    val activity = LocalContext.current as Activity
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var agree by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(removed) { if (removed) app.session.signOut() }

    fun run(block: suspend () -> Unit) {
        error = ""; busy = true
        scope.launch {
            try { block(); onDone() } catch (e: Exception) { error = app.session.message(e) }
            busy = false
        }
    }

    AuthPage {
        if (removed) {
            Text("Your access has been removed", style = Cg.type.title, color = Cg.colors.rejected)
            Text("The invite code for this account was revoked. Contact the person who invited you.", style = Cg.type.body, color = Cg.colors.text2)
            return@AuthPage
        }
        BrandMark(48.dp)
        if (signup) Text("STEP 2 OF 2 · CODE ACCEPTED", style = Cg.type.caption, color = Cg.colors.accent)
        Text(if (signup) "Create your account" else "Welcome back", style = Cg.type.title, color = Cg.colors.text)
        if (!app.session.available) Banner("Sign-in is not set up on this server yet.", BannerKind.Warn)
        CgButton("Continue with Google", { run { app.session.signInGoogle(activity) } }, kind = BtnKind.Secondary, enabled = !busy)
        CgButton("Continue with Apple", { run { app.session.signInApple(activity) } }, kind = BtnKind.Secondary, enabled = !busy)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).height(1.dp).background(Cg.colors.line))
            Text(if (signup) "or with email" else "or", style = Cg.type.caption, color = Cg.colors.text3)
            Box(Modifier.weight(1f).height(1.dp).background(Cg.colors.line))
        }
        CgField("Email", email, { email = it.trim() }, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
        CgField("Password", password, { password = it }, password = true, keyboard = KeyboardOptions(keyboardType = KeyboardType.Password))
        if (!signup) CgButton("Forgot password?", onForgot, kind = BtnKind.Text, block = false, modifier = Modifier.align(Alignment.End))
        if (signup) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(agree, { agree = it }, colors = CheckboxDefaults.colors(checkedColor = Cg.colors.accent))
                Text("I agree to the ", style = Cg.type.body, color = Cg.colors.text2)
                Text("Terms", style = Cg.type.bodyStrong, color = Cg.colors.accent, modifier = Modifier.clickable { onLegal("terms") })
                Text(" and ", style = Cg.type.body, color = Cg.colors.text2)
                Text("Privacy Policy", style = Cg.type.bodyStrong, color = Cg.colors.accent, modifier = Modifier.clickable { onLegal("privacy") })
            }
        }
        if (error.isNotEmpty()) Banner(error, BannerKind.Err)
        CgButton(if (busy) (if (signup) "Creating…" else "Logging in…") else if (signup) "Create account" else "Log in", {
            if (signup && !agree) error = "Agree to the Terms and Privacy Policy to continue."
            else run { if (signup) app.session.signUpEmail(email, password) else app.session.signInEmail(email, password) }
        }, enabled = !busy && email.isNotBlank() && password.isNotEmpty())
        CgButton(if (signup) "Already have an account? Log in" else "New here? Enter an access code", onSwitch, kind = BtnKind.Text)
    }
}

/** S06: resend with a timer; continue once verified. */
@Composable
fun VerifyEmailScreen(onVerified: suspend () -> Unit) {
    val app = LocalApp.current
    val user by app.session.user.collectAsState()
    val scope = rememberCoroutineScope()
    var wait by remember { mutableIntStateOf(60) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(wait) { if (wait > 0) { delay(1000); wait -= 1 } }
    AuthPage {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            Box(Modifier.size(88.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp)).background(Cg.colors.accentSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MarkEmailUnread, null, Modifier.size(40.dp), tint = Cg.colors.accent)
            }
            Text("Check your inbox", style = Cg.type.title, color = Cg.colors.text)
            Text("We sent a link to ${user?.email ?: "your email"}. Open it to finish signing up.", style = Cg.type.body, color = Cg.colors.text2, textAlign = TextAlign.Center)
        }
        if (error.isNotEmpty()) Banner(error, BannerKind.Err)
        CgButton("I've verified my email", {
            scope.launch {
                try { app.session.reloadUser(); if (app.session.user.value?.emailVerified == true) onVerified() else error = "Not verified yet. Open the link in the email first." }
                catch (e: Exception) { error = app.session.message(e) }
            }
        })
        CgButton(if (wait > 0) "Resend in 0:${wait.toString().padStart(2, '0')}" else "Resend email", {
            scope.launch { try { app.session.resendVerification(); wait = 60 } catch (e: Exception) { error = app.session.message(e) } }
        }, kind = BtnKind.Secondary, enabled = wait == 0)
    }
}

/** S07: the answer never reveals whether an account exists. */
@Composable
fun ResetScreen(onBack: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    AuthPage {
        CgButton("← Log in", onBack, kind = BtnKind.Text, block = false)
        Text("Reset your password", style = Cg.type.title, color = Cg.colors.text)
        Text("Enter your account email and we'll send a reset link.", style = Cg.type.body, color = Cg.colors.text2)
        CgField("Email", email, { email = it.trim() }, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
        CgButton("Send reset link", { scope.launch { runCatching { app.session.resetPassword(email) }; sent = true } }, enabled = email.isNotBlank())
        if (sent) Banner("If an account exists for this email, a link is on its way.")
    }
}
