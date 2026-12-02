package com.example.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.BuildConfig
import java.security.SecureRandom
import java.util.Base64

class SecureKeyManager(context: Context) {

    private val masterKey: MasterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        PREFS_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun getOrCreateDatabasePassphrase(): ByteArray {
        val existing = prefs.getString(KEY_DB_PASSPHRASE, null)
        if (!existing.isNullOrEmpty()) {
            return Base64.getDecoder().decode(existing)
        }
        val randomBytes = ByteArray(32)
        SecureRandom().nextBytes(randomBytes)
        val encoded = Base64.getEncoder().encodeToString(randomBytes)
        prefs.edit().putString(KEY_DB_PASSPHRASE, encoded).apply()
        return randomBytes
    }

    fun saveSession(
        token: String,
        userId: String,
        nick: String,
        email: String,
        inviteCode: String?,
    ) {
        prefs.edit()
            .putString(KEY_JWT_TOKEN, token)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_USER_NICK, nick)
            .putString(KEY_USER_EMAIL, email)
            .apply {
                if (inviteCode != null) {
                    putString(KEY_INVITE_CODE, inviteCode)
                }
            }
            .apply()
    }

    fun updateNickAndToken(nick: String, newToken: String?) {
        prefs.edit()
            .putString(KEY_USER_NICK, nick)
            .apply {
                if (newToken != null) {
                    putString(KEY_JWT_TOKEN, newToken)
                }
            }
            .apply()
    }

    fun saveInviteCode(code: String) {
        prefs.edit().putString(KEY_INVITE_CODE, code).apply()
    }

    fun getToken(): String? = prefs.getString(KEY_JWT_TOKEN, null)
    fun getUserId(): String? = prefs.getString(KEY_USER_ID, null)
    fun getUserNick(): String? = prefs.getString(KEY_USER_NICK, null)
    fun getUserEmail(): String? = prefs.getString(KEY_USER_EMAIL, null)
    fun getInviteCode(): String? = prefs.getString(KEY_INVITE_CODE, null)

    fun getServerUrl(): String =
        prefs.getString(KEY_SERVER_URL, null)?.takeIf { it.isNotBlank() }
            ?: BuildConfig.DEFAULT_SERVER_URL

    fun setServerUrl(url: String) {
        val normalized = url.trim().trimEnd('/')
        prefs.edit().putString(KEY_SERVER_URL, normalized).apply()
    }

    fun saveFcmToken(token: String) {
        prefs.edit().putString(KEY_FCM_TOKEN, token).apply()
    }

    fun getFcmToken(): String? = prefs.getString(KEY_FCM_TOKEN, null)

    fun clearSession() {
        prefs.edit()
            .remove(KEY_JWT_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_USER_NICK)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_INVITE_CODE)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "irc_chat_secure_keystore_prefs"
        const val KEY_DB_PASSPHRASE = "db_passphrase_b64"
        const val KEY_JWT_TOKEN = "jwt_token"
        const val KEY_USER_ID = "user_id"
        const val KEY_USER_NICK = "user_nick"
        const val KEY_USER_EMAIL = "user_email"
        const val KEY_INVITE_CODE = "invite_code"
        const val KEY_SERVER_URL = "server_url"
        const val KEY_FCM_TOKEN = "fcm_token"
    }
}
