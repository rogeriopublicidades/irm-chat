package com.example.data.remote.ws

import com.example.data.remote.NetworkClientProvider
import com.example.data.remote.dto.ContactDto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

class OkHttpChatTransport(
    private val networkProvider: NetworkClientProvider,
) : ChatTransport {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.OFFLINE)
    override val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _events = MutableSharedFlow<TransportEvent>(extraBufferCapacity = 128)
    override val events: Flow<TransportEvent> = _events.asSharedFlow()

    private var webSocket: WebSocket? = null
    private var currentToken: String? = null
    private var shouldReconnect = false
    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var heartbeatJob: Job? = null
    private val pendingPings = ConcurrentHashMap<Long, CompletableDeferred<Long>>()

    override fun connect(token: String) {
        if (token.isBlank()) return
        currentToken = token
        shouldReconnect = true
        if (_connectionStatus.value == ConnectionStatus.ONLINE ||
            _connectionStatus.value == ConnectionStatus.CONNECTING
        ) {
            return
        }
        openSocket(token)
    }

    override fun disconnect() {
        shouldReconnect = false
        currentToken = null
        reconnectJob?.cancel()
        heartbeatJob?.cancel()
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
        _connectionStatus.value = ConnectionStatus.OFFLINE
    }

    private fun openSocket(token: String) {
        reconnectJob?.cancel()
        _connectionStatus.value = ConnectionStatus.CONNECTING

        val request = runCatching {
            val wsHttpUrl = networkProvider.buildWebSocketHttpUrl(token)
            Request.Builder()
                .url(wsHttpUrl)
                .header("Authorization", "Bearer $token")
                .build()
        }.getOrElse {
            onSocketLost()
            return
        }

        webSocket = networkProvider.okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempt = 0
                val authPayload = JSONObject()
                    .put("type", "auth")
                    .put("token", token)
                    .toString()
                webSocket.send(authPayload)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingFrame(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onSocketLost()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onSocketLost()
            }
        })
    }

    private fun onSocketLost() {
        heartbeatJob?.cancel()
        webSocket = null
        _connectionStatus.value = ConnectionStatus.OFFLINE
        val token = currentToken
        if (shouldReconnect && !token.isNullOrBlank()) {
            scheduleReconnect(token)
        }
    }

    private fun scheduleReconnect(token: String) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val exponent = min(reconnectAttempt, 5)
            val delayMs = (1000L shl exponent).coerceAtMost(30_000L)
            reconnectAttempt++
            delay(delayMs)
            if (shouldReconnect && currentToken == token) {
                openSocket(token)
            }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (_connectionStatus.value == ConnectionStatus.ONLINE) {
                delay(25_000L)
                val ts = System.currentTimeMillis()
                val pingFrame = JSONObject().put("type", "ping").put("ts", ts).toString()
                webSocket?.send(pingFrame)
            }
        }
    }

    private fun handleIncomingFrame(raw: String) {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (obj.optString("type")) {
            "auth_ok" -> {
                _connectionStatus.value = ConnectionStatus.ONLINE
                startHeartbeat()
                _events.tryEmit(
                    TransportEvent.Authenticated(
                        userId = obj.optString("user_id"),
                        nick = obj.optString("nick"),
                    )
                )
            }
            "auth_error" -> {
                shouldReconnect = false
                _connectionStatus.value = ConnectionStatus.OFFLINE
                _events.tryEmit(TransportEvent.AuthFailed(obj.optString("reason", "Não autorizado")))
            }
            "msg" -> {
                _events.tryEmit(
                    TransportEvent.IncomingMessage(
                        msgId = obj.optString("msg_id"),
                        fromUserId = obj.optString("from"),
                        fromNick = obj.optString("from_nick").takeIf { it.isNotBlank() },
                        toUserId = obj.optString("to"),
                        text = obj.optString("text"),
                        kind = obj.optString("kind", "text"),
                        sentAt = obj.optLong("sent_at", System.currentTimeMillis() / 1000L),
                    )
                )
            }
            "ack" -> {
                _events.tryEmit(
                    TransportEvent.MessageAck(
                        msgId = obj.optString("msg_id"),
                        fromUserId = obj.optString("from").takeIf { it.isNotBlank() },
                        status = obj.optString("status", "delivered"),
                        at = obj.optLong("at", System.currentTimeMillis() / 1000L),
                    )
                )
            }
            "typing" -> {
                _events.tryEmit(
                    TransportEvent.TypingIndicator(
                        fromUserId = obj.optString("from"),
                        isTyping = obj.optBoolean("is_typing", false),
                    )
                )
            }
            "presence" -> {
                _events.tryEmit(
                    TransportEvent.PresenceChanged(
                        userId = obj.optString("user_id"),
                        online = obj.optBoolean("online", false),
                        lastSeen = obj.optLong("last_seen", 0L),
                    )
                )
            }
            "contact_event" -> {
                val c = obj.optJSONObject("contact") ?: return
                _events.tryEmit(
                    TransportEvent.ContactEvent(
                        event = obj.optString("event"),
                        contact = ContactDto(
                            userId = c.optString("user_id"),
                            nick = c.optString("nick"),
                            online = c.optBoolean("online", false),
                            lastSeen = c.optLong("last_seen", 0L),
                            status = c.optString("status", "pending"),
                            relationshipId = c.optString("relationship_id"),
                        ),
                    )
                )
            }
            "pong" -> {
                val ts = obj.optLong("ts", 0L)
                val rtt = (System.currentTimeMillis() - ts).coerceAtLeast(1L)
                pendingPings.remove(ts)?.complete(rtt)
                _events.tryEmit(TransportEvent.PongReceived(ts = ts, rttMs = rtt))
            }
            "error" -> {
                _events.tryEmit(
                    TransportEvent.ServerError(
                        code = obj.optString("code"),
                        message = obj.optString("message"),
                    )
                )
            }
        }
    }

    override fun sendMessage(
        msgId: String,
        toUserId: String,
        text: String,
        kind: String,
        sentAt: Long,
    ): Boolean {
        if (_connectionStatus.value != ConnectionStatus.ONLINE) return false
        val frame = JSONObject()
            .put("type", "msg")
            .put("msg_id", msgId)
            .put("to", toUserId)
            .put("text", text)
            .put("kind", kind)
            .put("sent_at", sentAt)
            .toString()
        return webSocket?.send(frame) == true
    }

    override fun sendAck(msgId: String, toSenderId: String, status: String, at: Long): Boolean {
        if (_connectionStatus.value != ConnectionStatus.ONLINE) return false
        val frame = JSONObject()
            .put("type", "ack")
            .put("msg_id", msgId)
            .put("to", toSenderId)
            .put("status", status)
            .put("at", at)
            .toString()
        return webSocket?.send(frame) == true
    }

    override fun sendTyping(toUserId: String, isTyping: Boolean): Boolean {
        if (_connectionStatus.value != ConnectionStatus.ONLINE) return false
        val frame = JSONObject()
            .put("type", "typing")
            .put("to", toUserId)
            .put("is_typing", isTyping)
            .toString()
        return webSocket?.send(frame) == true
    }

    override suspend fun pingAndMeasureLatency(): Long? {
        if (_connectionStatus.value != ConnectionStatus.ONLINE) return null
        val ts = System.currentTimeMillis()
        val deferred = CompletableDeferred<Long>()
        pendingPings[ts] = deferred
        val sent = webSocket?.send(JSONObject().put("type", "ping").put("ts", ts).toString()) == true
        if (!sent) {
            pendingPings.remove(ts)
            return null
        }
        val result = withTimeoutOrNull(4_000L) { deferred.await() }
        pendingPings.remove(ts)
        return result
    }
}
