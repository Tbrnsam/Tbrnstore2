package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Bundled Inter font styled with SF Pro–inspired proportions, weights, and tight display tracking.
 * Inter is legally redistributable and bundled locally in res/font/inter.ttf.
 */
val SfInspiredFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
)

val Typography = Typography(
    // iOS Large Title (34sp Bold, tight tracking)
    displayLarge = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.75).sp,
    ),
    // Primary Page Title (32sp Bold)
    displayMedium = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.65).sp,
    ),
    // iOS Title 1 (26sp Bold)
    headlineLarge = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.45).sp,
    ),
    // iOS Title 2 (21sp SemiBold)
    headlineMedium = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
    ),
    // iOS Title 3 (18sp SemiBold)
    titleLarge = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.2).sp,
    ),
    // iOS Headline / Cell Title (16sp Medium-SemiBold)
    titleMedium = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.15).sp,
    ),
    // iOS Section Header (13sp SemiBold)
    titleSmall = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
    // iOS Body (16sp Normal)
    bodyLarge = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    // iOS Callout / Subhead (14sp Normal)
    bodyMedium = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.05).sp,
    ),
    // iOS Footnote (13sp Normal)
    bodySmall = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.0.sp,
    ),
    // iOS Button / Pill Label (15sp SemiBold)
    labelLarge = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
    ),
    // iOS Secondary Value Label (13sp Medium)
    labelMedium = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.0.sp,
    ),
    // iOS Caption / Tab label (11sp Medium)
    labelSmall = TextStyle(
        fontFamily = SfInspiredFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.1.sp,
    ),
)
