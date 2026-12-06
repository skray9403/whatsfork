package com.whatsfork.app.bridge

import com.whatsfork.bridge.EventCallback
import com.whatsfork.bridge.RustBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

enum class ConnectionState {
    CONNECTED,
    RECONNECTING,
    STOPPED,
    CLIENT_OUTDATED_405
}

data class WaContact(
    val jid: String,
    val name: String,
    val phone: String
)

data class WaGroupParticipant(
    val jid: String,
    val phone: String,
    val isAdmin: Boolean
)

data class WaGroupInfo(
    val jid: String,
    val subject: String,
    val description: String,
    val isAnnouncement: Boolean,
    val isLocked: Boolean,
    val participants: List<WaGroupParticipant>
)

data class WaHistoryChat(
    val jid: String,
    val displayName: String,
    val phone: String,
    val lastPreview: String,
    val lastTsMs: Long,
    val unreadCount: Int,
    val isPinned: Boolean,
    val isArchived: Boolean,
    val isGroup: Boolean
)

data class WaHistoryMsg(
    val chatJid: String,
    val senderJid: String,
    val senderName: String,
    val msgId: String,
    val text: String,
    val tsMs: Long,
    val fromMe: Boolean,
    val mediaType: String? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    val fileLength: Long? = null,
    val rawProtoBase64: String? = null
)

sealed interface WaEvent {
    data class Connected(val pushName: String) : WaEvent
    data class SelfPushName(val name: String) : WaEvent
    data class Reconnecting(val attempt: Int, val reason: String = "") : WaEvent
    data class Stopped(val reason: String) : WaEvent
    data class QrCode(val code: String) : WaEvent
    data class PairingCode(val code: String) : WaEvent
    data object LinkSuccess : WaEvent
    data class LoggedOut14d(val reason: String) : WaEvent
    data class ClientOutdated405(val message: String) : WaEvent

    data class HistorySyncChunk(
        val chats: Int,
        val totalChats: Int,
        val messages: Int,
        val done: Boolean
    ) : WaEvent

    data class HistorySyncData(
        val chats: List<WaHistoryChat>,
        val messages: List<WaHistoryMsg>,
        val done: Boolean
    ) : WaEvent

    data class ContactsSync(
        val contacts: List<WaContact>
    ) : WaEvent

    data class IncomingMessage(
        val chatJid: String,
        val senderJid: String,
        val msgId: String,
        val text: String,
        val timestampMs: Long,
        val fromMe: Boolean,
        val pushName: String,
        val mediaType: String? = null,
        val fileName: String? = null,
        val mimeType: String? = null,
        val fileLength: Long? = null,
        val replyToMsgId: String? = null,
        val rawProtoBase64: String? = null
    ) : WaEvent

    data class MessageEdited(
        val chatJid: String,
        val msgId: String,
        val text: String,
        val rawProtoBase64: String? = null
    ) : WaEvent

    data class MessageRevoked(
        val chatJid: String,
        val msgId: String
    ) : WaEvent

    data class ReactionUpdate(
        val chatJid: String,
        val targetMsgId: String,
        val emoji: String,
        val senderJid: String
    ) : WaEvent

    data class StatusUpdate(
        val id: String,
        val authorJid: String,
        val authorName: String,
        val previewText: String,
        val timestampMs: Long,
        val isMine: Boolean,
        val rawProtoBase64: String? = null,
        val mediaType: String? = null,
        val mimeType: String? = null
    ) : WaEvent

    data class PresenceUpdate(
        val chatJid: String,
        val available: Boolean,
        val lastSeenMs: Long?
    ) : WaEvent

    data class TypingUpdate(
        val chatJid: String,
        val senderJid: String,
        val state: String
    ) : WaEvent

    data class IncomingCall(
        val callId: String,
        val fromJid: String
    ) : WaEvent

    data class UndecryptableMessage(
        val chatJid: String,
        val msgId: String,
        val timestampMs: Long
    ) : WaEvent

    data class ArchiveUpdate(
        val chatJid: String,
        val archived: Boolean
    ) : WaEvent

    data class MuteUpdate(
        val chatJid: String,
        val muted: Boolean
    ) : WaEvent

    data class PinUpdate(
        val chatJid: String,
        val pinned: Boolean
    ) : WaEvent

    data class ChatLockUpdate(
        val chatJid: String,
        val locked: Boolean
    ) : WaEvent

    data class StatusMuteUpdate(
        val chatJid: String,
        val muted: Boolean
    ) : WaEvent

    data class DeleteChatUpdate(
        val chatJid: String
    ) : WaEvent

    data class ClearChatUpdate(
        val chatJid: String
    ) : WaEvent

