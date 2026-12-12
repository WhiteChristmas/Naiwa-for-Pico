package com.example.picospatialdemo.pa7f3c912.platform

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import kotlin.concurrent.thread

/**
 * Handles 16 kHz mono PCM microphone capture and 24 kHz mono PCM playback
 * matching Gemini 4 Live audio requirements.
 */
class VoiceAudioEngine {
    private val playbackLock = Any()

    @Volatile
    private var capturing = false

    @Volatile
    private var muted = false

    private var recordThread: Thread? = null
    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var audioTrack: AudioTrack? = null

    fun setMuted(value: Boolean) {
        muted = value
    }

    @SuppressLint("MissingPermission")
    fun start(audioInput: Boolean = true, onMicChunk: (ByteArray) -> Unit, onError: (String) -> Unit) {
        stop()
        if (!initPlayback(onError)) return
        if (audioInput && !initCapture(onMicChunk, onError)) {
            releasePlayback()
        }
    }

    private fun initPlayback(onError: (String) -> Unit): Boolean {
        return try {
            val minBuffer = AudioTrack.getMinBufferSize(
                OUTPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(OUTPUT_SAMPLE_RATE / 2)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(OUTPUT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuffer * 2)
                .build()

            track.play()
            synchronized(playbackLock) {
                audioTrack = track
            }
            true
        } catch (t: Throwable) {
            onError("Audio playback init failed: ${t.message}")
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun initCapture(onMicChunk: (ByteArray) -> Unit, onError: (String) -> Unit): Boolean {
        return try {
            val minBuffer = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(CHUNK_BYTES * 2)

            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuffer * 2,
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                onError("AudioRecord failed to initialize (check RECORD_AUDIO permission).")
                return false
            }

            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
                    enabled = true
                }
            }

            audioRecord = recorder
            capturing = true
            recorder.startRecording()

            recordThread = thread(start = true, name = "pico-voice-mic") {
                val buffer = ByteArray(CHUNK_BYTES)
                while (capturing) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0 && !muted) {
                        onMicChunk(buffer.copyOf(read))
                    }
                }
            }
            true
        } catch (t: Throwable) {
            onError("Microphone init failed: ${t.message}")
            false
        }
    }

    fun playPcmChunk(pcm24kMono: ByteArray) {
        synchronized(playbackLock) {
            val track = audioTrack ?: return
            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                track.play()
            }
            track.write(pcm24kMono, 0, pcm24kMono.size)
        }
    }

    fun clearPlayback() {
        synchronized(playbackLock) {
            val track = audioTrack ?: return
            runCatching {
                track.pause()
                track.flush()
                track.play()
            }
        }
    }

    fun stop() {
        capturing = false
        recordThread?.join(300)
        recordThread = null

        runCatching { echoCanceler?.release() }
        echoCanceler = null

        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null

        releasePlayback()
    }

    private fun releasePlayback() {
        synchronized(playbackLock) {
            runCatching {
                audioTrack?.pause()
                audioTrack?.flush()
                audioTrack?.stop()
                audioTrack?.release()
            }
            audioTrack = null
        }
    }

    companion object {
        private const val INPUT_SAMPLE_RATE = 16000
        private const val OUTPUT_SAMPLE_RATE = 24000
        private const val CHUNK_BYTES = 3200 // 100 ms of 16 kHz 16-bit LE mono PCM
    }
}
