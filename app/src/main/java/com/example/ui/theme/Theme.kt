package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * Primary OLED-optimized cyber dark color scheme for GlidePad.
 */
private val DarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = SurfaceDark900,
    primaryContainer = DeepCyan,
    onPrimaryContainer = TextPrimary,
    secondary = ElectricBlue,
    onSecondary = SurfaceDark900,
    secondaryContainer = SurfaceDark700,
    onSecondaryContainer = TextPrimary,
    tertiary = AccentPurple,
    onTertiary = TextPrimary,
    background = SurfaceDark900,
    onBackground = TextPrimary,
    surface = SurfaceDark800,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceDark700,
    onSurfaceVariant = TextSecondary,
    outline = SurfaceDark600
)

/**
 * Fallback color scheme matching [DarkColorScheme] to preserve low eye fatigue during dark-room touchpad operation.
 */
private val LightColorScheme = darkColorScheme(
    // Trackpad app is optimized for OLED dark mode by default for low latency and zero eye fatigue
    primary = NeonCyan,
    onPrimary = SurfaceDark900,
    primaryContainer = DeepCyan,
    onPrimaryContainer = TextPrimary,
    secondary = ElectricBlue,
    onSecondary = SurfaceDark900,
    background = SurfaceDark900,
    surface = SurfaceDark800,
    outline = SurfaceDark600
)

/**
 * Root Material 3 theme wrapper for GlidePad, configuring its dark color scheme and typography.
 *
 * @param darkTheme Whether dark theme styling should be applied (defaults to `true`).
 * @param dynamicColor Whether Android 12+ dynamic wallpaper color extraction is enabled (defaults to `false`).
 * @param content Composable UI hierarchy rendered within the theme.
 */
@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Default to dark for touchpad usability
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
