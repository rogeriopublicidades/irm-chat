package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["peerUserId", "sentAt"]),
    ],
)
data class MessageEntity(
    @PrimaryKey val msgId: String,
    val peerUserId: String,
    val senderId: String,
    val senderNick: String,
    val text: String,
    val kind: String, // "text", "action", "system"
    val isOutgoing: Boolean,
    val status: String, // "pending_local", "sent_server", "delivered", "read"
    val sentAt: Long,
)
