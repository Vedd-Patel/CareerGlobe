package com.careerglobe.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Radius
import com.careerglobe.app.theme.Space

/** Editable chips: tap ✕ to remove, type and press done to add. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipEditor(label: String, items: List<String>, onChange: (List<String>) -> Unit, placeholder: String, max: Int = 100) {
    val c = Cg.colors
    var text by remember { mutableStateOf("") }
    fun add() {
        val t = text.trim()
        if (t.isNotEmpty() && items.none { it.equals(t, true) } && items.size < max) onChange(items + t)
        text = ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label.uppercase(), style = Cg.type.caption, color = c.text2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { it ->
                Row(
                    Modifier.clip(RoundedCornerShape(Radius.pill)).background(c.accentSoft).padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(it, style = Cg.type.caption.copy(fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp)), color = c.accentStrong)
                    Icon(Icons.Rounded.Close, "Remove $it", Modifier.padding(start = 4.dp).size(18.dp).clickable { onChange(items - it) }, tint = c.accentStrong)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(Radius.md)).background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(Radius.md)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                text, { text = it }, Modifier.weight(1f), singleLine = true,
                textStyle = Cg.type.body.copy(color = c.text), cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
                decorationBox = { inner -> if (text.isEmpty()) Text(placeholder, style = Cg.type.body, color = c.text3); inner() }
            )
            Icon(Icons.Rounded.Add, "Add", Modifier.size(24.dp).clickable { add() }, tint = c.accent)
        }
    }
}

/** Years stepper: − and + step by whole years; the middle number can also be typed. */
@Composable
fun YearsStepper(years: Double, onChange: (Double) -> Unit) {
    val c = Cg.colors
    var text by remember(years) { mutableStateOf(if (years % 1.0 == 0.0) years.toInt().toString() else years.toString()) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StepButton(Icons.Rounded.Remove, "Fewer years") { onChange((kotlin.math.ceil(years) - 1).coerceAtLeast(0.0)) }
        Box(Modifier.size(width = 84.dp, height = 48.dp).clip(RoundedCornerShape(Radius.md)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(Radius.md)), contentAlignment = Alignment.Center) {
            BasicTextField(
                text, { v ->
                    text = v
                    v.toDoubleOrNull()?.let { onChange((Math.round(it.coerceIn(0.0, 60.0) * 10) / 10.0)) }
                },
                singleLine = true, textStyle = Cg.type.numeric.copy(color = c.text, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal), cursorBrush = SolidColor(c.accent)
            )
        }
        StepButton(Icons.Rounded.Add, "More years") { onChange((kotlin.math.floor(years) + 1).coerceAtMost(60.0)) }
        Text(if (years == 1.0) "year" else "years", style = Cg.type.body, color = c.text2)
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).background(Cg.colors.surface).border(1.dp, Cg.colors.line, CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = Cg.colors.text)
    }
}

/** A settings-style row with a title, a hint and a switch. */
@Composable
fun SwitchRow(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    CgCard(onClick = { onChange(!checked) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Cg.type.bodyStrong, color = Cg.colors.text)
                Text(hint, style = Cg.type.caption, color = Cg.colors.text3)
            }
            Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = Cg.colors.accent, checkedThumbColor = Cg.colors.onAccent))
        }
    }
}
