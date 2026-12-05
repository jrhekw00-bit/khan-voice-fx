package com.khanvoicefx.app.ui

import com.khanvoicefx.app.audio.AudioRouteInfo
import com.khanvoicefx.audio.AudioConfig
import com.khanvoicefx.audio.AudioTelemetry
import java.io.File

data class VoiceFxUiState(
    val hasMicPermission: Boolean = false,
    val isEngineActive: Boolean = false,
    val config: AudioConfig = AudioConfig(),
    val telemetry: AudioTelemetry = AudioTelemetry(),
    val routeInfo: AudioRouteInfo = AudioRouteInfo(),
    val isRecordingClip: Boolean = false,
    val lastRecordedClip: File? = null,
    val isPlayingClip: Boolean = false,
    val statusBanner: String? = null,
    val showCompatibilitySheet: Boolean = false
)
