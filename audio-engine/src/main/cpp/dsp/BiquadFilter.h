#pragma once

#include <cmath>
#include <algorithm>

namespace khan::dsp {

/**
 * Lightweight 2nd-order Biquad IIR filter (Audio EQ Cookbook).
 * Real-time safe: no heap allocations, denormal protection included.
 */
class BiquadFilter {
public:
    void reset() {
        z1_ = 0.0f;
        z2_ = 0.0f;
    }

    void setHighPass(float sampleRate, float freqHz, float q = 0.7071f) {
        const float w0 = kTwoPi * clampFreq(freqHz, sampleRate) / sampleRate;
        const float cosW0 = std::cos(w0);
        const float alpha = std::sin(w0) / (2.0f * q);

        const float a0 = 1.0f + alpha;
        b0_ = ((1.0f + cosW0) * 0.5f) / a0;
        b1_ = (-(1.0f + cosW0)) / a0;
        b2_ = ((1.0f + cosW0) * 0.5f) / a0;
        a1_ = (-2.0f * cosW0) / a0;
        a2_ = (1.0f - alpha) / a0;
    }

    void setLowPass(float sampleRate, float freqHz, float q = 0.7071f) {
        const float w0 = kTwoPi * clampFreq(freqHz, sampleRate) / sampleRate;
        const float cosW0 = std::cos(w0);
        const float alpha = std::sin(w0) / (2.0f * q);

        const float a0 = 1.0f + alpha;
        b0_ = ((1.0f - cosW0) * 0.5f) / a0;
        b1_ = (1.0f - cosW0) / a0;
        b2_ = ((1.0f - cosW0) * 0.5f) / a0;
        a1_ = (-2.0f * cosW0) / a0;
        a2_ = (1.0f - alpha) / a0;
    }

    void setLowShelf(float sampleRate, float freqHz, float gainDb, float slope = 0.85f) {
        const float a = std::pow(10.0f, gainDb / 40.0f);
        const float w0 = kTwoPi * clampFreq(freqHz, sampleRate) / sampleRate;
        const float cosW0 = std::cos(w0);
        const float sinW0 = std::sin(w0);
        const float alpha = sinW0 * 0.5f * std::sqrt((a + 1.0f / a) * (1.0f / slope - 1.0f) + 2.0f);
        const float twoSqrtAAlpha = 2.0f * std::sqrt(a) * alpha;

        const float a0 = (a + 1.0f) + (a - 1.0f) * cosW0 + twoSqrtAAlpha;
        b0_ = (a * ((a + 1.0f) - (a - 1.0f) * cosW0 + twoSqrtAAlpha)) / a0;
        b1_ = (2.0f * a * ((a - 1.0f) - (a + 1.0f) * cosW0)) / a0;
        b2_ = (a * ((a + 1.0f) - (a - 1.0f) * cosW0 - twoSqrtAAlpha)) / a0;
        a1_ = (-2.0f * ((a - 1.0f) + (a + 1.0f) * cosW0)) / a0;
        a2_ = ((a + 1.0f) + (a - 1.0f) * cosW0 - twoSqrtAAlpha) / a0;
    }

    void setHighShelf(float sampleRate, float freqHz, float gainDb, float slope = 0.85f) {
        const float a = std::pow(10.0f, gainDb / 40.0f);
        const float w0 = kTwoPi * clampFreq(freqHz, sampleRate) / sampleRate;
        const float cosW0 = std::cos(w0);
        const float sinW0 = std::sin(w0);
        const float alpha = sinW0 * 0.5f * std::sqrt((a + 1.0f / a) * (1.0f / slope - 1.0f) + 2.0f);
        const float twoSqrtAAlpha = 2.0f * std::sqrt(a) * alpha;

        const float a0 = (a + 1.0f) - (a - 1.0f) * cosW0 + twoSqrtAAlpha;
        b0_ = (a * ((a + 1.0f) + (a - 1.0f) * cosW0 + twoSqrtAAlpha)) / a0;
        b1_ = (-2.0f * a * ((a - 1.0f) + (a + 1.0f) * cosW0)) / a0;
        b2_ = (a * ((a + 1.0f) + (a - 1.0f) * cosW0 - twoSqrtAAlpha)) / a0;
        a1_ = (2.0f * ((a - 1.0f) - (a + 1.0f) * cosW0)) / a0;
        a2_ = ((a + 1.0f) - (a - 1.0f) * cosW0 - twoSqrtAAlpha) / a0;
    }

    void setPeaking(float sampleRate, float freqHz, float q, float gainDb) {
        const float a = std::pow(10.0f, gainDb / 40.0f);
        const float w0 = kTwoPi * clampFreq(freqHz, sampleRate) / sampleRate;
        const float cosW0 = std::cos(w0);
        const float alpha = std::sin(w0) / (2.0f * std::max(0.1f, q));

        const float a0 = 1.0f + alpha / a;
        b0_ = (1.0f + alpha * a) / a0;
        b1_ = (-2.0f * cosW0) / a0;
        b2_ = (1.0f - alpha * a) / a0;
        a1_ = (-2.0f * cosW0) / a0;
        a2_ = (1.0f - alpha / a) / a0;
    }

    inline float process(float x) {
        // Transposed Direct Form II for good numerical stability in float32
        float y = b0_ * x + z1_;
        z1_ = b1_ * x - a1_ * y + z2_;
        z2_ = b2_ * x - a2_ * y;
        // Denormal flush
        if (std::fabs(z1_) < 1e-18f) z1_ = 0.0f;
        if (std::fabs(z2_) < 1e-18f) z2_ = 0.0f;
        return y;
    }

private:
    static constexpr float kTwoPi = 6.28318530717958647692f;

    static float clampFreq(float freqHz, float sampleRate) {
        return std::clamp(freqHz, 15.0f, sampleRate * 0.45f);
    }

    float b0_ = 1.0f, b1_ = 0.0f, b2_ = 0.0f;
    float a1_ = 0.0f, a2_ = 0.0f;
    float z1_ = 0.0f, z2_ = 0.0f;
};

} // namespace khan::dsp
