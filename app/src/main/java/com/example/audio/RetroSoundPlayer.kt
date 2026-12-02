package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.net.Uri
import com.example.R
import com.example.data.local.PreferencesDataStore
import com.example.data.local.RetroSoundPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RetroSoundPlayer(
    private val context: Context,
    preferences: PreferencesDataStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(audioAttributes)
        .build()

    private val presetSoundIds: Map<RetroSoundPreset, Int> = mapOf(
        RetroSoundPreset.BEEP_90S to soundPool.load(context, R.raw.retro_beep, 1),
        RetroSoundPreset.CHIME_90S to soundPool.load(context, R.raw.retro_chime, 1),
        RetroSoundPreset.PING_DIGITAL to soundPool.load(context, R.raw.retro_ping, 1),
    )

    private val sendSoundId: Int = soundPool.load(context, R.raw.retro_send, 1)

    @Volatile
    var soundEnabled: Boolean = true
        private set

    @Volatile
    var activePreset: RetroSoundPreset = RetroSoundPreset.BEEP_90S
        private set

    init {
        scope.launch {
            preferences.settingsFlow.collect { settings ->
                soundEnabled = settings.soundEnabled
                activePreset = settings.soundPreset
            }
        }
    }

    fun playIncomingMessage() {
        if (!soundEnabled || isDeviceSilent()) return
        val soundId = presetSoundIds[activePreset] ?: return
        soundPool.play(soundId, 0.9f, 0.9f, 1, 0, 1.0f)
    }

    fun playContactRequest() {
        if (!soundEnabled || isDeviceSilent()) return
        val soundId = presetSoundIds[RetroSoundPreset.CHIME_90S] ?: return
        soundPool.play(soundId, 0.85f, 0.85f, 1, 0, 1.0f)
    }

    fun playOutgoingSend() {
        if (!soundEnabled || isDeviceSilent()) return
        soundPool.play(sendSoundId, 0.45f, 0.45f, 0, 0, 1.0f)
    }

    fun previewPreset(preset: RetroSoundPreset) {
        val soundId = presetSoundIds[preset] ?: return
        soundPool.play(soundId, 0.9f, 0.9f, 1, 0, 1.0f)
    }

    private fun isDeviceSilent(): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL
    }

    companion object {
        fun notificationSoundUri(context: Context, preset: RetroSoundPreset): Uri =
            Uri.parse("android.resource://${context.packageName}/${preset.rawResId}")
    }
}
