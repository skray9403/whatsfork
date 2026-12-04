package com.whatsfork.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter
    fun fromOutboxStatus(status: OutboxStatus): String = status.name

    @TypeConverter
    fun toOutboxStatus(value: String): OutboxStatus =
        runCatching { OutboxStatus.valueOf(value) }.getOrDefault(OutboxStatus.PENDING)
}

@Database(
    entities = [
        ChatEntity::class,
        MessageEntity::class,
        StatusEntity::class,
        LidMappingEntity::class,
        MessageRemovalEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class WhatsForkDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun statusDao(): StatusDao
    abstract fun lidMappingDao(): LidMappingDao
    abstract fun messageRemovalDao(): MessageRemovalDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN mediaType TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN fileName TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN mimeType TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN fileLength INTEGER")
                db.execSQL("ALTER TABLE messages ADD COLUMN replyToMsgId TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN rawProtoBase64 TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_messages_chatJid_timestampMs ON messages(chatJid, timestampMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_messages_serverMsgId ON messages(serverMsgId)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS lid_mappings (
                        lidJid TEXT NOT NULL PRIMARY KEY,
                        phoneJid TEXT NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lid_mappings_phoneJid ON lid_mappings(phoneJid)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS message_removals (
                        msgId TEXT NOT NULL PRIMARY KEY,
                        chatJid TEXT NOT NULL,
                        removedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_message_removals_chatJid ON message_removals(chatJid)")
            }
        }

        @Volatile
        private var INSTANCE: WhatsForkDatabase? = null

        fun getInstance(context: Context): WhatsForkDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WhatsForkDatabase::class.java,
                    "whatsfork_archive.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
