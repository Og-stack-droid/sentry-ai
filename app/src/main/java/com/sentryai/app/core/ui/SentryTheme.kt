package com.sentryai.app.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Base palette only. The full design system arrives in Phase 2.
private val SentryColors = darkColorScheme(
    primary = Color(0xFF35D0F2),
    onPrimary = Color(0xFF00222B),
    secondary = Color(0xFF4C8DFF),
    background = Color(0xFF0B0E12),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF12171E),
    onSurface = Color(0xFFE6EDF3),
)

@Composable
fun SentryTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SentryColors, content = content)
}
