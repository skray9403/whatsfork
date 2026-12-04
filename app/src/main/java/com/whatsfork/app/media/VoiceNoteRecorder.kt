package com.whatsfork.app.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

data class RecordedVoiceNote(
    val file: File,
    val durationSec: Int,
    val mimeType: String
)

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L
    private var currentMime: String = "audio/ogg; codecs=opus"

    fun start(cacheDir: File): Boolean {
        stopAndDiscard()
        cacheDir.mkdirs()

        val tryOgg = tryStartInternal(
            file = File(cacheDir, "voice_${System.currentTimeMillis()}.ogg"),
            outputFormat = MediaRecorder.OutputFormat.OGG,
            audioEncoder = MediaRecorder.AudioEncoder.OPUS,
            mime = "audio/ogg; codecs=opus"
        )
        if (tryOgg) return true

        return tryStartInternal(
            file = File(cacheDir, "voice_${System.currentTimeMillis()}.m4a"),
            outputFormat = MediaRecorder.OutputFormat.MPEG_4,
            audioEncoder = MediaRecorder.AudioEncoder.AAC,
            mime = "audio/mp4"
        )
    }

    private fun tryStartInternal(
        file: File,
        outputFormat: Int,
        audioEncoder: Int,
        mime: String
    ): Boolean {
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return runCatching {
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(outputFormat)
            mr.setAudioEncoder(audioEncoder)
            mr.setAudioEncodingBitRate(32_000)
            mr.setAudioSamplingRate(16_000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            outputFile = file
            currentMime = mime
            startedAtMs = System.currentTimeMillis()
            true
        }.getOrElse {
            runCatching { mr.reset() }
            runCatching { mr.release() }
            runCatching { file.delete() }
            false
        }
    }

    fun stop(): RecordedVoiceNote? {
        val mr = recorder ?: return null
        val file = outputFile
        val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(1)
        val mime = currentMime
        recorder = null
        outputFile = null
        return runCatching {
            mr.stop()
            mr.release()
            if (file != null && file.exists() && file.length() > 0L) {
                RecordedVoiceNote(file = file, durationSec = elapsedSec, mimeType = mime)
            } else {
                null
            }
        }.getOrElse {
            runCatching { mr.release() }
            runCatching { file?.delete() }
            null
        }
    }

    fun stopAndDiscard() {
        val mr = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        runCatching { file?.delete() }
    }
}

class VoiceNotePlayer {
    private var player: MediaPlayer? = null
    private var currentPath: String? = null

    fun toggle(path: String, onCompletion: () -> Unit): Boolean {
        if (currentPath == path && player?.isPlaying == true) {
            stop()
            return false
        }
        stop()
        return runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener {
                    stop()
                    onCompletion()
                }
                prepare()
                start()
            }
            player = mp
            currentPath = path
            true
        }.getOrElse {
            stop()
            false
        }
    }

    fun stop() {
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
        currentPath = null
    }
}
