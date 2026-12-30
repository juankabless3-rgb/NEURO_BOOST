package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioOutputController
import com.example.audio.DspConfig
import com.example.audio.DspEngine
import com.example.audio.NeuroBoostDspEngine
import com.example.audio.OutputStatus
import com.example.audio.SessionAttachmentState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates UI state between the independent [DspEngine] and the
 * platform [AudioOutputController]. Uses plain constructor injection.
 *
 * Lifecycle observation (start/stop) is driven by the UI lifecycle so listeners
 * release cleanly when backgrounded (Phase 9 battery/memory optimization).
 */
class NeuroBoostViewModel(
    private val audioController: AudioOutputController,
    private val dspEngine: DspEngine = NeuroBoostDspEngine(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<NeuroBoostUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            audioController.hardwareVolume.collect { hw ->
                _uiState.update { current ->
                    val nextVolume = hw.volumePercent
                    val metrics = dspEngine.evaluate(
                        DspConfig(
                            volumePercent = nextVolume,
                            boostPercent = current.boostPercent,
                            limiterEnabled = current.limiterEnabled,
                        ),
                    )
                    current.copy(
                        volumePercent = nextVolume,
                        hardwareVolume = hw,
                        outputStatus = resolveOutputStatus(nextVolume, current.sessionState),
                        dspMetrics = metrics,
                    )
                }
            }
        }
        viewModelScope.launch {
            audioController.sessionState.collect { session ->
                _uiState.update { current ->
                    current.copy(
                        sessionState = session,
                        attachedSessionId = audioController.attachedSessionId.value,
                        outputStatus = resolveOutputStatus(current.volumePercent, session),
                    )
                }
            }
        }
        viewModelScope.launch {
            audioController.outputDevices.collect { devices ->
                _uiState.update { current -> current.copy(outputDevices = devices) }
            }
        }
        viewModelScope.launch {
            audioController.activeOutputDevice.collect { device ->
                _uiState.update { current -> current.copy(activeOutputDevice = device) }
            }
        }
        viewModelScope.launch {
            audioController.routeCapabilities.collect { caps ->
                _uiState.update { current -> current.copy(routeCapabilities = caps) }
            }
        }
    }

    fun onStartObserving() {
        audioController.startObserving()
    }

    fun onStopObserving() {
        audioController.stopObserving()
    }

    fun onVolumeChange(percent: Int) {
        val clamped = percent.coerceIn(
            DspConfig.MIN_VOLUME_PERCENT,
            DspConfig.MAX_VOLUME_PERCENT,
        )
        _uiState.update { current ->
            val metrics = dspEngine.evaluate(
                DspConfig(
                    volumePercent = clamped,
                    boostPercent = current.boostPercent,
                    limiterEnabled = current.limiterEnabled,
                ),
            )
            current.copy(
                volumePercent = clamped,
                outputStatus = resolveOutputStatus(clamped, current.sessionState),
                dspMetrics = metrics,
            )
        }
        audioController.setMasterVolumePercent(clamped)
    }

    fun onBoostChange(percent: Int) {
        val clamped = percent.coerceIn(
            DspConfig.MIN_BOOST_PERCENT,
            DspConfig.MAX_BOOST_PERCENT,
        )
        val current = _uiState.value
        val metrics = dspEngine.evaluate(
            DspConfig(
                volumePercent = current.volumePercent,
                boostPercent = clamped,
                limiterEnabled = current.limiterEnabled,
            ),
        )
        _uiState.update { state ->
            state.copy(
                boostPercent = clamped,
                dspMetrics = metrics,
                limiterStats = dspEngine.getLimiterStats(),
            )
        }
        // Only updates hardware AudioEffect if a valid non-zero audio session is actually attached.
        audioController.applyBoostGainDb(metrics.boostGainDb, current.limiterEnabled)
    }

    fun onLimiterToggled(enabled: Boolean) {
        val current = _uiState.value
        val metrics = dspEngine.evaluate(
            DspConfig(
                volumePercent = current.volumePercent,
                boostPercent = current.boostPercent,
                limiterEnabled = enabled,
            ),
        )
        _uiState.update { state ->
            state.copy(
                limiterEnabled = enabled,
                dspMetrics = metrics,
            )
        }
        audioController.applyBoostGainDb(metrics.boostGainDb, enabled)
    }

    /**
     * Resets Boost back to 100% unity gain (1.00x / 0.0 dB) per Phase 6.
     */
    fun onResetBoostToUnity() {
        onBoostChange(DspConfig.DEFAULT_BOOST_PERCENT)
    }

    fun onResetLimiterStats() {
        dspEngine.resetLimiterStats()
        _uiState.update { it.copy(limiterStats = dspEngine.getLimiterStats()) }
    }

    fun onRefreshAudioState() {
        audioController.refreshHardwareVolume()
        audioController.refreshDevicesAndCapabilities()
        _uiState.update { it.copy(limiterStats = dspEngine.getLimiterStats()) }
    }

    fun onOpenDiagnostics() {
        audioController.refreshDevicesAndCapabilities()
        _uiState.update {
            it.copy(
                showDiagnostics = true,
                limiterStats = dspEngine.getLimiterStats(),
            )
        }
    }

    fun onDismissDiagnostics() {
        _uiState.update { it.copy(showDiagnostics = false) }
    }

    override fun onCleared() {
        audioController.release()
        super.onCleared()
    }

    private fun buildInitialState(): NeuroBoostUiState {
        val hw = audioController.hardwareVolume.value
        val initialVolume = hw.volumePercent.coerceIn(
            DspConfig.MIN_VOLUME_PERCENT,
            DspConfig.MAX_VOLUME_PERCENT,
        )
        val session = audioController.sessionState.value
        val metrics = dspEngine.evaluate(
            DspConfig(
                volumePercent = initialVolume,
                boostPercent = DspConfig.DEFAULT_BOOST_PERCENT,
                limiterEnabled = true,
            ),
        )
        return NeuroBoostUiState(
            volumePercent = initialVolume,
            boostPercent = DspConfig.DEFAULT_BOOST_PERCENT,
            limiterEnabled = true,
            hardwareVolume = hw,
            outputDevices = audioController.outputDevices.value,
            activeOutputDevice = audioController.activeOutputDevice.value,
            routeCapabilities = audioController.routeCapabilities.value,
            sessionState = session,
            attachedSessionId = audioController.attachedSessionId.value,
            outputStatus = resolveOutputStatus(initialVolume, session),
            dspMetrics = metrics,
            limiterStats = dspEngine.getLimiterStats(),
        )
    }

    private fun resolveOutputStatus(
        volumePercent: Int,
        sessionState: SessionAttachmentState,
    ): OutputStatus = when {
        volumePercent <= 0 -> OutputStatus.MUTED
        sessionState == SessionAttachmentState.ATTACHED -> OutputStatus.ACTIVE
        else -> OutputStatus.READY
    }

    class Factory(
        private val audioController: AudioOutputController,
        private val dspEngine: DspEngine = NeuroBoostDspEngine(),
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(NeuroBoostViewModel::class.java)) {
                "Unsupported ViewModel class: ${modelClass.name}"
            }
            return NeuroBoostViewModel(
                audioController = audioController,
                dspEngine = dspEngine,
            ) as T
        }
    }
}
