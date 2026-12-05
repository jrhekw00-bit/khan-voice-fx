package com.khanvoicefx.audio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavClipRecorderTest {

    @Test
    fun `buildWavHeaderBytes writes valid 44-byte RIFF PCM16 mono header`() {
        val sampleRate = 48000
        val pcmBytes = 96000L // 1 second of 16-bit mono audio

        val header = WavClipRecorder.buildWavHeaderBytes(sampleRate, pcmBytes)
        assertEquals(44, header.size)

        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val riff = ByteArray(4).also { bb.get(it) }.toString(Charsets.US_ASCII)
        val chunkSize = bb.int
        val wave = ByteArray(4).also { bb.get(it) }.toString(Charsets.US_ASCII)
        val fmt = ByteArray(4).also { bb.get(it) }.toString(Charsets.US_ASCII)
        val subchunk1Size = bb.int
        val audioFormat = bb.short
        val numChannels = bb.short
        val headerSampleRate = bb.int
        val byteRate = bb.int
        val blockAlign = bb.short
        val bitsPerSample = bb.short
        val dataId = ByteArray(4).also { bb.get(it) }.toString(Charsets.US_ASCII)
        val dataSize = bb.int

        assertEquals("RIFF", riff)
        assertEquals(pcmBytes.toInt() + 36, chunkSize)
        assertEquals("WAVE", wave)
        assertEquals("fmt ", fmt)
        assertEquals(16, subchunk1Size)
        assertEquals(1.toShort(), audioFormat)
        assertEquals(1.toShort(), numChannels)
        assertEquals(48000, headerSampleRate)
        assertEquals(96000, byteRate)
        assertEquals(2.toShort(), blockAlign)
        assertEquals(16.toShort(), bitsPerSample)
        assertEquals("data", dataId)
        assertEquals(96000, dataSize)
    }
}
