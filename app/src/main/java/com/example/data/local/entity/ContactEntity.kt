package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey val userId: String,
    val nick: String,
    val relationshipId: String,
    val status: String, // "approved", "pending_incoming", "pending_outgoing", "blocked"
    val online: Boolean = false,
    val lastSeen: Long = 0L,
    val unreadCount: Int = 0,
    val lastMessagePreview: String = "",
    val lastMessageAt: Long = 0L,
)
