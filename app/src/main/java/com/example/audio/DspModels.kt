package com.example.audio

/**
 * Immutable configuration passed into the independent [DspEngine].
 *
 * Boost gain law (Phase 6):
 * - 0%   -> 0.00x (attenuated / muted boost stage)
 * - 100% -> 1.00x (unity gain / 0.0 dB)
 * - 200% -> 2.00x (+6.02 dB)
 */
data class DspConfig(
    val volumePercent: Int = DEFAULT_VOLUME_PERCENT,
    val boostPercent: Int = DEFAULT_BOOST_PERCENT,
    val limiterEnabled: Boolean = true,
    val ceilingDbfs: Float = DEFAULT_CEILING_DBFS,
) {
    companion object {
        const val MIN_VOLUME_PERCENT = 0
        const val MAX_VOLUME_PERCENT = 100
        const val DEFAULT_VOLUME_PERCENT = 80

        const val MIN_BOOST_PERCENT = 0
        const val MAX_BOOST_PERCENT = 200
        const val DEFAULT_BOOST_PERCENT = 100 // Unity gain (1.0x / 0.0 dB)

        const val DEFAULT_CEILING_DBFS = -0.5f
    }
}

enum class OutputStatus {
    READY,
    MUTED,
    ACTIVE,
}

enum class LimiterStatus {
    PROTECTED,
    LIMITING,
    BYPASSED,
}

enum class SessionAttachmentState {
    /**
     * DSP gain stage and clipping protector are initialized in standalone mode,
     * with no active external audio session ID attached. No audio is simulated.
     */
    UNBOUND,

    /**
     * Hardware AudioEffect (LoudnessEnhancer / DynamicsProcessing) is bound
     * to a valid non-zero audio session.
     */
    ATTACHED,

    /**
     * Device or environment does not support the requested audio effect for this session.
     */
    UNAVAILABLE,
}

enum class AudioOutputDeviceType {
    SPEAKER,
    HEADPHONES,
    BLUETOOTH,
    EXTERNAL,
}

data class AudioOutputDevice(
    val id: Int,
    val name: String,
    val type: AudioOutputDeviceType,
    val rawType: Int,
    val isActive: Boolean,
)

/**
 * Honest runtime capability report describing which audio processing routes
 * are actually permitted and available on this Android device.
 */
data class AudioRouteCapabilityReport(
    val streamMusicVolumeAvailable: Boolean,
    val loudnessEnhancerAvailable: Boolean,
    val dynamicsProcessingAvailable: Boolean,
    val playbackCaptureApiAvailable: Boolean,
    val universalGlobalBoostPermitted: Boolean = false,
)

/**
 * Deterministic DSP parameter calculation produced by [DspEngine].
 * Contains no simulated audio levels or randomized meter values.
 */
data class DspMetrics(
    val masterGainLinear: Float,
    val boostGainLinear: Float,
    val boostGainDb: Float,
    val totalGainLinear: Float,
    val totalGainDb: Float,
    val ceilingDbfs: Float,
    val headroomDb: Float,
    val predictedReductionDb: Float,
    val limiterStatus: LimiterStatus,
)

/**
 * Result of running a real PCM sample block through [ClippingProtector].
 */
data class LimiterReport(
    val inputPeakLinear: Float,
    val outputPeakLinear: Float,
    val clippedSamplesPrevented: Int,
    val saturationEvents: Int,
    val maxGainReductionDb: Float,
    val currentEnvelopeGain: Float,
)

/**
 * Accumulated real telemetry captured strictly from actual PCM buffers processed
 * by [ClippingProtector]. Starts at zero until real samples are processed.
 */
data class LimiterStats(
    val totalProcessedFrames: Long = 0L,
    val totalClippedSamplesPrevented: Long = 0L,
    val totalSaturationEvents: Long = 0L,
    val peakReductionDb: Float = 0f,
    val lastInputPeakLinear: Float = 0f,
    val lastOutputPeakLinear: Float = 0f,
)

/**
 * Snapshot exposed by [AudioOutputController] to decouple Android framework APIs from UI state.
 */
data class HardwareVolumeState(
    val volumePercent: Int,
    val currentStep: Int,
    val maxSteps: Int,
    val isAvailable: Boolean,
)
