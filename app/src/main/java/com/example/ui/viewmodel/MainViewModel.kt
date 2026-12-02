package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.IrcChatApplication
import com.example.data.local.IrcFontScale
import com.example.data.local.IrcThemeOption
import com.example.data.local.IrcUiSettings
import com.example.data.local.RetroSoundPreset
import com.example.data.local.entity.ContactEntity
import com.example.data.remote.ws.ConnectionStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthDestination {
    data object Pending : AuthDestination
    data object Login : AuthDestination
    data object Home : AuthDestination
}

data class BootState(
    val logs: List<String> = emptyList(),
    val destination: AuthDestination = AuthDestination.Pending,
)

data class AuthUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val infoMessage: String? = null,
    val recoverStep: Int = 1,
    val recoverEmail: String = "",
)

data class InviteUiState(
    val myCode: String = "IRM-0000-0000",
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as IrcChatApplication).container
    private val authRepo = container.authRepository
    private val chatRepo = container.chatRepository
    private val preferences = container.preferences
    private val soundPlayer = container.soundPlayer

    val uiSettings: StateFlow<IrcUiSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = IrcUiSettings(),
    )

    val connectionStatus: StateFlow<ConnectionStatus> = chatRepo.connectionStatus

    val approvedContacts: StateFlow<List<ContactEntity>> = chatRepo.observeApprovedContacts().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val pendingRequests: StateFlow<List<ContactEntity>> = chatRepo.observePendingIncoming().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _bootState = MutableStateFlow(BootState())
    val bootState: StateFlow<BootState> = _bootState.asStateFlow()

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _inviteState = MutableStateFlow(
        InviteUiState(myCode = authRepo.getCachedSession()?.inviteCode ?: "---")
    )
    val inviteState: StateFlow<InviteUiState> = _inviteState.asStateFlow()

    private val _currentNick = MutableStateFlow(authRepo.getCachedSession()?.nick ?: "usuario")
    val currentNick: StateFlow<String> = _currentNick.asStateFlow()

    private val _serverUrl = MutableStateFlow(authRepo.getServerUrl())
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _settingsFeedback = MutableStateFlow<String?>(null)
    val settingsFeedback: StateFlow<String?> = _settingsFeedback.asStateFlow()

    init {
        runBootSequence()
    }

    private fun runBootSequence() {
        viewModelScope.launch {
            val logs = mutableListOf<String>()
            fun append(line: String) {
                logs.add(line)
                _bootState.update { it.copy(logs = logs.toList()) }
            }

            append("*** IRM-CHAT KERNEL v1.0 BOOTING...")
            delay(180)
            // Touch database to verify SQLCipher + Keystore initialization
            runCatching { container.database.openHelper.writableDatabase }
                .onSuccess { append("*** Inicializando banco SQLCipher (Android Keystore)... OK") }
                .onFailure { append("*** Erro ao abrir SQLCipher: ${it.localizedMessage}") }
            delay(200)

            if (!authRepo.hasActiveToken()) {
                append("*** Nenhuma sessão ativa encontrada.")
                delay(220)
                _bootState.update { it.copy(destination = AuthDestination.Login) }
                return@launch
            }

            append("*** Validando token de sessão salvo...")
            val sessionResult = authRepo.validateSavedToken()
            sessionResult.onSuccess { session ->
                _currentNick.value = session.nick
                _inviteState.update { it.copy(myCode = session.inviteCode ?: it.myCode) }
                append("*** Autenticado como @${session.nick}")
                append("*** Conectando ao gateway WebSocket...")
                chatRepo.syncContactsAndInvite()
                delay(220)
                _bootState.update { it.copy(destination = AuthDestination.Home) }
            }.onFailure { err ->
                append("*** Sessão expirada: ${err.message}")
                delay(260)
                _bootState.update { it.copy(destination = AuthDestination.Login) }
            }
        }
    }

    fun clearAuthFeedback() {
        _authState.update { it.copy(error = null, infoMessage = null) }
    }

    fun login(identifier: String, password: String, onSuccess: () -> Unit) {
        if (identifier.isBlank() || password.isBlank()) {
            _authState.update { it.copy(error = "Preencha usuário/e-mail e senha.") }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null, infoMessage = null) }
            authRepo.login(identifier, password)
                .onSuccess { session ->
                    _currentNick.value = session.nick
                    _inviteState.update { it.copy(myCode = session.inviteCode ?: "---") }
                    chatRepo.syncContactsAndInvite()
                    _authState.update { it.copy(isLoading = false) }
                    onSuccess()
                }
                .onFailure { err ->
                    _authState.update { it.copy(isLoading = false, error = err.message) }
                }
        }
    }

    fun register(nick: String, email: String, password: String, confirm: String, onSuccess: () -> Unit) {
        val trimmedNick = nick.trim()
        if (!Regex("^[a-zA-Z0-9_]{3,20}$").matches(trimmedNick)) {
            _authState.update {
                it.copy(error = "Apelido inválido: use 3-20 caracteres (letras, números ou _).")
            }
            return
        }
        if (!email.contains("@") || email.trim().length < 5) {
            _authState.update { it.copy(error = "Informe um e-mail válido.") }
            return
        }
        if (password.length < 6) {
            _authState.update { it.copy(error = "A senha deve ter ao menos 6 caracteres.") }
            return
        }
        if (password != confirm) {
            _authState.update { it.copy(error = "As senhas não conferem.") }
            return
        }

        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null, infoMessage = null) }
            authRepo.register(trimmedNick, email, password)
                .onSuccess { session ->
                    _currentNick.value = session.nick
                    _inviteState.update { it.copy(myCode = session.inviteCode ?: "---") }
                    _authState.update { it.copy(isLoading = false) }
                    onSuccess()
                }
                .onFailure { err ->
                    _authState.update { it.copy(isLoading = false, error = err.message) }
                }
        }
    }

    fun requestRecoveryCode(email: String) {
        if (!email.contains("@")) {
            _authState.update { it.copy(error = "Informe um e-mail válido.") }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null, infoMessage = null) }
            authRepo.requestPasswordRecovery(email)
                .onSuccess { msg ->
                    _authState.update {
                        it.copy(
                            isLoading = false,
                            recoverStep = 2,
                            recoverEmail = email.trim(),
                            infoMessage = msg,
                        )
                    }
                }
                .onFailure { err ->
                    _authState.update { it.copy(isLoading = false, error = err.message) }
                }
        }
    }

    fun confirmPasswordReset(code: String, newPassword: String, onComplete: () -> Unit) {
        if (code.trim().length != 6) {
            _authState.update { it.copy(error = "Digite o código de 6 dígitos.") }
            return
        }
        if (newPassword.length < 6) {
            _authState.update { it.copy(error = "Nova senha deve ter ao menos 6 caracteres.") }
            return
        }
        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, error = null, infoMessage = null) }
            authRepo.confirmPasswordRecovery(_authState.value.recoverEmail, code, newPassword)
                .onSuccess { msg ->
                    _authState.update {
                        it.copy(isLoading = false, recoverStep = 1, infoMessage = msg)
                    }
                    onComplete()
                }
                .onFailure { err ->
                    _authState.update { it.copy(isLoading = false, error = err.message) }
                }
        }
    }

    fun resetRecoverWizard() {
        _authState.update { it.copy(recoverStep = 1, error = null, infoMessage = null) }
    }

    fun refreshContactsAndInvite() {
        viewModelScope.launch {
            chatRepo.syncContactsAndInvite()
                .onSuccess { code ->
                    if (!code.isNullOrBlank()) {
                        _inviteState.update { it.copy(myCode = code) }
                    }
                }
        }
    }

    fun acceptRequest(relationshipId: String) {
        viewModelScope.launch {
            chatRepo.acceptContact(relationshipId)
        }
    }

    fun rejectRequest(relationshipId: String, userId: String) {
        viewModelScope.launch {
            chatRepo.rejectContact(relationshipId, userId)
        }
    }

    fun regenerateInviteCode() {
        viewModelScope.launch {
            _inviteState.update { it.copy(isLoading = true, statusMessage = null, isError = false) }
            chatRepo.regenerateInviteCode()
                .onSuccess { newCode ->
                    _inviteState.update {
                        it.copy(
                            myCode = newCode,
                            isLoading = false,
                            statusMessage = "*** Novo código gerado. Código anterior invalidado.",
                            isError = false,
                        )
                    }
                }
                .onFailure { err ->
                    _inviteState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = "*** Erro: ${err.message}",
                            isError = true,
                        )
                    }
                }
        }
    }

    fun sendInviteRequest(friendCode: String) {
        if (friendCode.isBlank()) {
            _inviteState.update {
                it.copy(statusMessage = "*** Informe o código do conhecido.", isError = true)
            }
            return
        }
        viewModelScope.launch {
            _inviteState.update { it.copy(isLoading = true, statusMessage = null, isError = false) }
            chatRepo.sendInviteRequest(friendCode)
                .onSuccess { msg ->
                    _inviteState.update {
                        it.copy(isLoading = false, statusMessage = "*** $msg", isError = false)
                    }
                }
                .onFailure { err ->
                    _inviteState.update {
                        it.copy(isLoading = false, statusMessage = "*** Erro: ${err.message}", isError = true)
                    }
                }
        }
    }

    fun setTheme(theme: IrcThemeOption) {
        viewModelScope.launch { preferences.setTheme(theme) }
    }

    fun setFontScale(scale: IrcFontScale) {
        viewModelScope.launch { preferences.setFontScale(scale) }
    }

    fun setShowSeconds(show: Boolean) {
        viewModelScope.launch { preferences.setShowSeconds(show) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setSoundEnabled(enabled) }
    }

    fun setSoundPreset(preset: RetroSoundPreset) {
        viewModelScope.launch {
            preferences.setSoundPreset(preset)
            soundPlayer.previewPreset(preset)
        }
    }

    fun previewSoundPreset(preset: RetroSoundPreset) {
        soundPlayer.previewPreset(preset)
    }

    fun updateServerUrl(newUrl: String) {
        val raw = newUrl.trim().trimEnd('/')
        val cleaned = when {
            raw.startsWith("wss://", ignoreCase = true) -> "https://" + raw.substring(6)
            raw.startsWith("ws://", ignoreCase = true) -> "http://" + raw.substring(5)
            else -> raw
        }
        if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) {
            _settingsFeedback.value = "*** URL inválida (use https://... ou http://...)"
            return
        }
        authRepo.updateServerUrl(cleaned)
        _serverUrl.value = cleaned
        _settingsFeedback.value = "*** Servidor atualizado para $cleaned"
    }

    fun ensureSocketConnected() {
        authRepo.ensureSocketConnected()
    }

    suspend fun generateEncryptedBackup(password: String): Result<String> {
        return chatRepo.exportEncryptedBackup(password)
    }

    fun restoreEncryptedBackup(encryptedJson: String, password: String) {
        viewModelScope.launch {
            chatRepo.importEncryptedBackup(encryptedJson, password)
                .onSuccess { count ->
                    _settingsFeedback.value = "*** Backup restaurado: $count mensagens importadas."
                }
                .onFailure { err ->
                    _settingsFeedback.value = "*** Falha ao importar backup: ${err.message}"
                }
        }
    }

    fun notifySettingsFeedback(msg: String) {
        _settingsFeedback.value = msg
    }

    fun clearSettingsFeedback() {
        _settingsFeedback.value = null
    }

    fun refreshMyNickFromCache() {
        _currentNick.value = authRepo.getCachedSession()?.nick ?: _currentNick.value
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            authRepo.logout(clearLocalDatabase = false)
            _bootState.update { it.copy(destination = AuthDestination.Login) }
            onLoggedOut()
        }
    }
}
