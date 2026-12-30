package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.NeuroBoostDspEngine
import com.example.audio.SystemAudioOutputController
import com.example.ui.screen.NeuroBoostScreen
import com.example.ui.state.NeuroBoostViewModel
import com.example.ui.theme.NeuroBoostTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: NeuroBoostViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        val audioController = SystemAudioOutputController(applicationContext)
        val dspEngine = NeuroBoostDspEngine()
        val factory = NeuroBoostViewModel.Factory(
            audioController = audioController,
            dspEngine = dspEngine,
        )
        viewModel = ViewModelProvider(this, factory)[NeuroBoostViewModel::class.java]

        setContent {
            NeuroBoostTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                NeuroBoostScreen(
                    state = uiState,
                    onVolumeChange = viewModel::onVolumeChange,
                    onBoostChange = viewModel::onBoostChange,
                    onLimiterToggle = viewModel::onLimiterToggled,
                    onResetLimiterStats = viewModel::onResetLimiterStats,
                    onResetBoost = viewModel::onResetBoostToUnity,
                    onOpenDiagnostics = viewModel::onOpenDiagnostics,
                    onDismissDiagnostics = viewModel::onDismissDiagnostics,
                    onStartObserving = viewModel::onStartObserving,
                    onStopObserving = viewModel::onStopObserving,
                    onRefreshAudioState = viewModel::onRefreshAudioState,
                )
            }
        }
    }
}
