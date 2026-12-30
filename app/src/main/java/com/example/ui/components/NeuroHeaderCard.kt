package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.OutputStatus
import com.example.audio.SessionAttachmentState
import com.example.ui.theme.NeuroCyan
import com.example.ui.theme.NeuroDisplayFontFamily
import com.example.ui.theme.NeuroDivider
import com.example.ui.theme.NeuroHeaderBorder
import com.example.ui.theme.NeuroHeaderSurface
import com.example.ui.theme.NeuroMagenta
import com.example.ui.theme.NeuroMonoFontFamily
import com.example.ui.theme.NeuroTextPrimary
import com.example.ui.theme.NeuroTextSecondary

/**
 * NEUROBOOST brand header card featuring the animated neural brain logo,
 * title, tagline, divider, amplifier subtitle, and honest DSP engine state badge.
 */
@Composable
fun NeuroHeaderCard(
    outputStatus: OutputStatus,
    sessionState: SessionAttachmentState,
    energyLevel: Float,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    val stateLabel = when {
        sessionState == SessionAttachmentState.ATTACHED -> stringResource(R.string.amp_state_attached)
        outputStatus == OutputStatus.MUTED -> stringResource(R.string.amp_state_muted)
        else -> stringResource(R.string.amp_state_ready)
    }
    val stateColor = when {
        outputStatus == OutputStatus.MUTED -> NeuroTextSecondary
        else -> NeuroCyan
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NeuroHeaderSurface.copy(alpha = 0.96f),
                        NeuroHeaderSurface.copy(alpha = 0.88f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        NeuroHeaderBorder.copy(alpha = 0.95f),
                        NeuroCyan.copy(alpha = 0.25f),
                        NeuroMagenta.copy(alpha = 0.18f),
                    ),
                ),
                shape = shape,
            )
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NeuroBrainLogo(
                contentDescription = stringResource(R.string.logo_cd),
                size = 56.dp,
                energyLevel = energyLevel,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.brand_title),
                    fontFamily = NeuroDisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    letterSpacing = 2.0.sp,
                    color = NeuroTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.brand_tagline),
                    fontFamily = NeuroMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp,
                    color = NeuroCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(thickness = 1.dp, color = NeuroDivider)
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.brand_subtitle),
                style = MaterialTheme.typography.labelMedium,
                color = NeuroTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stateLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = stateColor,
                ),
                maxLines = 1,
            )
        }
    }
}
