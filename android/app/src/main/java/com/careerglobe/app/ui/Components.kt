package com.careerglobe.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.careerglobe.app.theme.Cg
import com.careerglobe.app.theme.Radius
import com.careerglobe.app.theme.Sizes
import com.careerglobe.app.theme.Space

enum class BtnKind { Primary, Secondary, Text, Danger }

/** Pill button, 48 dp tall. */
@Composable
fun CgButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: BtnKind = BtnKind.Primary,
    enabled: Boolean = true, loading: Boolean = false, icon: ImageVector? = null, block: Boolean = true
) {
    val c = Cg.colors
    val (bg, fg, border) = when (kind) {
        BtnKind.Primary -> Triple(c.accent, c.onAccent, Color.Transparent)
        BtnKind.Secondary -> Triple(c.surface, c.text, c.line)
        BtnKind.Danger -> Triple(c.surface, c.rejected, c.line)
        BtnKind.Text -> Triple(Color.Transparent, c.accent, Color.Transparent)
    }
    val shape = RoundedCornerShape(Radius.pill)
    Row(
        modifier
            .then(if (block) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = Sizes.button)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape).background(bg).border(BorderStroke(1.dp, border), shape)
            .clickable(enabled = enabled && !loading, onClick = onClick)
            .padding(horizontal = Space.s5),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = fg, strokeWidth = 2.dp)
        else {
            if (icon != null) { Icon(icon, null, Modifier.size(18.dp), tint = fg); Box(Modifier.size(8.dp)) }
            Text(text, style = Cg.type.bodyStrong, color = fg, textAlign = TextAlign.Center)
        }
    }
}

/** Labelled single-line field, 52 dp tall, rounded 12 dp, 1 dp border. */
@Composable
fun CgField(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions.Default, password: Boolean = false,
    placeholder: String = "", mono: Boolean = false, singleLine: Boolean = true, minHeight: Dp = Sizes.input
) {
    val c = Cg.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) Text(label, style = Cg.type.caption, color = c.text2)
        Box(
            Modifier.fillMaxWidth().heightIn(min = minHeight)
                .clip(RoundedCornerShape(Radius.md)).background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(Radius.md)).padding(horizontal = Space.s4, vertical = 14.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
        ) {
            BasicTextField(
                value, onChange, singleLine = singleLine,
                textStyle = (if (mono) Cg.type.heading else Cg.type.body).copy(color = c.text),
                cursorBrush = SolidColor(c.accent), keyboardOptions = keyboard,
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = Cg.type.body, color = c.text3)
                    inner()
                }
            )
        }
    }
}

/** A selectable pill, used for filters and tags. */
@Composable
fun CgChip(text: String, selected: Boolean = false, onClick: (() -> Unit)? = null, modifier: Modifier = Modifier, leading: ImageVector? = null) {
    val c = Cg.colors
    val shape = RoundedCornerShape(Radius.pill)
    Row(
        modifier.heightIn(min = 34.dp).clip(shape)
            .background(if (selected) c.accentSoft else c.surface)
            .border(1.dp, if (selected) c.accent else c.line, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) { Icon(leading, null, Modifier.size(16.dp), tint = if (selected) c.accentStrong else c.text2); Box(Modifier.size(6.dp)) }
        Text(text, style = Cg.type.caption.copy(fontSize = 13.sp), color = if (selected) c.accentStrong else c.text)
    }
}


/** Flat bordered card. */
@Composable
fun CgCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(Space.s4), content: @Composable ColumnScope.() -> Unit) {
    val c = Cg.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.line, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(Space.s2), content = content
    )
}

enum class BannerKind { Err, Warn, Ok, Info }

@Composable
fun Banner(text: String, kind: BannerKind = BannerKind.Info, modifier: Modifier = Modifier) {
    val c = Cg.colors
    val (bg, fg) = when (kind) {
        BannerKind.Err -> c.rejectedSoft to c.rejected
        BannerKind.Warn -> c.interviewSoft to c.interview
        BannerKind.Ok -> c.offerSoft to c.offer
        BannerKind.Info -> c.appliedSoft to c.applied
    }
    Text(text, style = Cg.type.body, color = fg,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).background(bg).padding(Space.s3))
}

