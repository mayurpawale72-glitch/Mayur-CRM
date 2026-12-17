package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BizGrowDarkColorScheme = darkColorScheme(
    primary = BrandBlueBright,
    onPrimary = Color.White,
    primaryContainer = BrandBlueDeepContainer,
    onPrimaryContainer = BrandBlueSoft,
    secondary = BrandCyanAccent,
    onSecondary = Color.White,
    secondaryContainer = BrandNavyElevated,
    onSecondaryContainer = BrandCyanSoft,
    tertiary = BrandEmerald,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = BrandEmeraldSoft,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1B2E4E),
    error = BrandRose,
    onError = Color.White,
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = BrandRoseSoft
)

private val BizGrowLightColorScheme = lightColorScheme(
    primary = BrandBluePrimary,
    onPrimary = Color.White,
    primaryContainer = BrandBlueSoft,
    onPrimaryContainer = BrandNavyDeep,
    secondary = BrandCyanAccent,
    onSecondary = Color.White,
    secondaryContainer = BrandCyanSoft,
    onSecondaryContainer = BrandNavyDeep,
    tertiary = BrandEmerald,
    onTertiary = Color.White,
    tertiaryContainer = BrandEmeraldSoft,
    onTertiaryContainer = Color(0xFF064E3B),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = BrandRose,
    onError = Color.White,
    errorContainer = BrandRoseSoft,
    onErrorContainer = Color(0xFF7F1D1D)
)

val BizGrowShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun BizGrowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isMarathi: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) BizGrowDarkColorScheme else BizGrowLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = bizGrowTypography(isMarathi),
        shapes = BizGrowShapes,
        content = content
    )
}
