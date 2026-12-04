package com.whatsfork.app.data.repository

import android.content.Context
import com.whatsfork.app.bridge.ConnectionState
import com.whatsfork.app.bridge.WaBridge
import com.whatsfork.app.bridge.WaContact
import com.whatsfork.app.bridge.WaEvent
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.MessageEntity
import com.whatsfork.app.data.db.MessageRemovalEntity
import com.whatsfork.app.data.db.OutboxStatus
import com.whatsfork.app.data.db.StatusEntity
import com.whatsfork.app.data.db.WhatsForkDatabase
import com.whatsfork.app.data.preferences.LockScreenContentMode
import com.whatsfork.app.data.preferences.UserPrefsRepository
import com.whatsfork.app.service.WhatsForkForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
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

    private val _contacts = MutableStateFlow<List<WaContact>>(emptyList())
    val contacts: StateFlow<List<WaContact>> = _contacts.asStateFlow()

    private val _typingByChat = MutableStateFlow<Map<String, String>>(emptyMap())
    val typingByChat: StateFlow<Map<String, String>> = _typingByChat.asStateFlow()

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

    fun signalStoreFile(): File = File(context.filesDir, "whatsfork_rust_signal.db")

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
        val existing = db.chatDao().getChat(chatJid)
        val phone = chatJid.substringBefore("@")
        db.chatDao().upsertChats(
            listOf(
                existing?.copy(
                    lastMessagePreview = text,
                    lastMessageTimestampMs = now
                ) ?: ChatEntity(
                    jid = chatJid,
                    displayName = "+$phone",
                    phoneNumber = phone,
                    lastMessagePreview = text,
                    lastMessageTimestampMs = now
                )
            )
        )
        db.messageDao().upsertMessage(pending)
        withContext(Dispatchers.IO) {
            dispatchPendingMessage(pending)
        }
    }

    suspend fun startNewChat(phoneOrJid: String, displayName: String? = null): String {
        val jid = if (phoneOrJid.contains("@")) {
            phoneOrJid.trim()
        } else {
            val digits = phoneOrJid.filter { it.isDigit() }
            "${digits}@s.whatsapp.net"
        }
        val existing = db.chatDao().getChat(jid)
        if (existing == null) {
            val phone = jid.substringBefore("@")
            db.chatDao().upsertChats(
                listOf(
                    ChatEntity(
                        jid = jid,
                        displayName = displayName?.ifBlank { null } ?: "+$phone",
                        phoneNumber = phone,
                        lastMessagePreview = "New chat",
                        lastMessageTimestampMs = System.currentTimeMillis()
                    )
                )
            )
        }
        return jid
    }

    suspend fun refreshContacts() {
        val raw = withContext(Dispatchers.IO) {
            bridge.sendCommand("GET_CONTACTS").getOrNull()
        } ?: return
        runCatching {
            val arr = JSONObject(raw).optJSONArray("contacts") ?: return
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        WaContact(
                            jid = obj.optString("jid"),
                            name = obj.optString("name"),
                            phone = obj.optString("phone")
                        )
                    )
                }
            }.sortedBy { it.name.lowercase() }
            _contacts.value = list
        }
    }

    suspend fun retryFailedMessage(msg: MessageEntity) {
        db.messageDao().updateOutboxStatus(msg.clientMsgId, OutboxStatus.PENDING)
        dispatchPendingMessage(msg.copy(outboxStatus = OutboxStatus.PENDING))
    }

    suspend fun editMessage(chatJid: String, msgId: String, newText: String) {
        val existing = db.messageDao().getByAnyId(msgId)
        val targetId = existing?.serverMsgId ?: msgId
        db.messageDao().applyEdit(msgId, newText)
        withContext(Dispatchers.IO) {
            bridge.sendCommand(
                type = "EDIT_MESSAGE",
                params = mapOf(
                    "chatJid" to chatJid,
                    "targetMsgId" to targetId,
                    "text" to newText
                )
            )
        }
    }

    suspend fun deleteMessage(clientMsgId: String, revokeForEveryone: Boolean = false) {
        val existing = db.messageDao().getByAnyId(clientMsgId)
        val serverOrClientId = existing?.serverMsgId ?: clientMsgId
        if (existing != null) {
            db.messageRemovalDao().recordRemoval(
                MessageRemovalEntity(
                    msgId = serverOrClientId,
                    chatJid = existing.chatJid,
                    removedAtMs = System.currentTimeMillis()
                )
            )
        }
        if (revokeForEveryone && existing != null) {
            db.messageDao().markDeleted(clientMsgId)
            withContext(Dispatchers.IO) {
                bridge.sendCommand(
                    type = "REVOKE_MESSAGE",
                    params = mapOf(
                        "chatJid" to existing.chatJid,
                        "targetMsgId" to serverOrClientId,
                        "fromMe" to existing.fromMe
                    )
                )
            }
        } else {
            db.messageDao().deleteMessage(clientMsgId)
        }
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
            return
        }
        val serverId = runCatching {
            JSONObject(result.getOrNull().orEmpty()).optString("serverId").takeIf { it.isNotEmpty() }
        }.getOrNull()
        db.messageDao().updateOutboxStatus(
            clientMsgId = msg.clientMsgId,
            status = OutboxStatus.SENT,
            serverId = serverId
        )
    }

    suspend fun reactToMessage(chatJid: String, msgId: String, emoji: String) {
        val existing = db.messageDao().getByAnyId(msgId)
        val targetId = existing?.serverMsgId ?: msgId
        db.messageDao().setReaction(msgId, emoji)
        withContext(Dispatchers.IO) {
            bridge.sendCommand(
                type = "SEND_REACTION",
                params = mapOf(
                    "chatJid" to chatJid,
                    "targetMsgId" to targetId,
                    "reactionEmoji" to emoji
                )
            )
        }
    }

    suspend fun markChatRead(chatJid: String) {
        db.chatDao().clearUnread(chatJid)
        val unreadIds = db.messageDao().getRecentIncomingServerIds(chatJid, limit = 20)
        if (unreadIds.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                bridge.sendCommand(
                    type = "MARK_READ",
                    params = mapOf(
                        "chatJid" to chatJid,
                        "msgIds" to JSONArray(unreadIds)
                    )
                )
            }
        }
    }

    suspend fun sendTyping(chatJid: String, composing: Boolean) {
        withContext(Dispatchers.IO) {
            bridge.sendCommand(
                type = "SEND_TYPING",
                params = mapOf(
                    "chatJid" to chatJid,
                    "state" to if (composing) "composing" else "paused"
                )
            )
        }
    }

    suspend fun setChatArchived(chatJid: String, archived: Boolean) {
        db.chatDao().setArchived(chatJid, archived)
    }

    suspend fun setChatMuted(chatJid: String, muted: Boolean) {
        db.chatDao().setMuted(chatJid, muted)
        withContext(Dispatchers.IO) {
            bridge.sendCommand(
                type = "SET_MUTED",
                params = mapOf("chatJid" to chatJid, "muted" to muted)
            )
        }
    }

    suspend fun setChatPinned(chatJid: String, pinned: Boolean) {
        db.chatDao().setPinned(chatJid, pinned)
        withContext(Dispatchers.IO) {
            bridge.sendCommand(
                type = "SET_PINNED",
                params = mapOf("chatJid" to chatJid, "pinned" to pinned)
            )
        }
    }

    suspend fun downloadMedia(msg: MessageEntity): Result<File> = withContext(Dispatchers.IO) {
        val rawProto = msg.rawProtoBase64
            ?: return@withContext Result.failure(IllegalStateException("Message has no downloadable media payload"))
        val safeName = (msg.fileName ?: "${msg.clientMsgId}.bin").replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dest = File(decryptedMediaCacheDir(), "${msg.clientMsgId}_$safeName")
        val res = bridge.sendCommand(
            type = "DOWNLOAD_MEDIA",
            params = mapOf(
                "rawProtoBase64" to rawProto,
                "destCachePath" to dest.absolutePath
            )
        )
        if (res.isSuccess && dest.exists()) {
            db.messageDao().setMediaPath(msg.clientMsgId, dest.absolutePath)
            Result.success(dest)
        } else {
            Result.failure(res.exceptionOrNull() ?: IllegalStateException("Media download failed"))
        }
    }

    suspend fun markStatusViewed(id: String) {
        db.statusDao().markViewed(id)
        withContext(Dispatchers.IO) {
            bridge.sendCommand(
                type = "MARK_READ",
                params = mapOf(
                    "chatJid" to "status@broadcast",
                    "msgIds" to JSONArray(listOf(id))
                )
            )
        }
    }

    /**
     * Explicit user-initiated unlink: notifies WhatsApp servers via LOGOUT so no zombie
     * linked device remains on the primary phone, then wipes only the Signal store.
     */
    suspend fun unlinkDevice() {
        withContext(Dispatchers.IO) {
            runCatching { bridge.sendCommand("LOGOUT") }
        }
        handleLoggedOutPreservingArchive()
    }

    suspend fun handleLoggedOutPreservingArchive() {
        bridge.disconnect()
        // Wipe ONLY the Signal store, preserving the Room archive
        signalStoreFile().delete()
        File(context.filesDir, "whatsmeow_signal.db").delete()
        prefs.setLinked(linked = false, showLoggedOutBanner = true)
    }

    suspend fun clearLocalHistory() {
        db.messageDao().deleteAllMessages()
        db.chatDao().deleteAllChats()
        db.statusDao().deleteAllStatuses()
        db.lidMappingDao().deleteAll()
        db.messageRemovalDao().deleteAll()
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
            is WaEvent.ContactsSync -> {
                _contacts.value = event.contacts.sortedBy { it.name.lowercase() }
            }
            is WaEvent.HistorySyncData -> {
                val chatEntities = event.chats.map { c ->
                    ChatEntity(
                        jid = c.jid,
                        displayName = c.displayName.ifBlank { c.phone.ifBlank { c.jid } },
                        phoneNumber = c.phone,
                        lastMessagePreview = c.lastPreview.ifBlank { "Synced chat" },
                        lastMessageTimestampMs = c.lastTsMs,
                        unreadCount = c.unreadCount,
                        isPinned = c.isPinned,
                        isArchived = c.isArchived,
                        isGroup = c.isGroup
                    )
                }
                // Filter out messages previously deleted by the user (ZapFast removal barrier)
                val incomingIds = event.messages.map { it.msgId }.filter { it.isNotEmpty() }
                val removedSet = if (incomingIds.isEmpty()) {
                    emptySet()
                } else {
                    incomingIds.chunked(500).flatMap { db.messageRemovalDao().findRemovedIds(it) }.toSet()
                }
                val msgEntities = event.messages
                    .filterNot { it.msgId in removedSet }
                    .map { m ->
                        MessageEntity(
                            clientMsgId = m.msgId,
                            serverMsgId = m.msgId,
                            chatJid = m.chatJid,
                            senderJid = m.senderJid,
                            senderName = m.senderName,
                            body = m.text,
                            timestampMs = m.tsMs,
                            fromMe = m.fromMe,
                            outboxStatus = OutboxStatus.DELIVERED,
                            mediaType = m.mediaType,
                            fileName = m.fileName,
                            mimeType = m.mimeType,
                            fileLength = m.fileLength,
                            rawProtoBase64 = m.rawProtoBase64
                        )
                    }
                db.messageDao().insertHistoryChunk(chatEntities, msgEntities)
            }
            is WaEvent.HistorySyncChunk -> {
                _historySyncState.value = HistorySyncUiState(
                    isSyncing = !event.done,
                    syncedChats = event.chats,
                    totalChats = event.totalChats,
                    syncedMessages = event.messages
                )
            }
            is WaEvent.IncomingMessage -> {
                // If this resolves an earlier undecryptable placeholder, update it cleanly
                val prior = db.messageDao().getByAnyId(event.msgId)
                if (prior != null && prior.isUndecryptable) {
                    db.messageDao().resolveUndecryptable(event.msgId, event.text)
                }
                val existing = db.chatDao().getChat(event.chatJid)
                val phone = event.chatJid.substringBefore("@")
                val fallbackName = event.pushName.ifBlank { "+$phone" }
                val updatedChat = existing?.copy(
                    lastMessagePreview = event.text,
                    lastMessageTimestampMs = event.timestampMs,
                    unreadCount = if (event.fromMe) existing.unreadCount else existing.unreadCount + 1
                ) ?: ChatEntity(
                    jid = event.chatJid,
                    displayName = fallbackName,
                    phoneNumber = phone,
                    lastMessagePreview = event.text,
                    lastMessageTimestampMs = event.timestampMs,
                    unreadCount = if (event.fromMe) 0 else 1,
                    isGroup = event.chatJid.endsWith("@g.us")
                )
                db.chatDao().upsertChats(listOf(updatedChat))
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
                        outboxStatus = OutboxStatus.DELIVERED,
                        mediaType = event.mediaType,
                        fileName = event.fileName,
                        mimeType = event.mimeType,
                        fileLength = event.fileLength,
                        replyToMsgId = event.replyToMsgId,
                        rawProtoBase64 = event.rawProtoBase64
                    )
                )
                if (!event.fromMe && !updatedChat.isMuted) {
                    val lockMode = prefs.preferences.firstOrNull()?.lockScreenContentMode
                        ?: LockScreenContentMode.FULL
                    WhatsForkForegroundService.postMessageNotification(
                        context = context,
                        chatJid = event.chatJid,
                        senderName = updatedChat.displayName,
                        messageBody = event.text,
                        lockMode = lockMode
                    )
                }
            }
            is WaEvent.MessageEdited -> {
                db.messageDao().applyEdit(event.msgId, event.text, event.rawProtoBase64)
            }
            is WaEvent.MessageRevoked -> {
                db.messageDao().markDeleted(event.msgId)
            }
            is WaEvent.ReactionUpdate -> {
                db.messageDao().setReaction(event.targetMsgId, event.emoji)
            }
            is WaEvent.StatusUpdate -> {
                db.statusDao().upsertStatuses(
                    listOf(
                        StatusEntity(
                            id = event.id,
                            authorJid = event.authorJid,
                            authorName = event.authorName,
                            previewText = event.previewText,
                            timestampMs = event.timestampMs,
                            isMine = event.isMine
                        )
                    )
                )
            }
            is WaEvent.TypingUpdate -> {
                val next = _typingByChat.value.toMutableMap()
                if (event.state.contains("composing") || event.state.contains("recording")) {
                    next[event.chatJid] = event.state
                } else {
                    next.remove(event.chatJid)
                }
                _typingByChat.value = next
            }
            is WaEvent.IncomingCall -> {
                val now = System.currentTimeMillis()
                db.messageDao().upsertMessage(
                    MessageEntity(
                        clientMsgId = "call_${event.callId}",
                        serverMsgId = event.callId,
                        chatJid = event.fromJid,
                        senderJid = event.fromJid,
                        senderName = event.fromJid.substringBefore("@"),
                        body = "Incoming WhatsApp call (not supported on companion)",
                        timestampMs = now,
                        fromMe = false,
                        isUnsupportedCall = true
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
                scope.launch {
                    delay(60_000L)
                    db.messageDao().markUndecryptableTimedOut(event.msgId)
                }
            }
            is WaEvent.ReceiptUpdate -> {
                val targetStatus = when (event.receiptType.lowercase()) {
                    "read", "readself" -> OutboxStatus.READ
                    "delivered", "delivery" -> OutboxStatus.DELIVERED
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
