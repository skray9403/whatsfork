package com.whatsfork.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats WHERE isArchived = 0 AND jid != 'status@broadcast' AND jid NOT LIKE '%@newsletter' ORDER BY isPinned DESC, lastMessageTimestampMs DESC")
    fun observeActiveChats(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats WHERE isArchived = 1 AND jid != 'status@broadcast' AND jid NOT LIKE '%@newsletter' ORDER BY lastMessageTimestampMs DESC")
    fun observeArchivedChats(): Flow<List<ChatEntity>>

    @Query("SELECT COUNT(*) FROM chats WHERE isArchived = 1 AND jid != 'status@broadcast' AND jid NOT LIKE '%@newsletter'")
    fun observeArchivedCount(): Flow<Int>

    @Query("SELECT * FROM chats WHERE jid = :jid LIMIT 1")
    fun observeChat(jid: String): Flow<ChatEntity?>

    @Query("SELECT * FROM chats WHERE jid = :jid LIMIT 1")
    suspend fun getChat(jid: String): ChatEntity?

    @Query("SELECT * FROM chats WHERE jid != 'status@broadcast' AND jid NOT LIKE '%@newsletter' AND (displayName LIKE '%' || :query || '%' OR lastMessagePreview LIKE '%' || :query || '%') ORDER BY lastMessageTimestampMs DESC")
    fun searchChats(query: String): Flow<List<ChatEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChats(chats: List<ChatEntity>)

    @Query("UPDATE chats SET isArchived = :archived WHERE jid = :jid")
    suspend fun setArchived(jid: String, archived: Boolean)

    @Query("UPDATE chats SET isMuted = :muted WHERE jid = :jid")
    suspend fun setMuted(jid: String, muted: Boolean)

    @Query("UPDATE chats SET isPinned = :pinned WHERE jid = :jid")
    suspend fun setPinned(jid: String, pinned: Boolean)

    @Query("UPDATE chats SET unreadCount = 0 WHERE jid = :jid")
    suspend fun clearUnread(jid: String)

    @Query("UPDATE chats SET unreadCount = :count WHERE jid = :jid")
    suspend fun setUnreadCount(jid: String, count: Int)

    @Query("SELECT * FROM chats")
    suspend fun getAllChatsOnce(): List<ChatEntity>

    @Query("UPDATE chats SET displayName = :displayName WHERE jid = :jid")
    suspend fun updateDisplayName(jid: String, displayName: String)

    @Query("DELETE FROM chats WHERE jid IN (:jids)")
    suspend fun deleteChats(jids: List<String>)

    @Query("DELETE FROM messages WHERE chatJid IN (:jids)")
    suspend fun deleteMessagesForChats(jids: List<String>)

    @Query("DELETE FROM chats WHERE jid LIKE '%@newsletter'")
    suspend fun deleteNewsletterChats()

    @Query("DELETE FROM messages WHERE chatJid LIKE '%@newsletter'")
    suspend fun deleteNewsletterMessages()

    @Query("DELETE FROM chats")
    suspend fun deleteAllChats()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatJid = :chatJid ORDER BY timestampMs DESC")
    fun observeMessagesForChat(chatJid: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatJid IN (:chatJids) ORDER BY timestampMs DESC")
    fun observeMessagesForChats(chatJids: List<String>): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chatJid = :chatJid ORDER BY timestampMs DESC")
    suspend fun getMessagesForChatOnce(chatJid: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE chatJid = :chatJid ORDER BY timestampMs DESC LIMIT 1")
    suspend fun getLatestMessageForChat(chatJid: String): MessageEntity?

    @Query("UPDATE messages SET chatJid = :targetJid WHERE chatJid = :sourceJid")
    suspend fun reassignChatJid(sourceJid: String, targetJid: String)

    @Query("SELECT * FROM messages WHERE clientMsgId = :msgId OR serverMsgId = :msgId LIMIT 1")
    suspend fun getByAnyId(msgId: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE serverMsgId IN (:ids) OR clientMsgId IN (:ids) ORDER BY timestampMs DESC")
    suspend fun getMessagesByIds(ids: List<String>): List<MessageEntity>

    @Query("SELECT serverMsgId FROM messages WHERE chatJid = :chatJid AND fromMe = 0 AND serverMsgId IS NOT NULL ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecentIncomingServerIds(chatJid: String, limit: Int = 20): List<String>

    @Query("SELECT * FROM messages WHERE body LIKE '%' || :query || '%' ORDER BY timestampMs DESC LIMIT 50")
    fun searchMessages(query: String): Flow<List<MessageEntity>>

    @Query(
        "SELECT messages.* FROM messages " +
            "JOIN messages_fts ON messages.rowid = messages_fts.rowid " +
            "WHERE messages_fts MATCH :ftsQuery " +
            "ORDER BY messages.timestampMs DESC LIMIT 50"
    )
    fun searchMessagesFts(ftsQuery: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE outboxStatus = 'PENDING' ORDER BY timestampMs ASC")
    suspend fun getPendingOutbox(): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertHistoryBatch(messages: List<MessageEntity>)

    @Transaction
    suspend fun insertHistoryChunk(chats: List<ChatEntity>, messages: List<MessageEntity>) {
        // Batch chat upserts + 500-message Room transaction chunking to avoid UI freezes and OOM.
        // Chat rows use REPLACE (SyncRepository preserves local isMuted/displayName/timestamp),
        // while message rows use IGNORE so existing local mediaPath & reactions are never overwritten.
        if (chats.isNotEmpty()) {
            upsertChatsInternal(chats)
        }
        messages.chunked(500).forEach { chunk ->
            insertHistoryBatch(chunk)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChatsInternal(chats: List<ChatEntity>)

    @Query("UPDATE messages SET outboxStatus = :status, serverMsgId = COALESCE(:serverId, serverMsgId) WHERE clientMsgId = :clientMsgId")
    suspend fun updateOutboxStatus(clientMsgId: String, status: OutboxStatus, serverId: String? = null)

    @Query("UPDATE messages SET outboxStatus = :status WHERE serverMsgId IN (:serverIds)")
    suspend fun updateReceiptByServerIds(serverIds: List<String>, status: OutboxStatus)

    @Query("UPDATE messages SET isUndecryptable = 0, undecryptableTimedOut = 0, body = :resolvedBody WHERE clientMsgId = :msgId OR serverMsgId = :msgId")
    suspend fun resolveUndecryptable(msgId: String, resolvedBody: String)

    @Query("UPDATE messages SET undecryptableTimedOut = 1 WHERE clientMsgId = :msgId AND isUndecryptable = 1")
    suspend fun markUndecryptableTimedOut(msgId: String)

    @Query("UPDATE messages SET reactionSummary = :emoji WHERE clientMsgId = :msgId OR serverMsgId = :msgId")
    suspend fun setReaction(msgId: String, emoji: String)

    @Query("UPDATE messages SET body = :newBody, isEdited = 1, rawProtoBase64 = COALESCE(:rawProtoBase64, rawProtoBase64) WHERE clientMsgId = :msgId OR serverMsgId = :msgId")
    suspend fun applyEdit(msgId: String, newBody: String, rawProtoBase64: String? = null)

    @Query("UPDATE messages SET isDeleted = 1, body = 'This message was deleted' WHERE clientMsgId = :msgId OR serverMsgId = :msgId")
    suspend fun markDeleted(msgId: String)

    @Query("UPDATE messages SET outboxStatus = :status, serverMsgId = COALESCE(:serverId, serverMsgId), rawProtoBase64 = COALESCE(:rawProtoBase64, rawProtoBase64) WHERE clientMsgId = :clientMsgId")
    suspend fun updateOutboxStatusWithProto(
        clientMsgId: String,
        status: OutboxStatus,
        serverId: String? = null,
        rawProtoBase64: String? = null
    )

    @Query("UPDATE messages SET mediaDecryptProgress = :progress WHERE clientMsgId = :msgId OR serverMsgId = :msgId")
    suspend fun updateMediaProgress(msgId: String, progress: Float?)

    @Query("UPDATE messages SET mediaPath = :mediaPath, mediaDecryptProgress = NULL WHERE clientMsgId = :msgId OR serverMsgId = :msgId")
    suspend fun setMediaPath(msgId: String, mediaPath: String)

    @Query("DELETE FROM messages WHERE clientMsgId = :msgId")
    suspend fun deleteMessage(msgId: String)

    @Query("DELETE FROM messages")
    suspend fun deleteAllMessages()
}

@Dao
interface StatusDao {
    @Query("SELECT * FROM status_updates ORDER BY isMine DESC, isViewed ASC, timestampMs DESC")
    fun observeStatuses(): Flow<List<StatusEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStatuses(items: List<StatusEntity>)

    @Query("UPDATE status_updates SET isViewed = 1 WHERE id = :id")
    suspend fun markViewed(id: String)

    @Query("DELETE FROM status_updates WHERE id = :id")
    suspend fun deleteStatus(id: String)

    @Query("DELETE FROM status_updates")
    suspend fun deleteAllStatuses()
}

@Dao
interface LidMappingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mapping: LidMappingEntity)

    @Query("SELECT phoneJid FROM lid_mappings WHERE lidJid = :lidJid LIMIT 1")
    suspend fun resolvePhoneJid(lidJid: String): String?

    @Query("SELECT lidJid FROM lid_mappings WHERE phoneJid = :phoneJid")
    suspend fun resolveLidJids(phoneJid: String): List<String>

    @Query("DELETE FROM lid_mappings")
    suspend fun deleteAll()
}

@Dao
interface MessageRemovalDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordRemoval(removal: MessageRemovalEntity)

    @Query("SELECT msgId FROM message_removals WHERE msgId IN (:msgIds)")
    suspend fun findRemovedIds(msgIds: List<String>): List<String>

    @Query("DELETE FROM message_removals")
    suspend fun deleteAll()
}
