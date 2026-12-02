package com.example.data.remote.ws

import com.example.data.remote.dto.ContactDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class ConnectionStatus {
    OFFLINE,
    CONNECTING,
    ONLINE,
}

sealed interface TransportEvent {
    data class Authenticated(val userId: String, val nick: String) : TransportEvent
    data class AuthFailed(val reason: String) : TransportEvent
    data class IncomingMessage(
        val msgId: String,
        val fromUserId: String,
        val fromNick: String?,
        val toUserId: String,
        val text: String,
        val kind: String,
        val sentAt: Long,
    ) : TransportEvent
    data class MessageAck(
        val msgId: String,
        val fromUserId: String?,
        val status: String, // "server", "delivered", "read"
        val at: Long,
    ) : TransportEvent
    data class TypingIndicator(
        val fromUserId: String,
        val isTyping: Boolean,
    ) : TransportEvent
    data class PresenceChanged(
        val userId: String,
        val online: Boolean,
        val lastSeen: Long,
    ) : TransportEvent
    data class ContactEvent(
        val event: String, // "request", "accepted", "removed"
        val contact: ContactDto,
    ) : TransportEvent
    data class PongReceived(val ts: Long, val rttMs: Long) : TransportEvent
    data class ServerError(val code: String, val message: String) : TransportEvent
}

interface ChatTransport {
    val connectionStatus: StateFlow<ConnectionStatus>
    val events: Flow<TransportEvent>

    fun connect(token: String)
    fun disconnect()

    fun sendMessage(msgId: String, toUserId: String, text: String, kind: String, sentAt: Long): Boolean
    fun sendAck(msgId: String, toSenderId: String, status: String, at: Long): Boolean
    fun sendTyping(toUserId: String, isTyping: Boolean): Boolean
    suspend fun pingAndMeasureLatency(): Long?
}
