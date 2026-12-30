package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NeuroDarkColorScheme = darkColorScheme(
    primary = NeuroCyan,
    onPrimary = NeuroVoidBg,
    primaryContainer = NeuroVolumeIconBg,
    onPrimaryContainer = NeuroCyanSoft,
    secondary = NeuroMagenta,
    onSecondary = NeuroVoidBg,
    secondaryContainer = NeuroBoostIconBg,
    onSecondaryContainer = NeuroHotPink,
    tertiary = NeuroViolet,
    onTertiary = NeuroTextPrimary,
    background = NeuroVoidBg,
    onBackground = NeuroTextPrimary,
    surface = NeuroDeepNavy,
    onSurface = NeuroTextPrimary,
    surfaceVariant = NeuroHeaderSurface,
    onSurfaceVariant = NeuroTextSecondary,
    outline = NeuroHeaderBorder,
    outlineVariant = NeuroDivider,
    error = NeuroHotPink,
    onError = NeuroTextPrimary,
)

private val NeuroShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Intentionally locked to the NEUROBOOST electric dark visual identity
 * without dynamic wallpaper color overrides so brand neon hues stay exact.
 */
@Composable
fun NeuroBoostTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = NeuroDarkColorScheme,
        typography = NeuroTypography,
        shapes = NeuroShapes,
        content = content,
    )
}
