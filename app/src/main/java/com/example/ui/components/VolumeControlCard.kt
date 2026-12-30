package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.DspConfig
import com.example.ui.theme.NeuroCyan
import com.example.ui.theme.NeuroCyanSoft
import com.example.ui.theme.NeuroElectricBlue
import com.example.ui.theme.NeuroTextMuted
import com.example.ui.theme.NeuroTextPrimary
import com.example.ui.theme.NeuroTextSecondary
import com.example.ui.theme.NeuroVolumeBadgeBg
import com.example.ui.theme.NeuroVolumeBadgeBorder
import com.example.ui.theme.NeuroVolumeBorder
import com.example.ui.theme.NeuroVolumeIconBg
import com.example.ui.theme.NeuroVolumeSurface
import com.example.ui.theme.NeuroVolumeTrackInactive

/**
 * VOLUME Master Output control card (0–100%) synced with device STREAM_MUSIC.
 */
@Composable
fun VolumeControlCard(
    volumePercent: Int,
    onVolumeChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeVolume = volumePercent.coerceIn(
        DspConfig.MIN_VOLUME_PERCENT,
        DspConfig.MAX_VOLUME_PERCENT,
    )
    val volumeFraction = safeVolume / 100f
    val cardShape = RoundedCornerShape(22.dp)
    val iconShape = RoundedCornerShape(14.dp)
    val badgeShape = RoundedCornerShape(50)

    val speakerIcon = when {
        safeVolume == 0 -> Icons.AutoMirrored.Rounded.VolumeOff
        safeVolume < 30 -> Icons.AutoMirrored.Rounded.VolumeMute
        safeVolume < 65 -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NeuroVolumeSurface.copy(alpha = 0.96f),
                        Color(0xFF081024).copy(alpha = 0.94f),
                    ),
                ),
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        NeuroVolumeBorder.copy(alpha = 0.95f),
                        NeuroCyan.copy(alpha = 0.45f),
                        NeuroVolumeBorder.copy(alpha = 0.85f),
                    ),
                ),
                shape = cardShape,
            )
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        // Header row: icon badge, title/subtitle, 4-bar level badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(iconShape)
                    .background(NeuroVolumeIconBg)
                    .border(
                        width = 1.dp,
                        color = NeuroVolumeBorder.copy(alpha = 0.85f),
                        shape = iconShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = speakerIcon,
                    contentDescription = stringResource(R.string.volume_icon_cd),
                    tint = NeuroCyan,
                    modifier = Modifier.size(24.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.volume_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = NeuroTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.volume_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeuroTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            LevelBarsBadge(
                levelFraction = volumeFraction,
                barHeights = listOf(7.dp, 11.dp, 15.dp, 19.dp),
                backgroundColor = NeuroVolumeBadgeBg,
                borderColor = NeuroVolumeBorder,
                activeBrush = Brush.verticalGradient(colors = listOf(NeuroCyanSoft, NeuroElectricBlue)),
                inactiveColor = NeuroVolumeTrackInactive,
                contentDescription = stringResource(R.string.level_indicator_cd),
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Value + range badge row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.percent_format, safeVolume),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = NeuroTextPrimary,
                maxLines = 1,
            )

            Box(
                modifier = Modifier
                    .clip(badgeShape)
                    .background(NeuroVolumeBadgeBg)
                    .border(width = 1.dp, color = NeuroVolumeBadgeBorder.copy(alpha = 0.78f), shape = badgeShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.volume_range_badge),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = NeuroCyan,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        NeuroSlider(
            value = safeVolume,
            valueRange = DspConfig.MIN_VOLUME_PERCENT..DspConfig.MAX_VOLUME_PERCENT,
            onValueChange = onVolumeChange,
            activeTrackColors = listOf(NeuroElectricBlue, NeuroCyan, NeuroCyanSoft),
            inactiveTrackColor = NeuroVolumeTrackInactive,
            thumbGlowColor = NeuroCyan,
            contentDescription = stringResource(R.string.volume_slider_cd),
            testTag = "volume_slider",
        )

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.volume_scale_min),
                style = MaterialTheme.typography.labelMedium,
                color = NeuroTextMuted,
            )
            Text(
                text = stringResource(R.string.volume_scale_mid),
                style = MaterialTheme.typography.labelMedium,
                color = NeuroTextMuted,
            )
            Text(
                text = stringResource(R.string.volume_scale_max),
                style = MaterialTheme.typography.labelMedium,
                color = NeuroTextMuted,
            )
        }
    }
}
