package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.OutboxMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox_messages ORDER BY createdAt ASC")
    suspend fun getPendingBatch(): List<OutboxMessageEntity>

    @Query("SELECT COUNT(*) FROM outbox_messages")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: OutboxMessageEntity)

    @Query("DELETE FROM outbox_messages WHERE msgId = :msgId")
    suspend fun removeById(msgId: String)

    @Query("UPDATE outbox_messages SET retryCount = retryCount + 1 WHERE msgId = :msgId")
    suspend fun incrementRetry(msgId: String)

    @Query("DELETE FROM outbox_messages")
    suspend fun deleteAll()
}
