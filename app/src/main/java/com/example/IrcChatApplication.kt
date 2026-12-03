package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle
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
import java.util.concurrent.atomic.AtomicInteger

class AppContainer(
    private val application: Application,
    private val isAppInForeground: () -> Boolean,
) {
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
            appContext = application,
            api = networkProvider.apiService,
            networkProvider = networkProvider,
            contactDao = database.contactDao(),
            messageDao = database.messageDao(),
            outboxDao = database.outboxDao(),
            keyManager = keyManager,
            transport = chatTransport,
            soundPlayer = soundPlayer,
            preferences = preferences,
            isAppInForeground = isAppInForeground,
        )
    }
}

class IrcChatApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val startedActivities = AtomicInteger(0)

    fun isAppInForeground(): Boolean = startedActivities.get() > 0

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, ::isAppInForeground)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) {
                startedActivities.incrementAndGet()
            }
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) {
                startedActivities.updateAndGet { current -> (current - 1).coerceAtLeast(0) }
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
