package com.example.picospatialdemo.pa7f3c912.domain.model

/** Connection lifecycle phase between the headset app and the PC Gemini Live bridge. */
enum class ConnectionPhase {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR,
}

/** Speaker identity for entries in the live transcript feed. */
enum class SpeakerRole {
    USER,
    AGENT,
    SYSTEM,
}

/** A single transcript or status message displayed in the conversation feed. */
data class TranscriptMessage(
    val id: Long,
    val role: SpeakerRole,
    val text: String,
)

/** A PC-side tool invocation status event reported by the bridge. */
data class ToolActivity(
    val id: Long,
    val name: String,
    val status: String,
    val summary: String,
    val callId: String = "",
)

/** Events emitted by [com.example.picospatialdemo.pa7f3c912.data.repository.VoiceAgentRepository]. */
sealed interface VoiceBridgeEvent {
    data class Status(val phase: ConnectionPhase, val detail: String, val agentBusy: Boolean = false) :
        VoiceBridgeEvent

    data class Transcript(val role: SpeakerRole, val text: String) : VoiceBridgeEvent

    data class ToolUpdate(
        val name: String,
        val status: String,
        val summary: String,
        val callId: String = "",
    ) : VoiceBridgeEvent
}
