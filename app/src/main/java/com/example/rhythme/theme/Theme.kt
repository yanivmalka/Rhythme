package com.example.rhythme.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Dark: deep blue-charcoal with warm gold. Own scheme (no wallpaper colors) so the look is the same
// on every phone.
private val DarkColorScheme = darkColorScheme(
    primary = GoldDark,
    onPrimary = Color(0xFF2A1D00),
    primaryContainer = Color(0xFF4A3510),
    onPrimaryContainer = Color(0xFFFFE2A8),
    secondary = HitDark,
    onSecondary = Color(0xFF00201D),
    secondaryContainer = Color(0xFF123B38),
    onSecondaryContainer = Color(0xFFB6F1EA),
    tertiary = NearDark,
    onTertiary = Color(0xFF2B1500),
    background = BgDark,
    onBackground = TextDark,
    surface = SurfaceDark,
    onSurface = TextDark,
    surfaceVariant = SurfaceHighDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = SurfaceHighDark,
    surfaceContainerHighest = Color(0xFF2E3750),
    surfaceContainerLow = Color(0xFF151A26),
    outline = Color(0xFF6A7490),
    outlineVariant = Color(0xFF2E3750),
    error = MissDark,
    onError = Color(0xFF330A0E),
)

// Light: warm cream, charcoal text, gold darkened to amber for contrast.
private val LightColorScheme = lightColorScheme(
    primary = GoldLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFBE7BE),
    onPrimaryContainer = Color(0xFF3A2600),
    secondary = HitLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDEEE9),
    onSecondaryContainer = Color(0xFF00201D),
    tertiary = NearLight,
    onTertiary = Color.White,
    background = BgLight,
    onBackground = TextLight,
    surface = SurfaceLight,
    onSurface = TextLight,
    surfaceVariant = Color(0xFFEFE8D8),
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainer = Color(0xFFF4EEDF),
    surfaceContainerHigh = Color(0xFFEFE8D8),
    surfaceContainerHighest = Color(0xFFE8E0CD),
    surfaceContainerLow = Color(0xFFFCF9F1),
    outline = Color(0xFF7A8296),
    outlineVariant = Color(0xFFD6CFBD),
    error = MissLight,
    onError = Color.White,
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    Palette.light = !darkTheme // the hand-drawn colors follow the theme
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content,
    )
}
