package com.khanvoicefx.audio

internal object NativeAudioBridge {
    init {
        System.loadLibrary("khan_audio_engine")
    }

    external fun nativeCreate(): Long
    external fun nativeDestroy(handle: Long)
    external fun nativeStart(handle: Long, preferredSampleRate: Int): Int
    external fun nativeStop(handle: Long)

    external fun nativeSetEffect(handle: Long, effectId: Int)
    external fun nativeSetIntensity(handle: Long, intensity: Float)
    external fun nativeSetMicGain(handle: Long, gain: Float)
    external fun nativeSetEchoDelayMs(handle: Long, delayMs: Float)
    external fun nativeSetEchoFeedback(handle: Long, feedback: Float)
    external fun nativeSetEchoOverlay(handle: Long, enabled: Boolean)
    external fun nativeSetMonitoringEnabled(handle: Long, enabled: Boolean)

    external fun nativeSetRecordingEnabled(handle: Long, enabled: Boolean)
    external fun nativeReadRecordedPcm16(handle: Long, destArray: ShortArray, maxSamples: Int): Int
    external fun nativeReadTelemetry(handle: Long, telemetry: NativeEngineTelemetry)
}
