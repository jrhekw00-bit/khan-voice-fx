#include <jni.h>
#include "OboeAudioEngine.h"

#include <algorithm>
#include <memory>
#include <vector>

namespace {
khan::OboeAudioEngine* fromHandle(jlong handle) {
    return reinterpret_cast<khan::OboeAudioEngine*>(handle);
}
} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeCreate(JNIEnv* /*env*/, jobject /*thiz*/) {
    auto* engine = new khan::OboeAudioEngine();
    return reinterpret_cast<jlong>(engine);
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeDestroy(JNIEnv* /*env*/, jobject /*thiz*/, jlong handle) {
    auto* engine = fromHandle(handle);
    delete engine;
}

JNIEXPORT jint JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeStart(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jint preferredSampleRate
) {
    auto* engine = fromHandle(handle);
    if (!engine) return -1;
    return engine->start(preferredSampleRate);
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeStop(JNIEnv* /*env*/, jobject /*thiz*/, jlong handle) {
    auto* engine = fromHandle(handle);
    if (engine) engine->stop();
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeSetEffect(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jint effectId
) {
    if (auto* engine = fromHandle(handle)) engine->setEffect(effectId);
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeSetIntensity(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jfloat intensity
) {
    if (auto* engine = fromHandle(handle)) engine->setIntensity(intensity);
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeSetMicGain(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jfloat gain
) {
    if (auto* engine = fromHandle(handle)) engine->setMicGain(gain);
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeSetEchoDelayMs(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jfloat delayMs
) {
    if (auto* engine = fromHandle(handle)) engine->setEchoDelayMs(delayMs);
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeSetEchoFeedback(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jfloat feedback
) {
    if (auto* engine = fromHandle(handle)) engine->setEchoFeedback(feedback);
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeSetEchoOverlay(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jboolean enabled
) {
    if (auto* engine = fromHandle(handle)) engine->setEchoOverlay(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeSetMonitoringEnabled(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jboolean enabled
) {
    if (auto* engine = fromHandle(handle)) engine->setMonitoringEnabled(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeSetRecordingEnabled(
    JNIEnv* /*env*/,
    jobject /*thiz*/,
    jlong handle,
    jboolean enabled
) {
    if (auto* engine = fromHandle(handle)) engine->setRecordingEnabled(enabled == JNI_TRUE);
}

JNIEXPORT jint JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeReadRecordedPcm16(
    JNIEnv* env,
    jobject /*thiz*/,
    jlong handle,
    jshortArray destArray,
    jint maxSamples
) {
    auto* engine = fromHandle(handle);
    if (!engine || !destArray || maxSamples <= 0) return 0;

    const jint len = std::min(maxSamples, env->GetArrayLength(destArray));
    std::vector<float> floatBuf(static_cast<size_t>(len));
    const size_t readCount = engine->readRecordedPcm(floatBuf.data(), static_cast<size_t>(len));
    if (readCount == 0) return 0;

    std::vector<jshort> pcm16(readCount);
    for (size_t i = 0; i < readCount; ++i) {
        const float clamped = std::clamp(floatBuf[i], -1.0f, 1.0f);
        pcm16[i] = static_cast<jshort>(clamped * 32767.0f);
    }
    env->SetShortArrayRegion(destArray, 0, static_cast<jsize>(readCount), pcm16.data());
    return static_cast<jint>(readCount);
}

JNIEXPORT void JNICALL
Java_com_khanvoicefx_audio_NativeAudioBridge_nativeReadTelemetry(
    JNIEnv* env,
    jobject /*thiz*/,
    jlong handle,
    jobject telemetryObj
) {
    auto* engine = fromHandle(handle);
    if (!engine || !telemetryObj) return;

    const auto& t = engine->telemetry();
    jclass cls = env->GetObjectClass(telemetryObj);
    if (!cls) return;

    static jfieldID fidInPeak = env->GetFieldID(cls, "inputPeak", "F");
    static jfieldID fidOutPeak = env->GetFieldID(cls, "outputPeak", "F");
    static jfieldID fidGrDb = env->GetFieldID(cls, "gainReductionDb", "F");
    static jfieldID fidClipped = env->GetFieldID(cls, "clippingProtected", "Z");
    static jfieldID fidSampleRate = env->GetFieldID(cls, "sampleRate", "I");
    static jfieldID fidBurst = env->GetFieldID(cls, "framesPerBurst", "I");
    static jfieldID fidLatency = env->GetFieldID(cls, "estimatedLatencyMs", "F");
    static jfieldID fidXruns = env->GetFieldID(cls, "xrunCount", "I");
    static jfieldID fidLowLat = env->GetFieldID(cls, "isLowLatency", "Z");
    static jfieldID fidExcl = env->GetFieldID(cls, "isExclusive", "Z");
    static jfieldID fidAAudio = env->GetFieldID(cls, "usingAAudio", "Z");
    static jfieldID fidRunning = env->GetFieldID(cls, "isRunning", "Z");

    env->SetFloatField(telemetryObj, fidInPeak, t.inputPeak.load(std::memory_order_relaxed));
    env->SetFloatField(telemetryObj, fidOutPeak, t.outputPeak.load(std::memory_order_relaxed));
    env->SetFloatField(telemetryObj, fidGrDb, t.gainReductionDb.load(std::memory_order_relaxed));
    env->SetBooleanField(telemetryObj, fidClipped, t.clippingProtected.load(std::memory_order_relaxed) ? JNI_TRUE : JNI_FALSE);
    env->SetIntField(telemetryObj, fidSampleRate, t.sampleRate.load(std::memory_order_relaxed));
    env->SetIntField(telemetryObj, fidBurst, t.framesPerBurst.load(std::memory_order_relaxed));
    env->SetFloatField(telemetryObj, fidLatency, t.estimatedLatencyMs.load(std::memory_order_relaxed));
    env->SetIntField(telemetryObj, fidXruns, t.xrunCount.load(std::memory_order_relaxed));
    env->SetBooleanField(telemetryObj, fidLowLat, t.isLowLatency.load(std::memory_order_relaxed) ? JNI_TRUE : JNI_FALSE);
    env->SetBooleanField(telemetryObj, fidExcl, t.isExclusive.load(std::memory_order_relaxed) ? JNI_TRUE : JNI_FALSE);
    env->SetBooleanField(telemetryObj, fidAAudio, t.usingAAudio.load(std::memory_order_relaxed) ? JNI_TRUE : JNI_FALSE);
    env->SetBooleanField(telemetryObj, fidRunning, t.isRunning.load(std::memory_order_relaxed) ? JNI_TRUE : JNI_FALSE);
}

} // extern "C"
