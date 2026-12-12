package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.picospatialdemo.pa7f3c912.domain.model.ConnectionPhase
import com.example.picospatialdemo.pa7f3c912.ui.voice.VoiceUiState
import com.pico.spatial.ui.design.CircularProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.Model
import com.pico.spatial.ui.foundation.content.ModelLoadingState
import com.pico.spatial.ui.foundation.content.Resizability
import com.pico.spatial.ui.foundation.content.Source
import com.pico.spatial.ui.foundation.content.SpatialModelView

@Composable
fun AvatarPanel(
    state: VoiceUiState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val assetName = remember(context) {
        val rootAssets = runCatching { context.assets.list("")?.toSet().orEmpty() }.getOrDefault(emptySet())
        when {
            "gemini_avatar.glb" in rootAssets -> "gemini_avatar.glb"
            "gemini_avatar.usdz" in rootAssets -> "gemini_avatar.usdz"
            else -> "box.usdz"
        }
    }
    val isPlaceholder = assetName == "box.usdz"

    val moodText = when {
        state.phase != ConnectionPhase.CONNECTED -> "Standby"
        state.agentBusy -> "Agent Thinking..."
        state.isMuted -> "Mic Muted"
        else -> "Listening"
    }
    val moodColor = when {
        state.phase != ConnectionPhase.CONNECTED -> PicoTheme.colorScheme.labelSecondary
        state.agentBusy -> PicoTheme.colorScheme.alert
        state.isMuted -> PicoTheme.colorScheme.labelTertiary
        else -> PicoTheme.colorScheme.passable
    }

    Column(
        modifier = modifier
            .width(230.dp)
            .fillMaxHeight()
            .background(PicoTheme.colorScheme.fillTertiary, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (isPlaceholder) "3D Avatar (Placeholder)" else "Gemini 3D Avatar",
            style = PicoTheme.typography.titleSmall,
            color = PicoTheme.colorScheme.labelPrimary,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(PicoTheme.colorScheme.fillSecondary, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val infiniteTransition = rememberInfiniteTransition(label = "avatarAnim")
            val floatY by infiniteTransition.animateFloat(
                initialValue = -6f,
                targetValue = 6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "floatY",
            )
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 1.0f,
                targetValue = if (state.agentBusy) 1.06f else 1.015f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = if (state.agentBusy) 450 else 1800, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "pulseScale",
            )

            SpatialModelView(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = floatY
                        scaleX = pulseScale
                        scaleY = pulseScale
                    },
                source = Source.assets(assetName),
                resizability = Resizability.FitInside,
            ) { modelState ->
                when (modelState) {
                    is ModelLoadingState.Loading -> CircularProgressIndicator()
                    is ModelLoadingState.Error -> Text(
                        text = "Load failed: ${modelState.reason}",
                        style = PicoTheme.typography.bodySmall,
                        color = PicoTheme.colorScheme.error,
                    )

                    is ModelLoadingState.Success -> {
                        Model(model = modelState.model)
                        LaunchedEffect(modelState.model) {
                            val player = modelState.model.animationPlayer
                            player.getAnimationResources().firstOrNull()?.let { clip ->
                                player.playAnimation(clip)
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = moodText,
            style = PicoTheme.typography.labelMedium,
            color = moodColor,
        )
        if (isPlaceholder) {
            Text(
                text = "Place gemini_avatar.glb in assets/",
                style = PicoTheme.typography.labelSmall,
                color = PicoTheme.colorScheme.labelTertiary,
            )
        }
    }
}
