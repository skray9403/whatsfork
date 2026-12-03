package com.whatsfork.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter
    fun fromOutboxStatus(status: OutboxStatus): String = status.name

    @TypeConverter
    fun toOutboxStatus(value: String): OutboxStatus =
        runCatching { OutboxStatus.valueOf(value) }.getOrDefault(OutboxStatus.PENDING)
}

@Database(
    entities = [ChatEntity::class, MessageEntity::class, StatusEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class WhatsForkDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun statusDao(): StatusDao

    companion object {
        @Volatile
        private var INSTANCE: WhatsForkDatabase? = null

        fun getInstance(context: Context): WhatsForkDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WhatsForkDatabase::class.java,
                    "whatsfork_archive.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
