package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import com.example.picospatialdemo.pa7f3c912.domain.model.PetMood
import kotlin.math.PI
import kotlin.math.sin

internal enum class Act { IDLE, LISTEN, NOD, THINK, WORK, CHEER, TALK, SHRINK, LAUGH, GAGA, DANCE }

internal fun petAct(mood: PetMood, line: String, clip: String?): Act = when {
    clip == "naiwa-gaga.wav" -> Act.GAGA
    clip != null -> Act.LAUGH
    mood == PetMood.SPEAKING && line.startsWith("左扭扭") -> Act.DANCE
    mood == PetMood.SPEAKING && line.startsWith("嘎嘎滴辣虾") -> Act.GAGA
    else -> when (mood) {
        PetMood.IDLE -> Act.IDLE
        PetMood.LISTENING -> Act.LISTEN
        PetMood.RECOGNIZING -> Act.NOD
        PetMood.THINKING -> Act.THINK
        PetMood.WORKING -> Act.WORK
        PetMood.HAPPY -> Act.CHEER
        PetMood.SPEAKING -> Act.TALK
        PetMood.ERROR -> Act.SHRINK
    }
}

internal data class Pose(
    val yaw: Float = 0f, val pitch: Float = 0f, val roll: Float = 0f,
    val side: Float = 0f, val lift: Float = 0f, val scale: Float = 1f,
) {
    fun toward(other: Pose, weight: Float): Pose {
        fun mix(a: Float, b: Float) = a + (b - a) * weight
        return Pose(mix(yaw, other.yaw), mix(pitch, other.pitch), mix(roll, other.roll),
            mix(side, other.side), mix(lift, other.lift), mix(scale, other.scale))
    }
}

internal fun poseAt(act: Act, ms: Long): Pose {
    fun wave(period: Int) = sin(2 * PI * (ms % period) / period).toFloat()
    fun hop(elapsed: Long, duration: Int): Float {
        val p = (elapsed.toFloat() / duration).coerceIn(0f, 1f)
        return 4f * p * (1f - p)
    }
    val breath = wave(3500)
    return when (act) {
        Act.IDLE -> {
            val t = ms % 11300
            val peek = hop(t - 2900, 1600) - hop(t - 7350, 1250)
            Pose(18 * peek, 2 * breath, 5 * peek, 8 * peek, 3 * breath, 1 + .009f * breath)
        }
        Act.LISTEN -> Pose(-13f, 9f, -10 + 2 * wave(1300), -12f, 4f, 1.045f)
        Act.NOD -> Pose(pitch = 13 * wave(440), lift = -4 * wave(440))
        Act.THINK -> Pose(16 * wave(2600), -10f, 8f, 5 * wave(2600), 2 * breath)
        Act.WORK -> Pose(9 * wave(1350), 9 + 5 * wave(420), 3 * wave(710), lift = 3 * wave(420))
        Act.CHEER -> Pose(pitch = -6f, lift = 19 * hop(ms, 410))
        Act.TALK -> Pose(7 * wave(1550), 5 * wave(360), 4 * wave(940), 4 * wave(940), 4 * wave(360))
        Act.SHRINK -> Pose(12 * wave(340) * hop(ms, 720), 15f, -7f, lift = -9f, scale = .96f)
        Act.LAUGH -> Pose(7 * wave(900), -21 + 6 * wave(200), 8 * wave(760), lift = 5 * wave(200))
        Act.GAGA -> {
            val beats = hop(ms, 180) - hop(ms - 180, 190)
            val finish = hop(ms - 750, 490)
            Pose(16 * beats, 12 * hop(ms - 365, 360) - 21 * finish, 10 * beats - 7 * finish,
                10 * beats, 25 * finish, 1 + .04f * finish)
        }
        Act.DANCE -> {
            val swing = wave(960)
            Pose(27 * swing, -6 * wave(480), 14 * swing, 26 * swing, 18 * hop(ms % 480, 410))
        }
    }
}