/** Company logo from its own site, falling back to a lettered badge (also while loading and on error). */
@Composable
fun Logo(url: String?, name: String, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    val c = Cg.colors
    val shape = RoundedCornerShape(size * 0.24f)
    val badge: @Composable () -> Unit = {
        Box(Modifier.size(size).clip(shape).background(c.accentSoft), contentAlignment = Alignment.Center) {
            Text(name.trim().take(1).uppercase(), color = c.accentStrong,
                style = Cg.type.heading.copy(fontSize = (size.value * 0.4f).sp))
        }
    }
    if (url.isNullOrBlank()) { Box(modifier) { badge() }; return }
    SubcomposeAsyncImage(
        model = url, contentDescription = null,
        modifier = modifier.size(size).clip(shape).background(Color.White).border(1.dp, c.line, shape).padding(size * 0.1f),
        loading = { badge() }, error = { badge() }
    )
}


/** Match score ring: arc in the score's band colour with the number inside. */
@Composable
fun ScoreRing(score: Int, size: Dp = 48.dp, modifier: Modifier = Modifier) {
    val c = Cg.colors
    val col = c.score(score)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 4.dp.toPx()
            drawArc(c.line, 0f, 360f, false, Offset(w / 2, w / 2), Size(this.size.width - w, this.size.height - w), style = Stroke(w))
            drawArc(col, -90f, 360f * score.coerceIn(0, 100) / 100f, false, Offset(w / 2, w / 2),
                Size(this.size.width - w, this.size.height - w), style = Stroke(w, cap = StrokeCap.Round))
        }
        Text("$score", style = Cg.type.bodyStrong.copy(fontSize = (size.value * 0.32f).sp), color = col)
    }
}

private val statusLabels = mapOf("saved" to "Saved", "applied" to "Applied", "interview" to "Interview", "offer" to "Offer", "rejected" to "Rejected", "withdrawn" to "Withdrawn")
fun statusLabel(s: String) = statusLabels[s] ?: s.replaceFirstChar { it.uppercase() }

@Composable
fun StatusPill(status: String, modifier: Modifier = Modifier) {
    val c = Cg.colors
    Text(statusLabel(status), style = Cg.type.caption, color = c.status(status),
        modifier = modifier.clip(RoundedCornerShape(Radius.pill)).background(c.statusSoft(status)).padding(horizontal = 10.dp, vertical = 4.dp))
}

/** Grey pulsing block for loading states. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, height: Dp = 16.dp, radius: Dp = Radius.sm) {
    val t = rememberInfiniteTransition(label = "skeleton")
    val a by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    Box(modifier.fillMaxWidth().height(height).alpha(a).clip(RoundedCornerShape(radius)).background(Cg.colors.skeleton))
}

@Composable
fun SkeletonCards(count: Int = 4) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        repeat(count) {
            CgCard {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Cg.colors.skeleton))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { Skeleton(Modifier.fillMaxWidth(0.6f)); Skeleton(Modifier.fillMaxWidth(0.4f), 12.dp) }
                }
                Skeleton(height = 12.dp)
            }
        }
    }
}

@Composable
fun EmptyState(title: String, body: String, icon: ImageVector, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val c = Cg.colors
    Column(modifier.fillMaxWidth().padding(Space.s8), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) { Icon(icon, null, tint = c.accent, modifier = Modifier.size(28.dp)) }
        Text(title, style = Cg.type.heading, color = c.text, textAlign = TextAlign.Center)
        Text(body, style = Cg.type.body, color = c.text2, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) { Box(modifier.fillMaxWidth().height(1.dp).background(Cg.colors.line)) }

/** A tappable row without a visible ripple fuss, for lists and settings. */
@Composable
fun Tappable(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)) { content() }
}
