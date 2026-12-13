package com.whatsfork.app.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.ContentValues
import android.os.Environment
import android.provider.ContactsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.whatsfork.app.util.ContactPhoneFormatter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import java.io.ByteArrayOutputStream
import com.whatsfork.app.bridge.ConnectionState
import com.whatsfork.app.bridge.WaBridge
import com.whatsfork.app.bridge.WaContact
import com.whatsfork.app.bridge.WaEvent
import com.whatsfork.app.bridge.WaGroupInfo
import com.whatsfork.app.bridge.WaGroupParticipant
import com.whatsfork.app.data.db.ChatEntity
import com.whatsfork.app.data.db.LidMappingEntity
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ReceiptTimestamps(
    val deliveredAtMs: Long? = null,
    val readAtMs: Long? = null
)

data class PresenceInfo(
    val available: Boolean,
    val lastSeenMs: Long? = null
)

data class ChannelInfo(
    val jid: String,
    val name: String,
    val description: String = "",
    val subscriberCount: Long? = null,
    val muted: Boolean = false,
    val pictureUrl: String = ""
)

data class ChannelReactionInfo(
    val emoji: String,
    val count: Long
)

data class ChannelMessageInfo(
    val serverId: Long,
    val text: String,
    val timestampMs: Long,
    val viewsCount: Long = 0L,
    val reactions: List<ChannelReactionInfo> = emptyList()
)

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

    private val _presenceByChat = MutableStateFlow<Map<String, PresenceInfo>>(emptyMap())
    val presenceByChat: StateFlow<Map<String, PresenceInfo>> = _presenceByChat.asStateFlow()

    private val _blockedJids = MutableStateFlow<Set<String>>(emptySet())
    val blockedJids: StateFlow<Set<String>> = _blockedJids.asStateFlow()

    private val _channels = MutableStateFlow<List<ChannelInfo>>(emptyList())
    val channels: StateFlow<List<ChannelInfo>> = _channels.asStateFlow()

    private val _avatarPaths = MutableStateFlow<Map<String, String>>(emptyMap())
    val avatarPaths: StateFlow<Map<String, String>> = _avatarPaths.asStateFlow()
    private val avatarFetchSemaphore = Semaphore(4)
    private val mediaDownloadSemaphore = Semaphore(3)
    private val outboxMutex = Mutex()
    private val outboxRetryCounts = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val draftPrefs by lazy {
        context.getSharedPreferences("whatsfork_chat_drafts", Context.MODE_PRIVATE)
    }
    private val _activeChatJid = MutableStateFlow<String?>(null)
    private val _chatDrafts = MutableStateFlow<Map<String, String>>(emptyMap())
    val chatDrafts: StateFlow<Map<String, String>> = _chatDrafts.asStateFlow()

    fun setActiveChat(chatJid: String?) {
        _activeChatJid.value = chatJid
        if (!chatJid.isNullOrBlank()) {
            WhatsForkForegroundService.cancelChatNotification(context, chatJid)
        }
    }

    suspend fun getStarredMessages(ids: Set<String>): List<MessageEntity> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) emptyList()
        else ids.chunked(500).flatMap { db.messageDao().getMessagesByIds(it) }
            .distinctBy { it.clientMsgId }
            .sortedByDescending { it.timestampMs }
    }

    fun getDraft(chatJid: String): String = _chatDrafts.value[chatJid].orEmpty()

    fun saveDraft(chatJid: String, text: String) {
        val cleaned = text.trimEnd()
        val prev = _chatDrafts.value[chatJid].orEmpty()
        if (cleaned == prev) return
        if (cleaned.isBlank()) {
            _chatDrafts.value = _chatDrafts.value - chatJid
            draftPrefs.edit().remove(chatJid).apply()
        } else {
            _chatDrafts.value = _chatDrafts.value + (chatJid to cleaned)
            draftPrefs.edit().putString(chatJid, cleaned).apply()
        }
    }
    private val attemptedAvatars = ConcurrentHashMap.newKeySet<String>()
    private val receiptTimestamps = ConcurrentHashMap<String, ReceiptTimestamps>()
    private val lastHistoryFetchByChat = ConcurrentHashMap<String, Long>()

    fun receiptTimestampsFor(msg: MessageEntity): ReceiptTimestamps? {
        return msg.serverMsgId?.let { receiptTimestamps[it] } ?: receiptTimestamps[msg.clientMsgId]
    }

    val connectionState: StateFlow<ConnectionState> = bridge.connectionState
    val activeChats: Flow<List<ChatEntity>> = db.chatDao().observeActiveChats()
    val archivedChats: Flow<List<ChatEntity>> = db.chatDao().observeArchivedChats()
    val archivedCount: Flow<Int> = db.chatDao().observeArchivedCount()
    val statuses: Flow<List<StatusEntity>> = db.statusDao().observeStatuses()

    init {
        runCatching {
            val loaded = draftPrefs.all.mapNotNull { (k, v) ->
                (v as? String)?.takeIf { it.isNotBlank() }?.let { k to it }
            }.toMap()
            if (loaded.isNotEmpty()) _chatDrafts.value = loaded
        }
        hydrateCachedAvatar("me")
        scope.launch {
            bridge.events.collect { event ->
                runCatching { handleEvent(event) }
                    .onFailure { err ->
                        Log.e("WhatsForkSync", "Error handling ${event::class.simpleName}", err)
                    }
            }
        }
    }

    fun signalStoreFile(): File = File(context.filesDir, "whatsfork_rust_signal.db")

    fun startBridge() {
        bridge.connect(signalStoreFile().absolutePath)
    }

    fun observeMessages(chatJid: String): Flow<List<MessageEntity>> = flow {
        val jids = linkedSetOf(chatJid)
        withContext(Dispatchers.IO) {
            if (chatJid.endsWith("@lid")) {
                db.lidMappingDao().resolvePhoneJid(chatJid)?.let { pn ->
                    if (pn.isNotBlank()) {
                        jids.add(pn)
                        jids.addAll(db.lidMappingDao().resolveLidJids(pn))
                    }
                }
            } else if (chatJid.endsWith("@s.whatsapp.net")) {
                jids.addAll(db.lidMappingDao().resolveLidJids(chatJid))
            }
            val chat = db.chatDao().getChat(chatJid)
            val phoneDigits = chat?.phoneNumber?.filter { it.isDigit() }.orEmpty()
            if (phoneDigits.length >= 7) {
                val pnJid = "$phoneDigits@s.whatsapp.net"
                jids.add(pnJid)
                jids.addAll(db.lidMappingDao().resolveLidJids(pnJid))
            }
        }
        emitAll(db.messageDao().observeMessagesForChats(jids.toList()))
    }

    fun observeChat(chatJid: String): Flow<ChatEntity?> =
        db.chatDao().observeChat(chatJid)

    fun searchChats(query: String): Flow<List<ChatEntity>> =
        db.chatDao().searchChats(query)

    fun searchMessages(query: String): Flow<List<MessageEntity>> {
        val tokens = query.trim()
            .split(Regex("\\s+"))
            .map { it.replace(Regex("[^\\p{L}\\p{N}_]"), "") }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return flowOf(emptyList())
        val ftsQuery = tokens.joinToString(" ") { "${it}*" }
        return db.messageDao().searchMessagesFts(ftsQuery)
    }

    suspend fun forwardMessage(
        msg: MessageEntity,
        targetChatJids: Collection<String>
    ): Int {
        var sentCount = 0
        val localFile = msg.mediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        val cleanCaption = msg.body.trim().takeUnless {
            it.isBlank() || (it.startsWith("[") && it.endsWith("]") && it.length <= 28)
        }.orEmpty()

        for (targetJid in targetChatJids) {
            if (targetJid.isBlank()) continue
            when {
                localFile != null && (msg.mediaType == "voice" || msg.mediaType == "audio") -> {
                    enqueueOutgoingVoiceNote(
                        chatJid = targetJid,
                        audioFile = localFile,
                        durationSec = 1,
                        mimeType = msg.mimeType ?: "audio/ogg; codecs=opus"
                    )
                    sentCount++
                }
                localFile != null -> {
                    enqueueOutgoingMedia(
                        chatJid = targetJid,
                        uri = Uri.fromFile(localFile),
                        mediaKind = msg.mediaType ?: "document",
                        caption = cleanCaption
                    )
                    sentCount++
                }
                msg.body.isNotBlank() -> {
                    enqueueOutgoingMessage(chatJid = targetJid, text = msg.body)
                    sentCount++
                }
            }
        }
        return sentCount
    }

    suspend fun enqueueOutgoingMessage(
        chatJid: String,
        text: String,
        replyToMsgId: String? = null,
        replyToSender: String? = null,
        replyToText: String? = null
    ) {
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
            outboxStatus = OutboxStatus.PENDING,
            replyToMsgId = replyToMsgId
        )
        upsertChatPreview(chatJid, text, now)
        db.messageDao().upsertMessage(pending)
        withContext(Dispatchers.IO) {
            dispatchPendingMessage(
                msg = pending,
                replyToSender = replyToSender,
                replyToText = replyToText
            )
        }
    }

    suspend fun enqueueOutgoingMedia(
        chatJid: String,
        uri: Uri,
        mediaKind: String,
        caption: String = "",
        hd: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val detectedMime = resolver.getType(uri) ?: when (mediaKind) {
            "image" -> "image/jpeg"
            "video" -> "video/mp4"
            else -> "application/octet-stream"
        }
        val effectiveKind = when {
            mediaKind == "auto" && detectedMime.startsWith("image/") -> "image"
            mediaKind == "auto" && detectedMime.startsWith("video/") -> "video"
            mediaKind == "auto" -> "document"
            else -> mediaKind
        }
        val origName = queryDisplayName(uri) ?: when (effectiveKind) {
            "image" -> "photo_${System.currentTimeMillis()}.jpg"
            "video" -> "video_${System.currentTimeMillis()}.mp4"
            else -> "file_${System.currentTimeMillis()}.bin"
        }
        val safeName = origName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val clientId = UUID.randomUUID().toString()
        val localFile = File(decryptedMediaCacheDir(), "${clientId}_$safeName")
        if (effectiveKind == "image" && !hd) {
            val transcoded = runCatching {
                val rawBmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return@runCatching false
                val maxEdge = 1600
                val scale = minOf(1f, maxEdge.toFloat() / maxOf(rawBmp.width, rawBmp.height).toFloat())
                val outBmp = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        rawBmp,
                        (rawBmp.width * scale).toInt().coerceAtLeast(1),
                        (rawBmp.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else rawBmp
                localFile.outputStream().use { out ->
                    outBmp.compress(Bitmap.CompressFormat.JPEG, 84, out)
                }
                if (outBmp !== rawBmp) outBmp.recycle()
                rawBmp.recycle()
                localFile.exists() && localFile.length() > 0L
            }.getOrDefault(false)
            if (!transcoded) {
                resolver.openInputStream(uri)?.use { input ->
                    localFile.outputStream().use { output -> input.copyTo(output) }
                } ?: return@withContext
            }
        } else {
            resolver.openInputStream(uri)?.use { input ->
                localFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext
        }

        val now = System.currentTimeMillis()
        val label = formatMediaLabel(effectiveKind, origName)
        val preview = caption.ifBlank { label ?: "[Media]" }
        val pending = MessageEntity(
            clientMsgId = clientId,
            chatJid = chatJid,
            senderJid = "me",
            senderName = "You",
            body = preview,
            timestampMs = now,
            fromMe = true,
            outboxStatus = OutboxStatus.PENDING,
            mediaPath = localFile.absolutePath,
            mediaLabel = label,
            mediaType = effectiveKind,
            fileName = origName,
            mimeType = detectedMime,
            fileLength = localFile.length()
        )
        upsertChatPreview(chatJid, preview, now)
        db.messageDao().upsertMessage(pending)
        dispatchPendingMessage(pending)
    }

    suspend fun enqueueOutgoingVoiceNote(
        chatJid: String,
        audioFile: File,
        durationSec: Int,
        mimeType: String
    ) = withContext(Dispatchers.IO) {
        if (!audioFile.exists() || audioFile.length() == 0L) return@withContext
        val clientId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val label = "Voice note (${durationSec}s)"
        val pending = MessageEntity(
            clientMsgId = clientId,
            chatJid = chatJid,
            senderJid = "me",
            senderName = "You",
            body = label,
            timestampMs = now,
            fromMe = true,
            outboxStatus = OutboxStatus.PENDING,
            mediaPath = audioFile.absolutePath,
            mediaLabel = label,
            mediaType = "voice",
            fileName = audioFile.name,
            mimeType = mimeType,
            fileLength = audioFile.length()
        )
        upsertChatPreview(chatJid, label, now)
        db.messageDao().upsertMessage(pending)
        dispatchPendingMessage(pending)
    }

    private suspend fun upsertChatPreview(chatJid: String, preview: String, tsMs: Long) {
        val existing = db.chatDao().getChat(chatJid)
        val phone = chatJid.substringBefore("@")
        db.chatDao().upsertChats(
            listOf(
                existing?.copy(
                    lastMessagePreview = preview,
                    lastMessageTimestampMs = tsMs
                ) ?: ChatEntity(
                    jid = chatJid,
                    displayName = "+$phone",
                    phoneNumber = phone,
                    lastMessagePreview = preview,
                    lastMessageTimestampMs = tsMs
                )
            )
        )
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun formatMediaLabel(mediaType: String?, fileName: String?): String? {
        if (!fileName.isNullOrBlank()) return fileName
        return when (mediaType) {
            "image" -> "Photo"
            "video" -> "Video"
            "document" -> "Document"
            "voice" -> "Voice message"
            "audio" -> "Audio"
            "sticker" -> "Sticker"
            else -> null
        }
    }

    private fun buildImageThumb(file: File): Triple<String?, Int?, Int?> = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        val origW = opts.outWidth.takeIf { it > 0 }
        val origH = opts.outHeight.takeIf { it > 0 }
        val sample = maxOf(1, maxOf(opts.outWidth, opts.outHeight) / 200)
        val bmp = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return Triple(null, origW, origH)
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 70, baos)
        bmp.recycle()
        Triple(Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP), origW, origH)
    }.getOrDefault(Triple(null, null, null))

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
            if (existing != null) {
                withContext(Dispatchers.IO) {
                    bridge.sendCommand(
                        type = "DELETE_MESSAGE_FOR_ME",
                        params = mapOf(
                            "chatJid" to existing.chatJid,
                            "targetMsgId" to serverOrClientId,
                            "fromMe" to existing.fromMe,
                            "senderJid" to existing.senderJid.takeIf { it.isNotBlank() && it != "me" }
                        )
                    )
                }
            }
        }
    }

    /**
     * Request older message history for a specific chat from the primary phone via
     * WhatsApp's official HistorySyncOnDemand PDO. Enforces a 15-second per-chat
     * cooldown to stay strictly within companion protocol rate limits.
     */
    suspend fun fetchChatHistory(chatJid: String, count: Int = 50): Result<String> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val last = lastHistoryFetchByChat[chatJid] ?: 0L
        if (now - last < 15_000L) {
            return@withContext Result.failure(IllegalStateException("Sync already requested — wait a moment"))
        }
        val oldest = db.messageDao().getMessagesForChatOnce(chatJid)
            .filter { !it.serverMsgId.isNullOrBlank() && it.timestampMs > 0L }
            .minByOrNull { it.timestampMs }
            ?: return@withContext Result.failure(
                IllegalStateException("Send or receive one message first to anchor history sync")
            )
        lastHistoryFetchByChat[chatJid] = now
        bridge.sendCommand(
            "FETCH_CHAT_HISTORY",
            mapOf(
                "chatJid" to chatJid,
                "targetMsgId" to oldest.serverMsgId,
                "fromMe" to oldest.fromMe,
                "timestampMs" to oldest.timestampMs,
                "count" to count.coerceIn(10, 50)
            )
        ).onFailure {
            lastHistoryFetchByChat.remove(chatJid)
        }
    }

    suspend fun flushPendingOutbox() {
        outboxMutex.withLock {
            if (bridge.connectionState.value != ConnectionState.CONNECTED) return@withLock
            db.messageDao().getPendingOutbox().forEach { pending ->
                dispatchPendingMessage(pending)
            }
        }
    }

    private suspend fun dispatchPendingMessage(
        msg: MessageEntity,
        replyToSender: String? = null,
        replyToText: String? = null
    ) {
        val result = when {
            msg.mediaPath != null && msg.mediaType == "image" -> {
                val (thumb, w, h) = buildImageThumb(File(msg.mediaPath))
                val caption = msg.body.takeIf { it != msg.mediaLabel && it != "[Photo]" }
                bridge.sendCommand(
                    type = "SEND_IMAGE",
                    params = mapOf(
                        "chatJid" to msg.chatJid,
                        "filePath" to msg.mediaPath,
                        "mimeType" to (msg.mimeType ?: "image/jpeg"),
                        "caption" to caption,
                        "jpegThumbBase64" to thumb,
                        "width" to w,
                        "height" to h
                    )
                )
            }
            msg.mediaPath != null && msg.mediaType == "video" -> {
                val caption = msg.body.takeIf { it != msg.mediaLabel && it != "[Video]" }
                bridge.sendCommand(
                    type = "SEND_VIDEO",
                    params = mapOf(
                        "chatJid" to msg.chatJid,
                        "filePath" to msg.mediaPath,
                        "mimeType" to (msg.mimeType ?: "video/mp4"),
                        "caption" to caption
                    )
                )
            }
            msg.mediaPath != null && (msg.mediaType == "voice" || msg.mediaType == "audio") -> {
                val durMatch = Regex("\\((\\d+)s\\)").find(msg.mediaLabel.orEmpty())
                val durationSec = durMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
                bridge.sendCommand(
                    type = "SEND_VOICE",
                    params = mapOf(
                        "chatJid" to msg.chatJid,
                        "filePath" to msg.mediaPath,
                        "mimeType" to (msg.mimeType ?: "audio/ogg; codecs=opus"),
                        "durationSec" to durationSec,
                        "ptt" to (msg.mediaType == "voice")
                    )
                )
            }
            msg.mediaPath != null && msg.mediaType == "document" -> {
                val caption = msg.body.takeIf { it != msg.mediaLabel && it != msg.fileName }
                bridge.sendCommand(
                    type = "SEND_DOCUMENT",
                    params = mapOf(
                        "chatJid" to msg.chatJid,
                        "filePath" to msg.mediaPath,
                        "mimeType" to (msg.mimeType ?: "application/octet-stream"),
                        "fileName" to (msg.fileName ?: "document"),
                        "caption" to caption
                    )
                )
            }
            else -> {
                val timer = prefs.preferences.firstOrNull()?.effectiveDisappearingTimer(msg.chatJid)
                val expSec = when (timer) {
                    com.whatsfork.app.data.preferences.DisappearingTimer.HOURS_24 -> 86400
                    com.whatsfork.app.data.preferences.DisappearingTimer.DAYS_7 -> 604800
                    com.whatsfork.app.data.preferences.DisappearingTimer.DAYS_90 -> 7776000
                    else -> null
                }
                bridge.sendCommand(
                    type = "SEND_TEXT",
                    params = mapOf(
                        "clientMsgId" to msg.clientMsgId,
                        "chatJid" to msg.chatJid,
                        "text" to msg.body,
                        "replyToMsgId" to msg.replyToMsgId,
                        "replyToSender" to replyToSender,
                        "replyToText" to replyToText,
                        "expirationSec" to expSec
                    )
                )
            }
        }
        if (result.isFailure) {
            val errMsg = result.exceptionOrNull()?.message.orEmpty().lowercase()
            val isTransient = bridge.connectionState.value != ConnectionState.CONNECTED ||
                errMsg.contains("not connected") ||
                errMsg.contains("disconnected") ||
                errMsg.contains("timeout") ||
                errMsg.contains("broken pipe") ||
                errMsg.contains("reset by peer") ||
                errMsg.contains("socket") ||
                errMsg.contains("network")
            val attempts = outboxRetryCounts.merge(msg.clientMsgId, 1, Int::plus) ?: 1
            if (isTransient && attempts <= 3) {
                db.messageDao().updateOutboxStatus(msg.clientMsgId, OutboxStatus.PENDING)
                if (bridge.connectionState.value == ConnectionState.CONNECTED) {
                    val backoffMs = when (attempts) {
                        1 -> 2_000L
                        2 -> 5_000L
                        else -> 12_000L
                    }
                    scope.launch {
                        delay(backoffMs)
                        flushPendingOutbox()
                    }
                }
            } else {
                outboxRetryCounts.remove(msg.clientMsgId)
                db.messageDao().updateOutboxStatus(msg.clientMsgId, OutboxStatus.FAILED)
            }
            return
        }
        outboxRetryCounts.remove(msg.clientMsgId)
        val parsed = runCatching { JSONObject(result.getOrNull().orEmpty()) }.getOrNull()
        val serverId = parsed?.optString("serverId")?.takeIf { it.isNotEmpty() }
        val rawProto = parsed?.optString("rawProtoBase64")?.takeIf { it.isNotEmpty() }
        db.messageDao().updateOutboxStatusWithProto(
            clientMsgId = msg.clientMsgId,
            status = OutboxStatus.SENT,
            serverId = serverId,
            rawProtoBase64 = rawProto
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

    suspend fun markChatUnread(chatJid: String) {
        db.chatDao().setUnreadCount(chatJid, 1)
        withContext(Dispatchers.IO) {
            bridge.sendCommand(
                type = "MARK_CHAT_READ_STATE",
                params = mapOf("chatJid" to chatJid, "read" to false)
            )
        }
    }

    suspend fun markChatRead(chatJid: String) {
        db.chatDao().clearUnread(chatJid)
        withContext(Dispatchers.IO) {
            bridge.sendCommand(
                type = "MARK_CHAT_READ_STATE",
                params = mapOf("chatJid" to chatJid, "read" to true)
            )
        }
        val allowReceipts = prefs.preferences.firstOrNull()?.sendReadReceipts ?: true
        if (!allowReceipts) return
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
        val allowTyping = prefs.preferences.firstOrNull()?.sendTypingIndicator ?: true
        if (!allowTyping) return
        withContext(Dispatchers.IO) {
            bridge.sendCommand(
                type = "SEND_TYPING",
                params = mapOf(
                    "chatJid" to chatJid,
                    "composing" to composing,
                    "state" to if (composing) "composing" else "paused"
                )
            )
        }
    }

    fun subscribePresence(chatJid: String) {
        if (chatJid.isBlank() || chatJid.endsWith("@g.us")) return
        scope.launch {
            bridge.sendCommand("SUBSCRIBE_PRESENCE", mapOf("chatJid" to chatJid))
        }
    }

    suspend fun setOnlinePresence(available: Boolean) {
        withContext(Dispatchers.IO) {
            bridge.sendCommand("SET_PRESENCE", mapOf("available" to available))
        }
    }

    suspend fun setLinkPreviewsDisabled(disabled: Boolean) {
        withContext(Dispatchers.IO) {
            bridge.sendCommand("SET_LINK_PREVIEWS_DISABLED", mapOf("disabled" to disabled))
        }
    }

    suspend fun refreshBlocklist() {
        withContext(Dispatchers.IO) {
            val raw = bridge.sendCommand("GET_BLOCKLIST").getOrNull() ?: return@withContext
            val arr = runCatching { JSONObject(raw).optJSONArray("blocked") }.getOrNull() ?: return@withContext
            val set = buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i)
                    if (v.isNotBlank()) add(v)
                }
            }
            _blockedJids.value = set
        }
    }

    suspend fun blockContact(jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        bridge.sendCommand("BLOCK_CONTACT", mapOf("chatJid" to jid)).map {
            _blockedJids.value = _blockedJids.value + jid
        }
    }

    suspend fun unblockContact(jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        bridge.sendCommand("UNBLOCK_CONTACT", mapOf("chatJid" to jid)).map {
            _blockedJids.value = _blockedJids.value - jid
        }
    }

    suspend fun setChatLockedRemote(chatJid: String, locked: Boolean) {
        withContext(Dispatchers.IO) {
            bridge.sendCommand("SET_CHAT_LOCKED", mapOf("chatJid" to chatJid, "locked" to locked))
        }
    }

    suspend fun setStatusMutedRemote(chatJid: String, muted: Boolean) {
        withContext(Dispatchers.IO) {
            bridge.sendCommand("SET_STATUS_MUTED", mapOf("chatJid" to chatJid, "muted" to muted))
        }
    }

    suspend fun updateProfileRemote(name: String, about: String) {
        withContext(Dispatchers.IO) {
            if (name.isNotBlank()) {
                bridge.sendCommand("SET_PROFILE_NAME", mapOf("text" to name.trim()))
            }
            bridge.sendCommand("SET_PROFILE_ABOUT", mapOf("text" to about))
        }
    }

    suspend fun postTextStatus(text: String): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty status"))
        val res = bridge.sendCommand("POST_TEXT_STATUS", mapOf("text" to clean))
        res.map { raw ->
            val sid = runCatching { JSONObject(raw).optString("serverId") }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "status_${System.currentTimeMillis()}"
            db.statusDao().upsertStatuses(
                listOf(
                    StatusEntity(
                        id = sid,
                        authorJid = "me",
                        authorName = "My Status",
                        previewText = clean,
                        timestampMs = System.currentTimeMillis(),
                        isViewed = true,
                        isMine = true
                    )
                )
            )
        }
    }

    private fun statusMediaDir(): File = File(context.filesDir, "status_media").apply { mkdirs() }

    fun statusImageFile(statusId: String): File? {
        val safe = statusId.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        val dirs = listOf(statusMediaDir(), decryptedMediaCacheDir())
        for (dir in dirs) {
            val found = listOf("jpg", "png", "webp", "mp4")
                .map { File(dir, "status_${safe}.$it") }
                .firstOrNull { it.exists() && it.length() > 0L }
            if (found != null) return found
        }
        return null
    }

    private fun statusProtoFile(statusId: String): File {
        val safe = statusId.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        val primary = File(statusMediaDir(), "status_${safe}.proto")
        if (primary.exists() && primary.length() > 0L) return primary
        val legacy = File(decryptedMediaCacheDir(), "status_${safe}.proto")
        return if (legacy.exists() && legacy.length() > 0L) legacy else primary
    }

    private fun statusMetaFile(statusId: String): File {
        val safe = statusId.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        val primary = File(statusMediaDir(), "status_${safe}.meta")
        if (primary.exists() && primary.length() > 0L) return primary
        val legacy = File(decryptedMediaCacheDir(), "status_${safe}.meta")
        return if (legacy.exists() && legacy.length() > 0L) legacy else primary
    }

    suspend fun ensureStatusMediaDownloaded(statusId: String): File? = withContext(Dispatchers.IO) {
        statusImageFile(statusId)?.let { return@withContext it }
        val protoFile = statusProtoFile(statusId)
        if (!protoFile.exists() || protoFile.length() == 0L) return@withContext null
        val rawProto = runCatching { protoFile.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        val meta = runCatching { statusMetaFile(statusId).readText() }.getOrDefault("")
        val parts = meta.split("|")
        val mediaType = parts.getOrNull(0).orEmpty()
        val mimeType = parts.getOrNull(1).orEmpty()
        val ext = when {
            mediaType == "video" || mimeType.startsWith("video/", ignoreCase = true) -> "mp4"
            mimeType.contains("png", ignoreCase = true) -> "png"
            mimeType.contains("webp", ignoreCase = true) -> "webp"
            else -> "jpg"
        }
        val safe = statusId.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        val dest = File(statusMediaDir(), "status_${safe}.$ext")
        val res = bridge.sendCommand(
            type = "DOWNLOAD_MEDIA",
            params = mapOf(
                "rawProtoBase64" to rawProto,
                "destCachePath" to dest.absolutePath
            )
        )
        if (res.isSuccess && dest.exists() && dest.length() > 0L) {
            dest
        } else {
            if (dest.exists() && dest.length() == 0L) dest.delete()
            null
        }
    }

    suspend fun postImageStatus(uri: Uri, caption: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: error("Could not read selected image")
            val maxEdge = 1280
            val scale = minOf(1f, maxEdge.toFloat() / maxOf(rawBitmap.width, rawBitmap.height).toFloat())
            val outW = (rawBitmap.width * scale).toInt().coerceAtLeast(1)
            val outH = (rawBitmap.height * scale).toInt().coerceAtLeast(1)
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(rawBitmap, outW, outH, true) else rawBitmap
            val imgBaos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, imgBaos)
            val jpegBytes = imgBaos.toByteArray()

            val thumbScale = minOf(1f, 96f / maxOf(scaled.width, scaled.height).toFloat())
            val thumbW = (scaled.width * thumbScale).toInt().coerceAtLeast(1)
            val thumbH = (scaled.height * thumbScale).toInt().coerceAtLeast(1)
            val thumbBmp = Bitmap.createScaledBitmap(scaled, thumbW, thumbH, true)
            val thumbBaos = ByteArrayOutputStream()
            thumbBmp.compress(Bitmap.CompressFormat.JPEG, 60, thumbBaos)
            val thumbB64 = Base64.encodeToString(thumbBaos.toByteArray(), Base64.NO_WRAP)

            if (thumbBmp !== scaled) thumbBmp.recycle()
            if (scaled !== rawBitmap) scaled.recycle()
            rawBitmap.recycle()

            val tmpFile = File(decryptedMediaCacheDir(), "upload_status_${System.currentTimeMillis()}.jpg")
            tmpFile.writeBytes(jpegBytes)
            val rawResp = try {
                bridge.sendCommand(
                    "POST_IMAGE_STATUS",
                    mapOf(
                        "filePath" to tmpFile.absolutePath,
                        "jpegThumbBase64" to thumbB64,
                        "caption" to caption.trim()
                    )
                ).getOrThrow()
            } finally {
                tmpFile.delete()
            }
            val sid = runCatching { JSONObject(rawResp).optString("serverId") }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "status_${System.currentTimeMillis()}"
            val safe = sid.replace(Regex("[^A-Za-z0-9_.-]"), "_")
            runCatching { File(decryptedMediaCacheDir(), "status_${safe}.jpg").writeBytes(jpegBytes) }
            val preview = if (caption.isNotBlank()) "Photo · ${caption.trim()}" else "Photo status"
            db.statusDao().upsertStatuses(
                listOf(
                    StatusEntity(
                        id = sid,
                        authorJid = "me",
                        authorName = "My Status",
                        previewText = preview,
                        timestampMs = System.currentTimeMillis(),
                        isViewed = true,
                        isMine = true
                    )
                )
            )
            Unit
        }
    }

    suspend fun deleteArchivedStatusLocal(statusId: String) = withContext(Dispatchers.IO) {
        db.statusDao().deleteStatus(statusId)
        runCatching { statusImageFile(statusId)?.delete() }
        runCatching { statusProtoFile(statusId).delete() }
        runCatching { statusMetaFile(statusId).delete() }
    }

    suspend fun revokeStatus(statusId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val res = bridge.sendCommand("REVOKE_STATUS", mapOf("targetMsgId" to statusId))
        res.map {
            db.statusDao().deleteStatus(statusId)
            statusImageFile(statusId)?.delete()
            Unit
        }
    }

    suspend fun refreshChannels(): Result<List<ChannelInfo>> = withContext(Dispatchers.IO) {
        val res = bridge.sendCommand("LIST_CHANNELS")
        res.map { raw ->
            val arr = JSONObject(raw).optJSONArray("channels") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val jid = obj.optString("jid")
                    if (jid.isBlank()) continue
                    val subs = if (obj.isNull("subscriberCount")) null else obj.optLong("subscriberCount")
                    add(
                        ChannelInfo(
                            jid = jid,
                            name = obj.optString("name").ifBlank { jid.substringBefore("@") },
                            description = obj.optString("description"),
                            subscriberCount = subs,
                            muted = obj.optBoolean("muted", false),
                            pictureUrl = obj.optString("pictureUrl")
                        )
                    )
                }
            }
            _channels.value = list
            list
        }
    }

    suspend fun fetchChannelMessages(channelJid: String, count: Int = 25): Result<List<ChannelMessageInfo>> =
        withContext(Dispatchers.IO) {
            val res = bridge.sendCommand(
                "GET_CHANNEL_MESSAGES",
                mapOf("chatJid" to channelJid, "count" to count)
            )
            res.map { raw ->
                val arr = JSONObject(raw).optJSONArray("messages") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val rxnArr = obj.optJSONArray("reactions") ?: JSONArray()
                        val rxns = buildList {
                            for (j in 0 until rxnArr.length()) {
                                val r = rxnArr.optJSONObject(j) ?: continue
                                val emoji = r.optString("emoji")
                                if (emoji.isNotBlank()) {
                                    add(ChannelReactionInfo(emoji = emoji, count = r.optLong("count", 0L)))
                                }
                            }
                        }
                        add(
                            ChannelMessageInfo(
                                serverId = obj.optLong("serverId", i.toLong()),
                                text = obj.optString("text").ifBlank { "Channel update" },
                                timestampMs = obj.optLong("timestampMs", 0L),
                                viewsCount = obj.optLong("viewsCount", 0L),
                                reactions = rxns
                            )
                        )
                    }
                }.sortedByDescending { it.timestampMs }
            }
        }

    suspend fun muteChannel(channelJid: String, muted: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val res = bridge.sendCommand("MUTE_CHANNEL", mapOf("chatJid" to channelJid, "muted" to muted))
        res.map {
            _channels.value = _channels.value.map { ch ->
                if (ch.jid == channelJid) ch.copy(muted = muted) else ch
            }
            Unit
        }
    }

    suspend fun leaveChannel(channelJid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val res = bridge.sendCommand("LEAVE_CHANNEL", mapOf("chatJid" to channelJid))
        res.map {
            _channels.value = _channels.value.filterNot { it.jid == channelJid }
            Unit
        }
    }

    suspend fun setChatArchived(chatJid: String, archived: Boolean) {
        db.chatDao().setArchived(chatJid, archived)
        withContext(Dispatchers.IO) {
            bridge.sendCommand(
                type = "SET_ARCHIVED",
                params = mapOf("chatJid" to chatJid, "archived" to archived)
            )
        }
    }

    suspend fun fetchGroupInfo(groupJid: String): WaGroupInfo? = withContext(Dispatchers.IO) {
        val raw = bridge.sendCommand(
            type = "GET_GROUP_INFO",
            params = mapOf("chatJid" to groupJid)
        ).getOrNull() ?: return@withContext null
        runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("participants")
            val participants = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val p = arr.optJSONObject(i) ?: continue
                        add(
                            WaGroupParticipant(
                                jid = p.optString("jid"),
                                phone = p.optString("phone"),
                                isAdmin = p.optBoolean("isAdmin")
                            )
                        )
                    }
                }
            }
            WaGroupInfo(
                jid = obj.optString("jid", groupJid),
                subject = obj.optString("subject"),
                description = obj.optString("description"),
                isAnnouncement = obj.optBoolean("isAnnouncement"),
                isLocked = obj.optBoolean("isLocked"),
                participants = participants
            )
        }.getOrNull()
    }

    suspend fun enqueueOutgoingPoll(
        chatJid: String,
        question: String,
        options: List<String>,
        multiSelect: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val cleanOpts = options.map { it.trim() }.filter { it.isNotEmpty() }
        if (question.isBlank() || cleanOpts.size < 2) return@withContext
        val clientId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val formatted = "📊 ${question.trim()}\n" + cleanOpts.joinToString("\n") { "• $it" }
        val pending = MessageEntity(
            clientMsgId = clientId,
            chatJid = chatJid,
            senderJid = "me",
            senderName = "You",
            body = formatted,
            timestampMs = now,
            fromMe = true,
            outboxStatus = OutboxStatus.PENDING,
            mediaType = "poll"
        )
        upsertChatPreview(chatJid, "📊 ${question.trim()}", now)
        db.messageDao().upsertMessage(pending)

        val res = bridge.sendCommand(
            type = "SEND_POLL",
            params = mapOf(
                "chatJid" to chatJid,
                "pollQuestion" to question.trim(),
                "pollOptions" to JSONArray(cleanOpts),
                "selectableCount" to if (multiSelect) 0 else 1
            )
        )
        if (res.isFailure) {
            db.messageDao().updateOutboxStatus(clientId, OutboxStatus.FAILED)
        } else {
            val serverId = runCatching {
                JSONObject(res.getOrNull().orEmpty()).optString("serverId").takeIf { it.isNotEmpty() }
            }.getOrNull()
            db.messageDao().updateOutboxStatus(clientId, OutboxStatus.SENT, serverId)
        }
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

    /**
     * One-shot migration for installs upgraded from earlier builds where `status@broadcast`
     * was stored in the `chats`/`messages` tables: moves all status messages into `statuses`
     * and removes `status@broadcast` from the Chats list.
     */
    suspend fun migrateBroadcastStatusesFromRoom(): Int = withContext(Dispatchers.IO) {
        val statusMsgs = db.messageDao().getMessagesForChatOnce("status@broadcast").filter { m ->
            !m.isUndecryptable &&
                !m.senderJid.equals("status@broadcast", ignoreCase = true) &&
                !m.body.contains("Waiting for encrypted message", ignoreCase = true)
        }
        if (statusMsgs.isNotEmpty()) {
            val entities = statusMsgs.map { m ->
                StatusEntity(
                    id = m.serverMsgId ?: m.clientMsgId,
                    authorJid = m.senderJid,
                    authorName = m.senderName.ifBlank {
                        ContactPhoneFormatter.formatPhoneNumber(m.senderJid, isLid = m.senderJid.endsWith("@lid"))
                    },
                    previewText = m.body.ifBlank { m.mediaLabel ?: "[Status]" },
                    timestampMs = m.timestampMs,
                    isMine = m.fromMe
                )
            }
            db.statusDao().upsertStatuses(entities)
        }
        db.chatDao().deleteChats(listOf("status@broadcast"))
        db.chatDao().deleteMessagesForChats(listOf("status@broadcast"))
        db.chatDao().deleteNewsletterChats()
        db.chatDao().deleteNewsletterMessages()
        statusMsgs.size
    }

    suspend fun calculateChatStorageBytes(chatJid: String): Long = withContext(Dispatchers.IO) {
        val msgs = db.messageDao().getMessagesForChatOnce(chatJid)
        msgs.sumOf { m ->
            val f = m.mediaPath?.let { File(it) }
            if (f != null && f.exists()) f.length() else 0L
        }
    }

    fun saveMediaToDeviceGallery(file: File, mimeType: String?) {
        val mime = mimeType ?: return
        if (!mime.startsWith("image/") && !mime.startsWith("video/")) return
        runCatching {
            val isVideo = mime.startsWith("video/")
            val collection = if (isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    if (isVideo) "${Environment.DIRECTORY_MOVIES}/WhatsFork"
                    else "${Environment.DIRECTORY_PICTURES}/WhatsFork"
                )
            }
            val uri = context.contentResolver.insert(collection, values) ?: return
            context.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
        }
    }

    suspend fun deleteChats(chatJids: Collection<String>) {
        val list = chatJids.toList()
        if (list.isEmpty()) return
        withContext(Dispatchers.IO) {
            db.chatDao().deleteMessagesForChats(list)
            db.chatDao().deleteChats(list)
            list.forEach { jid ->
                bridge.sendCommand("DELETE_CHAT", mapOf("chatJid" to jid))
            }
        }
    }

    suspend fun clearChat(chatJid: String): Result<Unit> = withContext(Dispatchers.IO) {
        db.chatDao().deleteMessagesForChats(listOf(chatJid))
        bridge.sendCommand("CLEAR_CHAT", mapOf("chatJid" to chatJid)).map { Unit }
    }

    suspend fun starMessage(msg: MessageEntity, starred: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val id = msg.serverMsgId ?: msg.clientMsgId
        prefs.setMessageStarred(id, starred)
        if (msg.clientMsgId != id) prefs.setMessageStarred(msg.clientMsgId, starred)
        bridge.sendCommand(
            type = "STAR_MESSAGE",
            params = mapOf(
                "chatJid" to msg.chatJid,
                "targetMsgId" to id,
                "starred" to starred,
                "fromMe" to msg.fromMe,
                "senderJid" to msg.senderJid.takeIf { it.isNotBlank() && it != "me" }
            )
        ).map { Unit }
    }

    suspend fun votePoll(msg: MessageEntity, selectedOptions: List<String>): Result<Unit> = withContext(Dispatchers.IO) {
        val rawProto = msg.rawProtoBase64
            ?: return@withContext Result.failure(IllegalStateException("Poll metadata unavailable for voting"))
        val targetId = msg.serverMsgId ?: msg.clientMsgId
        bridge.sendCommand(
            type = "VOTE_POLL",
            params = mapOf(
                "chatJid" to msg.chatJid,
                "targetMsgId" to targetId,
                "rawProtoBase64" to rawProto,
                "pollOptions" to JSONArray(selectedOptions),
                "senderJid" to msg.senderJid.takeIf { it.isNotBlank() && it != "me" }
            )
        ).map { Unit }
    }

    suspend fun syncCustomListRemote(name: String, chatJids: Set<String>) = withContext(Dispatchers.IO) {
        val labelId = name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "list" }
        bridge.sendCommand(
            "CREATE_LABEL",
            mapOf("labelId" to labelId, "labelName" to name.trim(), "labelColor" to 0)
        )
        chatJids.forEach { jid ->
            bridge.sendCommand(
                "SET_CHAT_LABEL",
                mapOf("labelId" to labelId, "chatJid" to jid, "associated" to true)
            )
        }
    }

    suspend fun deleteCustomListRemote(name: String) = withContext(Dispatchers.IO) {
        val labelId = name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "list" }
        bridge.sendCommand("DELETE_LABEL", mapOf("labelId" to labelId))
    }

    suspend fun setGroupDisappearingTimer(chatJid: String, expirationSec: Int): Result<Unit> = withContext(Dispatchers.IO) {
        if (!chatJid.endsWith("@g.us")) return@withContext Result.success(Unit)
        bridge.sendCommand(
            "SET_GROUP_EPHEMERAL",
            mapOf("chatJid" to chatJid, "expirationSec" to expirationSec)
        ).map { Unit }
    }

    suspend fun setGroupSubject(groupJid: String, subject: String): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = subject.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Empty group name"))
        val res = bridge.sendCommand("GROUP_SET_SUBJECT", mapOf("chatJid" to groupJid, "text" to clean))
        if (res.isSuccess) {
            db.chatDao().updateDisplayName(groupJid, clean)
        }
        res.map { Unit }
    }

    suspend fun setGroupDescription(groupJid: String, description: String): Result<Unit> = withContext(Dispatchers.IO) {
        bridge.sendCommand("GROUP_SET_DESCRIPTION", mapOf("chatJid" to groupJid, "text" to description.trim())).map { Unit }
    }

    suspend fun leaveGroup(groupJid: String): Result<Unit> = withContext(Dispatchers.IO) {
        bridge.sendCommand("GROUP_LEAVE", mapOf("chatJid" to groupJid)).map { Unit }
    }

    suspend fun getGroupInviteLink(groupJid: String): Result<String> = withContext(Dispatchers.IO) {
        bridge.sendCommand("GROUP_GET_INVITE_LINK", mapOf("chatJid" to groupJid)).map { raw ->
            JSONObject(raw).optString("inviteLink")
        }
    }

    suspend fun joinGroupByInvite(code: String): Result<String> = withContext(Dispatchers.IO) {
        bridge.sendCommand("GROUP_JOIN_INVITE", mapOf("inviteCode" to code.trim())).map { raw ->
            JSONObject(raw).optString("jid")
        }
    }

    suspend fun reactChannelPost(channelJid: String, serverId: Long, emoji: String): Result<Unit> = withContext(Dispatchers.IO) {
        bridge.sendCommand(
            "REACT_CHANNEL_POST",
            mapOf("chatJid" to channelJid, "serverId" to serverId, "reactionEmoji" to emoji)
        ).map { Unit }
    }

    suspend fun joinChannelByInvite(inviteCode: String): Result<ChannelInfo> = withContext(Dispatchers.IO) {
        val res = bridge.sendCommand("JOIN_CHANNEL_BY_INVITE", mapOf("inviteCode" to inviteCode.trim()))
        res.map { raw ->
            val obj = JSONObject(raw)
            val info = ChannelInfo(
                jid = obj.optString("jid"),
                name = obj.optString("name").ifBlank { "Channel" },
                description = obj.optString("description"),
                subscriberCount = if (obj.isNull("subscriberCount")) null else obj.optLong("subscriberCount")
            )
            refreshChannels()
            info
        }
    }

    suspend fun postVideoStatus(uri: Uri, caption: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val tmpFile = File(decryptedMediaCacheDir(), "upload_vstatus_${System.currentTimeMillis()}.mp4")
            context.contentResolver.openInputStream(uri)?.use { input ->
                tmpFile.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Could not read selected video")

            var durationSec = 5
            var thumbB64 = ""
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(tmpFile.absolutePath)
                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
                durationSec = (durMs / 1000L).toInt().coerceAtLeast(1)
                val frame = retriever.getFrameAtTime(0)
                if (frame != null) {
                    val scale = minOf(1f, 96f / maxOf(frame.width, frame.height).toFloat())
                    val scaled = Bitmap.createScaledBitmap(
                        frame,
                        (frame.width * scale).toInt().coerceAtLeast(1),
                        (frame.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 60, baos)
                    thumbB64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    if (scaled !== frame) scaled.recycle()
                    frame.recycle()
                }
            } catch (_: Throwable) {
                // fallback to default duration/thumb
            } finally {
                runCatching { retriever.release() }
            }

            val rawResp = try {
                bridge.sendCommand(
                    "POST_VIDEO_STATUS",
                    mapOf(
                        "filePath" to tmpFile.absolutePath,
                        "jpegThumbBase64" to thumbB64,
                        "durationSec" to durationSec,
                        "caption" to caption.trim()
                    )
                ).getOrThrow()
            } finally {
                tmpFile.delete()
            }
            val sid = runCatching { JSONObject(rawResp).optString("serverId") }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "status_${System.currentTimeMillis()}"
            val preview = if (caption.isNotBlank()) "Video · ${caption.trim()}" else "Video status"
            db.statusDao().upsertStatuses(
                listOf(
                    StatusEntity(
                        id = sid,
                        authorJid = "me",
                        authorName = "My Status",
                        previewText = preview,
                        timestampMs = System.currentTimeMillis(),
                        isViewed = true,
                        isMine = true
                    )
                )
            )
            Unit
        }
    }

    /**
     * Syncs Android device address book contacts (when READ_CONTACTS is granted) and
     * WhatsApp synced contacts into Room so chats display real names instead of raw phone numbers.
     * Returns the number of chats updated.
     */
    suspend fun syncContactsAndEnrichChats(): Int = withContext(Dispatchers.IO) {
        val nameByPhoneKey = mutableMapOf<String, String>()
        val nameByJid = mutableMapOf<String, String>()
        val mergedContacts = mutableListOf<WaContact>()
        val seenJids = mutableSetOf<String>()

        // 1. Read Android device address book if READ_CONTACTS is granted
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            runCatching {
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                )
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    null,
                    null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (cursor.moveToNext()) {
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim() else null
                        val num = if (numIdx >= 0) cursor.getString(numIdx)?.trim() else null
                        if (!name.isNullOrBlank() && !num.isNullOrBlank()) {
                            ContactPhoneFormatter.phoneLookupKeys(num).forEach { key ->
                                nameByPhoneKey.putIfAbsent(key, name)
                            }
                            val digits = ContactPhoneFormatter.extractDigits(num)
                            if (digits.length >= 10) {
                                val normalized = if (digits.length == 10 && digits[0] in '6'..'9') "91$digits" else digits
                                val jid = "$normalized@s.whatsapp.net"
                                if (seenJids.add(jid)) {
                                    mergedContacts.add(
                                        WaContact(
                                            jid = jid,
                                            name = name,
                                            phone = ContactPhoneFormatter.formatPhoneNumber(normalized)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Also include WhatsApp-synced contacts
        _contacts.value.forEach { c ->
            if (c.name.isNotBlank() && !ContactPhoneFormatter.isUnformattedNumericName(c.name)) {
                nameByJid.putIfAbsent(c.jid, c.name)
                ContactPhoneFormatter.phoneLookupKeys(c.phone.ifBlank { c.jid }).forEach { key ->
                    nameByPhoneKey.putIfAbsent(key, c.name)
                }
            }
            if (seenJids.add(c.jid)) {
                mergedContacts.add(c)
            }
        }
        if (mergedContacts.isNotEmpty()) {
            _contacts.value = mergedContacts.sortedBy { it.name.lowercase() }
        }

        // 3. Apply resolved names to existing Room chats whose displayName is still numeric/raw
        val chats = db.chatDao().getAllChatsOnce()
        val updates = mutableListOf<Pair<String, String>>()
        for (chat in chats) {
            if (chat.isGroup) continue
            val resolved = nameByJid[chat.jid]
                ?: ContactPhoneFormatter.phoneLookupKeys(chat.phoneNumber.ifBlank { chat.jid })
                    .firstNotNullOfOrNull { nameByPhoneKey[it] }
            if (!resolved.isNullOrBlank() && resolved != chat.displayName) {
                if (ContactPhoneFormatter.isUnformattedNumericName(chat.displayName) || hasPerm) {
                    updates.add(chat.jid to resolved)
                }
            }
        }
        if (updates.isNotEmpty()) {
            db.withTransaction {
                for ((jid, name) in updates) {
                    db.chatDao().updateDisplayName(jid, name)
                }
            }
        }
        val updated = updates.size
        updated + resolveUnresolvedUserChats()
    }

    suspend fun resolveUnresolvedUserChats(): Int = withContext(Dispatchers.IO) {
        val allChats = db.chatDao().getAllChatsOnce()
        val targets = allChats.filter { chat ->
            !chat.isGroup &&
                !chat.jid.endsWith("@newsletter") &&
                (chat.jid.endsWith("@lid") ||
                    chat.displayName.startsWith("WhatsApp User", ignoreCase = true) ||
                    ContactPhoneFormatter.isUnformattedNumericName(chat.displayName))
        }
        if (targets.isEmpty()) return@withContext 0

        // Build complete phone -> name map from BOTH Android device contacts & WhatsApp contacts
        val contactByPhoneKey = mutableMapOf<String, String>()
        val hasContactsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasContactsPerm) {
            runCatching {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (cursor.moveToNext()) {
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                        val num = if (numIdx >= 0) cursor.getString(numIdx)?.trim().orEmpty() else ""
                        if (name.isNotBlank() && num.isNotBlank()) {
                            ContactPhoneFormatter.phoneLookupKeys(num).forEach { k ->
                                contactByPhoneKey.putIfAbsent(k, name)
                            }
                        }
                    }
                }
            }
        }
        _contacts.value.forEach { c ->
            if (c.name.isNotBlank() && !ContactPhoneFormatter.isUnformattedNumericName(c.name)) {
                ContactPhoneFormatter.phoneLookupKeys(c.phone.ifBlank { c.jid }).forEach { k ->
                    contactByPhoneKey.putIfAbsent(k, c.name)
                }
            }
        }

        var resolvedCount = 0
        val stillUnresolved = mutableListOf<ChatEntity>()

        // Pass 1: Local instant resolution via LidMappingDao + device contacts + existing message senderName
        for (existing in targets) {
            val mappedPn = if (existing.jid.endsWith("@lid")) {
                db.lidMappingDao().resolvePhoneJid(existing.jid)
            } else {
                null
            }
            val phoneCandidate = mappedPn ?: existing.phoneNumber.ifBlank {
                if (!existing.jid.endsWith("@lid")) existing.jid else ""
            }
            val contactMatch = if (phoneCandidate.isNotBlank()) {
                ContactPhoneFormatter.phoneLookupKeys(phoneCandidate).firstNotNullOfOrNull { contactByPhoneKey[it] }
            } else null

            val msgSenderFallback = if (contactMatch.isNullOrBlank()) {
                db.messageDao().getMessagesForChatOnce(existing.jid)
                    .asReversed()
                    .firstOrNull { !it.fromMe && it.senderName.isNotBlank() &&
                        !it.senderName.startsWith("WhatsApp User", ignoreCase = true) &&
                        !ContactPhoneFormatter.isUnformattedNumericName(it.senderName)
                    }?.senderName
            } else null

            val existingIsRealName = existing.displayName.isNotBlank() &&
                !existing.displayName.startsWith("WhatsApp User", ignoreCase = true) &&
                !ContactPhoneFormatter.isUnformattedNumericName(existing.displayName) &&
                !existing.displayName.startsWith("+")
            val mappedPnDigits = ContactPhoneFormatter.extractDigits(mappedPn)
            val validMappedPn = mappedPn?.takeIf { !it.endsWith("@lid") && mappedPnDigits.length in 7..13 }
            val bestName = when {
                !contactMatch.isNullOrBlank() -> contactMatch
                existingIsRealName -> existing.displayName
                !msgSenderFallback.isNullOrBlank() -> msgSenderFallback
                !validMappedPn.isNullOrBlank() -> ContactPhoneFormatter.formatPhoneNumber(validMappedPn, isLid = false)
                else -> ""
            }
            val phoneCandDigits = ContactPhoneFormatter.extractDigits(phoneCandidate)
            val bestPhone = if (phoneCandidate.isNotBlank() && !phoneCandidate.endsWith("@lid") && phoneCandDigits.length in 7..13) {
                ContactPhoneFormatter.formatPhoneNumber(phoneCandidate, isLid = false)
            } else {
                existing.phoneNumber
            }

            if ((bestName.isNotBlank() && bestName != existing.displayName) || (bestPhone.isNotBlank() && bestPhone != existing.phoneNumber)) {
                db.chatDao().upsertChats(
                    listOf(
                        existing.copy(
                            displayName = bestName.ifBlank { existing.displayName },
                            phoneNumber = bestPhone
                        )
                    )
                )
                resolvedCount++
            }
            if (contactMatch.isNullOrBlank() && (
                    existing.jid.endsWith("@lid") ||
                    existing.displayName.startsWith("WhatsApp User", ignoreCase = true) ||
                    ContactPhoneFormatter.isUnformattedNumericName(existing.displayName) ||
                    existing.displayName.startsWith("+")
                )
            ) {
                stillUnresolved.add(existing)
            }
        }

        // Pass 2: Network RESOLVE_USERS in batches of 40 for all remaining unresolved chats
        for (chunk in stillUnresolved.chunked(40)) {
            val res = bridge.sendCommand(
                type = "RESOLVE_USERS",
                params = mapOf("jids" to JSONArray(chunk.map { it.jid }))
            )
            val raw = res.getOrNull() ?: continue
            val arr = runCatching { JSONObject(raw).optJSONArray("users") }.getOrNull() ?: continue
            val chatByJid = chunk.associateBy { it.jid }

            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val jid = item.optString("jid").takeIf { it.isNotBlank() } ?: continue
                val existing = db.chatDao().getChat(jid) ?: chatByJid[jid] ?: continue
                val phone = item.optString("phone").trim()
                val verifiedName = item.optString("verifiedName").trim()

                if (phone.isNotBlank() && jid.endsWith("@lid")) {
                    val pnJid = if (phone.contains("@")) phone else "$phone@s.whatsapp.net"
                    db.lidMappingDao().upsert(LidMappingEntity(lidJid = jid, phoneJid = pnJid, updatedAtMs = System.currentTimeMillis()))
                }

                val contactMatch = if (phone.isNotBlank()) {
                    ContactPhoneFormatter.phoneLookupKeys(phone).firstNotNullOfOrNull { contactByPhoneKey[it] }
                } else null

                val existingIsRealName = existing.displayName.isNotBlank() &&
                    !existing.displayName.startsWith("WhatsApp User", ignoreCase = true) &&
                    !ContactPhoneFormatter.isUnformattedNumericName(existing.displayName) &&
                    !existing.displayName.startsWith("+")
                val phoneDigits = ContactPhoneFormatter.extractDigits(phone)
                val validPhone = phone.takeIf { phoneDigits.length in 7..13 && !it.endsWith("@lid") }.orEmpty()
                val bestName = when {
                    !contactMatch.isNullOrBlank() -> contactMatch
                    existingIsRealName -> existing.displayName
                    verifiedName.isNotBlank() -> verifiedName
                    validPhone.isNotBlank() -> ContactPhoneFormatter.formatPhoneNumber(validPhone, isLid = false)
                    else -> ""
                }
                val bestPhone = if (validPhone.isNotBlank()) {
                    ContactPhoneFormatter.formatPhoneNumber(validPhone, isLid = false)
                } else {
                    existing.phoneNumber
                }

                if ((bestName.isNotBlank() && bestName != existing.displayName) || (bestPhone.isNotBlank() && bestPhone != existing.phoneNumber)) {
                    db.chatDao().upsertChats(
                        listOf(
                            existing.copy(
                                displayName = bestName.ifBlank { existing.displayName },
                                phoneNumber = bestPhone
                            )
                        )
                    )
                    resolvedCount++
                }
            }
        }
        resolvedCount + mergeDuplicateLidChatsAndFixPreviews()
    }

    /**
     * Merges duplicate `@lid` chats into their canonical `@s.whatsapp.net` thread when both exist
     * in Room (reassigning messages without changing schema), and backfills stale `"Synced chat"`
     * previews from the latest real message in Room.
     */
    suspend fun mergeDuplicateLidChatsAndFixPreviews(): Int = withContext(Dispatchers.IO) {
        val allChats = db.chatDao().getAllChatsOnce()
        val byJid = allChats.associateBy { it.jid }.toMutableMap()
        val pnByDigits = mutableMapOf<String, ChatEntity>()
        allChats.filter { it.jid.endsWith("@s.whatsapp.net") }.forEach { chat ->
            val digits = ContactPhoneFormatter.extractDigits(chat.jid)
            if (digits.length >= 10) {
                pnByDigits[digits] = chat
                pnByDigits[digits.takeLast(10)] = chat
            }
        }

        var mergedOrFixed = 0
        val lidChats = allChats.filter { it.jid.endsWith("@lid") && !it.isGroup }
        for (lidChat in lidChats) {
            val mappedPnJid = db.lidMappingDao().resolvePhoneJid(lidChat.jid)
            val pnCandidate = mappedPnJid?.let { byJid[it] }
                ?: ContactPhoneFormatter.extractDigits(lidChat.phoneNumber)
                    .takeIf { it.length >= 10 }
                    ?.let { digits -> pnByDigits[digits] ?: pnByDigits[digits.takeLast(10)] }

            if (pnCandidate != null && pnCandidate.jid != lidChat.jid) {
                // Reassign all messages from the @lid thread into the canonical @s.whatsapp.net thread
                db.messageDao().reassignChatJid(lidChat.jid, pnCandidate.jid)
                val newerIsLid = lidChat.lastMessageTimestampMs > pnCandidate.lastMessageTimestampMs
                val pnPreviewValid = pnCandidate.lastMessagePreview.isNotBlank() &&
                    pnCandidate.lastMessagePreview != "Synced chat"
                val lidPreviewValid = lidChat.lastMessagePreview.isNotBlank() &&
                    lidChat.lastMessagePreview != "Synced chat"
                val bestPreview = when {
                    newerIsLid && lidPreviewValid -> lidChat.lastMessagePreview
                    pnPreviewValid -> pnCandidate.lastMessagePreview
                    lidPreviewValid -> lidChat.lastMessagePreview
                    else -> pnCandidate.lastMessagePreview
                }
                val bestName = when {
                    !pnCandidate.displayName.startsWith("WhatsApp User", ignoreCase = true) &&
                        !ContactPhoneFormatter.isUnformattedNumericName(pnCandidate.displayName) -> pnCandidate.displayName
                    !lidChat.displayName.startsWith("WhatsApp User", ignoreCase = true) &&
                        !ContactPhoneFormatter.isUnformattedNumericName(lidChat.displayName) -> lidChat.displayName
                    else -> pnCandidate.displayName
                }
                val merged = pnCandidate.copy(
                    displayName = bestName,
                    lastMessagePreview = bestPreview,
                    lastMessageTimestampMs = maxOf(pnCandidate.lastMessageTimestampMs, lidChat.lastMessageTimestampMs),
                    unreadCount = maxOf(pnCandidate.unreadCount, lidChat.unreadCount),
                    isPinned = pnCandidate.isPinned || lidChat.isPinned
                )
                db.chatDao().upsertChats(listOf(merged))
                db.chatDao().deleteChats(listOf(lidChat.jid))
                byJid[pnCandidate.jid] = merged
                byJid.remove(lidChat.jid)
                mergedOrFixed++
            }
        }

        // Backfill any remaining "Synced chat" or blank previews from the latest real Room message
        for (chat in byJid.values) {
            if (chat.lastMessagePreview.isBlank() || chat.lastMessagePreview == "Synced chat") {
                val latest = db.messageDao().getLatestMessageForChat(chat.jid) ?: continue
                val realPreview = latest.body.trim().ifBlank {
                    latest.mediaLabel?.takeIf { it.isNotBlank() }
                        ?: formatMediaLabel(latest.mediaType, latest.fileName).orEmpty()
                }
                if (realPreview.isNotBlank() && realPreview != "Synced chat") {
                    db.chatDao().upsertChats(
                        listOf(
                            chat.copy(
                                lastMessagePreview = realPreview,
                                lastMessageTimestampMs = maxOf(chat.lastMessageTimestampMs, latest.timestampMs)
                            )
                        )
                    )
                    mergedOrFixed++
                }
            }
        }
        mergedOrFixed
    }

    private val autoDownloadAttemptedIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val inFlightMediaDownloads = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /**
     * Auto-downloads a visible media message at most ONCE per session so expired CDN media
     * never triggers a flickering retry loop in LazyColumn. Manual user taps still call
     * [downloadMedia] directly and trigger WhatsApp MediaReupload recovery.
     */
    suspend fun autoDownloadMediaOnce(msg: MessageEntity): Result<File>? {
        if (!autoDownloadAttemptedIds.add(msg.clientMsgId)) return null
        return downloadMedia(msg)
    }

    suspend fun downloadMedia(msg: MessageEntity): Result<File> = withContext(Dispatchers.IO) {
        val rawProto = msg.rawProtoBase64
            ?: return@withContext Result.failure(IllegalStateException("Message has no downloadable media payload"))
        val defaultExt = when {
            msg.mimeType?.contains("pdf", ignoreCase = true) == true -> "pdf"
            msg.mimeType?.startsWith("image/png", ignoreCase = true) == true -> "png"
            msg.mimeType?.startsWith("image/webp", ignoreCase = true) == true -> "webp"
            msg.mediaType == "image" -> "jpg"
            msg.mediaType == "sticker" -> "webp"
            msg.mediaType == "video" -> "mp4"
            msg.mediaType == "voice" || msg.mediaType == "audio" -> "ogg"
            else -> "bin"
        }
        val baseName = msg.fileName?.takeIf { it.isNotBlank() } ?: "${msg.clientMsgId}.$defaultExt"
        val safeName = baseName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dest = File(decryptedMediaCacheDir(), "${msg.clientMsgId}_$safeName")
        if (dest.exists() && dest.length() > 0L) {
            db.messageDao().setMediaPath(msg.clientMsgId, dest.absolutePath)
            return@withContext Result.success(dest)
        }
        if (!inFlightMediaDownloads.add(msg.clientMsgId)) {
            return@withContext Result.failure(IllegalStateException("Download already in progress"))
        }
        try {
            mediaDownloadSemaphore.withPermit {
                db.messageDao().updateMediaProgress(msg.clientMsgId, 0.35f)
                val params = mutableMapOf<String, Any>(
                    "rawProtoBase64" to rawProto,
                    "destCachePath" to dest.absolutePath,
                    "chatJid" to msg.chatJid,
                    "targetMsgId" to (msg.serverMsgId?.takeIf { it.isNotBlank() } ?: msg.clientMsgId),
                    "targetFromMe" to msg.fromMe
                )
                if (msg.senderJid.isNotBlank() && msg.senderJid != "me") {
                    params["senderJid"] = msg.senderJid
                }
                val res = bridge.sendCommand(
                    type = "DOWNLOAD_MEDIA",
                    params = params
                )
                if (res.isSuccess && dest.exists() && dest.length() > 0L) {
                    db.messageDao().setMediaPath(msg.clientMsgId, dest.absolutePath)
                    Result.success(dest)
                } else {
                    if (dest.exists() && dest.length() == 0L) dest.delete()
                    db.messageDao().updateMediaProgress(msg.clientMsgId, null)
                    Result.failure(res.exceptionOrNull() ?: IllegalStateException("Media download failed"))
                }
            }
        } finally {
            inFlightMediaDownloads.remove(msg.clientMsgId)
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

    fun avatarCacheDir(): File =
        File(context.cacheDir, "avatars").apply { mkdirs() }

    private fun avatarKey(jid: String): String =
        Base64.encodeToString(
            jid.toByteArray(Charsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

    private fun findCachedAvatarFile(jid: String): File? {
        val prefix = "${avatarKey(jid)}_"
        return avatarCacheDir()
            .listFiles { f -> f.isFile && f.name.startsWith(prefix) && f.name.endsWith(".jpg") && f.length() > 0L }
            ?.maxByOrNull { it.lastModified() }
    }

    private fun hydrateCachedAvatar(jid: String): Boolean {
        val existing = findCachedAvatarFile(jid) ?: return false
        val current = _avatarPaths.value
        if (current[jid] != existing.absolutePath) {
            _avatarPaths.value = current + (jid to existing.absolutePath)
        }
        return true
    }

    fun ensureAvatarLoaded(jid: String, preview: Boolean = true, forceRefresh: Boolean = false) {
        if (jid.isBlank() || jid == "status@broadcast" || jid.endsWith("@newsletter")) return
        val hadCache = hydrateCachedAvatar(jid)
        val attemptKey = if (preview) "$jid:p" else "$jid:f"
        if (!forceRefresh && hadCache && preview) return
        if (!forceRefresh && !attemptedAvatars.add(attemptKey)) return

        scope.launch {
            avatarFetchSemaphore.withPermit {
                if (connectionState.value != ConnectionState.CONNECTED && !forceRefresh) {
                    attemptedAvatars.remove(attemptKey)
                    return@withPermit
                }
                val raw = bridge.sendCommand(
                    "GET_PROFILE_PICTURE",
                    mapOf("chatJid" to jid, "preview" to preview)
                ).getOrNull() ?: return@withPermit
                val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return@withPermit
                if (!obj.optBoolean("found", false)) return@withPermit
                val url = obj.optString("url", "")
                if (url.isBlank()) return@withPermit

                runCatching {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 15_000
                        instanceFollowRedirects = true
                    }
                    val bytes = conn.inputStream.use { it.readBytes() }
                    conn.disconnect()
                    if (bytes.isEmpty()) return@runCatching
                    val keyPrefix = "${avatarKey(jid)}_"
                    avatarCacheDir().listFiles { f -> f.name.startsWith(keyPrefix) }?.forEach { it.delete() }
                    val out = File(avatarCacheDir(), "${keyPrefix}${System.currentTimeMillis()}.jpg")
                    out.writeBytes(bytes)
                    _avatarPaths.value = _avatarPaths.value + (jid to out.absolutePath)
                }
            }
        }
    }

    suspend fun setOwnProfilePicture(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: error("Could not read selected image")
            val squareSize = minOf(rawBitmap.width, rawBitmap.height)
            val xOff = (rawBitmap.width - squareSize) / 2
            val yOff = (rawBitmap.height - squareSize) / 2
            val cropped = Bitmap.createBitmap(rawBitmap, xOff, yOff, squareSize, squareSize)
            val scaled = Bitmap.createScaledBitmap(cropped, 640, 640, true)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, baos)
            val jpegBytes = baos.toByteArray()
            if (scaled !== cropped) scaled.recycle()
            if (cropped !== rawBitmap) cropped.recycle()
            rawBitmap.recycle()

            val uploadFile = File(avatarCacheDir(), "upload_me_${System.currentTimeMillis()}.jpg")
            uploadFile.writeBytes(jpegBytes)
            try {
                bridge.sendCommand(
                    "SET_PROFILE_PICTURE",
                    mapOf("filePath" to uploadFile.absolutePath)
                ).getOrThrow()
            } finally {
                uploadFile.delete()
            }

            val keyPrefix = "${avatarKey("me")}_"
            avatarCacheDir().listFiles { f -> f.name.startsWith(keyPrefix) }?.forEach { it.delete() }
            val cached = File(avatarCacheDir(), "${keyPrefix}${System.currentTimeMillis()}.jpg")
            cached.writeBytes(jpegBytes)
            _avatarPaths.value = _avatarPaths.value + ("me" to cached.absolutePath)
            Unit
        }
    }

    suspend fun removeOwnProfilePicture(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            bridge.sendCommand("REMOVE_PROFILE_PICTURE").getOrThrow()
            val keyPrefix = "${avatarKey("me")}_"
            avatarCacheDir().listFiles { f -> f.name.startsWith(keyPrefix) }?.forEach { it.delete() }
            _avatarPaths.value = _avatarPaths.value - "me"
            Unit
        }
    }

    fun calculateCacheBytes(): Long {
        val mediaBytes = decryptedMediaCacheDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val avatarBytes = avatarCacheDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return mediaBytes + avatarBytes
    }

    fun clearMediaCache() {
        decryptedMediaCacheDir().deleteRecursively()
        avatarCacheDir().deleteRecursively()
        attemptedAvatars.clear()
        _avatarPaths.value = emptyMap()
    }

    private suspend fun handleEvent(event: WaEvent) {
        when (event) {
            is WaEvent.Connected -> {
                attemptedAvatars.clear()
                scope.launch { flushPendingOutbox() }
                scope.launch { ensureAvatarLoaded("me", preview = false, forceRefresh = true) }
                val currentPrefs = prefs.preferences.firstOrNull()
                if (event.pushName.isNotBlank() && currentPrefs != null && currentPrefs.profileName.isBlank()) {
                    prefs.setProfile(event.pushName.trim(), currentPrefs.profileAbout)
                }
                val showOnline = currentPrefs?.showOnlinePresence ?: true
                if (!showOnline) {
                    scope.launch { setOnlinePresence(false) }
                }
                scope.launch { refreshBlocklist() }
                scope.launch { resolveUnresolvedUserChats() }
            }
            is WaEvent.SelfPushName -> {
                val currentPrefs = prefs.preferences.firstOrNull()
                if (event.name.isNotBlank() && currentPrefs != null) {
                    prefs.setProfile(event.name.trim(), currentPrefs.profileAbout)
                }
            }
            is WaEvent.LinkSuccess -> prefs.setLinked(linked = true, showLoggedOutBanner = false)
            is WaEvent.LoggedOut14d -> handleLoggedOutPreservingArchive()
            is WaEvent.ContactsSync -> {
                _contacts.value = event.contacts.sortedBy { it.name.lowercase() }
                scope.launch { syncContactsAndEnrichChats() }
            }
            is WaEvent.HistorySyncData -> {
                val existingByJid = db.chatDao().getAllChatsOnce().associateBy { it.jid }
                val latestMsgByChat = event.messages
                    .filterNot { it.chatJid == "status@broadcast" || it.chatJid.endsWith("@newsletter") }
                    .groupBy { it.chatJid }
                    .mapValues { (_, list) -> list.maxByOrNull { it.tsMs } }
                val chatEntities = event.chats
                    .filterNot { it.jid == "status@broadcast" || it.jid.endsWith("@newsletter") }
                    .map { c ->
                        val prev = existingByJid[c.jid]
                        val incomingName = c.displayName.ifBlank { c.phone.ifBlank { c.jid } }
                        val keepPrevName = prev != null &&
                            prev.displayName.isNotBlank() &&
                            !prev.displayName.startsWith("WhatsApp User", ignoreCase = true) &&
                            !ContactPhoneFormatter.isUnformattedNumericName(prev.displayName) &&
                            (ContactPhoneFormatter.isUnformattedNumericName(incomingName) ||
                                incomingName.endsWith("@lid") ||
                                incomingName.startsWith("WhatsApp User", ignoreCase = true))
                        val latestChunkMsg = latestMsgByChat[c.jid]
                        val chunkPreview = latestChunkMsg?.let { m ->
                            m.text.ifBlank { formatMediaLabel(m.mediaType, m.fileName).orEmpty() }
                        }.orEmpty()
                        val resolvedPreview = when {
                            c.lastPreview.isNotBlank() && c.lastPreview != "Synced chat" -> c.lastPreview
                            chunkPreview.isNotBlank() -> chunkPreview
                            prev != null && prev.lastMessagePreview.isNotBlank() && prev.lastMessagePreview != "Synced chat" ->
                                prev.lastMessagePreview
                            else -> "Synced chat"
                        }
                        val resolvedTs = maxOf(
                            c.lastTsMs,
                            latestChunkMsg?.tsMs ?: 0L,
                            prev?.lastMessageTimestampMs ?: 0L
                        )
                        ChatEntity(
                            jid = c.jid,
                            displayName = if (keepPrevName) prev!!.displayName else incomingName,
                            phoneNumber = c.phone.ifBlank { prev?.phoneNumber.orEmpty() },
                            lastMessagePreview = resolvedPreview,
                            lastMessageTimestampMs = resolvedTs,
                            unreadCount = c.unreadCount,
                            isPinned = c.isPinned || (prev?.isPinned == true),
                            isMuted = prev?.isMuted ?: false,
                            isArchived = c.isArchived || (prev?.isArchived == true),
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
                val broadcastStatuses = event.messages
                    .filter { it.chatJid == "status@broadcast" && it.msgId !in removedSet }
                    .map { m ->
                        StatusEntity(
                            id = m.msgId,
                            authorJid = m.senderJid,
                            authorName = m.senderName.ifBlank {
                                ContactPhoneFormatter.formatPhoneNumber(m.senderJid, isLid = m.senderJid.endsWith("@lid"))
                            },
                            previewText = m.text.ifBlank { formatMediaLabel(m.mediaType, m.fileName) ?: "[Status]" },
                            timestampMs = m.tsMs,
                            isMine = m.fromMe
                        )
                    }
                if (broadcastStatuses.isNotEmpty()) {
                    db.statusDao().upsertStatuses(broadcastStatuses)
                }
                val msgEntities = event.messages
                    .filterNot { it.msgId in removedSet || it.chatJid == "status@broadcast" || it.chatJid.endsWith("@newsletter") }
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
                            mediaLabel = formatMediaLabel(m.mediaType, m.fileName),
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
                if (event.chatJid.endsWith("@newsletter")) {
                    scope.launch { refreshChannels() }
                    return
                }
                // If this resolves an earlier undecryptable placeholder, update it cleanly
                val prior = db.messageDao().getByAnyId(event.msgId)
                if (prior != null && prior.isUndecryptable) {
                    db.messageDao().resolveUndecryptable(event.msgId, event.text)
                }
                val resolvedPreview = event.text.ifBlank {
                    formatMediaLabel(event.mediaType, event.fileName).orEmpty()
                }
                val updatedChat = db.withTransaction {
                    val existing = db.chatDao().getChat(event.chatJid)
                    val phone = event.chatJid.substringBefore("@")
                    val fallbackName = event.pushName.ifBlank { "+$phone" }
                    val nextChat = existing?.copy(
                        lastMessagePreview = resolvedPreview.ifBlank { existing.lastMessagePreview },
                        lastMessageTimestampMs = maxOf(existing.lastMessageTimestampMs, event.timestampMs),
                        unreadCount = if (event.fromMe) existing.unreadCount else existing.unreadCount + 1
                    ) ?: ChatEntity(
                        jid = event.chatJid,
                        displayName = fallbackName,
                        phoneNumber = phone,
                        lastMessagePreview = resolvedPreview,
                        lastMessageTimestampMs = event.timestampMs,
                        unreadCount = if (event.fromMe) 0 else 1,
                        isGroup = event.chatJid.endsWith("@g.us")
                    )
                    db.chatDao().upsertChats(listOf(nextChat))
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
                            mediaLabel = formatMediaLabel(event.mediaType, event.fileName),
                            mediaType = event.mediaType,
                            fileName = event.fileName,
                            mimeType = event.mimeType,
                            fileLength = event.fileLength,
                            replyToMsgId = event.replyToMsgId,
                            rawProtoBase64 = event.rawProtoBase64
                        )
                    )
                    nextChat
                }
                if (!event.fromMe && !updatedChat.isMuted && _activeChatJid.value != event.chatJid) {
                    val lockMode = prefs.preferences.firstOrNull()?.lockScreenContentMode
                        ?: LockScreenContentMode.FULL
                    val unreadWindow = updatedChat.unreadCount.coerceIn(1, 5)
                    val recentLines = db.messageDao().getMessagesForChatOnce(event.chatJid)
                        .asSequence()
                        .filter { !it.fromMe }
                        .take(unreadWindow)
                        .map { m ->
                            val line = m.body.ifBlank {
                                m.mediaLabel?.takeIf { it.isNotBlank() } ?: "New message"
                            }
                            line to m.timestampMs
                        }
                        .toList()
                        .reversed()
                    WhatsForkForegroundService.postMessageNotification(
                        context = context,
                        chatJid = event.chatJid,
                        senderName = updatedChat.displayName,
                        messageBody = resolvedPreview.ifBlank { "New message" },
                        lockMode = lockMode,
                        recentMessages = recentLines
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
                val cleanPreview = event.previewText.ifBlank {
                    when (event.mediaType) {
                        "image" -> "Photo status"
                        "video" -> "Video status"
                        else -> "Status update"
                    }
                }
                db.statusDao().upsertStatuses(
                    listOf(
                        StatusEntity(
                            id = event.id,
                            authorJid = event.authorJid,
                            authorName = event.authorName,
                            previewText = cleanPreview,
                            timestampMs = event.timestampMs,
                            isMine = event.isMine
                        )
                    )
                )
                if (!event.rawProtoBase64.isNullOrBlank() && event.id.isNotBlank()) {
                    runCatching {
                        statusProtoFile(event.id).writeText(event.rawProtoBase64)
                        statusMetaFile(event.id).writeText("${event.mediaType.orEmpty()}|${event.mimeType.orEmpty()}")
                    }
                    if (event.mediaType == "image" || event.mediaType == "video") {
                        scope.launch { ensureStatusMediaDownloaded(event.id) }
                    }
                }
            }
            is WaEvent.PresenceUpdate -> {
                _presenceByChat.value = _presenceByChat.value + (
                    event.chatJid to PresenceInfo(event.available, event.lastSeenMs)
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
            is WaEvent.ArchiveUpdate -> {
                db.chatDao().setArchived(event.chatJid, event.archived)
            }
            is WaEvent.MuteUpdate -> {
                db.chatDao().setMuted(event.chatJid, event.muted)
            }
            is WaEvent.PinUpdate -> {
                db.chatDao().setPinned(event.chatJid, event.pinned)
            }
            is WaEvent.ChatLockUpdate -> {
                prefs.setChatLocked(event.chatJid, event.locked)
            }
            is WaEvent.StatusMuteUpdate -> {
                prefs.setStatusMuted(event.chatJid, event.muted)
            }
            is WaEvent.DeleteChatUpdate -> {
                db.chatDao().deleteMessagesForChats(listOf(event.chatJid))
                db.chatDao().deleteChats(listOf(event.chatJid))
            }
            is WaEvent.ClearChatUpdate -> {
                db.chatDao().deleteMessagesForChats(listOf(event.chatJid))
            }
            is WaEvent.DeleteMessageForMeUpdate -> {
                db.messageDao().deleteMessage(event.msgId)
            }
            is WaEvent.MarkReadUpdate -> {
                if (event.read) {
                    db.chatDao().clearUnread(event.chatJid)
                }
            }
            is WaEvent.StarUpdate -> {
                prefs.setMessageStarred(event.msgId, event.starred)
            }
            is WaEvent.FavoritesUpdate -> {
                prefs.replaceFavouriteChats(event.jids)
            }
            is WaEvent.DisableLinkPreviewsUpdate -> {
                prefs.setDisableLinkPreviews(event.disabled)
            }
            is WaEvent.ReceiptUpdate -> {
                val targetStatus = when (event.receiptType.lowercase()) {
                    "read", "readself" -> OutboxStatus.READ
                    "delivered", "delivery" -> OutboxStatus.DELIVERED
                    else -> OutboxStatus.SENT
                }
                val now = System.currentTimeMillis()
                if (event.msgIds.isNotEmpty()) {
                    event.msgIds.forEach { id ->
                        val prev = receiptTimestamps[id] ?: ReceiptTimestamps()
                        receiptTimestamps[id] = when (targetStatus) {
                            OutboxStatus.READ -> prev.copy(
                                deliveredAtMs = prev.deliveredAtMs ?: now,
                                readAtMs = now
                            )
                            OutboxStatus.DELIVERED -> prev.copy(deliveredAtMs = prev.deliveredAtMs ?: now)
                            else -> prev
                        }
                    }
                    db.messageDao().updateReceiptByServerIds(event.msgIds, targetStatus)
                }
            }
            else -> Unit
        }
    }
}
