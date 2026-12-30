package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.NeuroCyan
import com.example.ui.theme.NeuroDeepNavy
import com.example.ui.theme.NeuroElectricBlue
import com.example.ui.theme.NeuroMagenta
import com.example.ui.theme.NeuroViolet
import com.example.ui.theme.NeuroVoidBg

/**
 * Full-bleed dark obsidian backdrop with subtle ambient cyan and magenta neural glow pools.
 * Animation is purely decorative brand atmosphere (never simulates audio waveform meters).
 */
@Composable
fun NeuroBackground(
    volumeFraction: Float,
    boostFraction: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "neuro_ambient_glow")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ambient_pulse",
    )

    val safeVolume = volumeFraction.coerceIn(0f, 1f)
    val safeBoost = boostFraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(NeuroVoidBg, NeuroDeepNavy, NeuroVoidBg),
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val cyanAlpha = (0.10f + 0.08f * safeVolume + 0.04f * pulse).coerceIn(0.05f, 0.28f)
            val blueAlpha = (0.08f + 0.08f * safeVolume).coerceIn(0.04f, 0.22f)
            val magentaAlpha = (0.08f + 0.14f * safeBoost + 0.04f * (1f - pulse)).coerceIn(0.05f, 0.30f)
            val violetAlpha = (0.06f + 0.10f * safeBoost).coerceIn(0.04f, 0.22f)

            // Top-right neural cyan halo behind header
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeuroCyan.copy(alpha = cyanAlpha), Color.Transparent),
                    center = Offset(w * 0.56f, h * 0.14f),
                    radius = w * 0.72f,
                ),
                center = Offset(w * 0.56f, h * 0.14f),
                radius = w * 0.72f,
            )

            // Mid-screen electric blue halo behind Volume card
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeuroElectricBlue.copy(alpha = blueAlpha), Color.Transparent),
                    center = Offset(w * 0.36f, h * 0.44f),
                    radius = w * 0.78f,
                ),
                center = Offset(w * 0.36f, h * 0.44f),
                radius = w * 0.78f,
            )

            // Lower magenta halo behind Boost card
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeuroMagenta.copy(alpha = magentaAlpha), Color.Transparent),
                    center = Offset(w * 0.52f, h * 0.75f),
                    radius = w * 0.80f,
                ),
                center = Offset(w * 0.52f, h * 0.75f),
                radius = w * 0.80f,
            )

            // Subtle lower-left violet bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeuroViolet.copy(alpha = violetAlpha), Color.Transparent),
                    center = Offset(w * 0.18f, h * 0.86f),
                    radius = w * 0.62f,
                ),
                center = Offset(w * 0.18f, h * 0.86f),
                radius = w * 0.62f,
            )
        }
        content()
    }
}
