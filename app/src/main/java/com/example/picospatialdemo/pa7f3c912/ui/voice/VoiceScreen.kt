package com.example.picospatialdemo.pa7f3c912.ui.voice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.picospatialdemo.pa7f3c912.ui.voice.components.AvatarPanel
import com.example.picospatialdemo.pa7f3c912.ui.voice.components.ConnectionBar
import com.example.picospatialdemo.pa7f3c912.ui.voice.components.ControlBar
import com.example.picospatialdemo.pa7f3c912.ui.voice.components.TranscriptPanel
import com.pico.spatial.ui.design.HorizontalDivider
import com.pico.spatial.ui.design.VerticalDivider

@Composable
fun VoiceScreen(
    modifier: Modifier = Modifier,
    viewModel: VoiceViewModel = viewModel(factory = VoiceViewModel.factory()),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onEvent(Event.MicPermissionUpdated(granted))
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onEvent(Event.MicPermissionUpdated(granted))
        if (!granted) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ConnectionBar(
            state = uiState,
            onEvent = viewModel::onEvent,
        )
        HorizontalDivider()
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AvatarPanel(state = uiState)
            VerticalDivider()
            TranscriptPanel(
                transcripts = uiState.transcripts,
                toolActivities = uiState.toolActivities,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider()
        ControlBar(
            state = uiState,
            onRequestMicPermission = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onEvent = viewModel::onEvent,
        )
    }
}
