#pragma once

#include <algorithm>
#include <cmath>
#include <cstddef>
#include <cstdint>
#include <vector>

namespace khan::dsp {

/**
 * Real-time low-latency dual-tap Hann-windowed delay-line pitch shifter.
 * Zero FFT latency, zero heap allocations in process().
 */
class DelayLinePitchShifter {
public:
    void prepare(float sampleRate) {
        sampleRate_ = std::max(8000.0f, sampleRate);
        // 24 ms grain window balances smooth speech pitch shifting with low latency
        windowSamples_ = std::max(256.0f, sampleRate_ * 0.024f);
        const size_t required = static_cast<size_t>(windowSamples_ * 4.0f) + 256;
        bufferSize_ = nextPowerOfTwo(required);
        bufferMask_ = bufferSize_ - 1;
        buffer_.assign(bufferSize_, 0.0f);
        reset();
    }

    void reset() {
        std::fill(buffer_.begin(), buffer_.end(), 0.0f);
        writePos_ = 0;
        phase_ = 0.0f;
    }

    inline float process(float input, float pitchRatio) {
        if (buffer_.empty()) return input;
        const float ratio = std::clamp(pitchRatio, 0.50f, 1.85f);

        buffer_[writePos_] = input;

        // If pitch ratio is essentially 1.0, skip modulation artifacts
        if (std::fabs(ratio - 1.0f) < 0.005f) {
            writePos_ = (writePos_ + 1) & bufferMask_;
            return input;
        }

        const float phase0 = phase_;
        float phase1 = phase0 + 0.5f;
        if (phase1 >= 1.0f) phase1 -= 1.0f;

        const float delay0 = phase0 * windowSamples_ + 2.0f;
        const float delay1 = phase1 * windowSamples_ + 2.0f;

        const float sample0 = readInterpolated(delay0);
        const float sample1 = readInterpolated(delay1);

        const float win0 = 0.5f * (1.0f - std::cos(kTwoPi * phase0));
        const float win1 = 0.5f * (1.0f - std::cos(kTwoPi * phase1));

        // Advance phase so read pointer tracks pitchRatio relative to write pointer
        const float phaseInc = (1.0f - ratio) / windowSamples_;
        phase_ += phaseInc;
        while (phase_ >= 1.0f) phase_ -= 1.0f;
        while (phase_ < 0.0f) phase_ += 1.0f;

        writePos_ = (writePos_ + 1) & bufferMask_;
        return sample0 * win0 + sample1 * win1;
    }

private:
    static constexpr float kTwoPi = 6.28318530717958647692f;

    static size_t nextPowerOfTwo(size_t n) {
        size_t p = 1;
        while (p < n) p <<= 1;
        return p;
    }

    inline float readInterpolated(float delaySamples) const {
        const float fIndex = static_cast<float>(writePos_) - delaySamples;
        const int32_t idx0 = static_cast<int32_t>(std::floor(fIndex));
        const float frac = fIndex - static_cast<float>(idx0);

        const size_t i0 = static_cast<size_t>(idx0) & bufferMask_;
        const size_t i1 = (i0 + 1) & bufferMask_;
        return buffer_[i0] + frac * (buffer_[i1] - buffer_[i0]);
    }

    std::vector<float> buffer_;
    size_t bufferSize_ = 0;
    size_t bufferMask_ = 0;
    size_t writePos_ = 0;
    float sampleRate_ = 48000.0f;
    float windowSamples_ = 1152.0f;
    float phase_ = 0.0f;
};

} // namespace khan::dsp
