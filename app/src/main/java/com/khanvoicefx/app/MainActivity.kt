package com.khanvoicefx.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.khanvoicefx.app.ui.VoiceFxScreen
import com.khanvoicefx.app.ui.VoiceFxViewModel
import com.khanvoicefx.app.ui.theme.KhanVoiceFxTheme
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: VoiceFxViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true || hasMicPermission()
        viewModel.onPermissionUpdated(micGranted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.onPermissionUpdated(hasMicPermission())

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            KhanVoiceFxTheme {
                VoiceFxScreen(
                    state = state,
                    onRequestMicPermission = ::requestAudioPermissions,
                    onToggleMic = {
                        if (!hasMicPermission()) {
                            requestAudioPermissions()
                        } else {
                            viewModel.toggleMicrophone()
                        }
                    },
                    onSelectEffect = viewModel::selectEffect,
                    onIntensityChange = viewModel::setIntensity,
                    onMicGainChange = viewModel::setMicGain,
                    onEchoDelayChange = viewModel::setEchoDelayMs,
                    onEchoFeedbackChange = viewModel::setEchoFeedback,
                    onEchoOverlayToggle = viewModel::setEchoOverlay,
                    onMonitoringToggle = viewModel::setMonitoringEnabled,
                    onToggleRecordClip = viewModel::toggleClipRecording,
                    onTogglePlayClip = viewModel::togglePlayLastClip,
                    onShareClip = ::shareWavClip,
                    onOpenCompatibility = { viewModel.setCompatibilitySheetVisible(true) },
                    onCloseCompatibility = { viewModel.setCompatibilitySheetVisible(false) },
                    onDismissBanner = viewModel::dismissBanner
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onPermissionUpdated(hasMicPermission())
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestAudioPermissions() {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    private fun shareWavClip(file: File) {
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(
            this,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Recorded with KHAN VOICE FX")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, "Share Processed Voice Clip"))
    }
}
