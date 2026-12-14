package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.picospatialdemo.pa7f3c912.ui.voice.Event
import com.example.picospatialdemo.pa7f3c912.ui.voice.IdleStyle
import com.example.picospatialdemo.pa7f3c912.ui.voice.Headwear
import com.example.picospatialdemo.pa7f3c912.ui.voice.PetMove
import com.example.picospatialdemo.pa7f3c912.ui.voice.VoiceUiState
import com.pico.spatial.ui.design.*

@Composable
internal fun MotionPanel(state: VoiceUiState, send: (Event) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val available = remember(context) { RIG in context.assets.list("").orEmpty() }
    if (!available) {
        Text("当前模型没有动作资源", style = PicoTheme.typography.bodyLarge)
        return
    }
    val prefs = remember(context) { context.getSharedPreferences("motions", 0) }
    var queue by remember { mutableStateOf(PetMove.restore(prefs.getString("queue", null))) }
    var edit by rememberSaveable { mutableStateOf(false) }
    var loop by rememberSaveable { mutableStateOf(false) }
    val tape = rememberLazyListState()
    fun save(moves: List<PetMove>) {
        queue = moves.take(PetMove.LIMIT)
        prefs.edit().putString("queue", queue.joinToString(",") { it.name }).apply()
    }
    LaunchedEffect(queue.size, edit) {
        if (edit && queue.isNotEmpty()) tape.scrollToItem(queue.lastIndex)
    }
    val colors = PicoTheme.colorScheme
    val current = state.preview
    val status = when {
        current != null -> "${current.move.label}  ·  ${current.number} / ${current.total}"
        !state.canPreview -> "对话结束后可播放"
        edit && queue.size == PetMove.LIMIT -> "已满 · 点 × 移除"
        edit -> "${queue.size} / ${PetMove.LIMIT} 步 · ${(queue.sumOf { it.ms } + 500) / 1000} 秒"
        else -> "点选动作即可播放"
    }
    val groups = remember { PetMove.entries.chunked(8) }
    val headings = listOf("见面打招呼", "舞台表演", "日常小动作", "对话神态", "表情与舞步")
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(status, modifier = Modifier.weight(1f), style = PicoTheme.typography.labelMedium, maxLines = 1)
            ToggleButton(checked = edit, onCheckedChange = { edit = it }, size = ToggleButtonDefaults.Small) {
                Text("编排")
            }
            ToggleButton(checked = loop, onCheckedChange = { loop = it }, enabled = current == null,
                size = ToggleButtonDefaults.Small) { Text("循环") }
            Button(onClick = {
                if (current != null) send(Event.StopMoves) else send(Event.PlayMoves(queue, loop))
            }, enabled = current != null || (state.canPreview && queue.isNotEmpty()), size = ButtonDefaults.Small) {
                Text(if (current != null) "停止" else "播放组合")
            }
        }
        if (edit) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (queue.isEmpty()) {
                    Text("点下方动作加入组合", modifier = Modifier.weight(1f), style = PicoTheme.typography.bodySmall)
                } else {
                    LazyRow(Modifier.weight(1f), state = tape, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(queue) { index, move ->
                            Button(onClick = { save(queue.filterIndexed { i, _ -> i != index }) },
                                size = ButtonDefaults.Small) { Text("${index + 1} ${move.label} ×") }
                        }
                    }
                }
                Button(onClick = { save(if (queue.isEmpty()) PetMove.demo else emptyList()) },
                    size = ButtonDefaults.Small) { Text(if (queue.isEmpty()) "示例" else "清空") }
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("待机 · ${state.feeling.label}", style = PicoTheme.typography.labelMedium,
                        color = colors.labelSecondary, modifier = Modifier.weight(1f))
                    val size = SegmentControlDefaults.Regular
                    SegmentControl(modifier = Modifier.width(340.dp).height(size.height),
                        cornerRadius = size.containerCornerRadius()) {
                        for (style in IdleStyle.entries) {
                            SegmentItem(selected = state.idleStyle == style,
                                onClick = { send(Event.ChangeIdleStyle(style)) },
                                title = { Text(style.label) },
                                contentPadding = size.itemContentPadding(), textStyle = size.textStyle())
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("拖动调整位置 · 双击回中 · 长按抱抱", style = PicoTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f), color = colors.labelSecondary)
                    ToggleButton(checked = state.breakReminders, size = ToggleButtonDefaults.Small,
                        onCheckedChange = { send(Event.BreakReminders(it)) }) { Text("25 分钟休息提醒") }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val outfit = state.outfit
                    ToggleButton(checked = outfit.studio, size = ToggleButtonDefaults.Small,
                        onCheckedChange = { send(Event.ChangeOutfit(outfit.copy(studio = it))) }) {
                        Text("迷你工作室")
                    }
                    Spacer(Modifier.weight(1f))
                    val size = SegmentControlDefaults.Regular
                    SegmentControl(modifier = Modifier.width(340.dp).height(size.height),
                        cornerRadius = size.containerCornerRadius()) {
                        for (piece in Headwear.entries) {
                            SegmentItem(selected = outfit.headwear == piece,
                                onClick = { send(Event.ChangeOutfit(outfit.copy(headwear = piece))) },
                                title = { Text(piece.title) },
                                contentPadding = size.itemContentPadding(), textStyle = size.textStyle())
                        }
                    }
                }
            }
            groups.forEachIndexed { group, moves ->
                item {
                    Text(headings[group], style = PicoTheme.typography.labelMedium, color = colors.labelSecondary)
                }
                moves.chunked(4).forEach { row ->
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (move in row) {
                                val active = move == current?.move
                                Button(
                                    onClick = {
                                        if (edit) save(queue + move) else send(Event.PlayMoves(listOf(move), loop))
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = if (edit) queue.size < PetMove.LIMIT else state.canPreview,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (active) colors.interaction else colors.fillTertiary,
                                        contentColor = colors.labelPrimary,
                                    ),
                                ) { Text(move.label) }
                            }
                        }
                    }
                }
            }
        }
    }
}
