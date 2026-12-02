package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.ContactDao
import com.example.data.local.dao.MessageDao
import com.example.data.local.dao.OutboxDao
import com.example.data.local.entity.ContactEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.OutboxMessageEntity
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        ContactEntity::class,
        MessageEntity::class,
        OutboxMessageEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class IrcDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun messageDao(): MessageDao
    abstract fun outboxDao(): OutboxDao

    companion object {
        private const val DB_NAME = "irc_chat_encrypted.db"

        @Volatile
        private var INSTANCE: IrcDatabase? = null

        fun getInstance(context: Context, passphrase: ByteArray): IrcDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext, passphrase).also {
                    INSTANCE = it
                }
            }
        }

        private fun buildDatabase(context: Context, passphrase: ByteArray): IrcDatabase {
            System.loadLibrary("sqlcipher")
            val factory = SupportOpenHelperFactory(passphrase)
            return Room.databaseBuilder(context, IrcDatabase::class.java, DB_NAME)
                .openHelperFactory(factory)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
        }
    }
}
