package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import android.util.Log
import com.example.picospatialdemo.pa7f3c912.ui.voice.PetMove
import com.example.picospatialdemo.pa7f3c912.ui.voice.IdleStyle
import com.example.picospatialdemo.pa7f3c912.ui.voice.Feeling
import com.example.picospatialdemo.pa7f3c912.ui.voice.idleCycle
import com.example.picospatialdemo.pa7f3c912.ui.voice.reaction
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import com.pico.spatial.core.ecs.animation.AnimationPlayConfig
import com.pico.spatial.core.ecs.animation.AnimationTransitionMode
import com.pico.spatial.ui.foundation.content.LoadedModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay

@Composable
internal fun WearOutfit(model: LoadedModel, frame: Float) {
    val selection = rememberUpdatedState(frame)
    LaunchedEffect(model) {
        try {
            val player = model.animationPlayer ?: return@LaunchedEffect
            val resource = player.getAnimationResources().find { it.getName() == "decor" }
                ?: return@LaunchedEffect
            val layer = player.playAnimation(resource, AnimationPlayConfig(
                transitionDuration = 0f, blendLayer = 2, blendWeight = 1f,
            )) ?: return@LaunchedEffect
            try {
                check(layer.valid)
                layer.pause()
                androidx.compose.runtime.snapshotFlow { selection.value }.collect {
                    layer.setTime(it)
                    Log.i("NaiwaRig", "Outfit frame $it")
                }
            } finally {
                layer.close()
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            Log.w("NaiwaRig", "Outfit layer unavailable", failure)
        }
    }
}

internal const val RIG = "naiwa-animated.glb"

@Composable
internal fun PlayPet(model: LoadedModel, act: Act, action: String?, step: Long, style: IdleStyle,
                     feeling: Feeling, reactionId: Long, speechLevel: () -> Float, fallback: () -> Unit) {
    val idle = style.takeIf { act == Act.IDLE && action == null }
    val currentFeeling = rememberUpdatedState(feeling)
    val lastReaction = remember(model) { longArrayOf(-1L) }
    val pending = reactionId.takeIf { idle != null }
    LaunchedEffect(model, act, action, step, idle, pending) {
        try {
            val player = checkNotNull(model.animationPlayer)
            val clips = player.getAnimationResources().associateBy { it.getName() }
            check("idle" in clips) { "Missing idle clip: ${clips.keys}" }
            val config = AnimationPlayConfig(
                transitionDuration = if (act == Act.GAGA) .045f else .14f,
                transitionMode = AnimationTransitionMode.CROSSFADE,
            )
            val resting = idle != null
            val automatic = if (lastReaction[0] == reactionId) Feeling.CALM else feeling
            val intro = reaction(automatic, style, action, act == Act.TALK, resting)
            if (resting && intro != null) delay(350) // let an incoming speech turn take priority
            if (resting || act == Act.TALK) lastReaction[0] = reactionId
            if ((resting || act == Act.TALK) && intro != null && intro.name in clips) {
                val controller = checkNotNull(player.playAnimation(clips.getValue(intro.name), config))
                try {
                    check(controller.valid)
                    Log.i("NaiwaRig", "Reaction ${intro.name}")
                    delay(intro.ms)
                } finally {
                    controller.close()
                }
            }
            val sequence = when {
                act == Act.TALK -> listOf(PetMove.talk, PetMove.chat, PetMove.explain)
                    .filter { it.name in clips }.map { it.name to it.ms }.ifEmpty { listOf("idle" to 7200L) }
                action != null && action != "jawLevel" && action != "decor" && action in clips -> listOf(action to 0L)
                act == Act.IDLE -> null
                else -> listOf(act.name.lowercase() to 0L)
            }
            val started = System.nanoTime()
            while (true) {
                val elapsedMs = (System.nanoTime() - started) / 1_000_000L
                val cycle = sequence ?: idleCycle(style, currentFeeling.value, elapsedMs)
                    .filter { it.first in clips }
                for ((name, duration) in cycle) {
                    val controller = checkNotNull(player.playAnimation(clips.getValue(name), config))
                    try {
                        check(controller.valid)
                        Log.i("NaiwaRig", "Playing $name (${clips.size} clips)")
                        if (duration == 0L) awaitCancellation() else delay(duration)
                    } finally {
                        controller.close()
                    }
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            Log.w("NaiwaRig", "Using static fallback", failure)
            fallback()
        }
    }

    // Keep authored speech on older rigs and players without layered animation.
    if (act == Act.TALK) LaunchedEffect(model) {
        try {
            val player = model.animationPlayer ?: return@LaunchedEffect
            val jaw = player.getAnimationResources().firstOrNull { it.getName() == "jawLevel" }
                ?: return@LaunchedEffect
            val layer = player.playAnimation(jaw, AnimationPlayConfig(
                transitionDuration = 0f, blendLayer = 1, blendWeight = 1f,
            )) ?: return@LaunchedEffect
            try {
                layer.pause()
                var last = 0L
                var level = 0f
                while (true) {
                    val now = withFrameNanos { it }
                    if (now - last < 28_000_000L) continue
                    last = now
                    val target = speechLevel()
                    level += (target - level) * if (target > level) .82f else .47f
                    layer.setTime(level)
                }
            } finally {
                layer.close()
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            Log.w("NaiwaRig", "Using authored mouth motion", failure)
        }
    }
}
