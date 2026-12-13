package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.offset as offsetXY
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.example.picospatialdemo.pa7f3c912.ui.voice.PetMove
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.layout.offset
import kotlinx.coroutines.delay

internal data class StageOffset(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    fun move(dx: Float, dy: Float, dz: Float, width: Float, height: Float): StageOffset {
        if (!dx.isFinite() || !dy.isFinite() || !dz.isFinite()) return this
        val side = ((width - 320f) / 2).coerceIn(0f, 80f)
        val lift = ((height - 320f) / 2).coerceIn(0f, 40f)
        return StageOffset(if (side == 0f) 0f else (x + dx).coerceIn(-side, side),
            if (lift == 0f) 0f else (y + dy).coerceIn(-lift, lift),
            (z + dz).coerceIn(-48f, 48f))
    }
}

@Composable
internal fun Modifier.stageInteraction(
    label: String, canTap: Boolean, canReact: Boolean, allowHover: Boolean, onTap: () -> Unit, onReact: (PetMove) -> Unit,
): Modifier {
    val context = LocalContext.current
    val scale = LocalDensity.current.density
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val react by rememberUpdatedState(onReact)
    val ready by rememberUpdatedState(canReact)
    var position by remember { mutableStateOf(StageOffset()) }
    var dragging by remember { mutableStateOf(false) }
    val x by animateFloatAsState(position.x, label = "stageX")
    val y by animateFloatAsState(position.y, label = "stageY")
    val z by animateFloatAsState(position.z, label = "stageZ")
    LaunchedEffect(hovered, dragging, allowHover) {
        if (allowHover && hovered && !dragging && ready) {
            delay(2200)
            if (ready) react(PetMove.wink)
        }
    }
    return offsetXY(x.dp, y.dp).offset(z = z.dp)
        .onSizeChanged { position = position.move(0f, 0f, 0f, it.width / scale, it.height / scale) }
        .hoverable(hover)
        .pointerInput(context) {
            try {
                detectSpatialDragGesture(
                    context,
                    onDragStart = { _, _ -> dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { event ->
                    val delta = event.dragAmount
                    position = position.move(delta.x / density, delta.y / density, delta.z / density,
                        size.width / density, size.height / density)
                }
            } finally {
                dragging = false
            }
        }
        .combinedClickable(
            onClickLabel = label,
            onClick = { if (canTap) onTap() },
            onDoubleClick = { position = StageOffset() },
            onLongClickLabel = "抱抱",
            onLongClick = { if (ready && !dragging) react(PetMove.hug) },
        )
}
