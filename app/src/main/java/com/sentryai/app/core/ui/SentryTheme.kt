package com.sentryai.app.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Charcoal = Color(0xFF12171E)
private val CharcoalHigh = Color(0xFF19202A)
private val Cyan = Color(0xFF35D0F2)

private val SentryColors = darkColorScheme(
    primary = Cyan,
    onPrimary = Color(0xFF00222B),
    primaryContainer = Color(0xFF0E3A47),
    onPrimaryContainer = Color(0xFFC7F3FF),
    secondary = Color(0xFF4C8DFF),
    onSecondary = Color(0xFF001A41),
    secondaryContainer = Color(0xFF14304F),
    onSecondaryContainer = Color(0xFFD6E5FF),
    background = Color(0xFF0B0E12),
    onBackground = Color(0xFFE6EDF3),
    surface = Charcoal,
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = CharcoalHigh,
    onSurfaceVariant = Color(0xFF9AA7B5),
    surfaceContainerLowest = Color(0xFF0B0E12),
    surfaceContainerLow = Charcoal,
    surfaceContainer = Charcoal,
    surfaceContainerHigh = CharcoalHigh,
    surfaceContainerHighest = CharcoalHigh,
    outline = Color(0xFF34404E),
    outlineVariant = Color(0xFF232C37),
)

private val SentryTypography = Typography().let { base ->
    base.copy(
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val SentryShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun SentryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SentryColors,
        typography = SentryTypography,
        shapes = SentryShapes,
        content = content,
    )
}
