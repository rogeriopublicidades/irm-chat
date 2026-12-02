package com.example

import android.app.Application
import com.example.audio.RetroSoundPlayer
import com.example.data.local.IrcDatabase
import com.example.data.local.PreferencesDataStore
import com.example.data.remote.NetworkClientProvider
import com.example.data.remote.ws.ChatTransport
import com.example.data.remote.ws.OkHttpChatTransport
import com.example.data.repository.AuthRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.DefaultAuthRepository
import com.example.security.SecureKeyManager

class AppContainer(application: Application) {
    val keyManager = SecureKeyManager(application)
    val preferences = PreferencesDataStore(application)
    val soundPlayer by lazy {
        RetroSoundPlayer(application, preferences)
    }
    val database: IrcDatabase by lazy {
        IrcDatabase.getInstance(application, keyManager.getOrCreateDatabasePassphrase())
    }
    val networkProvider = NetworkClientProvider(keyManager)
    val chatTransport: ChatTransport by lazy {
        OkHttpChatTransport(networkProvider)
    }
    val authRepository: AuthRepository by lazy {
        DefaultAuthRepository(
            api = networkProvider.apiService,
            networkProvider = networkProvider,
            keyManager = keyManager,
            database = database,
            chatTransport = chatTransport,
        )
    }
    val chatRepository: ChatRepository by lazy {
        ChatRepository(
            api = networkProvider.apiService,
            networkProvider = networkProvider,
            contactDao = database.contactDao(),
            messageDao = database.messageDao(),
            outboxDao = database.outboxDao(),
            keyManager = keyManager,
            transport = chatTransport,
            soundPlayer = soundPlayer,
        )
    }
}

class IrcChatApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
