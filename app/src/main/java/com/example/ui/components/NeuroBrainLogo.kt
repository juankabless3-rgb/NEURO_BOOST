package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NeuroCyan
import com.example.ui.theme.NeuroElectricBlue
import com.example.ui.theme.NeuroHeaderBorder
import com.example.ui.theme.NeuroMagenta
import com.example.ui.theme.NeuroViolet
import com.example.ui.theme.NeuroVoidBg
import kotlin.math.PI
import kotlin.math.sin

/**
 * Dual-hemisphere neon circuit brain logo matching the NEUROBOOST identity.
 * Left hemisphere glows electric cyan; right hemisphere glows neon magenta.
 * Subtle animated synaptic impulses pulse continuously along the neural pathways.
 */
@Composable
fun NeuroBrainLogo(
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    energyLevel: Float = 0.25f,
) {
    val transition = rememberInfiniteTransition(label = "brain_neural_pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "synapse_phase",
    )

    val glowBreath by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_breath",
    )

    val safeEnergy = energyLevel.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF091124), NeuroVoidBg, Color(0xFF120B24)),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        NeuroCyan.copy(alpha = 0.42f),
                        NeuroHeaderBorder.copy(alpha = 0.6f),
                        NeuroMagenta.copy(alpha = 0.42f),
                    ),
                ),
                shape = shape,
            )
            .padding(8.dp)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.5f
            val baseStroke = (w * 0.055f).coerceAtLeast(1.8f)

            // Subtle dual ambient glows behind each hemisphere
            val glowRadius = w * 0.42f
            val glowAlpha = (0.18f + 0.16f * safeEnergy) * glowBreath
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeuroCyan.copy(alpha = glowAlpha), Color.Transparent),
                    center = Offset(w * 0.30f, h * 0.50f),
                    radius = glowRadius,
                ),
                center = Offset(w * 0.30f, h * 0.50f),
                radius = glowRadius,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeuroMagenta.copy(alpha = glowAlpha), Color.Transparent),
                    center = Offset(w * 0.70f, h * 0.50f),
                    radius = glowRadius,
                ),
                center = Offset(w * 0.70f, h * 0.50f),
                radius = glowRadius,
            )

            // Draw left hemisphere (cyan) and right hemisphere (magenta)
            drawHemisphere(
                isLeft = true,
                w = w,
                h = h,
                strokeWidth = baseStroke,
                primaryColor = NeuroCyan,
                secondaryColor = NeuroElectricBlue,
                pulsePhase = phase,
                energy = safeEnergy,
            )
            drawHemisphere(
                isLeft = false,
                w = w,
                h = h,
                strokeWidth = baseStroke,
                primaryColor = NeuroMagenta,
                secondaryColor = NeuroViolet,
                pulsePhase = (phase + 0.5f) % 1f,
                energy = safeEnergy,
            )

            // Crisp neural spine divider
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        NeuroCyan.copy(alpha = 0.85f),
                        NeuroMagenta.copy(alpha = 0.85f),
                        Color.Transparent,
                    ),
                ),
                start = Offset(cx, h * 0.12f),
                end = Offset(cx, h * 0.88f),
                strokeWidth = (baseStroke * 0.65f).coerceAtLeast(1.2f),
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawHemisphere(
    isLeft: Boolean,
    w: Float,
    h: Float,
    strokeWidth: Float,
    primaryColor: Color,
    secondaryColor: Color,
    pulsePhase: Float,
    energy: Float,
) {
    val dir = if (isLeft) -1f else 1f
    val cx = w * 0.5f
    fun px(fracFromCenter: Float) = cx + dir * (fracFromCenter * w)
    fun py(fracY: Float) = fracY * h

    // Outer scalloped cortical outline
    val outline = Path().apply {
        moveTo(px(0.05f), py(0.16f))
        cubicTo(px(0.20f), py(0.06f), px(0.32f), py(0.14f), px(0.31f), py(0.25f))
        cubicTo(px(0.42f), py(0.27f), px(0.44f), py(0.40f), px(0.38f), py(0.48f))
        cubicTo(px(0.46f), py(0.55f), px(0.44f), py(0.71f), px(0.33f), py(0.74f))
        cubicTo(px(0.31f), py(0.86f), px(0.16f), py(0.92f), px(0.05f), py(0.83f))
        close()
    }

    val strokeStyle = Stroke(
        width = strokeWidth,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )

    // Soft outer halo stroke
    drawPath(
        path = outline,
        color = primaryColor.copy(alpha = 0.25f + 0.20f * energy),
        style = Stroke(width = strokeWidth * 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    // Primary neon outline
    drawPath(
        path = outline,
        brush = Brush.verticalGradient(colors = listOf(primaryColor, secondaryColor)),
        style = strokeStyle,
    )

    // Internal neural circuit traces
    val trace1 = Path().apply {
        moveTo(px(0.05f), py(0.34f))
        lineTo(px(0.18f), py(0.34f))
        lineTo(px(0.24f), py(0.27f))
    }
    val trace2 = Path().apply {
        moveTo(px(0.05f), py(0.52f))
        lineTo(px(0.23f), py(0.52f))
        lineTo(px(0.31f), py(0.45f))
    }
    val trace3 = Path().apply {
        moveTo(px(0.05f), py(0.68f))
        lineTo(px(0.17f), py(0.68f))
        lineTo(px(0.24f), py(0.75f))
    }

    val traceStroke = Stroke(width = strokeWidth * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(trace1, color = primaryColor.copy(alpha = 0.90f), style = traceStroke)
    drawPath(trace2, color = primaryColor.copy(alpha = 0.95f), style = traceStroke)
    drawPath(trace3, color = primaryColor.copy(alpha = 0.85f), style = traceStroke)

    // Synaptic terminal nodes with gentle sequential pulse
    val nodes = listOf(
        Offset(px(0.24f), py(0.27f)),
        Offset(px(0.31f), py(0.45f)),
        Offset(px(0.24f), py(0.75f)),
    )
    val baseNodeRadius = (w * 0.044f).coerceAtLeast(1.8f)

    nodes.forEachIndexed { index, node ->
        val wave = sin(((pulsePhase + index * 0.28f) * 2f * PI)).toFloat().coerceAtLeast(0f)
        val radius = baseNodeRadius * (0.90f + 0.35f * wave * (0.5f + 0.5f * energy))
        drawCircle(
            color = primaryColor.copy(alpha = 0.28f + 0.32f * wave),
            radius = radius * 1.9f,
            center = node,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.45f + 0.55f * wave),
            radius = radius * 0.75f,
            center = node,
        )
        drawCircle(
            color = primaryColor,
            radius = radius,
            center = node,
            style = Stroke(width = strokeWidth * 0.45f),
        )
    }
}
