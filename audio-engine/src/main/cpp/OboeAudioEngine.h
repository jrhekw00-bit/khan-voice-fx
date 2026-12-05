#pragma once

#include <oboe/Oboe.h>
#include "dsp/DspTypes.h"
#include "dsp/VoiceDspPipeline.h"

#include <atomic>
#include <cstddef>
#include <cstdint>
#include <memory>
#include <mutex>
#include <vector>

namespace khan {

class OboeAudioEngine : public oboe::AudioStreamDataCallback,
                        public oboe::AudioStreamErrorCallback {
public:
    OboeAudioEngine();
    ~OboeAudioEngine() override;

    /**
     * Starts full-duplex Oboe input + output streams.
     * Returns 0 on success, or negative Oboe Result code on failure.
     */
    int32_t start(int32_t preferredSampleRate = 0);
    void stop();

    void setEffect(int32_t effectId);
    void setIntensity(float intensity);
    void setMicGain(float gain);
    void setEchoDelayMs(float delayMs);
    void setEchoFeedback(float feedback);
    void setEchoOverlay(bool enabled);
    void setMonitoringEnabled(bool enabled);

    void setRecordingEnabled(bool enabled);
    size_t readRecordedPcm(float* dest, size_t maxSamples);

    const dsp::EngineTelemetry& telemetry() const { return telemetry_; }

    // oboe::AudioStreamDataCallback
    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream* oboeStream,
        void* audioData,
        int32_t numFrames
    ) override;

    // oboe::AudioStreamErrorCallback
    void onErrorBeforeClose(oboe::AudioStream* oboeStream, oboe::Result error) override;
    void onErrorAfterClose(oboe::AudioStream* oboeStream, oboe::Result error) override;

private:
    int32_t openStreamsLocked(int32_t preferredSampleRate);
    void closeStreamsLocked();
    void drainInputStream();
    void scheduleRestart();

    std::mutex streamMutex_;
    std::shared_ptr<oboe::AudioStream> outputStream_;
    std::shared_ptr<oboe::AudioStream> inputStream_;

    dsp::DspParameters params_;
    dsp::EngineTelemetry telemetry_;
    dsp::VoiceDspPipeline dspPipeline_;
    dsp::LockFreePcmRingBuffer recordingRing_;

    std::vector<float> inputScratch_;
    std::vector<float> dspScratch_;

    std::atomic<bool> isEngineActive_{false};
    std::atomic<bool> isRecording_{false};
    std::atomic<bool> needsInputDrain_{true};
    std::atomic<int32_t> startupSkipCallbacks_{0};
    std::atomic<uint64_t> streamGeneration_{0};
    int32_t lastPreferredSampleRate_{0};
    int32_t outputChannelCount_{1};
};

} // namespace khan
