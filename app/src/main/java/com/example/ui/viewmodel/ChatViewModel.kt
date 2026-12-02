package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.IrcChatApplication
import com.example.data.local.entity.ContactEntity
import com.example.data.local.entity.MessageEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(
    application: Application,
    private val peerUserId: String,
) : AndroidViewModel(application) {

    private val container = (application as IrcChatApplication).container
    private val chatRepo = container.chatRepository
    private val authRepo = container.authRepository

    val contact: StateFlow<ContactEntity?> = chatRepo.observeContact(peerUserId).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val messages: StateFlow<List<MessageEntity>> = chatRepo.observeConversation(peerUserId).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val isPeerTyping: StateFlow<Boolean> = chatRepo.typingPeers
        .map { it[peerUserId] == true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _myNick = MutableStateFlow(authRepo.getCachedSession()?.nick ?: "voce")
    val myNick: StateFlow<String> = _myNick.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var typingStopJob: Job? = null
    private var currentlyTyping = false

    init {
        chatRepo.setActiveChatPeer(peerUserId)
        viewModelScope.launch {
            chatRepo.markConversationRead(peerUserId)
        }
    }

    override fun onCleared() {
        chatRepo.setActiveChatPeer(null)
        if (currentlyTyping) {
            chatRepo.sendTyping(peerUserId, false)
        }
        super.onCleared()
    }

    fun markRead() {
        viewModelScope.launch {
            chatRepo.markConversationRead(peerUserId)
        }
    }

    fun onInputChanged(newValue: String) {
        _inputText.value = newValue
        if (newValue.isNotBlank() && !newValue.startsWith("/")) {
            if (!currentlyTyping) {
                currentlyTyping = true
                chatRepo.sendTyping(peerUserId, true)
            }
            typingStopJob?.cancel()
            typingStopJob = viewModelScope.launch {
                delay(2_500L)
                currentlyTyping = false
                chatRepo.sendTyping(peerUserId, false)
            }
        } else if (currentlyTyping) {
            currentlyTyping = false
            typingStopJob?.cancel()
            chatRepo.sendTyping(peerUserId, false)
        }
    }

    fun sendCurrentInput() {
        val raw = _inputText.value.trim()
        if (raw.isEmpty()) return
        _inputText.value = ""
        typingStopJob?.cancel()
        if (currentlyTyping) {
            currentlyTyping = false
            chatRepo.sendTyping(peerUserId, false)
        }

        viewModelScope.launch {
            when {
                raw.equals("/clear", ignoreCase = true) -> {
                    chatRepo.clearConversation(peerUserId)
                    chatRepo.insertLocalSystemMessage(peerUserId, "Tela limpa localmente.")
                }
                raw.equals("/ping", ignoreCase = true) -> {
                    val rtt = chatRepo.measurePingLatency()
                    val text = if (rtt != null) "PONG: ${rtt}ms" else "PING timeout (servidor offline)"
                    chatRepo.insertLocalSystemMessage(peerUserId, text)
                }
                raw.startsWith("/me ", ignoreCase = true) -> {
                    val actionText = raw.substring(4).trim()
                    if (actionText.isNotEmpty()) {
                        chatRepo.sendChatMessage(peerUserId, actionText, kind = "action")
                    }
                }
                raw.startsWith("/nick ", ignoreCase = true) -> {
                    val newNick = raw.substring(6).trim()
                    authRepo.updateNick(newNick)
                        .onSuccess { updated ->
                            _myNick.value = updated
                            chatRepo.insertLocalSystemMessage(
                                peerUserId,
                                "Você agora é conhecido como @$updated",
                            )
                        }
                        .onFailure { err ->
                            chatRepo.insertLocalSystemMessage(
                                peerUserId,
                                "Erro ao alterar nick: ${err.message}",
                            )
                        }
                }
                raw.startsWith("/") -> {
                    chatRepo.insertLocalSystemMessage(
                        peerUserId,
                        "Comandos: /me <ação>, /clear, /ping, /nick <novo_nick>",
                    )
                }
                else -> {
                    chatRepo.sendChatMessage(peerUserId, raw, kind = "text")
                }
            }
        }
    }

    fun clearScreen() {
        viewModelScope.launch {
            chatRepo.clearConversation(peerUserId)
            chatRepo.insertLocalSystemMessage(peerUserId, "Histórico local da janela limpo.")
        }
    }

    suspend fun exportChatBackup(password: String): Result<String> {
        return chatRepo.exportEncryptedBackup(password, onlyPeerUserId = peerUserId)
    }

    fun removeContact(onRemoved: () -> Unit) {
        viewModelScope.launch {
            val relId = contact.value?.relationshipId ?: peerUserId
            chatRepo.removeContact(peerUserId, relId)
                .onSuccess { onRemoved() }
                .onFailure { _statusBanner.value = "Erro: ${it.message}" }
        }
    }

    fun blockContact(onBlocked: () -> Unit) {
        viewModelScope.launch {
            val relId = contact.value?.relationshipId ?: peerUserId
            chatRepo.blockContact(peerUserId, relId)
                .onSuccess { onBlocked() }
                .onFailure { _statusBanner.value = "Erro: ${it.message}" }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }
}
