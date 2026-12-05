#include "OboeAudioEngine.h"

#include <android/log.h>
#include <algorithm>
#include <cstring>
#include <thread>

#define LOG_TAG "KhanOboeEngine"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace khan {

OboeAudioEngine::OboeAudioEngine()
    : recordingRing_(48000 * 6) {
    inputScratch_.assign(8192, 0.0f);
    dspScratch_.assign(8192, 0.0f);
}

OboeAudioEngine::~OboeAudioEngine() {
    stop();
}

int32_t OboeAudioEngine::start(int32_t preferredSampleRate) {
    std::lock_guard<std::mutex> lock(streamMutex_);
    lastPreferredSampleRate_ = preferredSampleRate;
    if (isEngineActive_.load()) {
        closeStreamsLocked();
    }

    const int32_t result = openStreamsLocked(preferredSampleRate);
    if (result != 0) {
        closeStreamsLocked();
        telemetry_.isRunning.store(false);
        return result;
    }

    isEngineActive_.store(true);
    telemetry_.isRunning.store(true);
    return 0;
}

void OboeAudioEngine::stop() {
    std::lock_guard<std::mutex> lock(streamMutex_);
    isEngineActive_.store(false);
    streamGeneration_.fetch_add(1);
    closeStreamsLocked();
    telemetry_.isRunning.store(false);
    telemetry_.inputPeak.store(0.0f);
    telemetry_.outputPeak.store(0.0f);
    telemetry_.gainReductionDb.store(0.0f);
    telemetry_.clippingProtected.store(false);
}

int32_t OboeAudioEngine::openStreamsLocked(int32_t preferredSampleRate) {
    // 1. Open Output Stream first so Oboe negotiates hardware native sample rate
    oboe::AudioStreamBuilder outBuilder;
    outBuilder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(oboe::ChannelCount::Mono)
        ->setUsage(oboe::Usage::Media)
        ->setContentType(oboe::ContentType::Speech)
        ->setDataCallback(this)
        ->setErrorCallback(this);

    if (preferredSampleRate > 0) {
        outBuilder.setSampleRate(preferredSampleRate);
    }

    oboe::Result result = outBuilder.openStream(outputStream_);
    if (result != oboe::Result::OK) {
        // Fallback to Stereo output if device HAL rejects Mono low-latency
        LOGW("Mono output stream failed (%s), retrying Stereo", oboe::convertToText(result));
        outBuilder.setChannelCount(oboe::ChannelCount::Stereo);
        result = outBuilder.openStream(outputStream_);
        if (result != oboe::Result::OK) {
            LOGE("Failed to open output stream: %s", oboe::convertToText(result));
            return static_cast<int32_t>(result);
        }
    }

    const int32_t sampleRate = outputStream_->getSampleRate();
    const int32_t framesPerBurst = std::max(64, outputStream_->getFramesPerBurst());
    outputChannelCount_ = outputStream_->getChannelCount();

    // Tune output buffer to 2 bursts for minimum glitch-free latency
    outputStream_->setBufferSizeInFrames(framesPerBurst * 2);

    // 2. Open Input Stream locked to exact output sample rate
    oboe::AudioStreamBuilder inBuilder;
    inBuilder.setDirection(oboe::Direction::Input)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(oboe::ChannelCount::Mono)
        ->setSampleRate(sampleRate)
        ->setInputPreset(oboe::InputPreset::VoicePerformance);

    result = inBuilder.openStream(inputStream_);
    if (result != oboe::Result::OK) {
        LOGW("VoicePerformance preset failed (%s), falling back to Generic", oboe::convertToText(result));
        inBuilder.setInputPreset(oboe::InputPreset::Generic);
        result = inBuilder.openStream(inputStream_);
        if (result != oboe::Result::OK) {
            LOGE("Failed to open input stream: %s", oboe::convertToText(result));
            return static_cast<int32_t>(result);
        }
    }

    // Ensure scratch buffers never reallocate inside real-time callback
    const size_t minScratch = static_cast<size_t>(framesPerBurst) * 16;
    if (inputScratch_.size() < minScratch) {
        inputScratch_.assign(minScratch, 0.0f);
        dspScratch_.assign(minScratch, 0.0f);
    }

    dspPipeline_.prepare(static_cast<float>(sampleRate));
    recordingRing_.reset();
    needsInputDrain_.store(true);
    startupSkipCallbacks_.store(3);

    // Telemetry setup
    telemetry_.sampleRate.store(sampleRate);
    telemetry_.framesPerBurst.store(framesPerBurst);
    telemetry_.xrunCount.store(0);
    telemetry_.usingAAudio.store(outputStream_->getAudioApi() == oboe::AudioApi::AAudio);
    telemetry_.isLowLatency.store(
        outputStream_->getPerformanceMode() == oboe::PerformanceMode::LowLatency
    );
    telemetry_.isExclusive.store(
        outputStream_->getSharingMode() == oboe::SharingMode::Exclusive
    );

    const float bufferLatencyMs =
        (static_cast<float>(outputStream_->getBufferSizeInFrames()) / static_cast<float>(sampleRate)) * 1000.0f;
    const float inputBurstMs =
        (static_cast<float>(std::max(64, inputStream_->getFramesPerBurst())) / static_cast<float>(sampleRate)) * 1000.0f;
    telemetry_.estimatedLatencyMs.store(bufferLatencyMs + inputBurstMs);

    // Start input first so samples are ready when output callback begins firing
    result = inputStream_->requestStart();
    if (result != oboe::Result::OK) {
        LOGE("Failed to start input stream: %s", oboe::convertToText(result));
        return static_cast<int32_t>(result);
    }

    result = outputStream_->requestStart();
    if (result != oboe::Result::OK) {
        LOGE("Failed to start output stream: %s", oboe::convertToText(result));
        return static_cast<int32_t>(result);
    }

    LOGI(
        "Started Oboe full-duplex: sr=%d burst=%d chOut=%d api=%s mode=%s",
        sampleRate,
        framesPerBurst,
        outputChannelCount_,
        telemetry_.usingAAudio.load() ? "AAudio" : "OpenSLES",
        telemetry_.isExclusive.load() ? "Exclusive" : "Shared"
    );
    return 0;
}

