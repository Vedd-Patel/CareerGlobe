package com.careerglobe.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Radius

/** A segmented control: one option selected, like the web app's `.segs`. */
@Composable
fun Segments(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Cg.colors
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.pill)).background(c.raised).padding(3.dp)) {
        options.forEach { (id, label) ->
            val on = id == selected
            Box(
                Modifier.weight(1f).heightIn(min = 36.dp).clip(RoundedCornerShape(Radius.pill)).background(if (on) c.surface else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onSelect(id) }, contentAlignment = Alignment.Center
            ) { Text(label, style = Cg.type.caption.copy(fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp)), color = if (on) c.text else c.text2) }
        }
    }
}

/** A row of chips that wraps. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipFlow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = Cg.type.caption, color = Cg.colors.text2, modifier = modifier.padding(top = 8.dp))
}
