package com.example.shakelight

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

val Pink = Color(0xFFFF4D8D)
val Red = Color(0xFFFF3B4E)

/** Preset accent colours, in the order of the swatches in Settings. Index 8 is the custom colour. */
val Accents = listOf(
    Pink,
    Red,
    Color(0xFFFF9F1C), // orange
    Color(0xFFFFD43B), // yellow
    Color(0xFF3DDC84), // green
    Color(0xFF2DD4BF), // teal
    Color(0xFF4D9DFF), // blue
    Color(0xFFB07CFF), // purple
)

val AccentNames = listOf("Pink", "Red", "Orange", "Yellow", "Green", "Teal", "Blue", "Purple")

fun accentColor(c: Config): Color =
    if (c.accent in Accents.indices) Accents[c.accent] else Color(c.customAccent).copy(alpha = 1f)

/** Dark text on bright accents, white text on dark ones. */
fun onAccent(accent: Color): Color =
    if (accent.luminance() > 0.18f) Color(0xFF2B0010) else Color.White

fun isDark(pref: ThemePref, system: Boolean) = when (pref) {
    ThemePref.DARK -> true
    ThemePref.LIGHT -> false
    ThemePref.SYSTEM -> system
}

@Composable
fun AppTheme(pref: ThemePref, accent: Color, content: @Composable () -> Unit) {
    val dark = isDark(pref, isSystemInDarkTheme())
    val scheme = if (dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent(accent),
            background = Color(0xFF070B16),
            surface = Color(0xFF111827),
            surfaceVariant = Color(0xFF1B2437),
            onBackground = Color(0xFFE6E9F2),
            onSurface = Color(0xFFE6E9F2),
            onSurfaceVariant = Color(0xFF98A2B8),
            outline = Color(0xFF2A3350),
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent(accent),
            background = Color(0xFFF4F6FB),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE6EAF3),
            onBackground = Color(0xFF111827),
            onSurface = Color(0xFF111827),
            onSurfaceVariant = Color(0xFF566078),
            outline = Color(0xFFC9D0E0),
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
