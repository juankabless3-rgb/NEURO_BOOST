package com.example.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Lifecycle-safe audio focus & route-change recovery coordinator (Phase 9).
 *
 * - Listens to [AudioManager.ACTION_AUDIO_BECOMING_NOISY] only while the UI is active,
 *   so hardware output disconnects refresh routes and prevent unexpected speaker blasts.
 * - Exposes explicit audio-focus helpers ready for future attached PCM playback sessions
 *   without stealing focus from other media apps while NEUROBOOST is in standalone mode.
 */
class AudioFocusAndRecoveryManager(
    context: Context,
    private val onAudioBecomingNoisy: () -> Unit,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var noisyReceiverRegistered = false
    private var activeFocusRequest: AudioFocusRequest? = null

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                onAudioBecomingNoisy()
            }
        }
    }

    fun startRouteRecoveryMonitor() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                becomingNoisyReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
            noisyReceiverRegistered = true
        }
    }

    fun stopRouteRecoveryMonitor() {
        if (!noisyReceiverRegistered) return
        runCatching {
            appContext.unregisterReceiver(becomingNoisyReceiver)
        }
        noisyReceiverRegistered = false
    }

    /**
     * Requests media audio focus for an attached real PCM playback session.
     * Never called automatically while idle/unbound so other apps are undisturbed.
     */
    fun requestPlaybackFocus(listener: AudioManager.OnAudioFocusChangeListener): Boolean {
        val manager = audioManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener(listener)
                .setWillPauseWhenDucked(false)
                .build()
            val result = manager.requestAudioFocus(request)
            if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                activeFocusRequest = request
                true
            } else {
                false
            }
        } else {
            @Suppress("DEPRECATION")
            val result = manager.requestAudioFocus(
                listener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
            result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    fun abandonPlaybackFocus(listener: AudioManager.OnAudioFocusChangeListener? = null) {
        val manager = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
                activeFocusRequest = null
            } else if (listener != null) {
                @Suppress("DEPRECATION")
                manager.abandonAudioFocus(listener)
            }
        }
    }

    fun release() {
        stopRouteRecoveryMonitor()
        abandonPlaybackFocus()
    }
}
