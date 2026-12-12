package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import android.media.MediaPlayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.picospatialdemo.pa7f3c912.domain.model.ConnectionPhase
import com.example.picospatialdemo.pa7f3c912.domain.model.PetMood
import com.example.picospatialdemo.pa7f3c912.ui.voice.VoiceUiState
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.CircularProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.Model
import com.pico.spatial.ui.foundation.content.ModelLoadingState
import com.pico.spatial.ui.foundation.content.Resizability
import com.pico.spatial.ui.foundation.content.Source
import com.pico.spatial.ui.foundation.content.SpatialModelView
import com.pico.spatial.ui.foundation.effect3d.rotate3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.foundation.layout.depth
import com.pico.spatial.ui.foundation.layout.offset
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import kotlinx.coroutines.delay

@Composable
fun MascotStage(
    state: VoiceUiState,
    onStartListening: () -> Unit,
    onTogglePanel: () -> Unit,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val assets = LocalContext.current.assets
    val files = remember(assets) { assets.list("").orEmpty().toSet() }
    val avatar = if ("naiwa-refined.glb" in files) "naiwa-refined.glb" else "naiwa.glb"
    val canLaugh = "nailong-laugh.mp3" in files && state.mood == PetMood.IDLE &&
        (state.phase != ConnectionPhase.CONNECTED || state.isMuted)
    var laughing by remember(canLaugh) { mutableStateOf(false) }

    if (laughing) {
        DisposableEffect(assets) {
            val player = MediaPlayer()
            runCatching {
                assets.openFd("nailong-laugh.mp3").use { fd ->
                    player.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                }
                player.setOnPreparedListener { it.start() }
                player.setOnCompletionListener { laughing = false }
                player.setOnErrorListener { _, _, _ -> laughing = false; true }
                player.prepareAsync()
            }.onFailure { laughing = false }
            onDispose { player.release() }
        }
        LaunchedEffect(Unit) {
            delay(2400)
            laughing = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MascotSubtitleArea(
            state = state,
            laughing = laughing,
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp),
        )

        MascotModelViewport(
            state = state,
            avatar = avatar,
            canLaugh = canLaugh,
            laughing = laughing,
            onToggleLaugh = { laughing = !laughing },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )

        MascotFootDock(
            state = state,
            onStartListening = onStartListening,
            onTogglePanel = onTogglePanel,
            onExitApp = onExitApp,
        )
    }
}

