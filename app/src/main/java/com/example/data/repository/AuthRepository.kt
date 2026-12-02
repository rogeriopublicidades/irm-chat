package com.example.data.repository

import com.example.data.local.IrcDatabase
import com.example.data.remote.IrcApiService
import com.example.data.remote.NetworkClientProvider
import com.example.data.remote.dto.FcmTokenRequest
import com.example.data.remote.dto.LoginRequest
import com.example.data.remote.dto.RecoverConfirmBody
import com.example.data.remote.dto.RecoverRequestBody
import com.example.data.remote.dto.RegisterRequest
import com.example.data.remote.dto.UpdateNickRequest
import com.example.data.remote.ws.ChatTransport
import com.example.security.SecureKeyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SessionUser(
    val userId: String,
    val nick: String,
    val email: String,
    val inviteCode: String?,
)

interface AuthRepository {
    fun getCachedSession(): SessionUser?
    fun hasActiveToken(): Boolean
    fun getServerUrl(): String
    fun updateServerUrl(url: String)
    fun ensureSocketConnected()
    suspend fun validateSavedToken(): Result<SessionUser>
    suspend fun login(identifier: String, password: String): Result<SessionUser>
    suspend fun register(nick: String, email: String, password: String): Result<SessionUser>
    suspend fun requestPasswordRecovery(email: String): Result<String>
    suspend fun confirmPasswordRecovery(email: String, code: String, newPassword: String): Result<String>
    suspend fun updateNick(newNick: String): Result<String>
    suspend fun syncFcmToken(token: String)
    suspend fun logout(clearLocalDatabase: Boolean = false)
}

class DefaultAuthRepository(
    private val api: IrcApiService,
    private val networkProvider: NetworkClientProvider,
    private val keyManager: SecureKeyManager,
    private val database: IrcDatabase,
    private val chatTransport: ChatTransport,
) : AuthRepository {

    override fun getCachedSession(): SessionUser? {
        val token = keyManager.getToken() ?: return null
        if (token.isBlank()) return null
        val userId = keyManager.getUserId() ?: return null
        val nick = keyManager.getUserNick() ?: return null
        val email = keyManager.getUserEmail() ?: ""
        return SessionUser(
            userId = userId,
            nick = nick,
            email = email,
            inviteCode = keyManager.getInviteCode(),
        )
    }

    override fun hasActiveToken(): Boolean = !keyManager.getToken().isNullOrBlank()

    override fun getServerUrl(): String = keyManager.getServerUrl()

    override fun updateServerUrl(url: String) {
        keyManager.setServerUrl(url)
        val token = keyManager.getToken()
        if (!token.isNullOrBlank()) {
            chatTransport.disconnect()
            chatTransport.connect(token)
        }
    }

    override fun ensureSocketConnected() {
        val token = keyManager.getToken()
        if (!token.isNullOrBlank()) {
            chatTransport.connect(token)
        }
    }

    override suspend fun validateSavedToken(): Result<SessionUser> = withContext(Dispatchers.IO) {
        val token = keyManager.getToken()
        if (token.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Sem sessão salva"))
        }
        runCatching {
            val me = api.getMe()
            keyManager.saveSession(
                token = token,
                userId = me.user.id,
                nick = me.user.nick,
                email = me.user.email,
                inviteCode = me.inviteCode,
            )
            chatTransport.connect(token)
            keyManager.getFcmToken()?.let { fcm ->
                runCatching { api.registerFcmToken(FcmTokenRequest(fcm)) }
            }
            SessionUser(me.user.id, me.user.nick, me.user.email, me.inviteCode)
        }.recoverCatching { err ->
            // If offline, fall back to cached session if it exists; only fail on explicit 401
            val msg = networkProvider.extractErrorMessage(err)
            if (msg.contains("401") || msg.contains("autorizado", ignoreCase = true)) {
                keyManager.clearSession()
                throw IllegalStateException(msg)
            }
            getCachedSession() ?: throw IllegalStateException(msg)
        }
    }

    override suspend fun login(identifier: String, password: String): Result<SessionUser> =
        withContext(Dispatchers.IO) {
            runCatching {
                val res = api.login(LoginRequest(identifier.trim(), password))
                keyManager.saveSession(
                    token = res.token,
                    userId = res.user.id,
                    nick = res.user.nick,
                    email = res.user.email,
                    inviteCode = res.inviteCode,
                )
                chatTransport.connect(res.token)
                keyManager.getFcmToken()?.let { fcm ->
                    runCatching { api.registerFcmToken(FcmTokenRequest(fcm)) }
                }
                SessionUser(res.user.id, res.user.nick, res.user.email, res.inviteCode)
            }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
        }

    override suspend fun register(nick: String, email: String, password: String): Result<SessionUser> =
        withContext(Dispatchers.IO) {
            runCatching {
                val res = api.register(RegisterRequest(nick.trim(), email.trim(), password))
                keyManager.saveSession(
                    token = res.token,
                    userId = res.user.id,
                    nick = res.user.nick,
                    email = res.user.email,
                    inviteCode = res.inviteCode,
                )
                chatTransport.connect(res.token)
                keyManager.getFcmToken()?.let { fcm ->
                    runCatching { api.registerFcmToken(FcmTokenRequest(fcm)) }
                }
                SessionUser(res.user.id, res.user.nick, res.user.email, res.inviteCode)
            }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
        }

    override suspend fun requestPasswordRecovery(email: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val res = api.recoverRequest(RecoverRequestBody(email.trim()))
                res.message ?: "Código enviado para o e-mail informado."
            }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
        }

    override suspend fun confirmPasswordRecovery(
        email: String,
        code: String,
        newPassword: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val res = api.recoverConfirm(RecoverConfirmBody(email.trim(), code.trim(), newPassword))
            res.message ?: "Senha redefinida com sucesso."
        }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
    }

    override suspend fun updateNick(newNick: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val res = api.updateNick(UpdateNickRequest(newNick.trim()))
            keyManager.updateNickAndToken(res.nick, res.token)
            if (!res.token.isNullOrBlank()) {
                chatTransport.disconnect()
                chatTransport.connect(res.token)
            }
            res.nick
        }.recoverCatching { throw IllegalStateException(networkProvider.extractErrorMessage(it)) }
    }

    override suspend fun syncFcmToken(token: String) {
        withContext(Dispatchers.IO) {
            keyManager.saveFcmToken(token)
            if (!keyManager.getToken().isNullOrBlank()) {
                runCatching { api.registerFcmToken(FcmTokenRequest(token)) }
            }
        }
    }

    override suspend fun logout(clearLocalDatabase: Boolean) {
        withContext(Dispatchers.IO) {
            chatTransport.disconnect()
            keyManager.clearSession()
            if (clearLocalDatabase) {
                database.messageDao().deleteAll()
                database.contactDao().deleteAll()
                database.outboxDao().deleteAll()
            }
        }
    }
}
