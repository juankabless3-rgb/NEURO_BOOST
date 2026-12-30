package com.example.ui.state

import com.example.audio.AudioOutputDevice
import com.example.audio.AudioRouteCapabilityReport
import com.example.audio.DspConfig
import com.example.audio.DspMetrics
import com.example.audio.HardwareVolumeState
import com.example.audio.LimiterStats
import com.example.audio.LimiterStatus
import com.example.audio.OutputStatus
import com.example.audio.SessionAttachmentState

/**
 * Immutable UI state consumed by [com.example.ui.screen.NeuroBoostScreen].
 */
data class NeuroBoostUiState(
    val volumePercent: Int = DspConfig.DEFAULT_VOLUME_PERCENT,
    val boostPercent: Int = DspConfig.DEFAULT_BOOST_PERCENT,
    val limiterEnabled: Boolean = true,
    val hardwareVolume: HardwareVolumeState = HardwareVolumeState(
        volumePercent = DspConfig.DEFAULT_VOLUME_PERCENT,
        currentStep = 0,
        maxSteps = 0,
        isAvailable = false,
    ),
    val outputDevices: List<AudioOutputDevice> = emptyList(),
    val activeOutputDevice: AudioOutputDevice? = null,
    val routeCapabilities: AudioRouteCapabilityReport = AudioRouteCapabilityReport(
        streamMusicVolumeAvailable = false,
        loudnessEnhancerAvailable = false,
        dynamicsProcessingAvailable = false,
        playbackCaptureApiAvailable = false,
        universalGlobalBoostPermitted = false,
    ),
    val sessionState: SessionAttachmentState = SessionAttachmentState.UNBOUND,
    val attachedSessionId: Int? = null,
    val outputStatus: OutputStatus = OutputStatus.READY,
    val dspMetrics: DspMetrics = DspMetrics(
        masterGainLinear = 0.8f,
        boostGainLinear = 1.0f,
        boostGainDb = 0.0f,
        totalGainLinear = 0.8f,
        totalGainDb = -1.94f,
        ceilingDbfs = DspConfig.DEFAULT_CEILING_DBFS,
        headroomDb = DspConfig.DEFAULT_CEILING_DBFS,
        predictedReductionDb = 0.0f,
        limiterStatus = LimiterStatus.PROTECTED,
    ),
    val limiterStats: LimiterStats = LimiterStats(),
    val showDiagnostics: Boolean = false,
)
