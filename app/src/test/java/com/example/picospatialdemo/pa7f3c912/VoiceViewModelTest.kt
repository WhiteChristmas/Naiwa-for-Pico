package com.example.picospatialdemo.pa7f3c912

import com.example.picospatialdemo.pa7f3c912.data.repository.BridgeVoiceRepository
import com.example.picospatialdemo.pa7f3c912.data.repository.VoiceAgentRepository
import com.example.picospatialdemo.pa7f3c912.domain.model.ConnectionPhase
import com.example.picospatialdemo.pa7f3c912.domain.model.SpeakerRole
import com.example.picospatialdemo.pa7f3c912.domain.model.VoiceBridgeEvent
import com.example.picospatialdemo.pa7f3c912.ui.voice.Event
import com.example.picospatialdemo.pa7f3c912.ui.voice.VoiceViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepo: FakeVoiceAgentRepository
    private lateinit var viewModel: VoiceViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepo = FakeVoiceAgentRepository()
        viewModel = VoiceViewModel(fakeRepo)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun connectWithoutMicPermissionReportsError() = runTest {
        viewModel.onEvent(Event.ConnectClicked)
        advanceUntilIdle()

        assertEquals(ConnectionPhase.ERROR, viewModel.uiState.value.phase)
        assertNull(fakeRepo.lastConnectedAddress)
    }

    @Test
    fun connectWithMicPermissionDelegatesToRepositoryAndMergesTranscripts() = runTest {
        viewModel.onEvent(Event.MicPermissionUpdated(true))
        viewModel.onEvent(Event.ServerAddressChanged("192.168.31.114:8765"))
        viewModel.onEvent(Event.ConnectClicked)
        fakeRepo.emit(VoiceBridgeEvent.Status(ConnectionPhase.CONNECTED, "gemini-4-live ready"))
        fakeRepo.emit(VoiceBridgeEvent.Transcript(SpeakerRole.AGENT, "Hello"))
        fakeRepo.emit(VoiceBridgeEvent.Transcript(SpeakerRole.AGENT, ", connected to PC."))
        advanceUntilIdle()

        assertEquals("192.168.31.114:8765", fakeRepo.lastConnectedAddress)
        assertEquals(ConnectionPhase.CONNECTED, viewModel.uiState.value.phase)
        assertEquals(1, viewModel.uiState.value.transcripts.size)
        assertEquals("Hello, connected to PC.", viewModel.uiState.value.transcripts.first().text)
    }

    @Test
    fun toggleMuteUpdatesRepositoryState() = runTest {
        viewModel.onEvent(Event.ToggleMuteClicked)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isMuted)
        assertEquals(true, fakeRepo.lastMuted)
    }

    @Test
    fun normalizeWebSocketUrlPrependsSchemeWhenMissing() {
        assertEquals("ws://192.168.31.114:8765", BridgeVoiceRepository.normalizeWebSocketUrl("192.168.31.114:8765"))
        assertEquals("wss://example.com:8443", BridgeVoiceRepository.normalizeWebSocketUrl("wss://example.com:8443"))
        assertNull(BridgeVoiceRepository.normalizeWebSocketUrl("   "))
    }

    @Test
    fun toolUpdatesWithMatchingCallIdUpdateCardInPlace() = runTest {
        fakeRepo.emit(VoiceBridgeEvent.ToolUpdate("run_dev_command", "running", "[0s] ./gradlew", callId = "c1"))
        fakeRepo.emit(VoiceBridgeEvent.ToolUpdate("run_dev_command", "running", "[2s] compiling...", callId = "c1"))
        fakeRepo.emit(VoiceBridgeEvent.ToolUpdate("run_dev_command", "done", "[5s] exit=0", callId = "c1"))
        advanceUntilIdle()

        val tools = viewModel.uiState.value.toolActivities
        assertEquals(1, tools.size)
        assertEquals("done", tools.first().status)
        assertEquals("[5s] exit=0", tools.first().summary)
    }
}

private class FakeVoiceAgentRepository : VoiceAgentRepository {
    private val _events = MutableSharedFlow<VoiceBridgeEvent>(extraBufferCapacity = 32)
    override val events: Flow<VoiceBridgeEvent> = _events

    var lastConnectedAddress: String? = null
    var lastMuted: Boolean? = null

    suspend fun emit(event: VoiceBridgeEvent) {
        _events.emit(event)
    }

    override fun connect(serverAddress: String) {
        lastConnectedAddress = serverAddress
    }

    override fun disconnect() = Unit

    override fun setMuted(muted: Boolean) {
        lastMuted = muted
    }

    override fun sendText(text: String) = Unit

    override fun release() = Unit
}
