package com.careerglobe.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.ui.CgButton
import com.careerglobe.app.ui.Hairline

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Globe", Icons.Outlined.Public), Tab("Matches", Icons.Outlined.AutoAwesome),
    Tab("Tracker", Icons.Outlined.ViewKanban), Tab("Saved", Icons.Outlined.BookmarkBorder), Tab("Profile", Icons.Outlined.Person)
)

/** The five tabs from the spec: Globe, Matches, Tracker, Saved, Profile. */
@Composable
fun MainScreen(nav: NavHostController) {
    val onCompany: (Long) -> Unit = { nav.navigate(com.careerglobe.app.nav.Routes.company(it)) }
    val onJob: (Long) -> Unit = { nav.navigate(com.careerglobe.app.nav.Routes.job(it)) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val unread = com.careerglobe.app.LocalApp.current.session.account.collectAsState().value.me?.unreadNotifications ?: 0
    Column(Modifier.fillMaxSize().background(Cg.colors.bg)) {
        Box(Modifier.weight(1f).fillMaxWidth()) { when (tab) {
                0 -> GlobeScreen(onCompany, onJob)
                1 -> MatchesScreen(onJob = onJob, onProfile = { tab = 4 })
                2 -> TrackerScreen(onApplication = { nav.navigate(com.careerglobe.app.nav.Routes.application(it)) })
                3 -> SavedScreen(onCompany, onJob)
                else -> ProfileScreen(onInbox = { nav.navigate(com.careerglobe.app.nav.Routes.Inbox) }, onSettings = { nav.navigate(com.careerglobe.app.nav.Routes.Settings) },
                    onReplaceResume = { nav.navigate(com.careerglobe.app.nav.Routes.OnbResume) }, unread = unread)
            } }
        Hairline()
        Row(Modifier.fillMaxWidth().background(Cg.colors.surface).navigationBarsPadding().height(64.dp)) {
            tabs.forEachIndexed { i, t ->
                val on = i == tab
                Column(Modifier.weight(1f).fillMaxSize().clickable { tab = i }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(t.icon, t.label, tint = if (on) Cg.colors.accent else Cg.colors.text3)
                    Text(t.label, style = Cg.type.caption, color = if (on) Cg.colors.accent else Cg.colors.text3)
                }
            }
        }
    }
}

/** Placeholder for a screen that is still to come. */
@Composable
fun Soon(name: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Cg.colors.bg).statusBarsPadding().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(name, style = Cg.type.title, color = Cg.colors.text)
        Text("Coming in the next step.", style = Cg.type.body, color = Cg.colors.text2)
    }
}
