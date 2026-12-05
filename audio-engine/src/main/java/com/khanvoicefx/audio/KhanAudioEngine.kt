package com.khanvoicefx.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Public facade for the KHAN VOICE FX low-latency native Oboe DSP engine.
 */
class KhanAudioEngine {

    sealed class StartResult {
        data object Success : StartResult()
        data class Error(val errorCode: Int, val message: String) : StartResult()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var nativeHandle: Long = NativeAudioBridge.nativeCreate()
    private val telemetryScratch = NativeEngineTelemetry()
    private val wavRecorder = WavClipRecorder()

    private val _telemetry = MutableStateFlow(AudioTelemetry())
    val telemetry: StateFlow<AudioTelemetry> = _telemetry.asStateFlow()

    private val _isRecordingClip = MutableStateFlow(false)
    val isRecordingClip: StateFlow<Boolean> = _isRecordingClip.asStateFlow()

    private var telemetryJob: Job? = null
    private var currentConfig: AudioConfig = AudioConfig()

    fun start(preferredSampleRate: Int = 0): StartResult {
        ensureHandle()
        applyConfig(currentConfig)
        val result = NativeAudioBridge.nativeStart(nativeHandle, preferredSampleRate)
        if (result != 0) {
            return StartResult.Error(
                errorCode = result,
                message = "Could not start low-latency audio streams (code $result)."
            )
        }
        startTelemetryPolling()
        return StartResult.Success
    }

    fun stop() {
        telemetryJob?.cancel()
        telemetryJob = null
        if (nativeHandle != 0L) {
            NativeAudioBridge.nativeStop(nativeHandle)
            NativeAudioBridge.nativeReadTelemetry(nativeHandle, telemetryScratch)
            _telemetry.value = telemetryScratch.toSnapshot()
        }
    }

    fun updateConfig(config: AudioConfig) {
        currentConfig = config.clamped()
        applyConfig(currentConfig)
    }

    fun startClipRecording(outputFile: File): Boolean {
        if (nativeHandle == 0L || !_telemetry.value.isRunning) return false
        val sr = _telemetry.value.sampleRate.coerceAtLeast(8000)
        wavRecorder.start(
            scope = scope,
            outputFile = outputFile,
            sampleRate = sr,
            enableNativeRecording = { enabled ->
                if (nativeHandle != 0L) {
                    NativeAudioBridge.nativeSetRecordingEnabled(nativeHandle, enabled)
                }
            },
            readPcm16 = { dest, max ->
                if (nativeHandle != 0L) {
                    NativeAudioBridge.nativeReadRecordedPcm16(nativeHandle, dest, max)
                } else {
                    0
                }
            }
        )
        _isRecordingClip.value = true
        return true
    }

    suspend fun stopClipRecording(): File? {
        val file = wavRecorder.stop { enabled ->
            if (nativeHandle != 0L) {
                NativeAudioBridge.nativeSetRecordingEnabled(nativeHandle, enabled)
            }
        }
        _isRecordingClip.value = false
        return file
    }

    fun release() {
        stop()
        scope.cancel()
        if (nativeHandle != 0L) {
            NativeAudioBridge.nativeDestroy(nativeHandle)
            nativeHandle = 0L
        }
    }

    private fun ensureHandle() {
        if (nativeHandle == 0L) {
            nativeHandle = NativeAudioBridge.nativeCreate()
        }
    }

    private fun applyConfig(config: AudioConfig) {
        if (nativeHandle == 0L) return
        NativeAudioBridge.nativeSetEffect(nativeHandle, config.effect.nativeId)
        NativeAudioBridge.nativeSetIntensity(nativeHandle, config.intensity)
        NativeAudioBridge.nativeSetMicGain(nativeHandle, config.micGain)
        NativeAudioBridge.nativeSetEchoDelayMs(nativeHandle, config.echoDelayMs)
        NativeAudioBridge.nativeSetEchoFeedback(nativeHandle, config.echoFeedback)
        NativeAudioBridge.nativeSetEchoOverlay(nativeHandle, config.echoOverlay)
        NativeAudioBridge.nativeSetMonitoringEnabled(nativeHandle, config.monitoringEnabled)
    }

    private fun startTelemetryPolling() {
        telemetryJob?.cancel()
        telemetryJob = scope.launch {
            while (isActive) {
                if (nativeHandle != 0L) {
                    NativeAudioBridge.nativeReadTelemetry(nativeHandle, telemetryScratch)
                    _telemetry.value = telemetryScratch.toSnapshot()
                }
                delay(33L) // ~30 Hz smooth UI metering
            }
        }
    }
}
