package com.whatsfork.app.bridge

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val fromMe: Boolean
)

sealed interface WaEvent {
    data class Connected(val pushName: String) : WaEvent
    data class Reconnecting(val attempt: Int) : WaEvent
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
        val pushName: String
    ) : WaEvent

    data class UndecryptableMessage(
        val chatJid: String,
        val msgId: String,
        val timestampMs: Long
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

class WhatsmeowBridgeClient : WaBridge {
    private val _events = MutableSharedFlow<WaEvent>(extraBufferCapacity = 128)
    override val events: SharedFlow<WaEvent> = _events.asSharedFlow()

    private val _connectionState = MutableStateFlow(ConnectionState.STOPPED)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val bridgeClass: Class<*>? = runCatching {
        Class.forName("com.whatsfork.bridge.Bridge")
    }.getOrNull()

    override val aarAvailable: Boolean
        get() = bridgeClass != null

    override val aarProtocolVersion: String
        get() = if (aarAvailable) "whatsmeow-0.2026.11 (JNI)" else "whatsmeow-bridge.aar not bundled"

    override fun connect(dbPath: String) {
        val cls = bridgeClass
        if (cls == null) {
            _connectionState.value = ConnectionState.STOPPED
            _events.tryEmit(WaEvent.Stopped("whatsmeow-bridge.aar not bundled"))
            return
        }
        runCatching {
            val callbackInterface = Class.forName("com.whatsfork.bridge.EventCallback")
            val proxy = java.lang.reflect.Proxy.newProxyInstance(
                cls.classLoader,
                arrayOf(callbackInterface)
            ) { _, method, args ->
                if (method.name == "onEvent" && args?.isNotEmpty() == true) {
                    val bytes = args[0] as? ByteArray ?: return@newProxyInstance null
                    parseAndEmit(bytes.decodeToString())
                }
                null
            }
            val connectMethod = cls.getMethod("connect", String::class.java, callbackInterface)
            connectMethod.invoke(null, dbPath, proxy)
        }.onFailure { err ->
            val rootErr = (err as? java.lang.reflect.InvocationTargetException)?.targetException ?: err
            _connectionState.value = ConnectionState.STOPPED
            _events.tryEmit(WaEvent.Stopped(rootErr.message ?: "Bridge connect failed"))
        }
    }

    override fun disconnect() {
        bridgeClass?.let { cls ->
            runCatching { cls.getMethod("disconnect").invoke(null) }
        }
        _connectionState.value = ConnectionState.STOPPED
    }

    override fun sendCommand(type: String, params: Map<String, Any?>): Result<String> {
        val cls = bridgeClass
            ?: return Result.failure(IllegalStateException("whatsmeow-bridge.aar not bundled"))
        return runCatching {
            val json = JSONObject().apply {
                put("type", type)
                params.forEach { (k, v) -> if (v != null) put(k, v) }
            }.toString().encodeToByteArray()
            val method = cls.getMethod("sendCommand", ByteArray::class.java)
            val resultBytes = method.invoke(null, json) as? ByteArray ?: ByteArray(0)
            resultBytes.decodeToString()
        }.recoverCatching { err ->
            val rootErr = (err as? java.lang.reflect.InvocationTargetException)?.targetException ?: err
            throw rootErr
        }
    }

    private fun parseAndEmit(rawJson: String) {
        runCatching {
            val root = JSONObject(rawJson)
            val type = root.optString("type")
            val payload = root.optJSONObject("payload") ?: JSONObject()
            when (type) {
                "CONNECTED" -> {
                    _connectionState.value = ConnectionState.CONNECTED
                    _events.tryEmit(WaEvent.Connected(payload.optString("pushName")))
                }
                "RECONNECTING" -> {
                    _connectionState.value = ConnectionState.RECONNECTING
                    _events.tryEmit(WaEvent.Reconnecting(payload.optInt("attempt", 1)))
                }
                "STOPPED" -> {
                    _connectionState.value = ConnectionState.STOPPED
                    _events.tryEmit(WaEvent.Stopped(payload.optString("reason")))
                }
                "CLIENT_OUTDATED_405" -> {
                    _connectionState.value = ConnectionState.CLIENT_OUTDATED_405
                    _events.tryEmit(WaEvent.ClientOutdated405(payload.optString("message")))
                }
                "LOGGED_OUT_14D" -> {
                    _connectionState.value = ConnectionState.STOPPED
                    _events.tryEmit(WaEvent.LoggedOut14d(payload.optString("reason")))
                }
                "QR_CODE" -> _events.tryEmit(WaEvent.QrCode(payload.optString("code")))
                "PAIRING_CODE" -> _events.tryEmit(WaEvent.PairingCode(payload.optString("code")))
                "LINK_SUCCESS" -> _events.tryEmit(WaEvent.LinkSuccess)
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
                    _events.tryEmit(WaEvent.ContactsSync(list))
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
                                        fromMe = obj.optBoolean("fromMe")
                                    )
                                )
                            }
                        }
                    }
                    _events.tryEmit(
                        WaEvent.HistorySyncData(
                            chats = chatsList,
                            messages = msgsList,
                            done = payload.optBoolean("done", false)
                        )
                    )
                }
                "HISTORY_SYNC_CHUNK" -> _events.tryEmit(
                    WaEvent.HistorySyncChunk(
                        chats = payload.optInt("chats"),
                        totalChats = payload.optInt("total"),
                        messages = payload.optInt("messages"),
                        done = payload.optBoolean("done", false)
                    )
                )
                "UNDECRYPTABLE" -> _events.tryEmit(
                    WaEvent.UndecryptableMessage(
                        chatJid = payload.optString("chatJid"),
                        msgId = payload.optString("msgId"),
                        timestampMs = payload.optLong("ts")
                    )
                )
                "MESSAGE" -> _events.tryEmit(
                    WaEvent.IncomingMessage(
                        chatJid = payload.optString("chatJid"),
                        senderJid = payload.optString("sender"),
                        msgId = payload.optString("msgId"),
                        text = payload.optString("text"),
                        timestampMs = payload.optLong("ts"),
                        fromMe = payload.optBoolean("fromMe"),
                        pushName = payload.optString("pushName")
                    )
                )
                "RECEIPT" -> {
                    val arr = payload.optJSONArray("msgIds")
                    val ids = buildList {
                        if (arr != null) {
                            for (i in 0 until arr.length()) add(arr.optString(i))
                        }
                    }
                    _events.tryEmit(
                        WaEvent.ReceiptUpdate(
                            chatJid = payload.optString("chatJid"),
                            msgIds = ids,
                            receiptType = payload.optString("type")
                        )
                    )
                }
            }
        }
    }
}
