package com.khanvoicefx.app

import com.khanvoicefx.app.ui.VoiceFxUiState
import com.khanvoicefx.audio.VoiceEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class VoiceFxStateTest {

    @Test
    fun `default ui state starts cleanly in standby with NORMAL voice`() {
        val state = VoiceFxUiState()
        assertFalse(state.isEngineActive)
        assertFalse(state.isRecordingClip)
        assertEquals(VoiceEffect.NORMAL, state.config.effect)
    }
}
