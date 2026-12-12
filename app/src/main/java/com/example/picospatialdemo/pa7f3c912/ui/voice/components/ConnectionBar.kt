package com.example.picospatialdemo.pa7f3c912.ui.voice.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.picospatialdemo.pa7f3c912.domain.model.ConnectionPhase
import com.example.picospatialdemo.pa7f3c912.ui.voice.Event
import com.example.picospatialdemo.pa7f3c912.ui.voice.VoiceUiState
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Chip
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField

@Composable
fun ConnectionBar(
    state: VoiceUiState,
    onEvent: (Event) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColor = when (state.phase) {
        ConnectionPhase.CONNECTED -> PicoTheme.colorScheme.passable
        ConnectionPhase.CONNECTING -> PicoTheme.colorScheme.alert
        ConnectionPhase.ERROR -> PicoTheme.colorScheme.error
        ConnectionPhase.DISCONNECTED -> PicoTheme.colorScheme.labelSecondary
    }
    val statusText = when {
        state.phase == ConnectionPhase.CONNECTED && state.agentBusy -> "Agent Working"
        state.phase == ConnectionPhase.CONNECTED && state.isMuted -> "Connected (Muted)"
        state.phase == ConnectionPhase.CONNECTED -> "Live Listening"
        state.phase == ConnectionPhase.CONNECTING -> "Connecting"
        state.phase == ConnectionPhase.ERROR -> "Error"
        else -> "Disconnected"
    }
    val isConnectedOrConnecting =
        state.phase == ConnectionPhase.CONNECTED || state.phase == ConnectionPhase.CONNECTING

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PICO VR Voice Agent",
                    style = PicoTheme.typography.titleLarge,
                    color = PicoTheme.colorScheme.labelPrimary,
                )
                Chip(
                    label = {
                        Text(
                            text = statusText,
                            style = PicoTheme.typography.labelMedium,
                            color = statusColor,
                        )
                    },
                    onClick = null,
                )
            }
            Text(
                text = state.statusDetail,
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        TextField(
            value = state.serverAddress,
            onValueChange = { onEvent(Event.ServerAddressChanged(it)) },
            modifier = Modifier.width(260.dp),
            enabled = !isConnectedOrConnecting,
            placeholder = { Text("192.168.31.114:8765") },
        )

        Button(
            onClick = {
                onEvent(
                    if (isConnectedOrConnecting) Event.DisconnectClicked else Event.ConnectClicked,
                )
            },
            size = ButtonDefaults.Regular,
        ) {
            Text(if (isConnectedOrConnecting) "Disconnect" else "Connect")
        }
    }
}
