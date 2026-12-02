package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE peerUserId = :peerUserId ORDER BY sentAt ASC")
    fun observeConversation(peerUserId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE peerUserId = :peerUserId ORDER BY sentAt ASC")
    suspend fun getConversationSnapshot(peerUserId: String): List<MessageEntity>

    @Query("SELECT * FROM messages ORDER BY sentAt ASC")
    suspend fun getAllMessagesSnapshot(): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(message: MessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(messages: List<MessageEntity>)

    @Query("UPDATE messages SET status = :newStatus WHERE msgId = :msgId")
    suspend fun updateStatus(msgId: String, newStatus: String)

    @Query("SELECT * FROM messages WHERE peerUserId = :peerUserId AND isOutgoing = 0 AND status != 'read'")
    suspend fun getUnreadIncomingMessages(peerUserId: String): List<MessageEntity>

    @Query("UPDATE messages SET status = 'read' WHERE peerUserId = :peerUserId AND isOutgoing = 0")
    suspend fun markIncomingAsRead(peerUserId: String)

    @Query("DELETE FROM messages WHERE peerUserId = :peerUserId")
    suspend fun clearConversation(peerUserId: String)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()
}
