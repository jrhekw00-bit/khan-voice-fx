package com.khanvoicefx.app.audio

import android.media.MediaPlayer
import java.io.File

/**
 * Lightweight preview player for recorded processed WAV clips.
 */
class ClipPlayer {
    private var mediaPlayer: MediaPlayer? = null

    fun play(file: File, onComplete: () -> Unit, onError: (String) -> Unit) {
        stop()
        if (!file.exists()) {
            onError("Recorded clip file no longer exists.")
            return
        }
        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                    onComplete()
                }
                setOnErrorListener { _, what, extra ->
                    stop()
                    onError("Playback error ($what/$extra).")
                    true
                }
                prepare()
                start()
            }
        } catch (e: Exception) {
            stop()
            onError(e.message ?: "Unable to play recorded clip.")
        }
    }

    fun stop() {
        mediaPlayer?.runCatching {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
    }
}
