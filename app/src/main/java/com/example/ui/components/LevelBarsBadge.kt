package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * Deterministic 4-bar level indicator badge reflecting the actual configured parameter value.
 * Never displays fake/random audio spectrum animations.
 */
@Composable
fun LevelBarsBadge(
    levelFraction: Float,
    barHeights: List<Dp>,
    backgroundColor: Color,
    borderColor: Color,
    activeBrush: Brush,
    inactiveColor: Color,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val safeFraction = levelFraction.coerceIn(0f, 1f)
    val litCount = if (safeFraction <= 0.01f) {
        0
    } else {
        ceil(safeFraction * barHeights.size).toInt().coerceIn(1, barHeights.size)
    }
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(width = 1.dp, color = borderColor.copy(alpha = 0.72f), shape = shape)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.5.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            barHeights.forEachIndexed { index, barHeight ->
                val isLit = index < litCount
                val barModifier = Modifier
                    .width(4.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(2.dp))
                if (isLit) {
                    Box(modifier = barModifier.background(brush = activeBrush))
                } else {
                    Box(modifier = barModifier.background(color = inactiveColor))
                }
            }
        }
    }
}
