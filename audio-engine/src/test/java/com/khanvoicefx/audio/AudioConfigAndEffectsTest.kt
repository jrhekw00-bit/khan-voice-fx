package com.khanvoicefx.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioConfigAndEffectsTest {

    @Test
    fun `all eight voice effects have unique sequential native ids`() {
        val effects = VoiceEffect.entries
        assertEquals(8, effects.size)
        val ids = effects.map { it.nativeId }
        assertEquals((0..7).toList(), ids)
    }

    @Test
    fun `fromId resolves every valid id and falls back to NORMAL`() {
        VoiceEffect.entries.forEach { effect ->
            assertEquals(effect, VoiceEffect.fromId(effect.nativeId))
        }
        assertEquals(VoiceEffect.NORMAL, VoiceEffect.fromId(-1))
        assertEquals(VoiceEffect.NORMAL, VoiceEffect.fromId(99))
    }

    @Test
    fun `audio config clamping keeps gain intensity delay and feedback safe`() {
        val extremeHigh = AudioConfig(
            intensity = 4.0f,
            micGain = 10.0f,
            echoDelayMs = 2000f,
            echoFeedback = 0.99f
        ).clamped()

        assertEquals(1.0f, extremeHigh.intensity, 0.0001f)
        assertEquals(3.0f, extremeHigh.micGain, 0.0001f)
        assertEquals(750f, extremeHigh.echoDelayMs, 0.0001f)
        assertEquals(0.85f, extremeHigh.echoFeedback, 0.0001f)

        val extremeLow = AudioConfig(
            intensity = -2.0f,
            micGain = -1.0f,
            echoDelayMs = 5f,
            echoFeedback = -0.5f
        ).clamped()

        assertEquals(0.0f, extremeLow.intensity, 0.0001f)
        assertEquals(0.2f, extremeLow.micGain, 0.0001f)
        assertEquals(50f, extremeLow.echoDelayMs, 0.0001f)
        assertEquals(0.0f, extremeLow.echoFeedback, 0.0001f)
        assertTrue(extremeHigh.echoFeedback <= 0.85f)
    }
}
