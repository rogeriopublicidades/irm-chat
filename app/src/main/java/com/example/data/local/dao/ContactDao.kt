package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.ContactEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts WHERE status = 'approved' ORDER BY online DESC, lastMessageAt DESC, nick ASC")
    fun observeApprovedContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE status = 'pending_incoming' ORDER BY nick ASC")
    fun observePendingIncoming(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE userId = :userId LIMIT 1")
    fun observeContact(userId: String): Flow<ContactEntity?>

    @Query("SELECT * FROM contacts WHERE userId = :userId LIMIT 1")
    suspend fun getContactById(userId: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE status = 'approved'")
    suspend fun getApprovedContactsSnapshot(): List<ContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(contacts: List<ContactEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(contact: ContactEntity)

    @Query("UPDATE contacts SET online = :online, lastSeen = :lastSeen WHERE userId = :userId")
    suspend fun updatePresence(userId: String, online: Boolean, lastSeen: Long)

    @Query("UPDATE contacts SET unreadCount = 0 WHERE userId = :userId")
    suspend fun clearUnread(userId: String)

    @Query("UPDATE contacts SET unreadCount = unreadCount + 1, lastMessagePreview = :preview, lastMessageAt = :sentAt WHERE userId = :userId")
    suspend fun recordIncomingMessage(userId: String, preview: String, sentAt: Long)

    @Query("UPDATE contacts SET lastMessagePreview = :preview, lastMessageAt = :sentAt WHERE userId = :userId")
    suspend fun updateLastMessagePreview(userId: String, preview: String, sentAt: Long)

    @Query("DELETE FROM contacts WHERE userId = :userId OR relationshipId = :relationshipId")
    suspend fun deleteByUserOrRelationship(userId: String, relationshipId: String)

    @Query("DELETE FROM contacts WHERE status IN ('approved', 'pending_incoming', 'pending_outgoing') AND userId NOT IN (:keepIds)")
    suspend fun pruneMissingContacts(keepIds: List<String>)

    @Query("DELETE FROM contacts")
    suspend fun deleteAll()
}
