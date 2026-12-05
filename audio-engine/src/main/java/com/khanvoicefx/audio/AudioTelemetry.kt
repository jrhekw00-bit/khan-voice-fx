package com.khanvoicefx.audio

/**
 * Mutable JNI transfer object populated by nativeReadTelemetry without allocations.
 * Field names and types must stay synchronized with voice_fx_jni.cpp.
 */
class NativeEngineTelemetry {
    @JvmField var inputPeak: Float = 0f
    @JvmField var outputPeak: Float = 0f
    @JvmField var gainReductionDb: Float = 0f
    @JvmField var clippingProtected: Boolean = false
    @JvmField var sampleRate: Int = 48000
    @JvmField var framesPerBurst: Int = 192
    @JvmField var estimatedLatencyMs: Float = 0f
    @JvmField var xrunCount: Int = 0
    @JvmField var isLowLatency: Boolean = false
    @JvmField var isExclusive: Boolean = false
    @JvmField var usingAAudio: Boolean = false
    @JvmField var isRunning: Boolean = false

    fun toSnapshot(): AudioTelemetry = AudioTelemetry(
        inputPeak = inputPeak.coerceIn(0f, 1f),
        outputPeak = outputPeak.coerceIn(0f, 1f),
        gainReductionDb = gainReductionDb.coerceAtLeast(0f),
        clippingProtected = clippingProtected,
        sampleRate = sampleRate,
        framesPerBurst = framesPerBurst,
        estimatedLatencyMs = estimatedLatencyMs.coerceAtLeast(0f),
        xrunCount = xrunCount.coerceAtLeast(0),
        isLowLatency = isLowLatency,
        isExclusive = isExclusive,
        usingAAudio = usingAAudio,
        isRunning = isRunning
    )
}

data class AudioTelemetry(
    val inputPeak: Float = 0f,
    val outputPeak: Float = 0f,
    val gainReductionDb: Float = 0f,
    val clippingProtected: Boolean = false,
    val sampleRate: Int = 48000,
    val framesPerBurst: Int = 192,
    val estimatedLatencyMs: Float = 0f,
    val xrunCount: Int = 0,
    val isLowLatency: Boolean = false,
    val isExclusive: Boolean = false,
    val usingAAudio: Boolean = false,
    val isRunning: Boolean = false
)
