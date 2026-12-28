package com.sentryai.app.core.ui

import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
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

private val Charcoal = Color(0xFF151A20)
private val CharcoalHigh = Color(0xFF1E252D)
private val Cyan = Color(0xFF5CC8E0)

private val SentryColors = darkColorScheme(
    primary = Cyan,
    onPrimary = Color(0xFF00222B),
    primaryContainer = Color(0xFF0E3A47),
    onPrimaryContainer = Color(0xFFC7F3FF),
    secondary = Color(0xFF4C8DFF),
    onSecondary = Color(0xFF001A41),
    secondaryContainer = Color(0xFF14304F),
    onSecondaryContainer = Color(0xFFD6E5FF),
    background = Color(0xFF0E1115),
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
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val SentryShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(24.dp),
)

/** Dark-theme and light-theme shades of each accent. */
private val Accents = listOf(
    Color(0xFF5CC8E0) to Color(0xFF00687A),
    Color(0xFF7AA7FF) to Color(0xFF1F5BC0),
    Color(0xFF5FD6C0) to Color(0xFF006B5B),
    Color(0xFFC0A8FF) to Color(0xFF5B44B0),
)

val ACCENT_NAMES = listOf("Cyan", "Blue", "Teal", "Violet")

@Composable
fun SentryTheme(
    light: Boolean = false,
    highContrast: Boolean = false,
    accent: Int = 0,
    largeText: Boolean = false,
    content: @Composable () -> Unit,
) {
    val (onDark, onLight) = Accents[accent.coerceIn(Accents.indices)]
    var colors = if (light) {
        lightColorScheme(
            primary = onLight,
            primaryContainer = onLight.copy(alpha = 0.15f).compositeOver(Color.White),
            onPrimaryContainer = Color(0xFF0B0E12),
            background = Color(0xFFF2F4F7),
            surface = Color.White,
        )
    } else {
        SentryColors.copy(
            primary = onDark,
            primaryContainer = onDark.copy(alpha = 0.22f).compositeOver(Color(0xFF0E1115)),
            onPrimaryContainer = Color.White,
        )
    }
    if (highContrast) {
        val ink = if (light) Color.Black else Color.White
        val paper = if (light) Color.White else Color.Black
        colors = colors.copy(
            background = paper,
            surface = paper,
            onBackground = ink,
            onSurface = ink,
            onSurfaceVariant = ink,
            outline = ink,
        )
    }
    val density = LocalDensity.current
    val scale = if (largeText) 1.2f else 1f
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * scale)) {
        MaterialTheme(colorScheme = colors, typography = SentryTypography, shapes = SentryShapes) {
            // Paints the background, so text is readable in both themes.
            Surface(color = colors.background, content = content)
        }
    }
}
