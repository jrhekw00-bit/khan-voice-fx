#pragma once

#include "BiquadFilter.h"
#include "DelayLinePitchShifter.h"
#include "DspTypes.h"
#include "EchoProcessor.h"
#include "Limiter.h"

#include <vector>

namespace khan::dsp {

class VoiceDspPipeline {
public:
    void prepare(float sampleRate);
    void reset();

    void processBlock(
        const float* input,
        float* output,
        int32_t numFrames,
        const DspParameters& params,
        EngineTelemetry& telemetry,
        LockFreePcmRingBuffer* recordingRing,
        bool isRecording
    );

private:
    void updateFilterCoefficientsIfNeeded(VoiceEffectId effect, float intensity);

    float sampleRate_ = 48000.0f;
    float smoothedGain_ = 1.0f;
    float smoothedMonitor_ = 1.0f;

    // Oscillator & comb state for Robot / Monster
    float robotPhase_ = 0.0f;
    float monsterPhase_ = 0.0f;
    std::vector<float> robotCombBuffer_;
    size_t robotCombPos_ = 0;

    // Effect state tracking to avoid recalculating biquad coeffs on every block unnecessarily
    VoiceEffectId lastEffect_ = VoiceEffectId::NORMAL;
    float lastIntensity_ = -1.0f;

    BiquadFilter dcBlocker_;
    BiquadFilter toneLowShelf_;
    BiquadFilter toneHighShelf_;
    BiquadFilter tonePresence_;
    BiquadFilter bassSubFilter_;

    DelayLinePitchShifter pitchShifter_;
    EchoProcessor echoProcessor_;
    SoftLimiter limiter_;
};

} // namespace khan::dsp
