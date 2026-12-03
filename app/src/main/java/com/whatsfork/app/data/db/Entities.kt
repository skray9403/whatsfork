package com.whatsfork.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class OutboxStatus {
    PENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED
}

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey val jid: String,
    val displayName: String,
    val phoneNumber: String,
    val lastMessagePreview: String,
    val lastMessageTimestampMs: Long,
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isArchived: Boolean = false,
    val isGroup: Boolean = false
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val clientMsgId: String,
    val serverMsgId: String? = null,
    val chatJid: String,
    val senderJid: String,
    val senderName: String,
    val body: String,
    val timestampMs: Long,
    val fromMe: Boolean,
    val outboxStatus: OutboxStatus = OutboxStatus.SENT,
    val isUndecryptable: Boolean = false,
    val undecryptableTimedOut: Boolean = false,
    val isEdited: Boolean = false,
    val isDeleted: Boolean = false,
    val isUnsupportedCall: Boolean = false,
    val reactionSummary: String = "",
    val mediaPath: String? = null,
    val mediaLabel: String? = null,
    val mediaDecryptProgress: Float? = null
)

@Entity(tableName = "status_updates")
data class StatusEntity(
    @PrimaryKey val id: String,
    val authorJid: String,
    val authorName: String,
    val previewText: String,
    val timestampMs: Long,
    val isViewed: Boolean = false,
    val isMine: Boolean = false
)
