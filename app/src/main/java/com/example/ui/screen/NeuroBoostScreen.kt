package com.example.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.audio.DspConfig
import com.example.ui.components.BoostControlCard
import com.example.ui.components.DspStatusStrip
import com.example.ui.components.EngineDiagnosticsDialog
import com.example.ui.components.NeuroBackground
import com.example.ui.components.NeuroHeaderCard
import com.example.ui.components.StatusIndicatorsRow
import com.example.ui.components.VolumeControlCard
import com.example.ui.state.NeuroBoostUiState

/**
 * Main NEUROBOOST screen matching the dark electric identity with adaptive layouts
 * for compact phones (vertical stack) and expanded tablets/foldables (dual-card console).
 */
@Composable
fun NeuroBoostScreen(
    state: NeuroBoostUiState,
    onVolumeChange: (Int) -> Unit,
    onBoostChange: (Int) -> Unit,
    onLimiterToggle: (Boolean) -> Unit,
    onResetLimiterStats: () -> Unit,
    onResetBoost: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onDismissDiagnostics: () -> Unit,
    onStartObserving: () -> Unit,
    onStopObserving: () -> Unit,
    onRefreshAudioState: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> onStartObserving()
                Lifecycle.Event.ON_RESUME -> onRefreshAudioState()
                Lifecycle.Event.ON_STOP -> onStopObserving()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onStopObserving()
        }
    }

    val volumeFraction = state.volumePercent / DspConfig.MAX_VOLUME_PERCENT.toFloat()
    val boostFraction = state.boostPercent / DspConfig.MAX_BOOST_PERCENT.toFloat()
    val visualEnergy = (volumeFraction * 0.45f + boostFraction * 0.55f).coerceIn(0f, 1f)

    NeuroBackground(
        volumeFraction = volumeFraction,
        boostFraction = boostFraction,
        modifier = modifier,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter,
        ) {
            val isWideLayout = maxWidth >= 700.dp
            val scrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (isWideLayout) 960.dp else 540.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = if (isWideLayout) 28.dp else 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                NeuroHeaderCard(
                    outputStatus = state.outputStatus,
                    sessionState = state.sessionState,
                    energyLevel = visualEnergy,
                )

                StatusIndicatorsRow(
                    outputStatus = state.outputStatus,
                    limiterStatus = state.dspMetrics.limiterStatus,
                    onOpenDiagnostics = onOpenDiagnostics,
                )

                if (isWideLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        VolumeControlCard(
                            volumePercent = state.volumePercent,
                            onVolumeChange = onVolumeChange,
                            modifier = Modifier.weight(1f),
                        )
                        BoostControlCard(
                            boostPercent = state.boostPercent,
                            onBoostChange = onBoostChange,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    VolumeControlCard(
                        volumePercent = state.volumePercent,
                        onVolumeChange = onVolumeChange,
                    )
                    BoostControlCard(
                        boostPercent = state.boostPercent,
                        onBoostChange = onBoostChange,
                    )
                }

                DspStatusStrip(
                    boostPercent = state.boostPercent,
                    metrics = state.dspMetrics,
                    activeDevice = state.activeOutputDevice,
                    sessionState = state.sessionState,
                    onOpenDiagnostics = onOpenDiagnostics,
                )
            }
        }
    }

    if (state.showDiagnostics) {
        EngineDiagnosticsDialog(
            boostPercent = state.boostPercent,
            hardwareVolume = state.hardwareVolume,
            metrics = state.dspMetrics,
            limiterEnabled = state.limiterEnabled,
            limiterStats = state.limiterStats,
            outputDevices = state.outputDevices,
            capabilities = state.routeCapabilities,
            sessionState = state.sessionState,
            attachedSessionId = state.attachedSessionId,
            onToggleLimiter = onLimiterToggle,
            onResetLimiterStats = onResetLimiterStats,
            onResetBoost = onResetBoost,
            onDismiss = onDismissDiagnostics,
        )
    }
}
