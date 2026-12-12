package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.picospatialdemo.pa7f3c912.domain.model.ConnectionPhase
import com.example.picospatialdemo.pa7f3c912.ui.voice.Event
import com.example.picospatialdemo.pa7f3c912.ui.voice.VoiceUiState
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.design.ToggleButton
import com.pico.spatial.ui.design.ToggleButtonDefaults

@Composable
fun ControlBar(
    state: VoiceUiState,
    onRequestMicPermission: () -> Unit,
    onEvent: (Event) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isConnected = state.phase == ConnectionPhase.CONNECTED
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!state.hasMicPermission) {
            Button(
                onClick = onRequestMicPermission,
                size = ButtonDefaults.Regular,
            ) {
                Text("Grant Mic")
            }
        } else {
            ToggleButton(
                checked = state.isMuted,
                onCheckedChange = { onEvent(Event.ToggleMuteClicked) },
                enabled = isConnected,
                size = ToggleButtonDefaults.Small,
            ) {
                Text(if (state.isMuted) "Mic Muted" else "Mic Live")
            }
        }

        TextField(
            value = state.draftText,
            onValueChange = { onEvent(Event.DraftTextChanged(it)) },
            modifier = Modifier.weight(1f),
            enabled = isConnected,
            placeholder = { Text("Optional text prompt to agent...") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onEvent(Event.SendTextClicked) }),
        )

        Button(
            onClick = { onEvent(Event.SendTextClicked) },
            enabled = isConnected && state.draftText.isNotBlank(),
            size = ButtonDefaults.Regular,
        ) {
            Text("Send")
        }

        Button(
            onClick = { onEvent(Event.ClearFeedClicked) },
            size = ButtonDefaults.Regular,
        ) {
            Text("Clear")
        }
    }
}
