package com.whatsfork.app.bridge

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import com.whatsfork.app.WhatsForkApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException

/**
 * Headless IPC bridge exposing WhatsFork's Room chat/message store, outgoing send queue,
 * and decrypted local media files strictly to LightOS (com.lightos.shell).
 */
class LightOsBridgeProvider : ContentProvider() {

    private val allowedCallers = setOf(
        "com.lightos.shell",
        "com.whatsfork.app",
        "com.whatsfork.app.debug"
    )

    override fun onCreate(): Boolean = true

    private fun enforceCaller() {
        val caller = callingPackage
        if (caller == null || caller !in allowedCallers) {
            throw SecurityException("Unauthorized caller: $caller")
        }
    }

    private fun appOrNull(): WhatsForkApplication? =
        context?.applicationContext as? WhatsForkApplication

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        enforceCaller()
        val app = appOrNull() ?: return Bundle().apply { putBoolean("ok", false) }

        return when (method) {
            "get_status" -> Bundle().apply {
                putBoolean("ok", true)
                putString("packageName", app.packageName)
                putString("state", app.bridge.connectionState.value.name)
            }

            "get_chats" -> {
                val limit = extras?.getInt("limit", 80)?.coerceIn(1, 200) ?: 80
                val chats = runBlocking(Dispatchers.IO) {
                    app.database.chatDao().getAllChatsOnce()
                        .filter { !it.isArchived && it.jid != "status@broadcast" && !it.jid.endsWith("@newsletter") }
                        .sortedWith(
                            compareByDescending<com.whatsfork.app.data.db.ChatEntity> { it.isPinned }
                                .thenByDescending { it.lastMessageTimestampMs }
                        )
                        .take(limit)
                }
                val arr = JSONArray()
                for (c in chats) {
                    arr.put(
                        JSONObject().apply {
                            put("jid", c.jid)
                            put("displayName", c.displayName)
                            put("phoneNumber", c.phoneNumber)
                            put("lastMessagePreview", c.lastMessagePreview)
                            put("lastMessageTimestampMs", c.lastMessageTimestampMs)
                            put("unreadCount", c.unreadCount)
                            put("isPinned", c.isPinned)
                            put("isMuted", c.isMuted)
                            put("isGroup", c.isGroup)
                        }
                    )
                }
                Bundle().apply {
                    putBoolean("ok", true)
                    putString("chats_json", arr.toString())
                }
            }

            "get_messages" -> {
                val chatJid = arg?.trim().orEmpty()
                if (chatJid.isEmpty()) return Bundle().apply { putBoolean("ok", false) }
                val limit = extras?.getInt("limit", 80)?.coerceIn(1, 200) ?: 80
                val markRead = extras?.getBoolean("mark_read", false) ?: false

                val messages = runBlocking(Dispatchers.IO) {
                    if (markRead) {
                        runCatching { app.syncRepository.markChatRead(chatJid) }
                    }
                    app.database.messageDao().getMessagesForChatOnce(chatJid)
                        .take(limit)
                        .reversed()
                }
                val arr = JSONArray()
                for (m in messages) {
                    val mediaFile = m.mediaPath?.let { File(it) }?.takeIf { it.exists() && it.isFile }
                    arr.put(
                        JSONObject().apply {
                            put("id", m.clientMsgId)
                            put("chatJid", m.chatJid)
                            put("senderName", m.senderName)
                            put("body", m.body)
                            put("timestampMs", m.timestampMs)
                            put("fromMe", m.fromMe)
                            put("outboxStatus", m.outboxStatus.name)
                            put("isDeleted", m.isDeleted)
                            put("isEdited", m.isEdited)
                            put("mediaType", m.mediaType ?: "")
                            put("mediaLabel", m.mediaLabel ?: "")
                            put("mimeType", m.mimeType ?: "")
                            put("fileName", m.fileName ?: "")
                            put("hasMedia", mediaFile != null)
                        }
                    )
                }
                Bundle().apply {
                    putBoolean("ok", true)
                    putString("messages_json", arr.toString())
                }
            }

            "send_message" -> {
                val chatJid = arg?.trim().orEmpty()
                val text = extras?.getString("text")?.trim().orEmpty()
                if (chatJid.isEmpty() || text.isEmpty()) {
                    return Bundle().apply { putBoolean("ok", false) }
                }
                val ok = runCatching {
                    runBlocking(Dispatchers.IO) {
                        app.syncRepository.enqueueOutgoingMessage(chatJid, text)
                    }
                    true
                }.getOrDefault(false)
                Bundle().apply { putBoolean("ok", ok) }
            }

            "mark_read" -> {
                val chatJid = arg?.trim().orEmpty()
                if (chatJid.isNotEmpty()) {
                    runCatching {
                        runBlocking(Dispatchers.IO) {
                            app.syncRepository.markChatRead(chatJid)
                        }
                    }
                }
                Bundle().apply { putBoolean("ok", true) }
            }

            else -> Bundle().apply { putBoolean("ok", false) }
        }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        enforceCaller()
        if (mode != "r") throw SecurityException("Read-only provider")
        val app = appOrNull() ?: throw FileNotFoundException("Application unavailable")
        val msgId = uri.lastPathSegment?.takeIf { it.isNotBlank() }
            ?: throw FileNotFoundException("Missing message ID")

        val msg = runBlocking(Dispatchers.IO) {
            app.database.messageDao().getByAnyId(msgId)
        } ?: throw FileNotFoundException("Message not found: $msgId")

        val path = msg.mediaPath?.takeIf { it.isNotBlank() }
            ?: throw FileNotFoundException("No media for message: $msgId")
        val file = File(path)
        if (!file.exists() || !file.isFile) {
            throw FileNotFoundException("Media file missing")
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