    data class DeleteMessageForMeUpdate(
        val chatJid: String,
        val msgId: String
    ) : WaEvent

    data class MarkReadUpdate(
        val chatJid: String,
        val read: Boolean
    ) : WaEvent

    data class StarUpdate(
        val chatJid: String,
        val msgId: String,
        val starred: Boolean
    ) : WaEvent

    data class FavoritesUpdate(
        val jids: Set<String>
    ) : WaEvent

    data class DisableLinkPreviewsUpdate(
        val disabled: Boolean
    ) : WaEvent

    data class ReceiptUpdate(
        val chatJid: String,
        val msgIds: List<String>,
        val receiptType: String
    ) : WaEvent
}

interface WaBridge {
    val events: SharedFlow<WaEvent>
    val connectionState: StateFlow<ConnectionState>
    val aarAvailable: Boolean
    val aarProtocolVersion: String

    fun connect(dbPath: String)
    fun disconnect()
    fun sendCommand(type: String, params: Map<String, Any?> = emptyMap()): Result<String>
}

/**
 * ZapFast-architecture Rust JNI client backed by `oxidezap/whatsapp-rust`.
 * Uses an unbounded Channel drained into a suspending SharedFlow so HistorySyncData
 * bursts from JNI are never silently dropped when Room is writing.
 */
class RustWaBridgeClient : WaBridge {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val incomingQueue = Channel<WaEvent>(capacity = Channel.UNLIMITED)
    private val _events = MutableSharedFlow<WaEvent>(
        extraBufferCapacity = 256,
        onBufferOverflow = BufferOverflow.SUSPEND
    )
    override val events: SharedFlow<WaEvent> = _events.asSharedFlow()

    private val _connectionState = MutableStateFlow(ConnectionState.STOPPED)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    override val aarAvailable: Boolean
        get() = RustBridge.isLibraryLoaded

    override val aarProtocolVersion: String
        get() = if (aarAvailable) {
            "whatsapp-rust 0.7.0 / ZapFast core (JNI)"
        } else {
            "libwhatsfork_bridge.so not bundled"
        }

    init {
        scope.launch {
            for (ev in incomingQueue) {
                _events.emit(ev)
            }
        }
    }

    override fun connect(dbPath: String) {
        if (!RustBridge.isLibraryLoaded) {
            _connectionState.value = ConnectionState.STOPPED
            incomingQueue.trySend(WaEvent.Stopped("libwhatsfork_bridge.so not bundled"))
            return
        }
        runCatching {
            val callback = EventCallback { bytes ->
                parseAndEnqueue(bytes.decodeToString())
            }
            RustBridge.nativeConnect(dbPath, callback)
        }.onFailure { err ->
            _connectionState.value = ConnectionState.STOPPED
            incomingQueue.trySend(WaEvent.Stopped(err.message ?: "Rust bridge connect failed"))
        }
    }

    override fun disconnect() {
        if (RustBridge.isLibraryLoaded) {
            runCatching { RustBridge.nativeDisconnect() }
        }
        _connectionState.value = ConnectionState.STOPPED
    }

