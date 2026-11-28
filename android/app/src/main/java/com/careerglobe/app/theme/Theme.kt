package com.careerglobe.app.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.careerglobe.app.R

private fun manrope(weight: Int) = Font(
    R.font.manrope, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

val Manrope = FontFamily(manrope(500), manrope(600), manrope(650), manrope(700), manrope(800))

/** Type scale from tokens: display, title, heading, body, caption, numeric. */
class CgType(
    val display: TextStyle, val title: TextStyle, val heading: TextStyle,
    val body: TextStyle, val bodyStrong: TextStyle, val caption: TextStyle, val numeric: TextStyle
)

private fun style(size: Int, line: Int, weight: Int, tracking: Float = 0f) = TextStyle(
    fontFamily = Manrope, fontSize = size.sp, lineHeight = line.sp,
    fontWeight = FontWeight(weight), letterSpacing = tracking.em
)

val DefaultType = CgType(
    display = style(34, 40, 700, -0.02f),
    title = style(24, 30, 700, -0.01f),
    heading = style(18, 24, 650),
    body = style(15, 22, 500),
    bodyStrong = style(15, 22, 700),
    caption = style(12, 16, 600, 0.02f),
    numeric = style(17, 22, 800)
)

val LocalCg = staticCompositionLocalOf { LightColors }
val LocalCgType = staticCompositionLocalOf { DefaultType }

/** Shortcut: `Cg.colors.accent`, `Cg.type.title`. */
object Cg {
    val colors: CgColors @Composable @ReadOnlyComposable get() = LocalCg.current
    val type: CgType @Composable @ReadOnlyComposable get() = LocalCgType.current
}

/** `mode` is "system", "light" or "dark" (the saved theme preference). Light is the default. */
@Composable
fun CareerGlobeTheme(mode: String = "light", content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "system" -> isSystemInDarkTheme(); else -> false }
    val c = if (dark) DarkColors else LightColors
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSoft, onPrimaryContainer = c.accentStrong,
        background = c.bg, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.raised, onSurfaceVariant = c.text2, outline = c.line, outlineVariant = c.line,
        error = c.rejected, secondaryContainer = c.accentSoft, onSecondaryContainer = c.accentStrong
    )
    val typo = Typography(
        bodyLarge = DefaultType.body, bodyMedium = DefaultType.body, bodySmall = DefaultType.caption,
        titleLarge = DefaultType.title, titleMedium = DefaultType.heading, titleSmall = DefaultType.bodyStrong,
        labelLarge = DefaultType.bodyStrong, labelMedium = DefaultType.caption, labelSmall = DefaultType.caption,
        headlineLarge = DefaultType.display, headlineMedium = DefaultType.title
    )
    CompositionLocalProvider(LocalCg provides c, LocalCgType provides DefaultType) {
        MaterialTheme(colorScheme = scheme, typography = typo, content = content)
    }
}
