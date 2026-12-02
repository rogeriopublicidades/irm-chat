package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "outbox_messages")
data class OutboxMessageEntity(
    @PrimaryKey val msgId: String,
    val toUserId: String,
    val text: String,
    val kind: String, // "text" | "action"
    val sentAt: Long,
    val retryCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)
