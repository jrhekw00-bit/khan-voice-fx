package com.khanvoicefx.app.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.khanvoicefx.app.audio.AudioDeviceMonitor
import com.khanvoicefx.app.audio.AudioFocusHandler
import com.khanvoicefx.app.audio.ClipPlayer
import com.khanvoicefx.app.audio.VoiceFxForegroundService
import com.khanvoicefx.audio.AudioConfig
import com.khanvoicefx.audio.KhanAudioEngine
import com.khanvoicefx.audio.VoiceEffect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class VoiceFxViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val audioEngine = KhanAudioEngine()
    private val deviceMonitor = AudioDeviceMonitor(appContext)
    private val clipPlayer = ClipPlayer()

    private val focusHandler = AudioFocusHandler(
        context = appContext,
        onAudioInterrupted = { reason ->
            if (_uiState.value.isEngineActive) {
                stopEngineInternal(statusMessage = reason)
            }
        },
        onBecomingNoisy = {
            if (_uiState.value.isEngineActive && _uiState.value.config.monitoringEnabled) {
                updateConfig { it.copy(monitoringEnabled = false) }
                _uiState.update {
                    it.copy(statusBanner = "Headphones disconnected — monitoring muted to prevent feedback.")
                }
            }
        }
    )

    private val serviceStopReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == VoiceFxForegroundService.BROADCAST_STOP_REQUESTED) {
                stopEngineInternal(statusMessage = null)
            }
        }
    }

    private val _uiState = MutableStateFlow(VoiceFxUiState())
    val uiState: StateFlow<VoiceFxUiState> = _uiState.asStateFlow()

    init {
        deviceMonitor.start()

        ContextCompat.registerReceiver(
            appContext,
            serviceStopReceiver,
            IntentFilter(VoiceFxForegroundService.BROADCAST_STOP_REQUESTED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        viewModelScope.launch {
            audioEngine.telemetry.collect { tel ->
                _uiState.update { it.copy(telemetry = tel) }
            }
        }
        viewModelScope.launch {
            audioEngine.isRecordingClip.collect { rec ->
                _uiState.update { it.copy(isRecordingClip = rec) }
            }
        }
        viewModelScope.launch {
            deviceMonitor.routeInfo.collect { route ->
                _uiState.update { it.copy(routeInfo = route) }
            }
        }
    }

    fun onPermissionUpdated(granted: Boolean) {
        _uiState.update { it.copy(hasMicPermission = granted) }
        if (!granted && _uiState.value.isEngineActive) {
            stopEngineInternal("Microphone permission is required for voice processing.")
        }
    }

    fun toggleMicrophone() {
        if (_uiState.value.isEngineActive) {
            stopEngineInternal(statusMessage = null)
        } else {
            startEngine()
        }
    }

    private fun startEngine() {
        if (!_uiState.value.hasMicPermission) {
            _uiState.update {
                it.copy(statusBanner = "Please grant microphone permission before starting KHAN VOICE FX.")
            }
            return
        }

        clipPlayer.stop()
        _uiState.update { it.copy(isPlayingClip = false, statusBanner = null) }

        val focusGranted = focusHandler.requestFocus()
        if (!focusGranted) {
            _uiState.update {
                it.copy(statusBanner = "Audio focus unavailable — another call or app may own the microphone.")
            }
            return
        }

        val preferredRate = _uiState.value.routeInfo.preferredSampleRate
        audioEngine.updateConfig(_uiState.value.config)

        when (val result = audioEngine.start(preferredSampleRate = preferredRate)) {
            is KhanAudioEngine.StartResult.Success -> {
                VoiceFxForegroundService.start(appContext, _uiState.value.config.effect.displayName)
                _uiState.update { it.copy(isEngineActive = true) }
            }
            is KhanAudioEngine.StartResult.Error -> {
                focusHandler.abandonFocus()
                _uiState.update {
                    it.copy(
                        isEngineActive = false,
                        statusBanner = result.message
                    )
                }
            }
        }
    }

    private fun stopEngineInternal(statusMessage: String?) {
        viewModelScope.launch {
            if (_uiState.value.isRecordingClip) {
                val clip = audioEngine.stopClipRecording()
                if (clip != null) {
                    _uiState.update { it.copy(lastRecordedClip = clip) }
                }
            }
            audioEngine.stop()
            focusHandler.abandonFocus()
            VoiceFxForegroundService.stop(appContext)
            _uiState.update {
                it.copy(
                    isEngineActive = false,
                    statusBanner = statusMessage ?: it.statusBanner
                )
            }
        }
    }

    fun selectEffect(effect: VoiceEffect) {
        updateConfig { cfg ->
            cfg.copy(
                effect = effect,
                intensity = effect.defaultIntensity
            )
        }
        if (_uiState.value.isEngineActive) {
            VoiceFxForegroundService.start(appContext, effect.displayName)
        }
    }

    fun setIntensity(value: Float) {
        updateConfig { it.copy(intensity = value) }
    }

    fun setMicGain(value: Float) {
        updateConfig { it.copy(micGain = value) }
    }

    fun setEchoDelayMs(value: Float) {
        updateConfig { it.copy(echoDelayMs = value) }
    }

    fun setEchoFeedback(value: Float) {
        updateConfig { it.copy(echoFeedback = value) }
    }

    fun setEchoOverlay(enabled: Boolean) {
        updateConfig { it.copy(echoOverlay = enabled) }
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        updateConfig { it.copy(monitoringEnabled = enabled) }
    }

    fun toggleClipRecording() {
        val state = _uiState.value
        if (!state.isEngineActive) {
            _uiState.update {
                it.copy(statusBanner = "Turn the Microphone ON first to record a processed clip.")
            }
            return
        }

        if (state.isRecordingClip) {
            viewModelScope.launch {
                val saved = audioEngine.stopClipRecording()
                _uiState.update {
                    it.copy(
                        lastRecordedClip = saved ?: it.lastRecordedClip,
                        statusBanner = if (saved != null) {
                            "Saved processed clip: ${saved.name}"
                        } else {
                            "Clip was too short to save."
                        }
                    )
                }
            }
        } else {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val clipsDir = File(appContext.filesDir, "clips").apply { mkdirs() }
            val effectSlug = state.config.effect.name.lowercase(Locale.US)
            val file = File(clipsDir, "khan_${effectSlug}_$timestamp.wav")
            val started = audioEngine.startClipRecording(file)
            if (!started) {
                _uiState.update { it.copy(statusBanner = "Could not start WAV clip recording.") }
            }
        }
    }

    fun togglePlayLastClip() {
        val clip = _uiState.value.lastRecordedClip ?: return
        if (_uiState.value.isPlayingClip) {
            clipPlayer.stop()
            _uiState.update { it.copy(isPlayingClip = false) }
            return
        }

        // Mute live monitoring temporarily if active so playback is clean
        if (_uiState.value.isEngineActive) {
            stopEngineInternal(statusMessage = null)
        }

        _uiState.update { it.copy(isPlayingClip = true) }
        clipPlayer.play(
            file = clip,
            onComplete = { _uiState.update { it.copy(isPlayingClip = false) } },
            onError = { msg ->
                _uiState.update { it.copy(isPlayingClip = false, statusBanner = msg) }
            }
        )
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun setCompatibilitySheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCompatibilitySheet = visible) }
    }

    private inline fun updateConfig(transform: (AudioConfig) -> AudioConfig) {
        val updated = transform(_uiState.value.config).clamped()
        audioEngine.updateConfig(updated)
        _uiState.update { it.copy(config = updated) }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { appContext.unregisterReceiver(serviceStopReceiver) }
        clipPlayer.stop()
        deviceMonitor.stop()
        focusHandler.abandonFocus()
        VoiceFxForegroundService.stop(appContext)
        audioEngine.release()
    }
}
