package com.example.rhythme.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Rounded, clean sans-serif. FontFamily.SansSerif keeps Hebrew and Latin working with no bundled
// font; swap in a rounded family (e.g. Rubik) here later and everything follows.
private val Rounded = FontFamily.SansSerif

val Typography = Typography(
    // Headlines: Bold 28
    headlineMedium = TextStyle(
        fontFamily = Rounded, fontWeight = FontWeight.Bold,
        fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = 0.sp,
    ),
    // Sub-headings: SemiBold 20
    titleLarge = TextStyle(
        fontFamily = Rounded, fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Rounded, fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = 0.sp,
    ),
    // Body: Regular 16
    bodyLarge = TextStyle(
        fontFamily = Rounded, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.2.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = Rounded, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.2.sp,
    ),
    // Small labels: Medium 12
    labelSmall = TextStyle(
        fontFamily = Rounded, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp,
    ),
    // Big numbers (BPM, score): Bold, tabular digits so they don't jump
    displayMedium = TextStyle(
        fontFamily = Rounded, fontWeight = FontWeight.Bold,
        fontSize = 48.sp, lineHeight = 52.sp, letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    ),
)
