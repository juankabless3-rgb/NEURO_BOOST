package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NeuroThumbWhite
import kotlin.math.roundToInt

/**
 * Reusable high-contrast neon gradient slider with glowing white circular thumb.
 * Enforces a 48.dp minimum interactive touch height and full TalkBack range semantics.
 */
@Composable
fun NeuroSlider(
    value: Int,
    valueRange: IntRange,
    onValueChange: (Int) -> Unit,
    activeTrackColors: List<Color>,
    inactiveTrackColor: Color,
    thumbGlowColor: Color,
    contentDescription: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val thumbRadiusPx = with(density) { 12.dp.toPx() }
    val trackHeightPx = with(density) { 10.dp.toPx() }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentValue by rememberUpdatedState(value)

    var sliderWidthPx by remember { mutableFloatStateOf(0f) }

    val minVal = valueRange.first
    val maxVal = valueRange.last.coerceAtLeast(minVal + 1)
    val span = (maxVal - minVal).toFloat()
    val fraction = ((value - minVal) / span).coerceIn(0f, 1f)

    fun pxToValue(x: Float): Int {
        val usableWidth = (sliderWidthPx - thumbRadiusPx * 2f).coerceAtLeast(1f)
        val rawFraction = ((x - thumbRadiusPx) / usableWidth).coerceIn(0f, 1f)
        return (minVal + rawFraction * span).roundToInt().coerceIn(minVal, maxVal)
    }

    fun emitValue(next: Int) {
        if (next != currentValue) {
            if (next == minVal || next == maxVal || next % 25 == 0) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            currentOnValueChange(next)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(testTag)
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                this.progressBarRangeInfo = ProgressBarRangeInfo(
                    current = value.toFloat(),
                    range = minVal.toFloat()..maxVal.toFloat(),
                    steps = maxVal - minVal,
                )
                setProgress { targetValue ->
                    val next = targetValue.roundToInt().coerceIn(minVal, maxVal)
                    currentOnValueChange(next)
                    true
                }
            }
            .onSizeChanged { sliderWidthPx = it.width.toFloat() }
            .pointerInput(minVal, maxVal, thumbRadiusPx) {
                detectTapGestures { offset ->
                    emitValue(pxToValue(offset.x))
                }
            }
            .pointerInput(minVal, maxVal, thumbRadiusPx) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        emitValue(pxToValue(offset.x))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        emitValue(pxToValue(change.position.x))
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            val centerY = size.height / 2f
            val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
            val usableWidth = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
            val thumbX = thumbRadiusPx + usableWidth * fraction

            // Inactive base track
            drawRoundRect(
                color = inactiveTrackColor,
                topLeft = Offset(0f, centerY - trackHeightPx / 2f),
                size = Size(size.width, trackHeightPx),
                cornerRadius = corner,
            )

            // Subtle outer glow along active segment
            val activeWidth = thumbX.coerceAtLeast(trackHeightPx)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = activeTrackColors.map { it.copy(alpha = 0.24f) },
                    startX = 0f,
                    endX = activeWidth,
                ),
                topLeft = Offset(0f, centerY - trackHeightPx * 0.9f),
                size = Size(activeWidth, trackHeightPx * 1.8f),
                cornerRadius = CornerRadius(trackHeightPx, trackHeightPx),
            )

            // Active neon gradient track
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = activeTrackColors,
                    startX = 0f,
                    endX = activeWidth,
                ),
                topLeft = Offset(0f, centerY - trackHeightPx / 2f),
                size = Size(activeWidth, trackHeightPx),
                cornerRadius = corner,
            )

            // Outer radial neon halo behind thumb
            val haloRadius = thumbRadiusPx * 1.95f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        thumbGlowColor.copy(alpha = 0.72f),
                        thumbGlowColor.copy(alpha = 0.20f),
                        Color.Transparent,
                    ),
                    center = Offset(thumbX, centerY),
                    radius = haloRadius,
                ),
                radius = haloRadius,
                center = Offset(thumbX, centerY),
            )

            // Crisp glowing border ring around white thumb
            drawCircle(
                color = thumbGlowColor.copy(alpha = 0.90f),
                radius = thumbRadiusPx + 2.dp.toPx(),
                center = Offset(thumbX, centerY),
            )

            // Pure white thumb core
            drawCircle(
                color = NeuroThumbWhite,
                radius = thumbRadiusPx,
                center = Offset(thumbX, centerY),
            )
        }
    }
}
