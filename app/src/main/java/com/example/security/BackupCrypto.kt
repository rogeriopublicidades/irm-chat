package com.example.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class EncryptedBackupEnvelope(
    val format: String = "IRM_CHAT_BACKUP_V1",
    val saltB64: String,
    val ivB64: String,
    val ciphertextB64: String,
    val createdAt: Long,
)

@Serializable
data class BackupContactDto(
    val userId: String,
    val nick: String,
    val relationshipId: String,
    val status: String,
    val lastSeen: Long,
)

@Serializable
data class BackupMessageDto(
    val msgId: String,
    val peerUserId: String,
    val senderId: String,
    val senderNick: String,
    val text: String,
    val kind: String,
    val isOutgoing: Boolean,
    val status: String,
    val sentAt: Long,
)

@Serializable
data class PlainBackupPayload(
    val exportedByNick: String,
    val exportedAt: Long,
    val contacts: List<BackupContactDto>,
    val messages: List<BackupMessageDto>,
)

object BackupCrypto {
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    fun encryptBackup(payload: PlainBackupPayload, password: String): String {
        require(password.length >= 4) { "A senha do backup deve ter ao menos 4 caracteres." }
        val rng = SecureRandom()
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val ciphertext = cipher.doFinal(plaintext)

        val envelope = EncryptedBackupEnvelope(
            saltB64 = Base64.getEncoder().encodeToString(salt),
            ivB64 = Base64.getEncoder().encodeToString(iv),
            ciphertextB64 = Base64.getEncoder().encodeToString(ciphertext),
            createdAt = System.currentTimeMillis() / 1000L,
        )
        return json.encodeToString(envelope)
    }

    fun decryptBackup(envelopeJson: String, password: String): PlainBackupPayload {
        val envelope = json.decodeFromString<EncryptedBackupEnvelope>(envelopeJson)
        require(
            envelope.format == "IRM_CHAT_BACKUP_V1" || envelope.format == "IRC_CHAT_BACKUP_V1"
        ) { "Formato de backup incompatível." }
        val salt = Base64.getDecoder().decode(envelope.saltB64)
        val iv = Base64.getDecoder().decode(envelope.ivB64)
        val ciphertext = Base64.getDecoder().decode(envelope.ciphertextB64)
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = cipher.doFinal(ciphertext)
        return json.decodeFromString<PlainBackupPayload>(String(plaintext, Charsets.UTF_8))
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