@Composable
private fun MascotSubtitleArea(
    state: VoiceUiState,
    laughing: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = PicoTheme.colorScheme
    val subtitleText = resolveMascotSubtitle(state, laughing)
    val badgeLabel = resolveMascotBadge(state, laughing)
    val dotColor = when {
        state.phase == ConnectionPhase.ERROR || state.mood == PetMood.ERROR -> colors.error
        state.phase == ConnectionPhase.CONNECTING || state.phase == ConnectionPhase.VOICE_ERROR -> colors.alert
        state.mood == PetMood.SPEAKING || state.mood == PetMood.LISTENING || state.pcConnected -> colors.interaction
        else -> colors.labelSecondary
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(subtitleText) {
        if (subtitleText.isNotEmpty()) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = subtitleText.isNotBlank(),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
        ) {
            val shape = RoundedCornerShape(22.dp)
            Column(
                modifier = Modifier
                    .offset(z = 36.dp)
                    .widthIn(min = 160.dp, max = 460.dp)
                    .heightIn(max = 104.dp)
                    .clip(shape)
                    .backgroundMaterial(enable = true, style = Material.Regular)
                    .background(colors.fillTertiary.copy(alpha = 0.25f), shape)
                    .border(1.dp, colors.dividerLine, shape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(7.dp).background(dotColor, CircleShape))
                    Text(
                        text = badgeLabel,
                        style = PicoTheme.typography.labelSmall,
                        color = colors.labelSecondary,
                    )
                }
                Column(modifier = Modifier.verticalScroll(scrollState)) {
                    Text(
                        text = subtitleText,
                        style = PicoTheme.typography.bodyLargeMultiline,
                        color = colors.labelPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun MascotModelViewport(
    state: VoiceUiState,
    avatar: String,
    canLaugh: Boolean,
    laughing: Boolean,
    onToggleLaugh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speaking = state.mood == PetMood.SPEAKING
    val tilt by animateFloatAsState(
        targetValue = when (state.mood) {
            PetMood.LISTENING -> -8f
            PetMood.RECOGNIZING, PetMood.THINKING -> 7f
            PetMood.ERROR -> -12f
            else -> 0f
        },
        animationSpec = tween(280),
        label = "petTilt",
    )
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
        targetValue = if (laughing || speaking || state.agentBusy) 1.05f else 1.015f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    laughing -> 125
                    speaking -> 210
                    state.agentBusy -> 450
                    else -> 1800
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseScale",
    )

    Box(
        modifier = modifier.clickable(enabled = canLaugh, onClickLabel = "播放奶蛙笑声", onClick = onToggleLaugh),
        contentAlignment = Alignment.Center,
    ) {
        SpatialModelView(
            modifier = Modifier
                .rotate3D(tilt, RotationAxis3D(0f, 0f, 1f))
                .rotate3D(if (avatar == "naiwa-refined.glb") 73f else 50f, RotationAxis3D(0f, 1f, 0f))
                .size(320.dp)
                .depth(240.dp)
                .graphicsLayer {
                    translationY = when {
                        state.mood == PetMood.HAPPY -> -18.dp.toPx()
                        speaking || laughing -> -(pulseScale - 1f) * 120.dp.toPx()
                        else -> floatY
                    }
                    scaleX = pulseScale
                    scaleY = pulseScale
                },
            source = Source.assets(avatar),
            resizability = Resizability.FitInside,
        ) { modelState ->
            when (modelState) {
                is ModelLoadingState.Loading -> CircularProgressIndicator()
                is ModelLoadingState.Error -> Text(
                    text = "模型加载失败 ${modelState.reason}",
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.error,
                )

                is ModelLoadingState.Success -> Model(model = modelState.model)
            }
        }
    }
}

@Composable
private fun MascotFootDock(
    state: VoiceUiState,
    onStartListening: () -> Unit,
    onTogglePanel: () -> Unit,
    onExitApp: () -> Unit,
) {
    val colors = PicoTheme.colorScheme
    val shape = RoundedCornerShape(30.dp)
    val listeningActive = state.phase == ConnectionPhase.CONNECTED && !state.isMuted && state.audioInput
    val connecting = state.phase == ConnectionPhase.CONNECTING || state.phase == ConnectionPhase.VOICE_CONNECTING
    val voiceError = state.phase == ConnectionPhase.VOICE_ERROR

    val listenLabel = when {
        listeningActive -> "正在听…"
        connecting -> "连接中…"
        voiceError -> "重试语音"
        else -> "开始听指令"
    }
    val listenColors = when {
        voiceError -> ButtonDefaults.buttonColors(
            containerColor = colors.alert,
            contentColor = colors.labelPrimaryLight,
        )
        listeningActive -> ButtonDefaults.buttonColors(
            containerColor = colors.passable.copy(alpha = 0.28f),
            contentColor = colors.labelPrimary,
        )
        else -> ButtonDefaults.buttonColors(
            containerColor = colors.interaction,
            contentColor = colors.labelPrimaryLight,
        )
    }

    Row(
        modifier = Modifier
            .offset(z = 40.dp)
            .clip(shape)
            .backgroundMaterial(enable = true, style = Material.Regular)
            .background(colors.fillTertiary.copy(alpha = 0.25f), shape)
            .border(1.dp, colors.dividerLine, shape)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onStartListening,
            size = ButtonDefaults.Regular,
            colors = listenColors,
            leadingIcon = {
                VoiceIcon(
                    glyph = if (connecting) Glyph.Wave else Glyph.Mic,
                    size = 18.dp,
                )
            },
        ) {
            Text(listenLabel)
        }

        Button(
            onClick = onTogglePanel,
            size = ButtonDefaults.Regular,
            colors = if (state.isPanelOpen) {
                ButtonDefaults.buttonColors(
                    containerColor = colors.fillSecondary,
                    contentColor = colors.labelPrimary,
                )
            } else {
                ButtonDefaults.buttonColors(
                    containerColor = colors.fillTertiary,
                    contentColor = colors.labelPrimary,
                )
            },
            leadingIcon = { VoiceIcon(Glyph.Panel, size = 18.dp) },
        ) {
            Text(if (state.isPanelOpen) "关闭面板" else "打开面板")
        }

        Button(
            onClick = onExitApp,
            size = ButtonDefaults.Regular,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.error.copy(alpha = 0.22f),
                contentColor = colors.error,
            ),
            leadingIcon = { VoiceIcon(Glyph.Power, size = 18.dp) },
        ) {
            Text("退出")
        }
    }
}

private fun resolveMascotSubtitle(state: VoiceUiState, laughing: Boolean): String = when {
    laughing -> "哈哈哈哈~"
    state.liveSubtitle.isNotBlank() -> state.liveSubtitle
    state.phase == ConnectionPhase.ERROR || state.phase == ConnectionPhase.VOICE_ERROR -> state.statusDetail
    state.phase == ConnectionPhase.CONNECTING -> state.statusDetail
    state.phase == ConnectionPhase.VOICE_CONNECTING ->
        if (state.statusDetail.startsWith("正在")) state.statusDetail else "正在连接语音…"
    state.mood == PetMood.LISTENING -> "我在听，请说…"
    state.mood == PetMood.RECOGNIZING -> "听到啦…"
    state.mood == PetMood.THINKING -> "让我想想…"
    state.mood == PetMood.WORKING -> "正在电脑上处理…"
    state.mood == PetMood.ERROR -> "刚才没处理好"
    else -> ""
}

private fun resolveMascotBadge(state: VoiceUiState, laughing: Boolean): String = when {
    laughing -> "奶蛙"
    state.phase == ConnectionPhase.ERROR || state.phase == ConnectionPhase.VOICE_ERROR -> "奶蛙 · 异常"
    state.phase == ConnectionPhase.CONNECTING || state.phase == ConnectionPhase.VOICE_CONNECTING -> "奶蛙 · 连接中"
    state.mood == PetMood.SPEAKING -> "奶蛙 · 正在说话"
    state.mood == PetMood.LISTENING -> "奶蛙 · 聆听中"
    state.mood == PetMood.WORKING -> "奶蛙 · 电脑处理中"
    state.mood == PetMood.THINKING -> "奶蛙 · 思考中"
    else -> "奶蛙"
}
