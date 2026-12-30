package com.example

import android.content.Context
import android.media.AudioDeviceInfo
import androidx.test.core.app.ApplicationProvider
import com.example.audio.AudioDeviceMonitor
import com.example.audio.AudioOutputController
import com.example.audio.AudioOutputDevice
import com.example.audio.AudioOutputDeviceType
import com.example.audio.AudioRouteCapabilityDetector
import com.example.audio.AudioRouteCapabilityReport
import com.example.audio.DspConfig
import com.example.audio.HardwareVolumeState
import com.example.audio.LimiterStatus
import com.example.audio.NeuroBoostDspEngine
import com.example.audio.OutputStatus
import com.example.audio.SessionAttachmentState
import com.example.ui.state.NeuroBoostViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AudioDeviceAndViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun deviceMonitorClassifiesCoreAudioOutputRoutes() {
        assertEquals(
            AudioOutputDeviceType.SPEAKER,
            AudioDeviceMonitor.classifyDeviceType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER),
        )
        assertEquals(
            AudioOutputDeviceType.HEADPHONES,
            AudioDeviceMonitor.classifyDeviceType(AudioDeviceInfo.TYPE_WIRED_HEADPHONES),
        )
        assertEquals(
            AudioOutputDeviceType.HEADPHONES,
            AudioDeviceMonitor.classifyDeviceType(AudioDeviceInfo.TYPE_WIRED_HEADSET),
        )
        assertEquals(
            AudioOutputDeviceType.BLUETOOTH,
            AudioDeviceMonitor.classifyDeviceType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP),
        )
        assertEquals(
            AudioOutputDeviceType.BLUETOOTH,
            AudioDeviceMonitor.classifyDeviceType(AudioDeviceInfo.TYPE_BLUETOOTH_SCO),
        )
        assertEquals(
            AudioOutputDeviceType.EXTERNAL,
            AudioDeviceMonitor.classifyDeviceType(AudioDeviceInfo.TYPE_HDMI),
        )
        assertEquals(
            AudioOutputDeviceType.EXTERNAL,
            AudioDeviceMonitor.classifyDeviceType(AudioDeviceInfo.TYPE_USB_DEVICE),
        )
    }

    @Test
    fun routeCapabilityDetectorHonestlyReportsGlobalBoostRestriction() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val report = AudioRouteCapabilityDetector.inspect(context)
        assertFalse(report.universalGlobalBoostPermitted)
    }

    @Test
    fun viewModelCoordinatesVolumeBoostUnityLimiterAndLifecycle() = runTest {
        val fakeController = FakeAudioOutputController(initialVolume = 75)
        val dspEngine = NeuroBoostDspEngine()
        val viewModel = NeuroBoostViewModel(audioController = fakeController, dspEngine = dspEngine)
        advanceUntilIdle()

        // Default boost is 100% unity (1.0x)
        assertEquals(DspConfig.DEFAULT_BOOST_PERCENT, viewModel.uiState.value.boostPercent)
        assertEquals(1.0f, viewModel.uiState.value.dspMetrics.boostGainLinear, 0.001f)
        assertEquals(75, viewModel.uiState.value.volumePercent)
        assertEquals(OutputStatus.READY, viewModel.uiState.value.outputStatus)

        // Lifecycle start/stop delegates cleanly
        viewModel.onStartObserving()
        assertTrue(fakeController.observing)
        viewModel.onStopObserving()
        assertFalse(fakeController.observing)

        // Mute via volume 0%
        viewModel.onVolumeChange(0)
        advanceUntilIdle()
        assertEquals(0, fakeController.lastRequestedVolume)
        assertEquals(OutputStatus.MUTED, viewModel.uiState.value.outputStatus)

        // Set volume to 100% and boost to 200% (2.0x)
        viewModel.onVolumeChange(100)
        viewModel.onBoostChange(200)
        advanceUntilIdle()
        assertEquals(2.0f, viewModel.uiState.value.dspMetrics.boostGainLinear, 0.001f)
        assertEquals(LimiterStatus.LIMITING, viewModel.uiState.value.dspMetrics.limiterStatus)

        // Toggle limiter off -> BYPASSED
        viewModel.onLimiterToggled(false)
        assertEquals(LimiterStatus.BYPASSED, viewModel.uiState.value.dspMetrics.limiterStatus)

        // Reset boost returns to 100% unity
        viewModel.onResetBoostToUnity()
        assertEquals(100, viewModel.uiState.value.boostPercent)
        assertEquals(1.0f, viewModel.uiState.value.dspMetrics.boostGainLinear, 0.001f)

        // Hardware volume sync from external physical button press
        fakeController.emitHardwareVolume(40)
        advanceUntilIdle()
        assertEquals(40, viewModel.uiState.value.volumePercent)

        // Diagnostics dialog toggle
        viewModel.onOpenDiagnostics()
        assertTrue(viewModel.uiState.value.showDiagnostics)
        viewModel.onDismissDiagnostics()
        assertFalse(viewModel.uiState.value.showDiagnostics)
    }

    private class FakeAudioOutputController(initialVolume: Int) : AudioOutputController {
        private val _hardwareVolume = MutableStateFlow(
            HardwareVolumeState(
                volumePercent = initialVolume,
                currentStep = 11,
                maxSteps = 15,
                isAvailable = true,
            ),
        )
        override val hardwareVolume: StateFlow<HardwareVolumeState> = _hardwareVolume.asStateFlow()

        private val _sessionState = MutableStateFlow(SessionAttachmentState.UNBOUND)
        override val sessionState: StateFlow<SessionAttachmentState> = _sessionState.asStateFlow()

        private val _attachedSessionId = MutableStateFlow<Int?>(null)
        override val attachedSessionId: StateFlow<Int?> = _attachedSessionId.asStateFlow()

        private val speaker = AudioOutputDevice(1, "Speaker", AudioOutputDeviceType.SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, true)
        private val _outputDevices = MutableStateFlow(listOf(speaker))
        override val outputDevices: StateFlow<List<AudioOutputDevice>> = _outputDevices.asStateFlow()

        private val _activeOutputDevice = MutableStateFlow<AudioOutputDevice?>(speaker)
        override val activeOutputDevice: StateFlow<AudioOutputDevice?> = _activeOutputDevice.asStateFlow()

        private val _routeCapabilities = MutableStateFlow(
            AudioRouteCapabilityReport(
                streamMusicVolumeAvailable = true,
                loudnessEnhancerAvailable = true,
                dynamicsProcessingAvailable = true,
                playbackCaptureApiAvailable = true,
                universalGlobalBoostPermitted = false,
            ),
        )
        override val routeCapabilities: StateFlow<AudioRouteCapabilityReport> = _routeCapabilities.asStateFlow()

        var observing = false
        var lastRequestedVolume: Int? = null

        override fun setMasterVolumePercent(percent: Int) {
            lastRequestedVolume = percent
            _hardwareVolume.value = _hardwareVolume.value.copy(volumePercent = percent)
        }

        fun emitHardwareVolume(percent: Int) {
            _hardwareVolume.value = _hardwareVolume.value.copy(volumePercent = percent)
        }

        override fun refreshHardwareVolume() = Unit
        override fun refreshDevicesAndCapabilities() = Unit
        override fun attachAudioSession(sessionId: Int, targetBoostDb: Float, limiterEnabled: Boolean): Boolean = false
        override fun applyBoostGainDb(targetBoostDb: Float, limiterEnabled: Boolean) = Unit
        override fun detachAudioSession() = Unit
        override fun startObserving() { observing = true }
        override fun stopObserving() { observing = false }
        override fun release() { observing = false }
    }
}