void OboeAudioEngine::closeStreamsLocked() {
    if (outputStream_) {
        outputStream_->requestStop();
        outputStream_->close();
        outputStream_.reset();
    }
    if (inputStream_) {
        inputStream_->requestStop();
        inputStream_->close();
        inputStream_.reset();
    }
}

void OboeAudioEngine::drainInputStream() {
    if (!inputStream_) return;
    int32_t totalDrained = 0;
    const int32_t chunkSize = static_cast<int32_t>(inputScratch_.size());
    for (int i = 0; i < 8; ++i) {
        auto res = inputStream_->read(inputScratch_.data(), chunkSize, 0);
        if (!res || res.value() <= 0) break;
        totalDrained += res.value();
    }
    if (totalDrained > 0) {
        LOGI("Drained %d stale startup input frames", totalDrained);
    }
}

oboe::DataCallbackResult OboeAudioEngine::onAudioReady(
    oboe::AudioStream* oboeStream,
    void* audioData,
    int32_t numFrames
) {
    auto* outFloat = static_cast<float*>(audioData);
    const int32_t totalOutSamples = numFrames * outputChannelCount_;

    if (!isEngineActive_.load(std::memory_order_acquire) || !inputStream_) {
        std::fill_n(outFloat, totalOutSamples, 0.0f);
        return oboe::DataCallbackResult::Continue;
    }

    const int32_t framesToProcess = std::min<int32_t>(numFrames, static_cast<int32_t>(inputScratch_.size()));

    // Discard initial buffered silence/pop during the first couple callbacks
    int32_t skips = startupSkipCallbacks_.load(std::memory_order_relaxed);
    if (skips > 0) {
        startupSkipCallbacks_.store(skips - 1, std::memory_order_relaxed);
        drainInputStream();
        std::fill_n(outFloat, totalOutSamples, 0.0f);
        return oboe::DataCallbackResult::Continue;
    }

    if (needsInputDrain_.exchange(false, std::memory_order_relaxed)) {
        drainInputStream();
    }

    // Non-blocking read from mic input stream
    auto readResult = inputStream_->read(inputScratch_.data(), framesToProcess, 0);
    int32_t framesRead = 0;
    if (readResult) {
        framesRead = readResult.value();
    } else {
        telemetry_.xrunCount.fetch_add(1, std::memory_order_relaxed);
    }

    if (framesRead < framesToProcess) {
        std::fill(inputScratch_.begin() + framesRead, inputScratch_.begin() + framesToProcess, 0.0f);
        if (framesRead == 0) {
            telemetry_.xrunCount.fetch_add(1, std::memory_order_relaxed);
        }
    }

    // Run real-time lock-free DSP chain into mono dspScratch_
    dspPipeline_.processBlock(
        inputScratch_.data(),
        dspScratch_.data(),
        framesToProcess,
        params_,
        telemetry_,
        &recordingRing_,
        isRecording_.load(std::memory_order_relaxed)
    );

    // Copy mono processed output to output channels (Mono or Stereo L/R)
    if (outputChannelCount_ == 1) {
        std::memcpy(outFloat, dspScratch_.data(), static_cast<size_t>(framesToProcess) * sizeof(float));
        if (framesToProcess < numFrames) {
            std::fill(outFloat + framesToProcess, outFloat + numFrames, 0.0f);
        }
    } else {
        for (int32_t i = 0; i < framesToProcess; ++i) {
            const float s = dspScratch_[i];
            for (int32_t ch = 0; ch < outputChannelCount_; ++ch) {
                outFloat[i * outputChannelCount_ + ch] = s;
            }
        }
        if (framesToProcess < numFrames) {
            std::fill(outFloat + framesToProcess * outputChannelCount_, outFloat + totalOutSamples, 0.0f);
        }
    }

    // Track output xruns
    auto xruns = oboeStream->getXRunCount();
    if (xruns) {
        telemetry_.xrunCount.store(xruns.value(), std::memory_order_relaxed);
    }

    return oboe::DataCallbackResult::Continue;
}

