package com.example.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.audio.RetroSoundPlayer
import com.example.data.local.PreferencesDataStore
import com.example.data.local.RetroSoundPreset
import com.example.data.local.dao.ContactDao
import com.example.data.local.dao.MessageDao
import com.example.data.local.dao.OutboxDao
import com.example.data.local.entity.ContactEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.OutboxMessageEntity
import com.example.data.remote.IrcApiService
import com.example.data.remote.NetworkClientProvider
import com.example.data.remote.dto.InviteRequestBody
import com.example.data.remote.ws.ChatTransport
import com.example.data.remote.ws.ConnectionStatus
import com.example.data.remote.ws.TransportEvent
import com.example.push.IrcMessagingService
import com.example.security.BackupContactDto
import com.example.security.BackupCrypto
import com.example.security.BackupMessageDto
import com.example.security.PlainBackupPayload
import com.example.security.SecureKeyManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

class ChatRepository(
    private val appContext: Context,
    private val api: IrcApiService,
    private val networkProvider: NetworkClientProvider,
    private val contactDao: ContactDao,
    private val messageDao: MessageDao,
    private val outboxDao: OutboxDao,
    private val keyManager: SecureKeyManager,
    private val transport: ChatTransport,
    private val soundPlayer: RetroSoundPlayer,
    private val preferences: PreferencesDataStore,
    private val isAppInForeground: () -> Boolean,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val outboxMutex = Mutex()

    private val _typingPeers = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val typingPeers: StateFlow<Map<String, Boolean>> = _typingPeers.asStateFlow()

    val connectionStatus: StateFlow<ConnectionStatus> = transport.connectionStatus

    @Volatile
    private var activeChatPeerId: String? = null

    init {
        observeTransportEvents()
        observeConnectionForOutboxFlush()
    }

    fun setActiveChatPeer(peerUserId: String?) {
        activeChatPeerId = peerUserId
    }

    fun observeApprovedContacts(): Flow<List<ContactEntity>> = contactDao.observeApprovedContacts()

    fun observePendingIncoming(): Flow<List<ContactEntity>> = contactDao.observePendingIncoming()

    fun observeContact(userId: String): Flow<ContactEntity?> = contactDao.observeContact(userId)

    fun observeConversation(peerUserId: String): Flow<List<MessageEntity>> =
        messageDao.observeConversation(peerUserId)

    fun getCurrentInviteCode(): String? = keyManager.getInviteCode()

    suspend fun syncContactsAndInvite(): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            val response = api.getContacts()
            val existingMap = contactDao.getApprovedContactsSnapshot().associateBy { it.userId }
            val merged = mutableListOf<ContactEntity>()

            for (c in response.approved) {
                val prev = existingMap[c.userId]
                merged += ContactEntity(
                    userId = c.userId,
                    nick = c.nick,
                    relationshipId = c.relationshipId,
                    status = "approved",
                    online = c.online,
                    lastSeen = c.lastSeen,
                    unreadCount = prev?.unreadCount ?: 0,
                    lastMessagePreview = prev?.lastMessagePreview ?: "",
                    lastMessageAt = prev?.lastMessageAt ?: 0L,
                )
            }
            for (c in response.pendingIncoming) {
                merged += ContactEntity(
                    userId = c.userId,
                    nick = c.nick,
                    relationshipId = c.relationshipId,
                    status = "pending_incoming",
                    online = false,
                    lastSeen = c.lastSeen,
                )
            }
            for (c in response.pendingOutgoing) {
                merged += ContactEntity(
                    userId = c.userId,
                    nick = c.nick,
                    relationshipId = c.relationshipId,
                    status = "pending_outgoing",
                    online = false,
                    lastSeen = c.lastSeen,
                )
            }

            contactDao.upsertAll(merged)
            val keepIds = merged.map { it.userId }
            if (keepIds.isNotEmpty()) {
                contactDao.pruneMissingContacts(keepIds)
            }

            val inviteRes = runCatching { api.getCurrentInvite() }.getOrNull()
            val code = inviteRes?.inviteCode
            if (!code.isNullOrBlank()) {
                keyManager.saveInviteCode(code)
            }
            code ?: keyManager.getInviteCode()
        }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
    }

    suspend fun regenerateInviteCode(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val res = api.regenerateInvite()
            val code = res.inviteCode ?: throw IllegalStateException("Código não retornado")
            keyManager.saveInviteCode(code)
            code
        }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
    }

    suspend fun sendInviteRequest(code: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            api.sendInviteRequest(InviteRequestBody(code.trim().uppercase()))
            "Solicitação enviada! Aguarde a aprovação do contato."
        }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
    }

    suspend fun acceptContact(relationshipId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            api.acceptContact(relationshipId)
            syncContactsAndInvite()
            Unit
        }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
    }

    suspend fun rejectContact(relationshipId: String, userId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.rejectContact(relationshipId)
                contactDao.deleteByUserOrRelationship(userId, relationshipId)
            }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
        }

    suspend fun blockContact(userId: String, relationshipId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.blockContact(relationshipId.ifBlank { userId })
                contactDao.deleteByUserOrRelationship(userId, relationshipId)
            }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
        }

    suspend fun removeContact(userId: String, relationshipId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                api.removeContact(relationshipId.ifBlank { userId })
                contactDao.deleteByUserOrRelationship(userId, relationshipId)
            }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
        }

    suspend fun sendChatMessage(peerUserId: String, rawText: String, kind: String = "text") {
        withContext(Dispatchers.IO) {
            val myUserId = keyManager.getUserId() ?: return@withContext
            val myNick = keyManager.getUserNick() ?: "voce"
            val msgId = UUID.randomUUID().toString()
            val sentAt = System.currentTimeMillis() / 1000L

            val message = MessageEntity(
                msgId = msgId,
                peerUserId = peerUserId,
                senderId = myUserId,
                senderNick = myNick,
                text = rawText,
                kind = kind,
                isOutgoing = true,
                status = "pending_local",
                sentAt = sentAt,
            )
            messageDao.upsert(message)

            val preview = if (kind == "action") "* $myNick $rawText" else rawText
            contactDao.updateLastMessagePreview(peerUserId, preview, sentAt)

            outboxDao.enqueue(
                OutboxMessageEntity(
                    msgId = msgId,
                    toUserId = peerUserId,
                    text = rawText,
                    kind = kind,
                    sentAt = sentAt,
                )
            )
            soundPlayer.playOutgoingSend()
            flushOutbox()
        }
    }

    suspend fun insertLocalSystemMessage(peerUserId: String, text: String) {
        withContext(Dispatchers.IO) {
            val msg = MessageEntity(
                msgId = UUID.randomUUID().toString(),
                peerUserId = peerUserId,
                senderId = "system",
                senderNick = "***",
                text = text,
                kind = "system",
                isOutgoing = false,
                status = "read",
                sentAt = System.currentTimeMillis() / 1000L,
            )
            messageDao.upsert(msg)
        }
    }

    suspend fun markConversationRead(peerUserId: String) {
        withContext(Dispatchers.IO) {
            contactDao.clearUnread(peerUserId)
            val unread = messageDao.getUnreadIncomingMessages(peerUserId)
            if (unread.isNotEmpty()) {
                val now = System.currentTimeMillis() / 1000L
                unread.forEach { msg ->
                    transport.sendAck(msg.msgId, msg.senderId, "read", now)
                }
                messageDao.markIncomingAsRead(peerUserId)
            }
        }
    }

    suspend fun clearConversation(peerUserId: String) {
        withContext(Dispatchers.IO) {
            messageDao.clearConversation(peerUserId)
            contactDao.updateLastMessagePreview(peerUserId, "", 0L)
        }
    }

    fun sendTyping(peerUserId: String, isTyping: Boolean) {
        transport.sendTyping(peerUserId, isTyping)
    }

    suspend fun measurePingLatency(): Long? = transport.pingAndMeasureLatency()

    suspend fun flushOutbox() {
        outboxMutex.withLock {
            if (transport.connectionStatus.value != ConnectionStatus.ONLINE) return
            val batch = outboxDao.getPendingBatch()
            for (item in batch) {
                val sent = transport.sendMessage(
                    msgId = item.msgId,
                    toUserId = item.toUserId,
                    text = item.text,
                    kind = item.kind,
                    sentAt = item.sentAt,
                )
                if (sent) {
                    outboxDao.removeById(item.msgId)
                } else {
                    outboxDao.incrementRetry(item.msgId)
                    break
                }
            }
        }
    }

    suspend fun exportEncryptedBackup(password: String, onlyPeerUserId: String? = null): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val myNick = keyManager.getUserNick() ?: "usuario"
                val contacts = if (onlyPeerUserId != null) {
                    listOfNotNull(contactDao.getContactById(onlyPeerUserId))
                } else {
                    contactDao.getApprovedContactsSnapshot()
                }
                val messages = if (onlyPeerUserId != null) {
                    messageDao.getConversationSnapshot(onlyPeerUserId)
                } else {
                    messageDao.getAllMessagesSnapshot()
                }

                val payload = PlainBackupPayload(
                    exportedByNick = myNick,
                    exportedAt = System.currentTimeMillis() / 1000L,
                    contacts = contacts.map {
                        BackupContactDto(
                            userId = it.userId,
                            nick = it.nick,
                            relationshipId = it.relationshipId,
                            status = it.status,
                            lastSeen = it.lastSeen,
                        )
                    },
                    messages = messages.map {
                        BackupMessageDto(
                            msgId = it.msgId,
                            peerUserId = it.peerUserId,
                            senderId = it.senderId,
                            senderNick = it.senderNick,
                            text = it.text,
                            kind = it.kind,
                            isOutgoing = it.isOutgoing,
                            status = it.status,
                            sentAt = it.sentAt,
                        )
                    },
                )
                BackupCrypto.encryptBackup(payload, password)
            }
        }

    suspend fun importEncryptedBackup(encryptedJson: String, password: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = BackupCrypto.decryptBackup(encryptedJson, password)
                val restoredContacts = payload.contacts.map {
                    ContactEntity(
                        userId = it.userId,
                        nick = it.nick,
                        relationshipId = it.relationshipId,
                        status = it.status,
                        online = false,
                        lastSeen = it.lastSeen,
                    )
                }
                if (restoredContacts.isNotEmpty()) {
                    contactDao.upsertAll(restoredContacts)
                }
                val restoredMessages = payload.messages.map {
                    MessageEntity(
                        msgId = it.msgId,
                        peerUserId = it.peerUserId,
                        senderId = it.senderId,
                        senderNick = it.senderNick,
                        text = it.text,
                        kind = it.kind,
                        isOutgoing = it.isOutgoing,
                        status = it.status,
                        sentAt = it.sentAt,
                    )
                }
                if (restoredMessages.isNotEmpty()) {
                    messageDao.upsertAll(restoredMessages)
                }
                restoredMessages.size
            }
        }

    private fun observeConnectionForOutboxFlush() {
        scope.launch {
            transport.connectionStatus.collect { status ->
                if (status == ConnectionStatus.ONLINE) {
                    flushOutbox()
                    runCatching { syncContactsAndInvite() }
                }
            }
        }
    }

    private fun observeTransportEvents() {
        scope.launch {
            transport.events.collect { event ->
                when (event) {
                    is TransportEvent.IncomingMessage -> handleIncomingMessage(event)
                    is TransportEvent.MessageAck -> handleMessageAck(event)
                    is TransportEvent.TypingIndicator -> {
                        val updated = _typingPeers.value.toMutableMap()
                        updated[event.fromUserId] = event.isTyping
                        _typingPeers.value = updated
                    }
                    is TransportEvent.PresenceChanged -> {
                        contactDao.updatePresence(event.userId, event.online, event.lastSeen)
                    }
                    is TransportEvent.ContactEvent -> {
                        handleContactEvent(event)
                    }
                    is TransportEvent.Authenticated -> {
                        flushOutbox()
                    }
                    else -> Unit
                }
            }
        }
    }

    private suspend fun handleIncomingMessage(event: TransportEvent.IncomingMessage) {
        val peerId = event.fromUserId
        val contact = contactDao.getContactById(peerId)
        val senderNick = event.fromNick ?: contact?.nick ?: peerId
        val inForeground = isAppInForeground()
        val isActiveChat = inForeground && activeChatPeerId == peerId
        val now = System.currentTimeMillis() / 1000L

        val message = MessageEntity(
            msgId = event.msgId,
            peerUserId = peerId,
            senderId = peerId,
            senderNick = senderNick,
            text = event.text,
            kind = event.kind,
            isOutgoing = false,
            status = if (isActiveChat) "read" else "delivered",
            sentAt = event.sentAt,
        )
        val insertedId = messageDao.insertIfAbsent(message)

        // Confirm delivery immediately so Cloudflare Durable Object permanently deletes it from queue
        transport.sendAck(event.msgId, peerId, "delivered", now)
        if (isActiveChat) {
            transport.sendAck(event.msgId, peerId, "read", now)
        }

        if (insertedId != -1L) {
            val preview = if (event.kind == "action") "* $senderNick ${event.text}" else event.text
            if (isActiveChat) {
                contactDao.updateLastMessagePreview(peerId, preview, event.sentAt)
            } else {
                contactDao.recordIncomingMessage(peerId, preview, event.sentAt)
            }

            if (inForeground) {
                soundPlayer.playIncomingMessage()
            } else {
                notifyBackgroundAlert(senderNick = senderNick, customText = null)
            }
        }

        // Clear typing indicator once message arrives
        val updatedTyping = _typingPeers.value.toMutableMap()
        updatedTyping[peerId] = false
        _typingPeers.value = updatedTyping
    }

    private suspend fun notifyBackgroundAlert(senderNick: String?, customText: String?) {
        val settings = runCatching { preferences.settingsFlow.first() }.getOrNull()
        val soundEnabled = settings?.soundEnabled ?: true
        val soundPreset = settings?.soundPreset ?: RetroSoundPreset.BEEP_90S

        val canPostNotification = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        if (canPostNotification) {
            IrcMessagingService.showPrivacySafeNotification(
                context = appContext,
                soundEnabled = soundEnabled,
                soundPreset = soundPreset,
                senderNick = senderNick,
                customText = customText,
            )
        } else {
            soundPlayer.playIncomingMessage()
        }
    }

    private suspend fun handleMessageAck(event: TransportEvent.MessageAck) {
        val mapped = when (event.status) {
            "server" -> "sent_server"
            "delivered" -> "delivered"
            "read" -> "read"
            else -> return
        }
        messageDao.updateStatus(event.msgId, mapped)
    }

    private suspend fun handleContactEvent(event: TransportEvent.ContactEvent) {
        when (event.event) {
            "request" -> {
                contactDao.upsert(
                    ContactEntity(
                        userId = event.contact.userId,
                        nick = event.contact.nick,
                        relationshipId = event.contact.relationshipId,
                        status = "pending_incoming",
                        online = false,
                        lastSeen = event.contact.lastSeen,
                    )
                )
                if (isAppInForeground()) {
                    soundPlayer.playContactRequest()
                } else {
                    notifyBackgroundAlert(
                        senderNick = null,
                        customText = "*** Nova solicitação de contato de @${event.contact.nick}",
                    )
                }
            }
            "accepted" -> {
                contactDao.upsert(
                    ContactEntity(
                        userId = event.contact.userId,
                        nick = event.contact.nick,
                        relationshipId = event.contact.relationshipId,
                        status = "approved",
                        online = event.contact.online,
                        lastSeen = event.contact.lastSeen,
                    )
                )
            }
            "removed" -> {
                contactDao.deleteByUserOrRelationship(event.contact.userId, event.contact.relationshipId)
            }
        }
    }
}
