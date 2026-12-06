package com.example.rhythme.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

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

// Round and generous: cards 24 dp, big buttons/sheets 28 dp, chips fully round. Base spacing is 8 dp
// (screens keep ~20 dp side padding); main controls should be at least 56 dp for the thumb.
val RhythmeShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp), // menus, text fields, snackbars
    small = RoundedCornerShape(50),         // chips: full pill
    medium = RoundedCornerShape(24.dp),     // cards
    large = RoundedCornerShape(28.dp),      // dialogs, bottom sheets
    extraLarge = RoundedCornerShape(32.dp),
)

/** Light, dark, or as the phone is set. */
enum class ThemeMode { SYSTEM, DARK, LIGHT }

/** The base scheme in the chosen [accent]: its primary color and the containers made from it. */
private fun schemeFor(dark: Boolean, accent: Accent) = if (dark) {
    if (accent == Accent.GOLD) DarkColorScheme else DarkColorScheme.copy(
        primary = accent.dark,
        onPrimary = lerp(accent.dark, Color.Black, 0.82f),
        primaryContainer = lerp(accent.dark, Color.Black, 0.65f),
        onPrimaryContainer = lerp(accent.dark, Color.White, 0.65f),
    )
} else {
    if (accent == Accent.GOLD) LightColorScheme else LightColorScheme.copy(
        primary = accent.light,
        onPrimary = Color.White,
        primaryContainer = lerp(accent.light, Color.White, 0.78f),
        onPrimaryContainer = lerp(accent.light, Color.Black, 0.6f),
    )
}

@Composable
fun MyApplicationTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    accent: Accent = Accent.GOLD,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    Palette.light = !darkTheme // the hand-drawn colors follow the theme
    Palette.accent = accent
    MaterialTheme(
        colorScheme = schemeFor(darkTheme, accent),
        typography = Typography,
        shapes = RhythmeShapes,
        content = content,
    )
}
