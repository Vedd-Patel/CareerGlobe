package com.careerglobe.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Space

/** A page with a back arrow and a title; the content scrolls. */
@Composable
fun DetailPage(title: String, onBack: () -> Unit, bottomBar: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Cg.colors.bg).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clickable(onClick = onBack).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", Modifier.size(22.dp), tint = Cg.colors.text)
                Text("  $title", style = Cg.type.bodyStrong, color = Cg.colors.text)
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Space.s4, vertical = Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s4), content = content)
        bottomBar?.invoke()
    }
}

/** A tab page: a title row (with optional actions) over a scrolling list. */
@Composable
fun TabPage(title: String, actions: (@Composable () -> Unit)? = null, header: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Cg.colors.bg).statusBarsPadding()) {
        Column(Modifier.fillMaxWidth().background(Cg.colors.bg.copy(alpha = 0.94f)).padding(horizontal = Space.s4, vertical = Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s2)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = Cg.type.title, color = Cg.colors.text, modifier = Modifier.weight(1f))
                actions?.invoke()
            }
            header?.invoke(this)
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(PaddingValues(horizontal = Space.s4, vertical = Space.s2)), verticalArrangement = Arrangement.spacedBy(Space.s3), content = content)
    }
}

@Composable
fun SectionTitle(text: String) { Text(text, style = Cg.type.heading, color = Cg.colors.text) }
