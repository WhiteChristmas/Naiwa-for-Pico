package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import android.media.MediaPlayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.picospatialdemo.pa7f3c912.domain.model.ConnectionPhase
import com.example.picospatialdemo.pa7f3c912.domain.model.PetMood
import com.example.picospatialdemo.pa7f3c912.ui.voice.Event
import com.example.picospatialdemo.pa7f3c912.ui.voice.VoiceUiState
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
import kotlinx.coroutines.delay

@Composable
fun AvatarPanel(
    state: VoiceUiState,
    onEvent: (Event) -> Unit,
    onRequestMicPermission: () -> Unit,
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
    val colors = PicoTheme.colorScheme
    val connected = state.phase == ConnectionPhase.CONNECTED
    val status = when (state.phase) {
        ConnectionPhase.CONNECTED -> when {
            !state.audioInput -> "文字模式"
            state.isMuted -> "已静音"
            state.localAgent -> "本地助手"
            else -> "实时语音"
        }
        ConnectionPhase.CONNECTING -> "连接电脑中"
        ConnectionPhase.VOICE_CONNECTING -> "电脑已连接"
        ConnectionPhase.VOICE_ERROR -> "电脑已连接"
        ConnectionPhase.DISCONNECTED -> "离线陪伴"
        ConnectionPhase.ERROR -> "连接失败"
    }
    val statusColor = when {
        state.phase == ConnectionPhase.ERROR -> colors.error
        state.phase == ConnectionPhase.CONNECTING || (connected && state.isMuted) -> colors.alert
        state.pcConnected -> colors.interaction
        else -> colors.labelSecondary
    }
    val moodText = when {
        laughing -> "哈哈哈哈"
        state.phase == ConnectionPhase.VOICE_ERROR -> "语音暂不可用"
        state.phase == ConnectionPhase.VOICE_CONNECTING -> if (state.statusDetail.startsWith("正在")) state.statusDetail else "正在连接语音…"
        state.phase == ConnectionPhase.CONNECTING -> state.statusDetail
        canLaugh && connected -> "已静音 · 点我笑一笑"
        canLaugh -> "点我笑一笑"
        state.phase == ConnectionPhase.ERROR -> "请检查电脑地址和语音服务"
        !connected -> "准备好啦"
        state.mood == PetMood.LISTENING -> "嗯，我在听"
        state.mood == PetMood.RECOGNIZING -> "听到啦"
        state.mood == PetMood.WORKING -> "正在电脑上处理…"
        state.mood == PetMood.SPEAKING -> "正在说话"
        state.mood == PetMood.HAPPY -> "有结果啦"
        state.mood == PetMood.ERROR -> "刚才没处理好"
        state.agentBusy -> "让我想想…"
        !state.audioInput -> "可以打字和我聊"
        state.isMuted -> "麦克风已静音"
        else -> "我在听呢"
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(listOf(colors.passable.copy(alpha = .17f), colors.interaction.copy(alpha = .09f))),
                RoundedCornerShape(28.dp),
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            VoiceIcon(Glyph.Wave, tint = colors.interaction)
            Text("奶蛙", style = PicoTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(8.dp).background(statusColor, CircleShape))
            Text(status, style = PicoTheme.typography.labelMedium, color = colors.labelPrimary)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .drawBehind {
                    val glow = colors.alert
                    drawCircle(
                        Brush.radialGradient(
                            listOf(glow.copy(alpha = .21f), glow.copy(alpha = 0f)),
                            center = center, radius = size.width * .5f,
                        ),
                        radius = size.width * .5f,
                    )
                    for (i in 0..2) {
                        val w = size.width * (.43f + i * .19f)
                        val h = w * .16f
                        drawOval(
                            color = colors.labelPrimary.copy(alpha = .19f - .055f * i),
                            topLeft = Offset(center.x - w / 2, size.height * .91f - h / 2),
                            size = Size(w, h), style = Stroke(1.5.dp.toPx()),
                        )
                    }
                }
                .clickable(enabled = canLaugh, onClickLabel = "播放奶蛙笑声") { laughing = !laughing },
            contentAlignment = Alignment.Center,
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

            SpatialModelView(
                modifier = Modifier
                    .offset(x = 44.dp, y = 12.dp)
                    .size(290.dp)
                    .depth(200.dp)
                    .rotate3D(tilt, RotationAxis3D(0f, 0f, 1f))
                    .rotate3D(if (avatar == "naiwa-refined.glb") 73f else 50f, RotationAxis3D(0f, 1f, 0f))
                    .padding(vertical = 4.dp)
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

        Text(moodText, style = PicoTheme.typography.titleSmall, color = colors.labelPrimary)
        Text(
            text = state.serverAddress,
            style = PicoTheme.typography.bodySmall,
            color = colors.labelSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        ConnectionBar(state, onEvent, onRequestMicPermission)
    }
}
