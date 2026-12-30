package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SettingsInputHdmi
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioOutputDevice
import com.example.audio.AudioOutputDeviceType
import com.example.audio.AudioRouteCapabilityReport
import com.example.audio.DspMetrics
import com.example.audio.HardwareVolumeState
import com.example.audio.LimiterStats
import com.example.audio.SessionAttachmentState
import com.example.ui.theme.NeuroAmberWarn
import com.example.ui.theme.NeuroBoostBorder
import com.example.ui.theme.NeuroCyan
import com.example.ui.theme.NeuroDialogSurface
import com.example.ui.theme.NeuroDivider
import com.example.ui.theme.NeuroDspStripBorder
import com.example.ui.theme.NeuroDspStripSurface
import com.example.ui.theme.NeuroMagenta
import com.example.ui.theme.NeuroTextMuted
import com.example.ui.theme.NeuroTextPrimary
import com.example.ui.theme.NeuroTextSecondary
import com.example.ui.theme.NeuroVoidBg
import java.util.Locale

/**
 * Compact, honest DSP engine & active output route telemetry strip.
 * Shows real deterministic gain law (100% = 1.0x unity, 200% = 2.0x), ceiling, and output device.
 */
@Composable
fun DspStatusStrip(
    boostPercent: Int,
    metrics: DspMetrics,
    activeDevice: AudioOutputDevice?,
    sessionState: SessionAttachmentState,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val gainText = formatGainSummary(boostPercent, metrics)
    val ceilingText = String.format(Locale.US, "%.1f dBFS", metrics.ceilingDbfs)
    val outputText = deviceTypeLabel(activeDevice?.type)
    val outputIcon = deviceTypeIcon(activeDevice?.type)

    val noteText = if (sessionState == SessionAttachmentState.ATTACHED) {
        stringResource(R.string.dsp_honest_note_attached)
    } else {
        stringResource(R.string.dsp_honest_note)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NeuroDspStripSurface.copy(alpha = 0.88f))
            .border(width = 1.dp, color = NeuroDspStripBorder, shape = shape)
            .clickable(role = Role.Button, onClick = onOpenDiagnostics)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("dsp_status_strip")
            .semantics(mergeDescendants = true) {
                contentDescription = noteText
            },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = NeuroCyan,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.dsp_panel_title),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = NeuroTextSecondary,
                )
            }
            Icon(
                imageVector = outputIcon,
                contentDescription = outputText,
                tint = NeuroCyan,
                modifier = Modifier.size(16.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DspMetricColumn(
                label = stringResource(R.string.dsp_gain_label),
                value = gainText,
                valueColor = when {
                    boostPercent > 100 -> NeuroMagenta
                    boostPercent == 0 -> NeuroTextMuted
                    else -> NeuroTextPrimary
                },
                modifier = Modifier.weight(1.35f),
            )
            DspMetricColumn(
                label = stringResource(R.string.dsp_ceiling_label),
                value = ceilingText,
                valueColor = NeuroCyan,
                modifier = Modifier.weight(0.95f),
            )
            DspMetricColumn(
                label = stringResource(R.string.dsp_output_label),
                value = outputText,
                valueColor = NeuroTextPrimary,
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = noteText,
            style = MaterialTheme.typography.bodySmall,
            color = NeuroTextMuted,
        )
    }
}

