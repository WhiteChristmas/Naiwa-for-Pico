package com.example.picospatialdemo.pa7f3c912.ui.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.picospatialdemo.pa7f3c912.data.repository.BridgeVoiceRepository
import com.example.picospatialdemo.pa7f3c912.data.repository.VoiceAgentRepository
import com.example.picospatialdemo.pa7f3c912.domain.model.ConnectionPhase
import com.example.picospatialdemo.pa7f3c912.domain.model.SpeakerRole
import com.example.picospatialdemo.pa7f3c912.domain.model.ToolActivity
import com.example.picospatialdemo.pa7f3c912.domain.model.TranscriptMessage
import com.example.picospatialdemo.pa7f3c912.domain.model.VoiceBridgeEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VoiceViewModel(
    private val repository: VoiceAgentRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoiceUiState())
    val uiState: StateFlow<VoiceUiState> = _uiState.asStateFlow()

    private var nextMessageId = 1L

    init {
        viewModelScope.launch {
            repository.events.collect { event ->
                handleBridgeEvent(event)
            }
        }
    }

    fun onEvent(event: Event) {
        when (event) {
            is Event.ServerAddressChanged -> {
                _uiState.update { it.copy(serverAddress = event.value) }
            }

            is Event.MicPermissionUpdated -> {
                _uiState.update { it.copy(hasMicPermission = event.granted) }
            }

            Event.ConnectClicked -> {
                val state = _uiState.value
                if (!state.hasMicPermission) {
                    _uiState.update {
                        it.copy(
                            phase = ConnectionPhase.ERROR,
                            statusDetail = "Microphone permission required before connecting.",
                        )
                    }
                    return
                }
                repository.connect(state.serverAddress)
            }

            Event.DisconnectClicked -> {
                repository.disconnect()
            }

            Event.ToggleMuteClicked -> {
                val nextMuted = !_uiState.value.isMuted
                _uiState.update { it.copy(isMuted = nextMuted) }
                repository.setMuted(nextMuted)
            }

            is Event.DraftTextChanged -> {
                _uiState.update { it.copy(draftText = event.value) }
            }

            Event.SendTextClicked -> {
                val text = _uiState.value.draftText.trim()
                if (text.isNotEmpty() && _uiState.value.phase == ConnectionPhase.CONNECTED) {
                    _uiState.update { it.copy(draftText = "") }
                    repository.sendText(text)
                }
            }

            Event.ClearFeedClicked -> {
                _uiState.update { it.copy(transcripts = emptyList(), toolActivities = emptyList()) }
            }
        }
    }

    private fun handleBridgeEvent(event: VoiceBridgeEvent) {
        when (event) {
            is VoiceBridgeEvent.Status -> {
                _uiState.update {
                    it.copy(
                        phase = event.phase,
                        statusDetail = event.detail.ifBlank { it.statusDetail },
                        agentBusy = event.agentBusy,
                    )
                }
            }

            is VoiceBridgeEvent.Transcript -> {
                _uiState.update { state ->
                    val current = state.transcripts
                    val last = current.lastOrNull()
                    val updated = if (
                        last != null &&
                        last.role == event.role &&
                        event.role != SpeakerRole.SYSTEM
                    ) {
                        current.dropLast(1) + last.copy(text = mergeTranscriptChunk(last.text, event.text))
                    } else {
                        (current + TranscriptMessage(nextId(), event.role, event.text)).takeLast(60)
                    }
                    state.copy(transcripts = updated)
                }
            }

            is VoiceBridgeEvent.ToolUpdate -> {
                _uiState.update { state ->
                    val existingIndex = if (event.callId.isNotBlank()) {
                        state.toolActivities.indexOfLast { it.callId == event.callId }
                    } else {
                        -1
                    }
                    val updated = if (existingIndex >= 0) {
                        state.toolActivities.toMutableList().apply {
                            val current = this[existingIndex]
                            this[existingIndex] = current.copy(
                                name = event.name,
                                status = event.status,
                                summary = event.summary,
                            )
                        }
                    } else {
                        val entry = ToolActivity(
                            id = nextId(),
                            name = event.name,
                            status = event.status,
                            summary = event.summary,
                            callId = event.callId,
                        )
                        (state.toolActivities + entry).takeLast(30)
                    }
                    state.copy(toolActivities = updated)
                }
            }
        }
    }

    private fun mergeTranscriptChunk(existing: String, delta: String): String {
        if (existing.isEmpty()) return delta
        if (delta.isEmpty()) return existing
        val needsSpace = existing.last().isLetterOrDigit() && delta.first().isLetterOrDigit() &&
            existing.last().code < 128 && delta.first().code < 128
        return if (needsSpace) "$existing $delta" else "$existing$delta"
    }

    private fun nextId(): Long = nextMessageId++

    override fun onCleared() {
        repository.release()
        super.onCleared()
    }

    companion object {
        fun factory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VoiceViewModel(BridgeVoiceRepository()) as T
            }
        }
    }
}
