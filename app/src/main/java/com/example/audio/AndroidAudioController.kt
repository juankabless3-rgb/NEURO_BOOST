package com.example.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Abstracts Android audio hardware, device routing, capabilities, and AudioEffect
 * session attachment from the UI/ViewModel layer.
 */
interface AudioOutputController {
    val hardwareVolume: StateFlow<HardwareVolumeState>
    val sessionState: StateFlow<SessionAttachmentState>
    val attachedSessionId: StateFlow<Int?>
    val outputDevices: StateFlow<List<AudioOutputDevice>>
    val activeOutputDevice: StateFlow<AudioOutputDevice?>
    val routeCapabilities: StateFlow<AudioRouteCapabilityReport>

    fun setMasterVolumePercent(percent: Int)
    fun refreshHardwareVolume()
    fun refreshDevicesAndCapabilities()
    fun attachAudioSession(sessionId: Int, targetBoostDb: Float, limiterEnabled: Boolean = true): Boolean
    fun applyBoostGainDb(targetBoostDb: Float, limiterEnabled: Boolean = true)
    fun detachAudioSession()
    fun startObserving()
    fun stopObserving()
    fun release()
}

/**
 * Real Android SDK controller backed by:
 * - [AudioManager.STREAM_MUSIC] for live master volume + hardware button sync.
 * - [AudioDeviceMonitor] for Speaker / Headphones / Bluetooth / External output detection.
 * - [AudioRouteCapabilityDetector] for honest runtime capability reporting.
 * - [AudioFocusAndRecoveryManager] for lifecycle-safe route recovery.
 * - Optional [LoudnessEnhancer] and API 28+ [DynamicsProcessing] limiter bound ONLY when
 *   provided with a valid non-zero audio session ID. Never simulates global boost.
 */
