package com.sirezhakrutoi.fyp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val FypDarkScheme = darkColorScheme(
    primary = FypColors.Parchment,
    onPrimary = FypColors.ParchmentInk,
    secondary = FypColors.Gold,
    onSecondary = FypColors.ParchmentInk,
    tertiary = FypColors.ElHydro,
    background = FypColors.Canvas,
    onBackground = FypColors.TextPrimary,
    surface = FypColors.Surface,
    onSurface = FypColors.TextPrimary,
    surfaceVariant = FypColors.SurfaceRaised,
    onSurfaceVariant = FypColors.TextSecondary,
    outline = FypColors.BorderFrame,
    outlineVariant = FypColors.BorderSubtle,
    error = FypColors.SemDanger,
    onError = FypColors.Canvas,
)

// Clean sans-serif hierarchy, weights 400 / 500 / 600 only (no font salad, no tracked ALL CAPS)
val FypTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = FypColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = FypColors.TextPrimary,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        color = FypColors.TextPrimary,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = FypColors.TextPrimary,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = FypColors.TextPrimary,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = FypColors.TextSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        color = FypColors.TextPrimary,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = FypColors.TextSecondary,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = FypColors.TextMuted,
    ),
)

/** Helper ensuring tabular-nums (tnum) on every number, counter, pity, resin, or stat. */
fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
fun FypTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FypDarkScheme,
        typography = FypTypography,
        content = content,
    )
}
