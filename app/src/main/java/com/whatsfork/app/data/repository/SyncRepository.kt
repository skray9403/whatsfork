package com.whatsfork.app.data.repository

import android.content.Context
import com.whatsfork.app.bridge.ConnectionState
import com.whatsfork.app.bridge.WaBridge
import com.whatsfork.app.bridge.WaEvent
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.db.OutboxStatus
import com.whatsfork.app.data.db.StatusEntity
import com.whatsfork.app.data.db.WhatsForkDatabase
import com.whatsfork.app.data.preferences.UserPrefsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class HistorySyncUiState(
    val isSyncing: Boolean = false,
    val syncedChats: Int = 0,
    val totalChats: Int = 0,
    val syncedMessages: Int = 0
)

class SyncRepository(
    private val context: Context,
    private val db: WhatsForkDatabase,
    private val bridge: WaBridge,
    private val prefs: UserPrefsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _historySyncState = MutableStateFlow(HistorySyncUiState())
    val historySyncState: StateFlow<HistorySyncUiState> = _historySyncState.asStateFlow()

    val connectionState: StateFlow<ConnectionState> = bridge.connectionState
    val activeChats: Flow<List<ChatEntity>> = db.chatDao().observeActiveChats()
    val archivedChats: Flow<List<ChatEntity>> = db.chatDao().observeArchivedChats()
    val archivedCount: Flow<Int> = db.chatDao().observeArchivedCount()
    val statuses: Flow<List<StatusEntity>> = db.statusDao().observeStatuses()

    init {
        scope.launch {
            bridge.events.collect { event ->
                handleEvent(event)
            }
        }
    }

    fun signalStoreFile(): File = File(context.filesDir, "whatsmeow_signal.db")

    fun startBridge() {
        bridge.connect(signalStoreFile().absolutePath)
    }

    fun observeMessages(chatJid: String): Flow<List<MessageEntity>> =
        db.messageDao().observeMessagesForChat(chatJid)

    fun observeChat(chatJid: String): Flow<ChatEntity?> =
        db.chatDao().observeChat(chatJid)

    fun searchChats(query: String): Flow<List<ChatEntity>> =
        db.chatDao().searchChats(query)

    fun searchMessages(query: String): Flow<List<MessageEntity>> =
        db.messageDao().searchMessages(query)

    suspend fun enqueueOutgoingMessage(chatJid: String, text: String) {
        val clientId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val pending = MessageEntity(
            clientMsgId = clientId,
            chatJid = chatJid,
            senderJid = "me",
            senderName = "You",
            body = text,
            timestampMs = now,
            fromMe = true,
            outboxStatus = OutboxStatus.PENDING
        )
        db.messageDao().upsertMessage(pending)
        dispatchPendingMessage(pending)
    }

    suspend fun retryFailedMessage(msg: MessageEntity) {
        db.messageDao().updateOutboxStatus(msg.clientMsgId, OutboxStatus.PENDING)
        dispatchPendingMessage(msg.copy(outboxStatus = OutboxStatus.PENDING))
    }

    suspend fun deleteMessage(clientMsgId: String) {
        db.messageDao().deleteMessage(clientMsgId)
    }

    suspend fun flushPendingOutbox() {
        if (bridge.connectionState.value != ConnectionState.CONNECTED) return
        db.messageDao().getPendingOutbox().forEach { pending ->
            dispatchPendingMessage(pending)
        }
    }

    private suspend fun dispatchPendingMessage(msg: MessageEntity) {
        val result = bridge.sendCommand(
            type = "SEND_TEXT",
            params = mapOf(
                "clientMsgId" to msg.clientMsgId,
                "chatJid" to msg.chatJid,
                "text" to msg.body
            )
        )
        if (result.isFailure) {
            db.messageDao().updateOutboxStatus(msg.clientMsgId, OutboxStatus.FAILED)
        } else {
            db.messageDao().updateOutboxStatus(msg.clientMsgId, OutboxStatus.SENT)
        }
    }

    suspend fun reactToMessage(chatJid: String, msgId: String, emoji: String) {
        db.messageDao().setReaction(msgId, emoji)
        bridge.sendCommand(
            type = "SEND_REACTION",
            params = mapOf("chatJid" to chatJid, "targetMsgId" to msgId, "reactionEmoji" to emoji)
        )
    }

    suspend fun markChatRead(chatJid: String) {
        db.chatDao().clearUnread(chatJid)
    }

    suspend fun setChatArchived(chatJid: String, archived: Boolean) {
        db.chatDao().setArchived(chatJid, archived)
    }

    suspend fun setChatMuted(chatJid: String, muted: Boolean) {
        db.chatDao().setMuted(chatJid, muted)
    }

    suspend fun markStatusViewed(id: String) {
        db.statusDao().markViewed(id)
    }

    suspend fun handleLoggedOutPreservingArchive() {
        bridge.disconnect()
        // Finding 4: wipe ONLY whatsmeow Signal store, preserve Room archive
        signalStoreFile().delete()
        prefs.setLinked(linked = false, showLoggedOutBanner = true)
    }

    suspend fun clearLocalHistory() {
        db.messageDao().deleteAllMessages()
        db.chatDao().deleteAllChats()
        db.statusDao().deleteAllStatuses()
        prefs.setLinked(linked = false, showLoggedOutBanner = false)
    }

    fun decryptedMediaCacheDir(): File =
        File(context.cacheDir, "decrypted_media").apply { mkdirs() }

    fun calculateCacheBytes(): Long =
        decryptedMediaCacheDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun clearMediaCache() {
        decryptedMediaCacheDir().deleteRecursively()
    }

    private suspend fun handleEvent(event: WaEvent) {
        when (event) {
            is WaEvent.Connected -> flushPendingOutbox()
            is WaEvent.LinkSuccess -> prefs.setLinked(linked = true, showLoggedOutBanner = false)
            is WaEvent.LoggedOut14d -> handleLoggedOutPreservingArchive()
            is WaEvent.HistorySyncChunk -> {
                _historySyncState.value = HistorySyncUiState(
                    isSyncing = !event.done,
                    syncedChats = event.chats,
                    totalChats = event.totalChats,
                    syncedMessages = event.messages
                )
            }
            is WaEvent.IncomingMessage -> {
                db.messageDao().upsertMessage(
                    MessageEntity(
                        clientMsgId = event.msgId,
                        serverMsgId = event.msgId,
                        chatJid = event.chatJid,
                        senderJid = event.senderJid,
                        senderName = event.pushName.ifBlank { event.senderJid },
                        body = event.text,
                        timestampMs = event.timestampMs,
                        fromMe = event.fromMe,
                        outboxStatus = OutboxStatus.DELIVERED
                    )
                )
            }
            is WaEvent.UndecryptableMessage -> {
                db.messageDao().upsertMessage(
                    MessageEntity(
                        clientMsgId = event.msgId,
                        serverMsgId = event.msgId,
                        chatJid = event.chatJid,
                        senderJid = event.chatJid,
                        senderName = event.chatJid,
                        body = "Waiting for encrypted message…",
                        timestampMs = event.timestampMs,
                        fromMe = false,
                        isUndecryptable = true
                    )
                )
                // Finding 3: timeout state so placeholder never spins forever
                scope.launch {
                    delay(60_000L)
                    db.messageDao().markUndecryptableTimedOut(event.msgId)
                }
            }
            is WaEvent.ReceiptUpdate -> {
                val targetStatus = when (event.receiptType.lowercase()) {
                    "read" -> OutboxStatus.READ
                    "delivered" -> OutboxStatus.DELIVERED
                    else -> OutboxStatus.SENT
                }
                if (event.msgIds.isNotEmpty()) {
                    db.messageDao().updateReceiptByServerIds(event.msgIds, targetStatus)
                }
            }
            else -> Unit
        }
    }
}
