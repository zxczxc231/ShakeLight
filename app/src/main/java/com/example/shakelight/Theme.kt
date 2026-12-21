package com.example.shakelight

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Pink = Color(0xFFFF4D8D)
val Red = Color(0xFFFF3B4E)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Pink,
        onPrimary = Color(0xFF2B0010),
        background = Color(0xFF070B16),
        surface = Color(0xFF111827),
        surfaceVariant = Color(0xFF1B2437),
        onBackground = Color(0xFFE6E9F2),
        onSurface = Color(0xFFE6E9F2),
        onSurfaceVariant = Color(0xFF98A2B8),
        outline = Color(0xFF2A3350),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
