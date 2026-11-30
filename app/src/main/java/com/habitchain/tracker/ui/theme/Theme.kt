package com.habitchain.tracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

val Brand = Color(0xFF5B4FCF)
val SuccessGreen = Color(0xFF22A861)
val MissRed = Color(0xFFE5534B)
val PartialAmber = Color(0xFFF2A93B)

private val LightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E2FF),
    onPrimaryContainer = Color(0xFF1C1366),
    secondary = Color(0xFF14A098),
    background = Color(0xFFF5F5FA),
    surface = Color.White,
    surfaceVariant = Color(0xFFECECF3),
    outlineVariant = Color(0xFFCFCFDA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9B0FF),
    onPrimary = Color(0xFF221A6E),
    primaryContainer = Color(0xFF3A3192),
    secondary = Color(0xFF5FD3C6),
    background = Color(0xFF111117),
    surface = Color(0xFF1B1B23),
    surfaceVariant = Color(0xFF2A2A35),
    outlineVariant = Color(0xFF45455A),
)

@Composable
fun HabitChainTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}

/** A colour the user can pick for a habit. */
data class NamedColor(val name: String, val argb: Int)

val HabitPalette: List<NamedColor> = listOf(
    NamedColor("Crimson Red", 0xFFDC143C.toInt()),
    NamedColor("Amber Yellow", 0xFFFFB300.toInt()),
    NamedColor("Emerald Green", 0xFF10A36B.toInt()),
    NamedColor("Royal Blue", 0xFF4169E1.toInt()),
    NamedColor("Purple", 0xFF8E44AD.toInt()),
    NamedColor("Teal", 0xFF14A098.toInt()),
    NamedColor("Orange", 0xFFFF7A1A.toInt()),
    NamedColor("Rose Pink", 0xFFE84393.toInt()),
    NamedColor("Indigo", 0xFF3F51B5.toInt()),
    NamedColor("Lime", 0xFF7CB342.toInt()),
    NamedColor("Cocoa", 0xFF8D6E63.toInt()),
    NamedColor("Slate", 0xFF546E7A.toInt()),
)

fun colorName(argb: Int): String = HabitPalette.firstOrNull { it.argb == argb }?.name ?: "Custom colour"

/** Progressive tap intensity: 30 % tint, 65 % shade, 100 % solid. */
fun stageFill(base: Color, stage: Int): Color = when (stage) {
    1 -> base.copy(alpha = 0.30f)
    2 -> base.copy(alpha = 0.65f)
    3 -> base
    else -> Color.Transparent
}

/** Readable text colour on top of a filled circle. */
fun textOn(base: Color, stage: Int, default: Color): Color = when {
    stage >= 3 && base.luminance() < 0.6f -> Color.White
    stage == 2 && base.luminance() < 0.3f -> Color.White
    else -> default
}