class SystemAudioOutputController(
    context: Context,
) : AudioOutputController {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val deviceMonitor = AudioDeviceMonitor(appContext)
    private val recoveryManager = AudioFocusAndRecoveryManager(appContext) {
        refreshDevicesAndCapabilities()
        refreshHardwareVolume()
    }

    private val _hardwareVolume = MutableStateFlow(readVolumeState())
    override val hardwareVolume: StateFlow<HardwareVolumeState> = _hardwareVolume.asStateFlow()

    private val _sessionState = MutableStateFlow(SessionAttachmentState.UNBOUND)
    override val sessionState: StateFlow<SessionAttachmentState> = _sessionState.asStateFlow()

    private val _attachedSessionId = MutableStateFlow<Int?>(null)
    override val attachedSessionId: StateFlow<Int?> = _attachedSessionId.asStateFlow()

    override val outputDevices: StateFlow<List<AudioOutputDevice>> = deviceMonitor.devices
    override val activeOutputDevice: StateFlow<AudioOutputDevice?> = deviceMonitor.activeDevice

    private val _routeCapabilities = MutableStateFlow(AudioRouteCapabilityDetector.inspect(appContext))
    override val routeCapabilities: StateFlow<AudioRouteCapabilityReport> = _routeCapabilities.asStateFlow()

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var isReceiverRegistered = false

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == VOLUME_CHANGED_ACTION) {
                val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1)
                if (streamType == AudioManager.STREAM_MUSIC || streamType == -1) {
                    refreshHardwareVolume()
                }
            }
        }
    }

    override fun refreshHardwareVolume() {
        _hardwareVolume.value = readVolumeState()
    }

    override fun refreshDevicesAndCapabilities() {
        deviceMonitor.refreshDevices()
        _routeCapabilities.value = AudioRouteCapabilityDetector.inspect(appContext)
    }

    override fun setMasterVolumePercent(percent: Int) {
        val manager = audioManager ?: return
        val clamped = percent.coerceIn(
            DspConfig.MIN_VOLUME_PERCENT,
            DspConfig.MAX_VOLUME_PERCENT,
        )
        val maxSteps = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (maxSteps <= 0) return

        val targetStep = ((clamped / 100f) * maxSteps).roundToInt().coerceIn(0, maxSteps)
        val currentStep = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (targetStep != currentStep) {
            runCatching {
                manager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
            }
        }
        _hardwareVolume.value = HardwareVolumeState(
            volumePercent = clamped,
            currentStep = targetStep,
            maxSteps = maxSteps,
            isAvailable = true,
        )
    }

    override fun attachAudioSession(
        sessionId: Int,
        targetBoostDb: Float,
        limiterEnabled: Boolean,
    ): Boolean {
        if (sessionId <= 0) {
            detachAudioSession()
            return false
        }
        detachAudioSession()

        val capabilities = _routeCapabilities.value
        var attachedAny = false

        // Prefer API 28+ DynamicsProcessing when available for combined post-gain + hardware limiter
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && capabilities.dynamicsProcessingAvailable) {
            attachedAny = attachDynamicsProcessing(sessionId, targetBoostDb, limiterEnabled)
        }

        // Fallback to LoudnessEnhancer if DynamicsProcessing is unavailable or failed to initialize
        if (!attachedAny && capabilities.loudnessEnhancerAvailable) {
            attachedAny = attachLoudnessEnhancer(sessionId, targetBoostDb)
        }

        if (attachedAny) {
            _attachedSessionId.value = sessionId
            _sessionState.value = SessionAttachmentState.ATTACHED
        } else {
            _attachedSessionId.value = null
            _sessionState.value = SessionAttachmentState.UNAVAILABLE
        }
        return attachedAny
    }

    override fun applyBoostGainDb(targetBoostDb: Float, limiterEnabled: Boolean) {
        if (_sessionState.value != SessionAttachmentState.ATTACHED) return

        val safeGainDb = targetBoostDb.coerceIn(0f, MAX_HARDWARE_BOOST_DB)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dp = dynamicsProcessing
            if (dp != null) {
                val ok = runCatching {
                    dp.setInputGainAllChannelsTo(safeGainDb)
                    val limiter = DynamicsProcessing.Limiter(
                        /* inUse = */ true,
                        /* enabled = */ limiterEnabled,
                        /* linkGroup = */ 0,
                        /* attackTime = */ 2.0f,
                        /* releaseTime = */ 60.0f,
                        /* ratio = */ 10.0f,
                        /* threshold = */ DspConfig.DEFAULT_CEILING_DBFS,
                        /* postGain = */ 0.0f,
                    )
                    dp.setLimiterAllChannelsTo(limiter)
                }.isSuccess
                if (ok) return
                // Recovery: audio server may have reclaimed the effect handle
                recoverFromEffectFailure()
                return
            }
        }

        val enhancer = loudnessEnhancer ?: return
        val ok = runCatching {
            enhancer.setTargetGain(NeuroBoostDspEngine.dbToMillibels(safeGainDb))
        }.isSuccess
        if (!ok) {
            recoverFromEffectFailure()
        }
    }

    override fun detachAudioSession() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dynamicsProcessing?.enabled = false
                dynamicsProcessing?.release()
            }
        }
        dynamicsProcessing = null

        runCatching {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        }
        loudnessEnhancer = null

        _attachedSessionId.value = null
        _sessionState.value = SessionAttachmentState.UNBOUND
    }

    override fun startObserving() {
        if (!isReceiverRegistered) {
            val filter = IntentFilter(VOLUME_CHANGED_ACTION)
            runCatching {
                ContextCompat.registerReceiver(
                    appContext,
                    volumeReceiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED,
                )
                isReceiverRegistered = true
            }
        }
        deviceMonitor.start()
        recoveryManager.startRouteRecoveryMonitor()
        refreshHardwareVolume()
        _routeCapabilities.value = AudioRouteCapabilityDetector.inspect(appContext)
    }

    override fun stopObserving() {
        if (isReceiverRegistered) {
            runCatching {
                appContext.unregisterReceiver(volumeReceiver)
            }
            isReceiverRegistered = false
        }
        deviceMonitor.stop()
        recoveryManager.stopRouteRecoveryMonitor()
    }

    override fun release() {
        stopObserving()
        detachAudioSession()
        recoveryManager.release()
    }

    private fun attachLoudnessEnhancer(sessionId: Int, targetBoostDb: Float): Boolean =
        runCatching {
            val enhancer = LoudnessEnhancer(sessionId).apply {
                setTargetGain(NeuroBoostDspEngine.dbToMillibels(targetBoostDb))
                enabled = true
            }
            loudnessEnhancer = enhancer
            true
        }.getOrElse {
            loudnessEnhancer = null
            false
        }

    private fun attachDynamicsProcessing(
        sessionId: Int,
        targetBoostDb: Float,
        limiterEnabled: Boolean,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return runCatching {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                /* channelCount = */ 2,
                /* preEqInUse = */ false,
                /* preEqBandCount = */ 0,
                /* mbcInUse = */ false,
                /* mbcBandCount = */ 0,
                /* postEqInUse = */ false,
                /* postEqBandCount = */ 0,
                /* limiterInUse = */ true,
            ).build()
            val dp = DynamicsProcessing(0, sessionId, config).apply {
                setInputGainAllChannelsTo(targetBoostDb.coerceIn(0f, MAX_HARDWARE_BOOST_DB))
                setLimiterAllChannelsTo(
                    DynamicsProcessing.Limiter(
                        true,
                        limiterEnabled,
                        0,
                        2.0f,
                        60.0f,
                        10.0f,
                        DspConfig.DEFAULT_CEILING_DBFS,
                        0.0f,
                    ),
                )
                enabled = true
            }
            dynamicsProcessing = dp
            true
        }.getOrElse {
            dynamicsProcessing = null
            false
        }
    }

    private fun recoverFromEffectFailure() {
        detachAudioSession()
        _sessionState.value = SessionAttachmentState.UNAVAILABLE
    }

    private fun readVolumeState(): HardwareVolumeState {
        val manager = audioManager
        if (manager == null) {
            return HardwareVolumeState(
                volumePercent = DspConfig.DEFAULT_VOLUME_PERCENT,
                currentStep = 0,
                maxSteps = 0,
                isAvailable = false,
            )
        }
        val maxSteps = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (maxSteps <= 0) {
            return HardwareVolumeState(
                volumePercent = DspConfig.DEFAULT_VOLUME_PERCENT,
                currentStep = 0,
                maxSteps = 0,
                isAvailable = false,
            )
        }
        val currentStep = manager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxSteps)
        val percent = ((currentStep.toFloat() / maxSteps.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(0, 100)
        return HardwareVolumeState(
            volumePercent = percent,
            currentStep = currentStep,
            maxSteps = maxSteps,
            isAvailable = true,
        )
    }

    companion object {
        private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        private const val MAX_HARDWARE_BOOST_DB = 6.02f // 200% linear = 2.0x = +6.02 dB
    }
}
