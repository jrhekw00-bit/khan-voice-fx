package com.khanvoicefx.audio

/**
 * Supported real-time voice effects. Ordinal/id matches khan::dsp::VoiceEffectId in C++.
 */
enum class VoiceEffect(
    val nativeId: Int,
    val displayName: String,
    val subtitle: String,
    val defaultIntensity: Float
) {
    NORMAL(0, "Normal Voice", "Clean studio pass-through", 0.50f),
    LOUD(1, "Loud Voice", "Broadcast presence & boost", 0.75f),
    ECHO(2, "Echo Voice", "Tunable spatial delay", 0.75f),
    ROBOT(3, "Robot Voice", "Metallic ring & comb synth", 0.80f),
    DEEP(4, "Deep Voice", "Lowered resonant vocal tone", 0.75f),
    MONSTER(5, "Monster Voice", "Sub-octave growl & cavern", 0.85f),
    BABY(6, "Baby Voice", "Bright high-pitched shift", 0.80f),
    BASS_BOOST(7, "Bass Boost", "Punchy low-end warmth", 0.80f);

    companion object {
        fun fromId(id: Int): VoiceEffect = entries.firstOrNull { it.nativeId == id } ?: NORMAL
    }
}
