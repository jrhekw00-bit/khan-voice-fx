#pragma once

#include <algorithm>
#include <cmath>

namespace khan::dsp {

/**
 * Smooth envelope-following peak limiter + soft-clipping ceiling protection.
 * Prevents digital clipping distortion even at high microphone gain or Loud/Bass effects.
 */
class SoftLimiter {
public:
    void prepare(float sampleRate) {
        const float sr = std::max(8000.0f, sampleRate);
        attackCoeff_ = std::exp(-1.0f / (0.0008f * sr));  // 0.8 ms fast attack
        releaseCoeff_ = std::exp(-1.0f / (0.080f * sr));  // 80 ms smooth release
        reset();
    }

    void reset() {
        envelope_ = 0.0f;
        lastGainReductionDb_ = 0.0f;
        clippedInBlock_ = false;
    }

    inline float process(float sample, float threshold = 0.85f) {
        const float absIn = std::fabs(sample);
        if (absIn > envelope_) {
            envelope_ = attackCoeff_ * envelope_ + (1.0f - attackCoeff_) * absIn;
        } else {
            envelope_ = releaseCoeff_ * envelope_ + (1.0f - releaseCoeff_) * absIn;
        }

        float gain = 1.0f;
        if (envelope_ > threshold) {
            gain = threshold / (envelope_ + 1e-6f);
            clippedInBlock_ = true;
        }

        const float grDb = (gain < 0.999f) ? (-20.0f * std::log10(std::max(gain, 1e-4f))) : 0.0f;
        lastGainReductionDb_ = std::max(lastGainReductionDb_ * 0.995f, grDb);

        // Final soft saturation ceiling guarantees output stays strictly inside [-0.98, 0.98]
        const float limited = sample * gain;
        return 0.98f * std::tanh(limited / 0.98f);
    }

    float consumeBlockGainReductionDb() {
        const float val = lastGainReductionDb_;
        lastGainReductionDb_ *= 0.7f;
        return val;
    }

    bool consumeBlockClipped() {
        const bool wasClipped = clippedInBlock_;
        clippedInBlock_ = false;
        return wasClipped;
    }

private:
    float attackCoeff_ = 0.97f;
    float releaseCoeff_ = 0.9997f;
    float envelope_ = 0.0f;
    float lastGainReductionDb_ = 0.0f;
    bool clippedInBlock_ = false;
};

} // namespace khan::dsp
