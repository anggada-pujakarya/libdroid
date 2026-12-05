package com.anggada.libdroid.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Official Android brand palette used across LibDroid. */
object LibDroidColors {
    /** Primary app background — Android Dark Blue / Navy. */
    val Navy = Color(0xFF073042)
    /** Cards, topic surfaces and sections — Android Green. */
    val Green = Color(0xFF3DDC84)
    /** Secondary text / metadata on green cards. */
    val SlateNavy = Color(0xFF0D4A66)
    val White = Color(0xFFFFFFFF)
    /** Tonal accents: chips, active pills, dividers. */
    val LightBlue = Color(0xFFD7EFFE)
    val Chartreuse = Color(0xFFEFF7CF)
    val DarkSurface = Color(0xFF0B3F56)
}

private val LibDroidColorScheme = darkColorScheme(
    primary = LibDroidColors.Green,
    onPrimary = LibDroidColors.Navy,
    primaryContainer = LibDroidColors.Green,
    onPrimaryContainer = LibDroidColors.Navy,
    secondary = LibDroidColors.LightBlue,
    onSecondary = LibDroidColors.Navy,
    secondaryContainer = LibDroidColors.DarkSurface,
    onSecondaryContainer = LibDroidColors.White,
    tertiary = LibDroidColors.Chartreuse,
    onTertiary = LibDroidColors.Navy,
    background = LibDroidColors.Navy,
    onBackground = LibDroidColors.White,
    surface = LibDroidColors.Navy,
    onSurface = LibDroidColors.White,
    surfaceVariant = LibDroidColors.DarkSurface,
    onSurfaceVariant = LibDroidColors.LightBlue,
    outline = LibDroidColors.SlateNavy,
)

private val BaseTypography = Typography()

/** Roboto (system sans-serif) on the Material 3 scale, slightly bolder headings. */
private val LibDroidTypography = Typography(
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = FontFamily.SansSerif, lineHeight = 26.sp),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = FontFamily.SansSerif, lineHeight = 22.sp),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = FontFamily.SansSerif),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium),
)

private val LibDroidShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LibDroidTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LibDroidColorScheme,
        typography = LibDroidTypography,
        shapes = LibDroidShapes,
        content = content,
    )
}
