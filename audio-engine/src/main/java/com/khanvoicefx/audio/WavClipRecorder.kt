package com.khanvoicefx.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Streams processed mono PCM16 samples from the native lock-free ring buffer into a standard WAV file.
 */
internal class WavClipRecorder {
    private var writerJob: Job? = null
    private var activeFile: File? = null
    private var totalPcmBytes: Long = 0L
    private var sampleRateHz: Int = 48000

    val isRecording: Boolean
        get() = writerJob?.isActive == true

    fun start(
        scope: CoroutineScope,
        outputFile: File,
        sampleRate: Int,
        enableNativeRecording: (Boolean) -> Unit,
        readPcm16: (ShortArray, Int) -> Int
    ) {
        if (isRecording) return
        outputFile.parentFile?.mkdirs()
        activeFile = outputFile
        sampleRateHz = sampleRate.coerceAtLeast(8000)
        totalPcmBytes = 0L

        enableNativeRecording(true)

        writerJob = scope.launch(Dispatchers.IO) {
            val buffer = ShortArray(4096)
            val byteBuffer = ByteBuffer.allocate(buffer.size * 2).order(ByteOrder.LITTLE_ENDIAN)

            RandomAccessFile(outputFile, "rw").use { raf ->
                raf.setLength(0L)
                raf.write(ByteArray(44)) // Reserve 44-byte RIFF/WAVE header

                try {
                    while (isActive) {
                        val readSamples = readPcm16(buffer, buffer.size)
                        if (readSamples > 0) {
                            byteBuffer.clear()
                            for (i in 0 until readSamples) {
                                byteBuffer.putShort(buffer[i])
                            }
                            raf.write(byteBuffer.array(), 0, readSamples * 2)
                            totalPcmBytes += readSamples * 2L
                        } else {
                            delay(15L)
                        }
                    }
                    // Drain final samples after cancellation requested
                    while (true) {
                        val readSamples = readPcm16(buffer, buffer.size)
                        if (readSamples <= 0) break
                        byteBuffer.clear()
                        for (i in 0 until readSamples) {
                            byteBuffer.putShort(buffer[i])
                        }
                        raf.write(byteBuffer.array(), 0, readSamples * 2)
                        totalPcmBytes += readSamples * 2L
                    }
                } finally {
                    writeWavHeader(raf, sampleRateHz, totalPcmBytes)
                }
            }
        }
    }

    suspend fun stop(enableNativeRecording: (Boolean) -> Unit): File? {
        enableNativeRecording(false)
        val job = writerJob
        writerJob = null
        if (job != null) {
            job.cancel()
            job.join()
        }
        return withContext(Dispatchers.IO) {
            val file = activeFile
            activeFile = null
            if (file != null && file.exists() && totalPcmBytes > 0L) file else null
        }
    }

    companion object {
        /**
         * Builds a standard 44-byte little-endian PCM16 mono WAV header.
         */
        fun buildWavHeaderBytes(sampleRate: Int, pcmDataBytes: Long): ByteArray {
            val channels = 1
            val bitsPerSample = 16
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = (channels * bitsPerSample / 8).toShort()
            val totalDataLen = (pcmDataBytes + 36L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            val dataLen = pcmDataBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

            return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(totalDataLen)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM subchunk size
                putShort(1.toShort()) // AudioFormat = 1 (PCM)
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign)
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataLen)
            }.array()
        }

        private fun writeWavHeader(raf: RandomAccessFile, sampleRate: Int, pcmDataBytes: Long) {
            raf.seek(0L)
            raf.write(buildWavHeaderBytes(sampleRate, pcmDataBytes))
        }
    }
}
