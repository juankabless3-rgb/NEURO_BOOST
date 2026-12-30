package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.LimiterStatus
import com.example.audio.OutputStatus
import com.example.ui.theme.NeuroAmberWarn
import com.example.ui.theme.NeuroCyan
import com.example.ui.theme.NeuroHotPink
import com.example.ui.theme.NeuroStatusBorderCyan
import com.example.ui.theme.NeuroStatusBorderNeutral
import com.example.ui.theme.NeuroStatusSurface
import com.example.ui.theme.NeuroTextPrimary
import com.example.ui.theme.NeuroTextSecondary

/**
 * Dual side-by-side status indicator cards (STATUS & DISTORTION) matching NEUROBOOST layout.
 * Tapping either card opens the honest DSP Engine Diagnostics dialog.
 */
@Composable
fun StatusIndicatorsRow(
    outputStatus: OutputStatus,
    limiterStatus: LimiterStatus,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusText = when (outputStatus) {
        OutputStatus.ACTIVE -> stringResource(R.string.status_active)
        OutputStatus.READY -> stringResource(R.string.status_ready)
        OutputStatus.MUTED -> stringResource(R.string.status_muted)
    }
    val statusColor = when (outputStatus) {
        OutputStatus.ACTIVE, OutputStatus.READY -> NeuroCyan
        OutputStatus.MUTED -> NeuroTextSecondary
    }

    val distortionText = when (limiterStatus) {
        LimiterStatus.PROTECTED -> stringResource(R.string.distortion_protected)
        LimiterStatus.LIMITING -> stringResource(R.string.distortion_limiting)
        LimiterStatus.BYPASSED -> stringResource(R.string.distortion_bypassed)
    }
    val distortionIconColor = when (limiterStatus) {
        LimiterStatus.PROTECTED -> NeuroCyan
        LimiterStatus.LIMITING -> NeuroHotPink
        LimiterStatus.BYPASSED -> NeuroAmberWarn
    }
    val distortionValueColor = when (limiterStatus) {
        LimiterStatus.PROTECTED -> NeuroTextPrimary
        LimiterStatus.LIMITING -> NeuroHotPink
        LimiterStatus.BYPASSED -> NeuroAmberWarn
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusIndicatorCard(
            label = stringResource(R.string.status_label),
            value = statusText,
            valueColor = statusColor,
            borderColor = if (outputStatus != OutputStatus.MUTED) NeuroStatusBorderCyan else NeuroStatusBorderNeutral,
            contentDescription = stringResource(R.string.status_card_cd),
            testTag = "status_indicator_card",
            onClick = onOpenDiagnostics,
            leadingIndicator = {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                }
            },
            modifier = Modifier.weight(1f),
        )

        StatusIndicatorCard(
            label = stringResource(R.string.distortion_label),
            value = distortionText,
            valueColor = distortionValueColor,
            borderColor = when (limiterStatus) {
                LimiterStatus.LIMITING -> NeuroHotPink.copy(alpha = 0.55f)
                LimiterStatus.BYPASSED -> NeuroAmberWarn.copy(alpha = 0.55f)
                LimiterStatus.PROTECTED -> NeuroStatusBorderNeutral
            },
            contentDescription = stringResource(R.string.distortion_card_cd),
            testTag = "distortion_indicator_card",
            onClick = onOpenDiagnostics,
            leadingIndicator = {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = distortionIconColor,
                    modifier = Modifier.size(13.dp),
                )
            },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun StatusIndicatorCard(
    label: String,
    value: String,
    valueColor: Color,
    borderColor: Color,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    leadingIndicator: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(NeuroStatusSurface.copy(alpha = 0.94f))
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag)
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
            },
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            leadingIndicator()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = NeuroTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