    override fun sendCommand(type: String, params: Map<String, Any?>): Result<String> {
        if (!RustBridge.isLibraryLoaded) {
            return Result.failure(IllegalStateException("libwhatsfork_bridge.so not bundled"))
        }
        return runCatching {
            val json = JSONObject().apply {
                put("type", type)
                params.forEach { (k, v) -> if (v != null) put(k, v) }
            }.toString().encodeToByteArray()
            val resultBytes = RustBridge.nativeSendCommand(json)
            resultBytes.decodeToString()
        }
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotEmpty() }
    }

    private fun JSONObject.optNullableLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return optLong(key)
    }

    private fun parseAndEnqueue(rawJson: String) {
        runCatching {
            val root = JSONObject(rawJson)
            val type = root.optString("type")
            val payload = root.optJSONObject("payload") ?: JSONObject()
            val event: WaEvent = when (type) {
                "CONNECTED" -> {
                    _connectionState.value = ConnectionState.CONNECTED
                    WaEvent.Connected(payload.optString("pushName"))
                }
                "SELF_PUSH_NAME" -> WaEvent.SelfPushName(payload.optString("pushName"))
                "RECONNECTING" -> {
                    _connectionState.value = ConnectionState.RECONNECTING
                    WaEvent.Reconnecting(
                        attempt = payload.optInt("attempt", 1),
                        reason = payload.optString("reason")
                    )
                }
                "STOPPED" -> {
                    _connectionState.value = ConnectionState.STOPPED
                    WaEvent.Stopped(payload.optString("reason"))
                }
                "CLIENT_OUTDATED_405" -> {
                    _connectionState.value = ConnectionState.CLIENT_OUTDATED_405
                    WaEvent.ClientOutdated405(payload.optString("message"))
                }
                "LOGGED_OUT_14D" -> {
                    _connectionState.value = ConnectionState.STOPPED
                    WaEvent.LoggedOut14d(payload.optString("reason"))
                }
                "QR_CODE" -> WaEvent.QrCode(payload.optString("code"))
                "PAIRING_CODE" -> WaEvent.PairingCode(payload.optString("code"))
                "LINK_SUCCESS" -> WaEvent.LinkSuccess
                "CONTACTS_SYNC" -> {
                    val arr = payload.optJSONArray("contacts")
                    val list = buildList {
                        if (arr != null) {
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
                        }
                    }
                    WaEvent.ContactsSync(list)
                }
                "HISTORY_SYNC_DATA" -> {
                    val chatsArr = payload.optJSONArray("chats")
                    val chatsList = buildList {
                        if (chatsArr != null) {
                            for (i in 0 until chatsArr.length()) {
                                val obj = chatsArr.optJSONObject(i) ?: continue
                                add(
                                    WaHistoryChat(
                                        jid = obj.optString("jid"),
                                        displayName = obj.optString("displayName"),
                                        phone = obj.optString("phone"),
                                        lastPreview = obj.optString("lastPreview"),
                                        lastTsMs = obj.optLong("lastTsMs"),
                                        unreadCount = obj.optInt("unreadCount"),
                                        isPinned = obj.optBoolean("isPinned"),
                                        isArchived = obj.optBoolean("isArchived"),
                                        isGroup = obj.optBoolean("isGroup")
                                    )
                                )
                            }
                        }
                    }
                    val msgsArr = payload.optJSONArray("messages")
                    val msgsList = buildList {
                        if (msgsArr != null) {
                            for (i in 0 until msgsArr.length()) {
                                val obj = msgsArr.optJSONObject(i) ?: continue
                                add(
                                    WaHistoryMsg(
                                        chatJid = obj.optString("chatJid"),
                                        senderJid = obj.optString("senderJid"),
                                        senderName = obj.optString("senderName"),
                                        msgId = obj.optString("msgId"),
                                        text = obj.optString("text"),
                                        tsMs = obj.optLong("tsMs"),
                                        fromMe = obj.optBoolean("fromMe"),
                                        mediaType = obj.optNullableString("mediaType"),
                                        fileName = obj.optNullableString("fileName"),
                                        mimeType = obj.optNullableString("mimeType"),
                                        fileLength = obj.optNullableLong("fileLength"),
                                        rawProtoBase64 = obj.optNullableString("rawProtoBase64")
                                    )
                                )
                            }
                        }
                    }
                    WaEvent.HistorySyncData(
                        chats = chatsList,
                        messages = msgsList,
                        done = payload.optBoolean("done", false)
                    )
                }
                "HISTORY_SYNC_CHUNK" -> WaEvent.HistorySyncChunk(
                    chats = payload.optInt("chats"),
                    totalChats = payload.optInt("total"),
                    messages = payload.optInt("messages"),
                    done = payload.optBoolean("done", false)
                )
                "UNDECRYPTABLE" -> WaEvent.UndecryptableMessage(
                    chatJid = payload.optString("chatJid"),
                    msgId = payload.optString("msgId"),
                    timestampMs = payload.optLong("ts")
                )
                "MESSAGE" -> WaEvent.IncomingMessage(
                    chatJid = payload.optString("chatJid"),
                    senderJid = payload.optString("sender"),
                    msgId = payload.optString("msgId"),
                    text = payload.optString("text"),
                    timestampMs = payload.optLong("ts"),
                    fromMe = payload.optBoolean("fromMe"),
                    pushName = payload.optString("pushName"),
                    mediaType = payload.optNullableString("mediaType"),
                    fileName = payload.optNullableString("fileName"),
                    mimeType = payload.optNullableString("mimeType"),
                    fileLength = payload.optNullableLong("fileLength"),
                    replyToMsgId = payload.optNullableString("replyToMsgId"),
                    rawProtoBase64 = payload.optNullableString("rawProtoBase64")
                )
                "MESSAGE_EDITED" -> WaEvent.MessageEdited(
                    chatJid = payload.optString("chatJid"),
                    msgId = payload.optString("msgId"),
                    text = payload.optString("text"),
                    rawProtoBase64 = payload.optNullableString("rawProtoBase64")
                )
                "MESSAGE_REVOKED" -> WaEvent.MessageRevoked(
                    chatJid = payload.optString("chatJid"),
                    msgId = payload.optString("msgId")
                )
                "REACTION" -> WaEvent.ReactionUpdate(
                    chatJid = payload.optString("chatJid"),
                    targetMsgId = payload.optString("targetMsgId"),
                    emoji = payload.optString("emoji"),
                    senderJid = payload.optString("sender")
                )
                "STATUS_UPDATE" -> WaEvent.StatusUpdate(
                    id = payload.optString("id"),
                    authorJid = payload.optString("authorJid"),
                    authorName = payload.optString("authorName"),
                    previewText = payload.optString("previewText"),
                    timestampMs = payload.optLong("ts").takeIf { it > 0L } ?: payload.optLong("timestampMs"),
                    isMine = payload.optBoolean("isMine"),
                    rawProtoBase64 = payload.optString("rawProtoBase64").takeIf { it.isNotBlank() },
                    mediaType = payload.optString("mediaType").takeIf { it.isNotBlank() },
                    mimeType = payload.optString("mimeType").takeIf { it.isNotBlank() }
                )
                "TYPING" -> WaEvent.TypingUpdate(
                    chatJid = payload.optString("chatJid"),
                    senderJid = payload.optString("sender"),
                    state = payload.optString("state")
                )
                "PRESENCE" -> WaEvent.PresenceUpdate(
                    chatJid = payload.optString("chatJid"),
                    available = payload.optBoolean("available", false),
                    lastSeenMs = if (payload.isNull("lastSeenMs")) null else payload.optLong("lastSeenMs").takeIf { it > 0L }
                )
                "ARCHIVE_UPDATE" -> WaEvent.ArchiveUpdate(
                    chatJid = payload.optString("chatJid"),
                    archived = payload.optBoolean("archived")
                )
                "MUTE_UPDATE" -> WaEvent.MuteUpdate(
                    chatJid = payload.optString("chatJid"),
                    muted = payload.optBoolean("muted")
                )
                "PIN_UPDATE" -> WaEvent.PinUpdate(
                    chatJid = payload.optString("chatJid"),
                    pinned = payload.optBoolean("pinned")
                )
                "CHAT_LOCK_UPDATE" -> WaEvent.ChatLockUpdate(
                    chatJid = payload.optString("chatJid"),
                    locked = payload.optBoolean("locked")
                )
                "STATUS_MUTE_UPDATE" -> WaEvent.StatusMuteUpdate(
                    chatJid = payload.optString("chatJid"),
                    muted = payload.optBoolean("muted")
                )
                "DELETE_CHAT_UPDATE" -> WaEvent.DeleteChatUpdate(
                    chatJid = payload.optString("chatJid")
                )
                "CLEAR_CHAT_UPDATE" -> WaEvent.ClearChatUpdate(
                    chatJid = payload.optString("chatJid")
                )
                "DELETE_MSG_FOR_ME_UPDATE" -> WaEvent.DeleteMessageForMeUpdate(
                    chatJid = payload.optString("chatJid"),
                    msgId = payload.optString("msgId")
                )
                "MARK_READ_UPDATE" -> WaEvent.MarkReadUpdate(
                    chatJid = payload.optString("chatJid"),
                    read = payload.optBoolean("read", true)
                )
                "STAR_UPDATE" -> WaEvent.StarUpdate(
                    chatJid = payload.optString("chatJid"),
                    msgId = payload.optString("msgId"),
                    starred = payload.optBoolean("starred", false)
                )
                "FAVORITES_UPDATE" -> {
                    val arr = payload.optJSONArray("jids")
                    val jids = buildSet {
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val v = arr.optString(i)
                                if (v.isNotBlank()) add(v)
                            }
                        }
                    }
                    WaEvent.FavoritesUpdate(jids = jids)
                }
                "DISABLE_LINK_PREVIEWS_UPDATE" -> WaEvent.DisableLinkPreviewsUpdate(
                    disabled = payload.optBoolean("disabled", false)
                )
                "CALL_OFFER" -> WaEvent.IncomingCall(
                    callId = payload.optString("callId"),
                    fromJid = payload.optString("from")
                )
                "RECEIPT" -> {
                    val arr = payload.optJSONArray("msgIds")
                    val ids = buildList {
                        if (arr != null) {
                            for (i in 0 until arr.length()) add(arr.optString(i))
                        }
                    }
                    WaEvent.ReceiptUpdate(
                        chatJid = payload.optString("chatJid"),
                        msgIds = ids,
                        receiptType = payload.optString("type")
                    )
                }
                else -> return
            }
            incomingQueue.trySend(event)
        }
    }
}
