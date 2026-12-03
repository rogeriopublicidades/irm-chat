package com.example.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.IrcChatApplication
import com.example.MainActivity
import com.example.R
import com.example.audio.RetroSoundPlayer
import com.example.data.local.RetroSoundPreset
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class IrcMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val app = applicationContext as? IrcChatApplication ?: return
        serviceScope.launch {
            app.container.authRepository.syncFcmToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        // Zero-content wake-up ping: trigger background sync worker to pull & ACK from Durable Object
        val work = OneTimeWorkRequestBuilder<WakeUpSyncWorker>().build()
        WorkManager.getInstance(applicationContext).enqueue(work)

        val app = applicationContext as? IrcChatApplication
        val settings = runCatching {
            runBlocking { app?.container?.preferences?.settingsFlow?.first() }
        }.getOrNull()

        showPrivacySafeNotification(
            context = applicationContext,
            soundEnabled = settings?.soundEnabled ?: true,
            soundPreset = settings?.soundPreset ?: RetroSoundPreset.BEEP_90S,
        )
    }

    companion object {
        private const val NOTIFICATION_ID = 9001

        fun showPrivacySafeNotification(
            context: Context,
            soundEnabled: Boolean = true,
            soundPreset: RetroSoundPreset = RetroSoundPreset.BEEP_90S,
            senderNick: String? = null,
            customText: String? = null,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val channelId = if (soundEnabled) {
                "irm_wake_${soundPreset.name.lowercase()}"
            } else {
                "irm_wake_silent"
            }

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                channelId,
                "Mensagens Privadas IRM-Chat",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificações com alertas retrô sem expor conteúdo"
                if (soundEnabled) {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    setSound(RetroSoundPlayer.notificationSoundUri(context, soundPreset), attrs)
                } else {
                    setSound(null, null)
                }
            }
            manager.createNotificationChannel(channel)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val contentText = when {
                !customText.isNullOrBlank() -> customText
                !senderNick.isNullOrBlank() -> "*** Nova mensagem privada de @$senderNick"
                else -> "*** Nova mensagem privada aguardando leitura"
            }

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("IRM-Chat")
                .setContentText(contentText)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }
}

class WakeUpSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? IrcChatApplication ?: return Result.failure()
        val token = app.container.keyManager.getToken() ?: return Result.success()
        app.container.chatTransport.connect(token)
        delay(4_000L)
        app.container.chatRepository.flushOutbox()
        return Result.success()
    }
}
