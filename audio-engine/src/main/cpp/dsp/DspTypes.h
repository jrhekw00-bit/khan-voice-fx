#pragma once

#include <atomic>
#include <cstddef>
#include <cstdint>
#include <vector>
#include <algorithm>

namespace khan::dsp {

enum class VoiceEffectId : int32_t {
    NORMAL = 0,
    LOUD = 1,
    ECHO = 2,
    ROBOT = 3,
    DEEP = 4,
    MONSTER = 5,
    BABY = 6,
    BASS_BOOST = 7
};

struct DspParameters {
    std::atomic<int32_t> effectId{static_cast<int32_t>(VoiceEffectId::NORMAL)};
    std::atomic<float> intensity{0.75f};       // 0.0 .. 1.0
    std::atomic<float> micGain{1.0f};          // 0.2 .. 3.0
    std::atomic<float> echoDelayMs{260.0f};    // 50.0 .. 750.0
    std::atomic<float> echoFeedback{0.42f};    // 0.0 .. 0.85
    std::atomic<bool> echoOverlay{false};      // Allow echo on non-Echo effects
    std::atomic<bool> monitoringEnabled{true}; // Headphone output enable
};

struct EngineTelemetry {
    std::atomic<float> inputPeak{0.0f};
    std::atomic<float> outputPeak{0.0f};
    std::atomic<float> gainReductionDb{0.0f};
    std::atomic<bool> clippingProtected{false};
    std::atomic<int32_t> sampleRate{48000};
    std::atomic<int32_t> framesPerBurst{192};
    std::atomic<float> estimatedLatencyMs{0.0f};
    std::atomic<int32_t> xrunCount{0};
    std::atomic<bool> isLowLatency{false};
    std::atomic<bool> isExclusive{false};
    std::atomic<bool> usingAAudio{false};
    std::atomic<bool> isRunning{false};
};

/**
 * Single-producer, single-consumer lock-free ring buffer for float PCM recording.
 * Producer: Oboe real-time audio callback.
 * Consumer: Kotlin/native WAV writer thread.
 */
class LockFreePcmRingBuffer {
public:
    explicit LockFreePcmRingBuffer(size_t capacitySamples = 48000 * 4)
        : buffer_(capacitySamples, 0.0f), capacity_(capacitySamples) {}

    void reset() {
        readIndex_.store(0, std::memory_order_relaxed);
        writeIndex_.store(0, std::memory_order_release);
    }

    size_t write(const float* data, size_t count) {
        const size_t r = readIndex_.load(std::memory_order_acquire);
        const size_t w = writeIndex_.load(std::memory_order_relaxed);
        const size_t available = capacity_ - 1 - ((w >= r) ? (w - r) : (capacity_ - r + w));
        const size_t toWrite = std::min(count, available);
        for (size_t i = 0; i < toWrite; ++i) {
            buffer_[(w + i) % capacity_] = data[i];
        }
        writeIndex_.store((w + toWrite) % capacity_, std::memory_order_release);
        return toWrite;
    }

    size_t read(float* dest, size_t maxCount) {
        const size_t w = writeIndex_.load(std::memory_order_acquire);
        const size_t r = readIndex_.load(std::memory_order_relaxed);
        const size_t available = (w >= r) ? (w - r) : (capacity_ - r + w);
        const size_t toRead = std::min(maxCount, available);
        for (size_t i = 0; i < toRead; ++i) {
            dest[i] = buffer_[(r + i) % capacity_];
        }
        readIndex_.store((r + toRead) % capacity_, std::memory_order_release);
        return toRead;
    }

private:
    std::vector<float> buffer_;
    const size_t capacity_;
    std::atomic<size_t> readIndex_{0};
    std::atomic<size_t> writeIndex_{0};
};

} // namespace khan::dsp
