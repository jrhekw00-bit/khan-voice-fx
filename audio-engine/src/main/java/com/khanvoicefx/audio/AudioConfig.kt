package com.khanvoicefx.audio

/**
 * Validated real-time DSP configuration passed to the native Oboe audio engine.
 */
data class AudioConfig(
    val effect: VoiceEffect = VoiceEffect.NORMAL,
    val intensity: Float = 0.75f,
    val micGain: Float = 1.0f,
    val echoDelayMs: Float = 260f,
    val echoFeedback: Float = 0.42f,
    val echoOverlay: Boolean = false,
    val monitoringEnabled: Boolean = true
) {
    fun clamped(): AudioConfig = copy(
        intensity = intensity.coerceIn(0f, 1f),
        micGain = micGain.coerceIn(0.2f, 3.0f),
        echoDelayMs = echoDelayMs.coerceIn(50f, 750f),
        echoFeedback = echoFeedback.coerceIn(0f, 0.85f)
    )
}
