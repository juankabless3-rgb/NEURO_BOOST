package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Captures only playback that Android and the source app explicitly allow to be captured.
 * It never uses the microphone. The captured PCM is amplified and routed to the current
 * media output through AudioTrack. Android's MediaProjection consent is mandatory.
 */
class PlaybackAmplifierService : Service() {
    @Volatile private var running = false
    private var worker: Thread? = null
    private var projection: MediaProjection? = null
    private var recorder: AudioRecord? = null
    private var track: AudioTrack? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopPipeline()
            stopSelf()
            return START_NOT_STICKY
        }
        if (running) return START_NOT_STICKY

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val resultData = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (resultCode == 0 || resultData == null || Build.VERSION.SDK_INT < 29) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, resultData)
            startPipeline(projection ?: error("MediaProjection unavailable"))
        } catch (error: Exception) {
            Log.e(TAG, "Could not start playback capture", error)
            stopPipeline()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startPipeline(mediaProjection: MediaProjection) {
        val sampleRate = 48_000
        val channelMask = AudioFormat.CHANNEL_IN_STEREO
        val outputMask = AudioFormat.CHANNEL_OUT_STEREO
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(channelMask)
            .build()
        val config = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(sampleRate / 5)
        val input = AudioRecord.Builder()
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuffer * 2)
            .setAudioPlaybackCaptureConfig(config)
            .build()
        check(input.state == AudioRecord.STATE_INITIALIZED) { "AudioRecord initialization failed" }

        val outputFormat = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(outputMask)
            .build()
        val outputBuffer = (minBuffer * 2).coerceAtLeast(AudioTrack.getMinBufferSize(
            sampleRate, outputMask, AudioFormat.ENCODING_PCM_16BIT,
        ))
        val output = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(outputFormat)
            .setBufferSizeInBytes(outputBuffer)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        check(output.state == AudioTrack.STATE_INITIALIZED) { "AudioTrack initialization failed" }

        recorder = input
        track = output
        running = true
        mediaProjection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopPipeline()
                stopSelf()
            }
        }, android.os.Handler(mainLooper))

        worker = Thread({
            val samples = ShortArray(4096)
            val ceiling = 0.944f // -0.5 dBFS
            input.startRecording()
            output.play()
            try {
                while (running && !Thread.currentThread().isInterrupted) {
                    val count = input.read(samples, 0, samples.size, AudioRecord.READ_BLOCKING)
                    if (count <= 0) continue
                    val gain = (boostPercent.coerceIn(0, 200) / 100f)
                    var peak = 0f
                    for (i in 0 until count) {
                        val value = (samples[i] / 32768f) * gain
                        peak = maxOf(peak, abs(value))
                    }
                    val limiterGain = if (peak > ceiling) ceiling / peak else 1f
                    for (i in 0 until count) {
                        val value = (samples[i] / 32768f) * gain * limiterGain
                        samples[i] = (value.coerceIn(-1f, 0.999969f) * 32767f).roundToInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    output.write(samples, 0, count, AudioTrack.WRITE_BLOCKING)
                }
            } catch (error: Exception) {
                if (running) Log.e(TAG, "Playback amplification stopped", error)
            } finally {
                stopPipeline()
                stopSelf()
            }
        }, "NeuroBoost-PcmPipeline").also { it.start() }
    }

    @Synchronized
    private fun stopPipeline() {
        running = false
        runCatching { recorder?.stop() }
        runCatching { track?.pause(); track?.flush(); track?.stop() }
        runCatching { recorder?.release() }
        runCatching { track?.release() }
        runCatching { projection?.stop() }
        recorder = null
        track = null
        projection = null
        worker = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
        else @Suppress("DEPRECATION") stopForeground(true)
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "NEUROBOOST audio", NotificationManager.IMPORTANCE_LOW),
            )
        }
        return if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
                .setContentTitle("NEUROBOOST")
                .setContentText("Amplificación de audio compatible activa")
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
                .setContentTitle("NEUROBOOST")
                .setContentText("Amplificación de audio compatible activa")
                .setOngoing(true)
                .build()
        }
    }

    override fun onDestroy() {
        stopPipeline()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.neuroboost.START_CAPTURE"
        const val ACTION_STOP = "com.example.neuroboost.STOP_CAPTURE"
        const val EXTRA_RESULT_CODE = "projection_result_code"
        const val EXTRA_RESULT_DATA = "projection_result_data"
        const val CHANNEL_ID = "neuroboost_playback_capture"
        private const val NOTIFICATION_ID = 7301
        private const val TAG = "NeuroBoostCapture"

        @Volatile var boostPercent: Int = 100
    }
}
