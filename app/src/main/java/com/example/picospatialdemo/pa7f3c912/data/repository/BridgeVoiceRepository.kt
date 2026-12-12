package com.example.picospatialdemo.pa7f3c912.data.repository

import com.example.picospatialdemo.pa7f3c912.domain.model.ConnectionPhase
import com.example.picospatialdemo.pa7f3c912.domain.model.SpeakerRole
import com.example.picospatialdemo.pa7f3c912.domain.model.VoiceBridgeEvent
import com.example.picospatialdemo.pa7f3c912.platform.VoiceAudioEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * WebSocket implementation of [VoiceAgentRepository] talking to `bridge/server.py`
 * and delegating PCM capture/playback to [VoiceAudioEngine].
 */
class BridgeVoiceRepository(
    private val audioEngine: VoiceAudioEngine = VoiceAudioEngine(),
) : VoiceAgentRepository {

    private val httpClient = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val _events = MutableSharedFlow<VoiceBridgeEvent>(extraBufferCapacity = 128)
    override val events: Flow<VoiceBridgeEvent> = _events.asSharedFlow()

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var muted = false

    override fun connect(serverAddress: String) {
        val url = normalizeWebSocketUrl(serverAddress)
        if (url == null) {
            _events.tryEmit(VoiceBridgeEvent.Status(ConnectionPhase.ERROR, "Bridge address cannot be empty."))
            return
        }

        disconnectInternal(emitDisconnected = false)
        _events.tryEmit(VoiceBridgeEvent.Status(ConnectionPhase.CONNECTING, "Connecting to $url..."))

        val request = Request.Builder().url(url).build()
        webSocket = httpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send(JSONObject().put("type", "start").put("thinking_level", "low").toString())
                    audioEngine.setMuted(muted)
                    audioEngine.start(
                        onMicChunk = { chunk ->
                            if (!muted) {
                                this@BridgeVoiceRepository.webSocket?.send(chunk.toByteString())
                            }
                        },
                        onError = { err ->
                            _events.tryEmit(VoiceBridgeEvent.Transcript(SpeakerRole.SYSTEM, err))
                        },
                    )
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    audioEngine.playPcmChunk(bytes.toByteArray())
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleJsonMessage(text)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    audioEngine.stop()
                    this@BridgeVoiceRepository.webSocket = null
                    _events.tryEmit(
                        VoiceBridgeEvent.Status(
                            ConnectionPhase.DISCONNECTED,
                            reason.ifBlank { "Disconnected (code $code)" },
                        ),
                    )
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    audioEngine.stop()
                    this@BridgeVoiceRepository.webSocket = null
                    _events.tryEmit(
                        VoiceBridgeEvent.Status(
                            ConnectionPhase.ERROR,
                            t.message ?: "WebSocket connection failed",
                        ),
                    )
                }
            },
        )
    }

    override fun disconnect() {
        disconnectInternal(emitDisconnected = true)
    }

    private fun disconnectInternal(emitDisconnected: Boolean) {
        val ws = webSocket
        webSocket = null
        if (ws != null) {
            runCatching { ws.send(JSONObject().put("type", "stop").toString()) }
            runCatching { ws.close(1000, "User disconnected") }
        }
        audioEngine.stop()
        if (emitDisconnected) {
            _events.tryEmit(VoiceBridgeEvent.Status(ConnectionPhase.DISCONNECTED, "Disconnected"))
        }
    }

    override fun setMuted(muted: Boolean) {
        this.muted = muted
        audioEngine.setMuted(muted)
        webSocket?.send(JSONObject().put("type", "mute").put("muted", muted).toString())
    }

    override fun sendText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        webSocket?.send(JSONObject().put("type", "text").put("text", trimmed).toString())
    }

    override fun release() {
        disconnectInternal(emitDisconnected = false)
        httpClient.dispatcher.executorService.shutdown()
    }

    private fun handleJsonMessage(raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (json.optString("type")) {
            "status" -> {
                val state = json.optString("state")
                val detail = json.optString("detail")
                val phase = when (state) {
                    "connected", "listening", "thinking", "idle", "muted", "ready" -> ConnectionPhase.CONNECTED
                    "connecting" -> ConnectionPhase.CONNECTING
                    "error" -> ConnectionPhase.ERROR
                    else -> ConnectionPhase.DISCONNECTED
                }
                _events.tryEmit(VoiceBridgeEvent.Status(phase, detail, agentBusy = state == "thinking"))
            }

            "transcript" -> {
                val role = when (json.optString("role")) {
                    "user" -> SpeakerRole.USER
                    "agent" -> SpeakerRole.AGENT
                    else -> SpeakerRole.SYSTEM
                }
                val text = json.optString("text")
                if (text.isNotBlank()) {
                    _events.tryEmit(VoiceBridgeEvent.Transcript(role, text))
                }
            }

            "tool" -> {
                _events.tryEmit(
                    VoiceBridgeEvent.ToolUpdate(
                        name = json.optString("name"),
                        status = json.optString("status"),
                        summary = json.optString("summary"),
                        callId = json.optString("id"),
                    ),
                )
            }

            "interrupt" -> audioEngine.clearPlayback()
        }
    }

    companion object {
        internal fun normalizeWebSocketUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            return if (trimmed.startsWith("ws://") || trimmed.startsWith("wss://")) {
                trimmed
            } else {
                "ws://$trimmed"
            }
        }
    }
}
