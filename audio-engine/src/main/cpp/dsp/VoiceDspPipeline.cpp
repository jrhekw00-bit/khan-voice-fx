#include "VoiceDspPipeline.h"

#include <algorithm>
#include <cmath>

namespace khan::dsp {

namespace {
constexpr float kTwoPi = 6.28318530717958647692f;
} // namespace

void VoiceDspPipeline::prepare(float sampleRate) {
    sampleRate_ = std::max(8000.0f, sampleRate);

    dcBlocker_.setHighPass(sampleRate_, 70.0f, 0.7071f);
    toneLowShelf_.setLowShelf(sampleRate_, 160.0f, 0.0f);
    toneHighShelf_.setHighShelf(sampleRate_, 2600.0f, 0.0f);
    tonePresence_.setPeaking(sampleRate_, 2400.0f, 1.0f, 0.0f);
    bassSubFilter_.setLowPass(sampleRate_, 150.0f, 0.7071f);

    pitchShifter_.prepare(sampleRate_);
    echoProcessor_.prepare(sampleRate_);
    limiter_.prepare(sampleRate_);

    // ~8 ms comb resonator for metallic robot sheen
    const size_t combSize = std::max<size_t>(64, static_cast<size_t>(sampleRate_ * 0.008f));
    robotCombBuffer_.assign(combSize, 0.0f);

    lastIntensity_ = -1.0f;
    reset();
}

void VoiceDspPipeline::reset() {
    dcBlocker_.reset();
    toneLowShelf_.reset();
    toneHighShelf_.reset();
    tonePresence_.reset();
    bassSubFilter_.reset();
    pitchShifter_.reset();
    echoProcessor_.reset();
    limiter_.reset();
    std::fill(robotCombBuffer_.begin(), robotCombBuffer_.end(), 0.0f);
    robotCombPos_ = 0;
    robotPhase_ = 0.0f;
    monsterPhase_ = 0.0f;
    smoothedGain_ = 1.0f;
}

void VoiceDspPipeline::updateFilterCoefficientsIfNeeded(VoiceEffectId effect, float intensity) {
    if (effect == lastEffect_ && std::fabs(intensity - lastIntensity_) < 0.005f) {
        return;
    }
    if (effect != lastEffect_) {
        pitchShifter_.reset();
        echoProcessor_.reset();
    }
    lastEffect_ = effect;
    lastIntensity_ = intensity;

    switch (effect) {
        case VoiceEffectId::LOUD:
            toneLowShelf_.setLowShelf(sampleRate_, 150.0f, 1.5f * intensity);
            tonePresence_.setPeaking(sampleRate_, 2400.0f, 0.9f, 4.5f * intensity);
            toneHighShelf_.setHighShelf(sampleRate_, 4200.0f, 2.0f * intensity);
            break;
        case VoiceEffectId::ROBOT:
            toneLowShelf_.setLowShelf(sampleRate_, 220.0f, -4.0f * intensity);
            tonePresence_.setPeaking(sampleRate_, 1400.0f, 1.2f, 3.5f * intensity);
            toneHighShelf_.setHighShelf(sampleRate_, 3600.0f, -2.5f);
            break;
        case VoiceEffectId::DEEP:
            toneLowShelf_.setLowShelf(sampleRate_, 170.0f, 4.5f * intensity);
            tonePresence_.setPeaking(sampleRate_, 1800.0f, 0.8f, 1.5f);
            toneHighShelf_.setHighShelf(sampleRate_, 3500.0f, -1.5f * intensity);
            break;
        case VoiceEffectId::MONSTER:
            toneLowShelf_.setLowShelf(sampleRate_, 145.0f, 6.5f * intensity);
            tonePresence_.setPeaking(sampleRate_, 950.0f, 1.0f, 2.5f * intensity);
            toneHighShelf_.setHighShelf(sampleRate_, 3000.0f, -3.5f * intensity);
            break;
        case VoiceEffectId::BABY:
            toneLowShelf_.setLowShelf(sampleRate_, 220.0f, -5.0f * intensity);
            tonePresence_.setPeaking(sampleRate_, 2600.0f, 0.9f, 3.5f * intensity);
            toneHighShelf_.setHighShelf(sampleRate_, 3200.0f, 3.0f * intensity);
            break;
        case VoiceEffectId::BASS_BOOST:
            toneLowShelf_.setLowShelf(sampleRate_, 120.0f, 10.5f * intensity, 0.9f);
            tonePresence_.setPeaking(sampleRate_, 220.0f, 0.85f, 3.0f * intensity);
            toneHighShelf_.setHighShelf(sampleRate_, 3800.0f, 0.5f);
            break;
        case VoiceEffectId::NORMAL:
        case VoiceEffectId::ECHO:
        default:
            toneLowShelf_.setLowShelf(sampleRate_, 160.0f, 0.0f);
            tonePresence_.setPeaking(sampleRate_, 2400.0f, 1.0f, 0.0f);
            toneHighShelf_.setHighShelf(sampleRate_, 3200.0f, 0.0f);
            break;
    }
}

void VoiceDspPipeline::processBlock(
    const float* input,
    float* output,
    int32_t numFrames,
    const DspParameters& params,
    EngineTelemetry& telemetry,
    LockFreePcmRingBuffer* recordingRing,
    bool isRecording
) {
    if (numFrames <= 0 || input == nullptr || output == nullptr) {
        return;
    }

    const auto effect = static_cast<VoiceEffectId>(
        std::clamp(params.effectId.load(std::memory_order_relaxed), 0, 7)
    );
    const float intensity = std::clamp(params.intensity.load(std::memory_order_relaxed), 0.0f, 1.0f);
    const float targetGain = std::clamp(params.micGain.load(std::memory_order_relaxed), 0.1f, 3.5f);
    const float echoDelayMs = std::clamp(params.echoDelayMs.load(std::memory_order_relaxed), 50.0f, 750.0f);
    const float echoFeedback = std::clamp(params.echoFeedback.load(std::memory_order_relaxed), 0.0f, 0.85f);
    const bool echoOverlay = params.echoOverlay.load(std::memory_order_relaxed);
    const float targetMonitor = params.monitoringEnabled.load(std::memory_order_relaxed) ? 1.0f : 0.0f;

    updateFilterCoefficientsIfNeeded(effect, intensity);

    const float robotFreq = 58.0f + 52.0f * intensity;
    const float robotPhaseInc = kTwoPi * robotFreq / sampleRate_;
    const float monsterFreq = 28.0f + 10.0f * intensity;
    const float monsterPhaseInc = kTwoPi * monsterFreq / sampleRate_;

    float inPeak = 0.0f;
    float outPeak = 0.0f;

    for (int32_t i = 0; i < numFrames; ++i) {
        // 1. DC/rumble removal + smooth mic gain
        const float cleanIn = dcBlocker_.process(input[i]);
        inPeak = std::max(inPeak, std::fabs(cleanIn));

        smoothedGain_ += 0.003f * (targetGain - smoothedGain_);
        float x = cleanIn * smoothedGain_;

        // 2. Effect stage
        switch (effect) {
            case VoiceEffectId::NORMAL: {
                // Transparent pass-through
                break;
            }

            case VoiceEffectId::LOUD: {
                const float boost = 1.0f + 1.85f * intensity;
                x = toneLowShelf_.process(x);
                x = tonePresence_.process(x);
                x = toneHighShelf_.process(x);
                // Smooth soft-saturation adds perceived loudness without harsh clipping
                const float drive = 1.0f + 1.4f * intensity;
                x = std::tanh(x * boost * drive) / std::tanh(drive);
                break;
            }

            case VoiceEffectId::ECHO: {
                const float echoWet = 0.20f + 0.72f * intensity;
                x = echoProcessor_.process(x, echoDelayMs, echoFeedback, echoWet);
                break;
            }

            case VoiceEffectId::ROBOT: {
                const float dry = x;
                // Carrier ring modulator with rich odd-harmonic metallic texture
                const float carrier = std::sin(robotPhase_) + 0.30f * std::sin(2.0f * robotPhase_);
                robotPhase_ += robotPhaseInc;
                if (robotPhase_ >= kTwoPi) robotPhase_ -= kTwoPi;

                float mod = x * carrier * 1.35f;
                // Short metallic comb feedback
                if (!robotCombBuffer_.empty()) {
                    const float delayed = robotCombBuffer_[robotCombPos_];
                    const float combOut = mod + 0.48f * delayed;
                    robotCombBuffer_[robotCombPos_] = std::clamp(combOut, -1.5f, 1.5f);
                    robotCombPos_ = (robotCombPos_ + 1) % robotCombBuffer_.size();
                    mod = 0.65f * mod + 0.35f * combOut;
                }
                mod = toneLowShelf_.process(mod);
                mod = tonePresence_.process(mod);
                mod = toneHighShelf_.process(mod);

                const float wet = 0.35f + 0.65f * intensity;
                x = dry * (1.0f - wet) + mod * wet;
                break;
            }

            case VoiceEffectId::DEEP: {
                // -2.5 to -6.2 semitones down
                const float pitchRatio = 1.0f - (0.14f + 0.16f * intensity);
                x = pitchShifter_.process(x, pitchRatio);
                x = toneLowShelf_.process(x);
                x = tonePresence_.process(x);
                x = toneHighShelf_.process(x);
                break;
            }

            case VoiceEffectId::MONSTER: {
                // Deep pitch shift (-4.8 to -9.4 semitones) + low growl modulation + warmth
                const float pitchRatio = 1.0f - (0.24f + 0.18f * intensity);
                float shifted = pitchShifter_.process(x, pitchRatio);

                const float growl = 1.0f - (0.35f * intensity) * (0.5f + 0.5f * std::sin(monsterPhase_));
                monsterPhase_ += monsterPhaseInc;
                if (monsterPhase_ >= kTwoPi) monsterPhase_ -= kTwoPi;

                shifted *= growl;
                shifted = toneLowShelf_.process(shifted);
                shifted = tonePresence_.process(shifted);
                shifted = toneHighShelf_.process(shifted);
                // Subtle warm drive + cavern tail
                shifted = std::tanh(shifted * (1.15f + 0.65f * intensity));
                x = echoProcessor_.process(shifted, 68.0f, 0.20f, 0.16f * intensity);
                break;
            }

            case VoiceEffectId::BABY: {
                // +3.5 to +7.7 semitones up + bright vocal shaping
                const float pitchRatio = 1.0f + (0.22f + 0.34f * intensity);
                x = pitchShifter_.process(x, pitchRatio);
                x = toneLowShelf_.process(x);
                x = tonePresence_.process(x);
                x = toneHighShelf_.process(x);
                break;
            }

            case VoiceEffectId::BASS_BOOST: {
                const float sub = bassSubFilter_.process(x);
                const float harmonics = 0.22f * intensity * std::tanh(sub * 2.8f);
                x = toneLowShelf_.process(x + harmonics);
                x = tonePresence_.process(x);
                x = toneHighShelf_.process(x);
                break;
            }
        }

        // 3. Optional Echo Layer on non-Echo, non-Monster effects
        if (echoOverlay && effect != VoiceEffectId::ECHO && effect != VoiceEffectId::MONSTER) {
            x = echoProcessor_.process(x, echoDelayMs, echoFeedback, 0.38f);
        }

        // 4. Protective soft limiter (always active to prevent clipping distortion)
        const float processed = limiter_.process(x, 0.85f);
        outPeak = std::max(outPeak, std::fabs(processed));

        // 5. Write processed sample to WAV recording buffer even if live monitoring is muted
        if (isRecording && recordingRing != nullptr) {
            recordingRing->write(&processed, 1);
        }

        // 6. Smooth monitoring mute/unmute ramp
        smoothedMonitor_ += 0.005f * (targetMonitor - smoothedMonitor_);
        output[i] = processed * smoothedMonitor_;
    }

    // Update atomic UI telemetry (lock-free)
    telemetry.inputPeak.store(inPeak, std::memory_order_relaxed);
    telemetry.outputPeak.store(outPeak, std::memory_order_relaxed);
    telemetry.gainReductionDb.store(limiter_.consumeBlockGainReductionDb(), std::memory_order_relaxed);
    telemetry.clippingProtected.store(limiter_.consumeBlockClipped(), std::memory_order_relaxed);
}

} // namespace khan::dsp
