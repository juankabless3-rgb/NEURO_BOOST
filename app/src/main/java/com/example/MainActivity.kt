package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.NeuroBoostDspEngine
import com.example.audio.PlaybackAmplifierService
import com.example.audio.SystemAudioOutputController
import com.example.ui.screen.NeuroBoostScreen
import com.example.ui.state.NeuroBoostViewModel
import com.example.ui.theme.NeuroBoostTheme

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: NeuroBoostViewModel
    private lateinit var projectionManager: MediaProjectionManager
    private var captureActive by mutableStateOf(false)

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val serviceIntent = Intent(this, PlaybackAmplifierService::class.java).apply {
                action = PlaybackAmplifierService.ACTION_START
                putExtra(PlaybackAmplifierService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(PlaybackAmplifierService.EXTRA_RESULT_DATA, result.data)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
            captureActive = true
        }
    }

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) requestProjectionConsent()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        val audioController = SystemAudioOutputController(applicationContext)
        val factory = NeuroBoostViewModel.Factory(
            audioController = audioController,
            dspEngine = NeuroBoostDspEngine(),
        )
        viewModel = ViewModelProvider(this, factory)[NeuroBoostViewModel::class.java]

        setContent {
            NeuroBoostTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                Box(Modifier.fillMaxSize()) {
                    NeuroBoostScreen(
                        state = uiState,
                        onVolumeChange = viewModel::onVolumeChange,
                        onBoostChange = { percent ->
                            PlaybackAmplifierService.boostPercent = percent.coerceIn(0, 200)
                            viewModel.onBoostChange(percent)
                        },
                        onLimiterToggle = viewModel::onLimiterToggled,
                        onResetLimiterStats = viewModel::onResetLimiterStats,
                        onResetBoost = viewModel::onResetBoostToUnity,
                        onOpenDiagnostics = viewModel::onOpenDiagnostics,
                        onDismissDiagnostics = viewModel::onDismissDiagnostics,
                        onStartObserving = viewModel::onStartObserving,
                        onStopObserving = viewModel::onStopObserving,
                        onRefreshAudioState = viewModel::onRefreshAudioState,
                    )
                    Button(
                        onClick = {
                            if (captureActive) stopPlaybackCapture() else beginPlaybackCapture()
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp),
                    ) {
                        Text(if (captureActive) "DETENER AMPLIFICACIÓN" else "AMPLIFICAR AUDIO DE OTRAS APPS")
                    }
                }
            }
        }
    }

    private fun beginPlaybackCapture() {
        if (Build.VERSION.SDK_INT < 29) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            requestProjectionConsent()
        }
    }

    private fun requestProjectionConsent() {
        projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    private fun stopPlaybackCapture() {
        startService(Intent(this, PlaybackAmplifierService::class.java).apply {
            action = PlaybackAmplifierService.ACTION_STOP
        })
        captureActive = false
    }

    override fun onDestroy() {
        if (isFinishing && captureActive) stopPlaybackCapture()
        super.onDestroy()
    }
}
