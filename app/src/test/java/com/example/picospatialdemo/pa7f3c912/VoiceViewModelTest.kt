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
import org.junit.Assert.assertFalse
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
    fun invalidSettingsCannotBecomeBridgeAddresses() {
        for (address in listOf("host:99999", "ws://", "host:", "not a host", "https://example.com")) {
            assertNull(address, BridgeVoiceRepository.normalizeWebSocketUrl(address))
        }
    }

    @Test
    fun draftSurvivesOfflineSendUntilUserSendsWhileConnected() = runTest {
        viewModel.onEvent(Event.DraftTextChanged("  介绍项目  "))
        viewModel.onEvent(Event.SendTextClicked)
        assertEquals("  介绍项目  ", viewModel.uiState.value.draftText)
        fakeRepo.emit(VoiceBridgeEvent.Status(ConnectionPhase.CONNECTED, "connected"))
        advanceUntilIdle()
        assertNull(fakeRepo.sentText)
        viewModel.onEvent(Event.SendTextClicked)
        assertEquals("介绍项目", fakeRepo.sentText)
        assertEquals("", viewModel.uiState.value.draftText)
    }

    @Test
    fun pcRetryStopsAfterThreeAttempts() = runTest {
        viewModel.onEvent(Event.MicPermissionUpdated(true))
        viewModel.onEvent(Event.ConnectClicked)
        repeat(4) {
            fakeRepo.emit(VoiceBridgeEvent.Status(ConnectionPhase.ERROR, "offline"))
            advanceUntilIdle()
        }
        assertEquals(4, fakeRepo.connections)
        assertEquals(ConnectionPhase.ERROR, viewModel.uiState.value.phase)
    }

    @Test
    fun disconnectCancelsQueuedRetry() = runTest {
        viewModel.onEvent(Event.MicPermissionUpdated(true))
        viewModel.onEvent(Event.ConnectClicked)
        fakeRepo.emit(VoiceBridgeEvent.Status(ConnectionPhase.ERROR, "offline"))
        testDispatcher.scheduler.runCurrent()
        assertEquals(ConnectionPhase.CONNECTING, viewModel.uiState.value.phase)
        viewModel.onEvent(Event.DisconnectClicked)
        advanceUntilIdle()
        assertEquals(1, fakeRepo.connections)
    }

    @Test
    fun voiceOutageKeepsTasksAndDraft() = runTest {
        viewModel.onEvent(Event.DraftTextChanged("继续"))
        fakeRepo.emit(VoiceBridgeEvent.ToolUpdate("run_codex_task", "running", "working", "v"))
        fakeRepo.emit(VoiceBridgeEvent.Status(ConnectionPhase.VOICE_ERROR, "offline"))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.pcConnected)
        assertEquals("running", viewModel.uiState.value.toolActivities.single().status)
        viewModel.onEvent(Event.SendTextClicked)
        assertEquals("继续", viewModel.uiState.value.draftText)
        viewModel.onEvent(Event.RetryVoiceClicked)
        assertEquals(1, fakeRepo.retries)
        assertNull(fakeRepo.lastConnectedAddress)
    }

    @Test
    fun interruptedTasksDoNotStayMarkedRunning() = runTest {
        fakeRepo.emit(VoiceBridgeEvent.ToolUpdate("run_codex_task", "running", "starting", "a"))
        fakeRepo.emit(VoiceBridgeEvent.ToolUpdate("read_workspace_file", "done", "complete", "b"))
        fakeRepo.emit(VoiceBridgeEvent.Status(ConnectionPhase.ERROR, "offline"))
        advanceUntilIdle()
        assertEquals(listOf("unknown", "done"), viewModel.uiState.value.toolActivities.map { it.status })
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

    @Test
    fun startListeningConnectsUnmutedAndTogglesMuteWhenConnected() = runTest {
        viewModel.onEvent(Event.MicPermissionUpdated(true))
        viewModel.onEvent(Event.ToggleMuteClicked)
        assertTrue(viewModel.uiState.value.isMuted)

        viewModel.onEvent(Event.StartListeningClicked)
        assertEquals(1, fakeRepo.connections)
        assertFalse(viewModel.uiState.value.isMuted)
        assertEquals(false, fakeRepo.lastMuted)

        fakeRepo.emit(VoiceBridgeEvent.Status(ConnectionPhase.CONNECTED, "ready"))
        advanceUntilIdle()
        viewModel.onEvent(Event.StartListeningClicked)
        assertTrue(viewModel.uiState.value.isMuted)
        assertEquals(true, fakeRepo.lastMuted)
    }

    @Test
    fun liveSubtitleFollowsLatestAgentSpeechAndClearsOnUserTurnOrClear() = runTest {
        fakeRepo.emit(VoiceBridgeEvent.Transcript(SpeakerRole.AGENT, "你好"))
        fakeRepo.emit(VoiceBridgeEvent.Transcript(SpeakerRole.AGENT, "，我是奶蛙"))
        advanceUntilIdle()
        assertEquals("你好，我是奶蛙", viewModel.uiState.value.liveSubtitle)

        fakeRepo.emit(VoiceBridgeEvent.Transcript(SpeakerRole.USER, "看看代码"))
        advanceUntilIdle()
        assertEquals("", viewModel.uiState.value.liveSubtitle)

        fakeRepo.emit(VoiceBridgeEvent.Transcript(SpeakerRole.AGENT, "好的"))
        advanceUntilIdle()
        assertEquals("好的", viewModel.uiState.value.liveSubtitle)

        viewModel.onEvent(Event.ClearFeedClicked)
        assertEquals("", viewModel.uiState.value.liveSubtitle)
    }

    @Test
    fun panelVisibilityEventTracksPanelOpenState() = runTest {
        assertFalse(viewModel.uiState.value.isPanelOpen)
        viewModel.onEvent(Event.PanelVisibilityChanged(true))
        assertTrue(viewModel.uiState.value.isPanelOpen)
        viewModel.onEvent(Event.PanelVisibilityChanged(false))
        assertFalse(viewModel.uiState.value.isPanelOpen)
    }
}

private class FakeVoiceAgentRepository : VoiceAgentRepository {
    private val _events = MutableSharedFlow<VoiceBridgeEvent>(extraBufferCapacity = 32)
    override val events: Flow<VoiceBridgeEvent> = _events

    var lastConnectedAddress: String? = null
    var sentText: String? = null
    var lastMuted: Boolean? = null

    suspend fun emit(event: VoiceBridgeEvent) {
        _events.emit(event)
    }

    override fun connect(serverAddress: String) {
        connections++
        lastConnectedAddress = serverAddress
    }

    var connections = 0
    var retries = 0
    override fun retryVoice() { retries++ }

    override fun disconnect() = Unit

    override fun setMuted(muted: Boolean) {
        lastMuted = muted
    }

    override fun sendText(text: String) { sentText = text }

    override fun release() = Unit
}