@Composable
private fun DspMetricColumn(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = NeuroTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Diagnostics dialog surfacing real state of AudioManager, AudioDeviceMonitor,
 * AudioRouteCapabilityDetector, NeuroBoostDspEngine, and ClippingProtector.
 */
@Composable
fun EngineDiagnosticsDialog(
    boostPercent: Int,
    hardwareVolume: HardwareVolumeState,
    metrics: DspMetrics,
    limiterEnabled: Boolean,
    limiterStats: LimiterStats,
    outputDevices: List<AudioOutputDevice>,
    capabilities: AudioRouteCapabilityReport,
    sessionState: SessionAttachmentState,
    attachedSessionId: Int?,
    onToggleLimiter: (Boolean) -> Unit,
    onResetLimiterStats: () -> Unit,
    onResetBoost: () -> Unit,
    onDismiss: () -> Unit,
) {
    val gainSummary = formatGainSummary(boostPercent, metrics)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeuroDialogSurface,
        titleContentColor = NeuroTextPrimary,
        textContentColor = NeuroTextSecondary,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.border(
            width = 1.dp,
            color = NeuroBoostBorder.copy(alpha = 0.7f),
            shape = RoundedCornerShape(22.dp),
        ),
        title = {
            Text(
                text = stringResource(R.string.diagnostics_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = NeuroTextPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                DiagnosticRow(
                    title = stringResource(R.string.diagnostics_volume_row),
                    detail = stringResource(
                        R.string.diagnostics_volume_detail,
                        hardwareVolume.currentStep,
                        hardwareVolume.maxSteps,
                    ),
                )
                HorizontalDivider(color = NeuroDivider)

                DiagnosticRow(
                    title = stringResource(R.string.diagnostics_boost_row),
                    detail = stringResource(
                        R.string.diagnostics_boost_detail,
                        boostPercent,
                        metrics.boostGainLinear,
                        gainSummary,
                    ),
                )
                HorizontalDivider(color = NeuroDivider)

                DiagnosticRow(
                    title = stringResource(R.string.diagnostics_limiter_row),
                    detail = stringResource(
                        R.string.diagnostics_limiter_detail,
                        metrics.ceilingDbfs,
                        limiterStats.totalClippedSamplesPrevented,
                        limiterStats.totalSaturationEvents,
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.diagnostics_limiter_toggle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeuroTextPrimary,
                    )
                    Switch(
                        checked = limiterEnabled,
                        onCheckedChange = onToggleLimiter,
                        modifier = Modifier.testTag("limiter_protection_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = NeuroVoidBg,
                            checkedTrackColor = NeuroCyan,
                            uncheckedThumbColor = NeuroTextSecondary,
                            uncheckedTrackColor = NeuroDivider,
                        ),
                    )
                }
                if (limiterStats.totalProcessedFrames > 0L) {
                    TextButton(
                        onClick = onResetLimiterStats,
                        modifier = Modifier.testTag("reset_limiter_stats_button"),
                        colors = ButtonDefaults.textButtonColors(contentColor = NeuroTextSecondary),
                    ) {
                        Text(stringResource(R.string.diagnostics_reset_stats))
                    }
                }
                HorizontalDivider(color = NeuroDivider)

                // Output Devices (Phase 8)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.diagnostics_devices_row),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = NeuroTextPrimary,
                    )
                    if (outputDevices.isEmpty()) {
                        Text(
                            text = stringResource(R.string.diagnostics_devices_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = NeuroTextMuted,
                        )
                    } else {
                        outputDevices.forEach { device ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = deviceTypeIcon(device.type),
                                        contentDescription = null,
                                        tint = if (device.isActive) NeuroCyan else NeuroTextMuted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = device.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (device.isActive) NeuroTextPrimary else NeuroTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (device.isActive) {
                                    Text(
                                        text = stringResource(R.string.diagnostics_device_active_tag),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = NeuroCyan,
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = NeuroDivider)

                // Honest Android Audio Route Capabilities
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.diagnostics_caps_row),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = NeuroTextPrimary,
                    )
                    CapabilityLine(
                        label = stringResource(R.string.diagnostics_cap_stream_music),
                        available = capabilities.streamMusicVolumeAvailable,
                    )
                    CapabilityLine(
                        label = stringResource(R.string.diagnostics_cap_loudness),
                        available = capabilities.loudnessEnhancerAvailable,
                    )
                    CapabilityLine(
                        label = stringResource(R.string.diagnostics_cap_dynamics),
                        available = capabilities.dynamicsProcessingAvailable,
                    )
                    Text(
                        text = "${stringResource(R.string.diagnostics_cap_capture)}: " + if (capabilities.playbackCaptureApiAvailable) {
                            stringResource(R.string.diagnostics_cap_consent)
                        } else {
                            stringResource(R.string.diagnostics_cap_unavailable)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = NeuroAmberWarn,
                    )
                    Text(
                        text = stringResource(R.string.diagnostics_cap_global),
                        style = MaterialTheme.typography.bodySmall,
                        color = NeuroTextMuted,
                    )
                }
                HorizontalDivider(color = NeuroDivider)

                val sessionDetail = when (sessionState) {
                    SessionAttachmentState.UNBOUND -> stringResource(R.string.diagnostics_session_unbound)
                    SessionAttachmentState.ATTACHED -> stringResource(
                        R.string.diagnostics_session_attached,
                        attachedSessionId ?: 0,
                    )
                    SessionAttachmentState.UNAVAILABLE -> stringResource(R.string.diagnostics_session_unavailable)
                }
                DiagnosticRow(
                    title = stringResource(R.string.diagnostics_session_row),
                    detail = sessionDetail,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onResetBoost,
                modifier = Modifier.testTag("reset_boost_button"),
                colors = ButtonDefaults.textButtonColors(contentColor = NeuroMagenta),
            ) {
                Text(stringResource(R.string.diagnostics_reset_boost))
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_diagnostics_button"),
                colors = ButtonDefaults.textButtonColors(contentColor = NeuroCyan),
            ) {
                Text(stringResource(R.string.diagnostics_close))
            }
        },
    )
}

@Composable
private fun CapabilityLine(
    label: String,
    available: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = NeuroTextSecondary,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = if (available) {
                stringResource(R.string.diagnostics_cap_supported)
            } else {
                stringResource(R.string.diagnostics_cap_unavailable)
            },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (available) NeuroCyan else NeuroTextMuted,
        )
    }
}

@Composable
private fun DiagnosticRow(
    title: String,
    detail: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = NeuroTextPrimary,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = NeuroTextSecondary,
        )
    }
}

@Composable
private fun formatGainSummary(boostPercent: Int, metrics: DspMetrics): String = when {
    boostPercent <= 0 -> stringResource(R.string.dsp_gain_muted)
    boostPercent == 100 -> stringResource(R.string.dsp_gain_unity)
    else -> stringResource(R.string.dsp_gain_format, metrics.boostGainLinear, metrics.boostGainDb)
}

@Composable
private fun deviceTypeLabel(type: AudioOutputDeviceType?): String = when (type) {
    AudioOutputDeviceType.SPEAKER -> stringResource(R.string.device_speaker)
    AudioOutputDeviceType.HEADPHONES -> stringResource(R.string.device_headphones)
    AudioOutputDeviceType.BLUETOOTH -> stringResource(R.string.device_bluetooth)
    AudioOutputDeviceType.EXTERNAL -> stringResource(R.string.device_external)
    null -> stringResource(R.string.device_unknown)
}

private fun deviceTypeIcon(type: AudioOutputDeviceType?): ImageVector = when (type) {
    AudioOutputDeviceType.BLUETOOTH -> Icons.Rounded.BluetoothAudio
    AudioOutputDeviceType.HEADPHONES -> Icons.Rounded.Headphones
    AudioOutputDeviceType.EXTERNAL -> Icons.Rounded.SettingsInputHdmi
    AudioOutputDeviceType.SPEAKER, null -> Icons.Rounded.Speaker
}