void OboeAudioEngine::onErrorBeforeClose(oboe::AudioStream* /*oboeStream*/, oboe::Result error) {
    LOGW("Oboe stream error before close: %s", oboe::convertToText(error));
}

void OboeAudioEngine::onErrorAfterClose(oboe::AudioStream* /*oboeStream*/, oboe::Result error) {
    LOGW("Oboe stream error after close (%s); scheduling safe restart", oboe::convertToText(error));
    if (isEngineActive_.load() && error == oboe::Result::ErrorDisconnected) {
        scheduleRestart();
    } else {
        telemetry_.isRunning.store(false);
    }
}

void OboeAudioEngine::scheduleRestart() {
    const uint64_t expectedGen = streamGeneration_.load();
    std::thread([this, expectedGen]() {
        std::lock_guard<std::mutex> lock(streamMutex_);
        if (!isEngineActive_.load() || streamGeneration_.load() != expectedGen) {
            return;
        }
        closeStreamsLocked();
        const int32_t res = openStreamsLocked(lastPreferredSampleRate_);
        telemetry_.isRunning.store(res == 0);
        if (res != 0) {
            isEngineActive_.store(false);
            LOGE("Stream auto-restart failed with code %d", res);
        }
    }).detach();
}

void OboeAudioEngine::setEffect(int32_t effectId) {
    params_.effectId.store(effectId, std::memory_order_relaxed);
}

void OboeAudioEngine::setIntensity(float intensity) {
    params_.intensity.store(intensity, std::memory_order_relaxed);
}

void OboeAudioEngine::setMicGain(float gain) {
    params_.micGain.store(gain, std::memory_order_relaxed);
}

void OboeAudioEngine::setEchoDelayMs(float delayMs) {
    params_.echoDelayMs.store(delayMs, std::memory_order_relaxed);
}

void OboeAudioEngine::setEchoFeedback(float feedback) {
    params_.echoFeedback.store(feedback, std::memory_order_relaxed);
}

void OboeAudioEngine::setEchoOverlay(bool enabled) {
    params_.echoOverlay.store(enabled, std::memory_order_relaxed);
}

void OboeAudioEngine::setMonitoringEnabled(bool enabled) {
    params_.monitoringEnabled.store(enabled, std::memory_order_relaxed);
}

void OboeAudioEngine::setRecordingEnabled(bool enabled) {
    if (enabled) {
        recordingRing_.reset();
    }
    isRecording_.store(enabled, std::memory_order_release);
}

size_t OboeAudioEngine::readRecordedPcm(float* dest, size_t maxSamples) {
    return recordingRing_.read(dest, maxSamples);
}

} // namespace khan
