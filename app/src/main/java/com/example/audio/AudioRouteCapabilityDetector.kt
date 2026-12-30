package com.example.audio

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Build

/**
 * Probes actual Android audio framework capabilities on this device at runtime.
 *
 * Explicitly reports that Android does NOT allow silent universal modification of
 * all third-party apps' audio output. Third-party playback capture requires API 29+
 * MediaProjection with explicit user consent and app-level capture policies.
 */
object AudioRouteCapabilityDetector {

    fun inspect(context: Context): AudioRouteCapabilityReport {
        val audioManager = context.applicationContext
            .getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        val streamMusicAvailable = audioManager?.let { manager ->
            runCatching {
                manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) > 0
            }.getOrDefault(false)
        } ?: false

        val queriedEffects = runCatching {
            AudioEffect.queryEffects().orEmpty()
        }.getOrDefault(emptyArray())

        val loudnessSupported = queriedEffects.any { descriptor ->
            descriptor.type == AudioEffect.EFFECT_TYPE_LOUDNESS_ENHANCER
        }

        val dynamicsSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            queriedEffects.any { descriptor ->
                descriptor.type == AudioEffect.EFFECT_TYPE_DYNAMICS_PROCESSING
            }
        } else {
            false
        }

        val playbackCaptureSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        return AudioRouteCapabilityReport(
            streamMusicVolumeAvailable = streamMusicAvailable,
            loudnessEnhancerAvailable = loudnessSupported,
            dynamicsProcessingAvailable = dynamicsSupported,
            playbackCaptureApiAvailable = playbackCaptureSupported,
            universalGlobalBoostPermitted = false,
        )
    }
}
