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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.DspConfig
import com.example.ui.theme.NeuroBoostBadgeBg
import com.example.ui.theme.NeuroBoostBadgeBorder
import com.example.ui.theme.NeuroBoostBorder
import com.example.ui.theme.NeuroBoostIconBg
import com.example.ui.theme.NeuroBoostSegmentInactive
import com.example.ui.theme.NeuroBoostSurface
import com.example.ui.theme.NeuroBoostTrackInactive
import com.example.ui.theme.NeuroCyan
import com.example.ui.theme.NeuroHotPink
import com.example.ui.theme.NeuroMagenta
import com.example.ui.theme.NeuroTextMuted
import com.example.ui.theme.NeuroTextPrimary
import com.example.ui.theme.NeuroTextSecondary
import com.example.ui.theme.NeuroViolet
import kotlin.math.ceil

/**
 * BOOST Neural Overdrive control card (0–200%) with deterministic 10-segment pill meter
 * and electric violet-to-magenta gradient slider.
 */
@Composable
fun BoostControlCard(
    boostPercent: Int,
    onBoostChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeBoost = boostPercent.coerceIn(
        DspConfig.MIN_BOOST_PERCENT,
        DspConfig.MAX_BOOST_PERCENT,
    )
    val boostFraction = safeBoost / DspConfig.MAX_BOOST_PERCENT.toFloat()
    val cardShape = RoundedCornerShape(22.dp)
    val iconShape = RoundedCornerShape(14.dp)
    val badgeShape = RoundedCornerShape(50)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NeuroBoostSurface.copy(alpha = 0.96f),
                        Color(0xFF0E091B).copy(alpha = 0.94f),
                    ),
                ),
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        NeuroBoostBorder.copy(alpha = 0.95f),
                        NeuroMagenta.copy(alpha = 0.55f),
                        NeuroHotPink.copy(alpha = 0.42f),
                    ),
                ),
                shape = cardShape,
            )
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        // Header row: lightning badge, title/subtitle, 4-bar level indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(iconShape)
                    .background(NeuroBoostIconBg)
                    .border(
                        width = 1.dp,
                        color = NeuroViolet.copy(alpha = 0.65f),
                        shape = iconShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = stringResource(R.string.boost_icon_cd),
                    tint = NeuroCyan,
                    modifier = Modifier.size(26.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.boost_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = NeuroTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.boost_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeuroTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            LevelBarsBadge(
                levelFraction = boostFraction,
                barHeights = listOf(12.dp, 20.dp, 15.dp, 9.dp),
                backgroundColor = NeuroBoostBadgeBg,
                borderColor = NeuroBoostBorder,
                activeBrush = Brush.verticalGradient(colors = listOf(NeuroHotPink, NeuroViolet)),
                inactiveColor = NeuroBoostTrackInactive,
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
                text = stringResource(R.string.percent_format, safeBoost),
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
                    .background(NeuroBoostBadgeBg)
                    .border(width = 1.dp, color = NeuroBoostBadgeBorder.copy(alpha = 0.85f), shape = badgeShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.boost_range_badge),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = NeuroMagenta,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 10-segment deterministic pill meter bar (each segment represents 20% boost)
        BoostSegmentBar(boostFraction = boostFraction)

        Spacer(modifier = Modifier.height(6.dp))

        NeuroSlider(
            value = safeBoost,
            valueRange = DspConfig.MIN_BOOST_PERCENT..DspConfig.MAX_BOOST_PERCENT,
            onValueChange = onBoostChange,
            activeTrackColors = listOf(NeuroViolet, NeuroMagenta, NeuroHotPink),
            inactiveTrackColor = NeuroBoostTrackInactive,
            thumbGlowColor = NeuroHotPink,
            contentDescription = stringResource(R.string.boost_slider_cd),
            testTag = "boost_slider",
        )

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.boost_scale_min),
                style = MaterialTheme.typography.labelMedium,
                color = NeuroTextMuted,
            )
            Text(
                text = stringResource(R.string.boost_scale_mid),
                style = MaterialTheme.typography.labelMedium,
                color = NeuroTextMuted,
            )
            Text(
                text = stringResource(R.string.boost_scale_max),
                style = MaterialTheme.typography.labelMedium,
                color = NeuroTextMuted,
            )
        }
    }
}

@Composable
private fun BoostSegmentBar(
    boostFraction: Float,
    segmentCount: Int = 10,
) {
    val activeCount = if (boostFraction <= 0.005f) {
        0
    } else {
        ceil(boostFraction * segmentCount).toInt().coerceIn(1, segmentCount)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (i in 0 until segmentCount) {
            val isActive = i < activeCount
            val t = i.toFloat() / (segmentCount - 1).coerceAtLeast(1)
            val color = if (!isActive) {
                NeuroBoostSegmentInactive
            } else if (t < 0.5f) {
                lerp(NeuroViolet, NeuroMagenta, t * 2f)
            } else {
                lerp(NeuroMagenta, NeuroHotPink, (t - 0.5f) * 2f)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color),
            )
        }
    }
}
