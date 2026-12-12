package com.example.picospatialdemo.pa7f3c912.ui.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.picospatialdemo.pa7f3c912.domain.model.ConnectionPhase
import com.example.picospatialdemo.pa7f3c912.ui.voice.components.AvatarPanel
import com.example.picospatialdemo.pa7f3c912.ui.voice.components.ControlBar
import com.example.picospatialdemo.pa7f3c912.ui.voice.components.TranscriptPanel
import com.example.picospatialdemo.pa7f3c912.ui.voice.components.WorkspaceBar

@Composable
fun VoiceScreen(
    modifier: Modifier = Modifier,
    viewModel: VoiceViewModel = viewModel(factory = VoiceViewModel.factory()),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("voice", Context.MODE_PRIVATE) }
    var showTasks by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onEvent(Event.MicPermissionUpdated(it))
    }
    LaunchedEffect(Unit) {
        preferences.getString("address", null)?.let { viewModel.onEvent(Event.ServerAddressChanged(it)) }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        viewModel.onEvent(Event.MicPermissionUpdated(granted))
    }
    val dispatch: (Event) -> Unit = { event ->
        if (event is Event.ServerAddressChanged) {
            preferences.edit().putString("address", event.value).apply()
        }
        viewModel.onEvent(event)
    }

    Row(
        modifier = modifier.fillMaxSize().padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        AvatarPanel(
            state = state,
            modifier = Modifier.width(348.dp),
            onEvent = dispatch,
            onRequestMicPermission = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
        )
        Column(
            modifier = Modifier.weight(1f).padding(top = 8.dp, end = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            WorkspaceBar(state, showTasks, { showTasks = it }, dispatch)
            TranscriptPanel(state, showTasks, dispatch, Modifier.weight(1f))
            ControlBar(state) { event ->
                if (event == Event.SendTextClicked && state.phase == ConnectionPhase.CONNECTED) {
                    showTasks = false
                }
                dispatch(event)
            }
        }
    }
}
