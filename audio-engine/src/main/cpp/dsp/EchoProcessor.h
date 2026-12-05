#pragma once

#include <algorithm>
#include <cmath>
#include <cstddef>
#include <vector>

namespace khan::dsp {

/**
 * Feedback echo / delay processor with parameter smoothing and feedback LP damping.
 */
class EchoProcessor {
public:
    void prepare(float sampleRate) {
        sampleRate_ = std::max(8000.0f, sampleRate);
        // Support up to 1.0 second of delay cleanly at any supported sample rate
        maxDelaySamples_ = static_cast<size_t>(sampleRate_ * 1.0f) + 16;
        buffer_.assign(maxDelaySamples_, 0.0f);
        // One-pole LP coefficient around 4.5 kHz in feedback loop
        const float fc = 4500.0f;
        const float x = std::exp(-6.2831853f * fc / sampleRate_);
        lpCoeff_ = 1.0f - x;
        reset();
    }

    void reset() {
        std::fill(buffer_.begin(), buffer_.end(), 0.0f);
        writePos_ = 0;
        smoothedDelaySamples_ = sampleRate_ * 0.25f;
        lpState_ = 0.0f;
    }

    inline float process(float dry, float delayMs, float feedback, float wetMix) {
        if (buffer_.empty() || wetMix <= 0.001f) {
            return dry;
        }

        const float targetDelay = std::clamp(
            delayMs * 0.001f * sampleRate_,
            8.0f,
            static_cast<float>(maxDelaySamples_ - 4)
        );
        // Smooth delay time changes to avoid pitch jumps / zipper noise
        smoothedDelaySamples_ += 0.0015f * (targetDelay - smoothedDelaySamples_);

        const float readPosF = static_cast<float>(writePos_) - smoothedDelaySamples_;
        float wrapped = readPosF;
        const float bufSizeF = static_cast<float>(maxDelaySamples_);
        if (wrapped < 0.0f) wrapped += bufSizeF;

        const size_t idx0 = static_cast<size_t>(wrapped) % maxDelaySamples_;
        const size_t idx1 = (idx0 + 1) % maxDelaySamples_;
        const float frac = wrapped - std::floor(wrapped);
        const float delayed = buffer_[idx0] + frac * (buffer_[idx1] - buffer_[idx0]);

        // Damped feedback prevents harsh high-frequency ringing
        lpState_ += lpCoeff_ * (delayed - lpState_);
        if (std::fabs(lpState_) < 1e-18f) lpState_ = 0.0f;

        const float clampedFeedback = std::clamp(feedback, 0.0f, 0.85f);
        buffer_[writePos_] = std::clamp(dry + lpState_ * clampedFeedback, -1.5f, 1.5f);
        writePos_ = (writePos_ + 1) % maxDelaySamples_;

        return dry + delayed * std::clamp(wetMix, 0.0f, 1.0f);
    }

private:
    std::vector<float> buffer_;
    size_t maxDelaySamples_ = 0;
    size_t writePos_ = 0;
    float sampleRate_ = 48000.0f;
    float smoothedDelaySamples_ = 12000.0f;
    float lpState_ = 0.0f;
    float lpCoeff_ = 0.45f;
};

} // namespace khan::dsp
