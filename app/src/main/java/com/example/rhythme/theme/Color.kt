package com.example.rhythme.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Which theme is showing. The app's own colors (ring, ink, score colors...) are drawn by hand,
 * outside Material's color scheme, so they read this to pick a shade that stands out on the
 * current background: bright on dark, deep on light.
 */
object Palette {
    var light by mutableStateOf(false)

    /** [onDark] in the dark theme, [onLight] in the light one. */
    fun pick(onDark: Color, onLight: Color): Color = if (light) onLight else onDark
}

// ---- "Live rhythm" palette (dark / light) -------------------------------------------------

// Backgrounds and surfaces
val BgDark = Color(0xFF10141C)
val BgLight = Color(0xFFFAF5EA)
val SurfaceDark = Color(0xFF1A2030)
val SurfaceHighDark = Color(0xFF242C40)
val SurfaceLight = Color(0xFFFFFFFF)

// Brand gold (amber on light, for contrast)
val GoldDark = Color(0xFFF2B94B)
val GoldLight = Color(0xFFB7791F)

// Text
val TextDark = Color(0xFFF3EEE3)
val TextLight = Color(0xFF1B2030)
val TextSecondaryDark = Color(0xFF9AA3B5)
val TextSecondaryLight = Color(0xFF5B6479)

// Feedback: exact hit / a little early or late / miss. No shouting red: a miss is guidance.
val HitDark = Color(0xFF2EC4B6)
val HitLight = Color(0xFF0F8F84)
val NearDark = Color(0xFFFF9F43)
val NearLight = Color(0xFFD9730D)
val MissDark = Color(0xFFF0707A)
val MissLight = Color(0xFFC94A56)

// Empty ring track / guides
val TrackDark = Color(0xFF2E3750)

/** Brand gold: ring head, primary button, current note. */
val Gold: Color get() = Palette.pick(GoldDark, GoldLight)

/** Exact hit. */
val Hit: Color get() = Palette.pick(HitDark, HitLight)

/** Slightly early or late. */
val Near: Color get() = Palette.pick(NearDark, NearLight)

/** Missed note (soft coral, never alarm red). */
val Miss: Color get() = Palette.pick(MissDark, MissLight)

/** Empty ring track and quiet guides. */
val Track: Color get() = Palette.pick(TrackDark, Color(0xFFDDD6C6))

/** Secondary text. */
val InkSecondary: Color get() = Palette.pick(TextSecondaryDark, TextSecondaryLight)

/** Lines, glyphs and marks drawn straight on the background. */
val Ink: Color get() = Palette.pick(TextDark, TextLight)
