package com.example.picospatialdemo.pa7f3c912.platform

import kotlin.math.sqrt

/** 20 ms RMS windows of 24 kHz mono PCM16, indexed by the output clock. */
internal class SpeechEnvelope {
    private val levels = FloatArray(256)
    private var frames = 0L
    private var energy = 0.0
    private var wraps = 0L
    private var previous = 0L

    @Synchronized fun reset() {
        frames = 0
        energy = 0.0
        wraps = 0
        previous = 0
    }

    @Synchronized fun append(bytes: ByteArray, offset: Int, size: Int) {
        for (i in offset until offset + size - 1 step 2) {
            val sample = (bytes[i].toInt() and 255) or (bytes[i + 1].toInt() shl 8)
            energy += sample * sample
            frames++
            if (frames % WINDOW == 0L) {
                levels[slot(frames / WINDOW - 1)] = strength(WINDOW)
                energy = 0.0
            }
        }
    }

    @Synchronized fun level(position: Int): Float {
        val head = position.toLong() and 0xffffffffL
        if (previous - head > Int.MAX_VALUE) wraps++
        previous = head
        val frame = (wraps shl 32) + head
        if (frame >= frames) return 0f
        val bin = frame / WINDOW
        val completed = frames / WINDOW
        return when {
            bin == completed -> strength((frames % WINDOW).toInt())
            completed - bin > levels.size -> 0f
            else -> levels[slot(bin)]
        }
    }

    private fun strength(count: Int) = ((sqrt(energy / count) - 150) / 5200).toFloat().coerceIn(0f, 1f)
    private fun slot(bin: Long) = (bin % levels.size).toInt()
    private companion object { const val WINDOW = 480 }
}
