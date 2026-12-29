package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LuzzDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = DeepCyan,
    onPrimaryContainer = TextPrimary,
    secondary = RoyalViolet,
    onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF281C54),
    onSecondaryContainer = SoftViolet,
    tertiary = GoldAmber,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = MidnightBg,
    surfaceContainer = NavySurface,
    surfaceContainerHigh = NavySurfaceElevated,
    surfaceContainerHighest = NavySurfaceHigh,
    outline = GlassStroke,
    outlineVariant = GlassStroke.copy(alpha = 0.5f),
    error = CoralAlert,
    onError = ObsidianVoid
)

private val LuzzShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun LuzzAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LuzzDarkColorScheme,
        typography = Typography,
        shapes = LuzzShapes,
        content = content
    )
}
