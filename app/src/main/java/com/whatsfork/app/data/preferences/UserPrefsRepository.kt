package com.whatsfork.app.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "whatsfork_prefs")

enum class ThemeMode {
    DYNAMIC,
    LIGHT,
    DARK
}

enum class LockScreenContentMode {
    FULL,
    SENDER_ONLY,
    HIDDEN
}

enum class ChatFontSize(val label: String, val scale: Float) {
    SMALL("Small", 0.90f),
    MEDIUM("Medium", 1.0f),
    LARGE("Large", 1.15f)
}

enum class ChatThemePreset(
    val id: String,
    val label: String,
    val outBubbleLight: Long,
    val outBubbleDark: Long,
    val accentHex: Long
) {
    DEFAULT("default", "Default", 0xFFD5E6C7, 0xFF384C30, 0xFF4F6346),
    FOREST("forest", "Forest", 0xFFC7E6D5, 0xFF234D3A, 0xFF2E6B4F),
    OCEAN("ocean", "Ocean", 0xFFCDE4FF, 0xFF1F4266, 0xFF2563A6),
    LAVENDER("lavender", "Lavender", 0xFFE6D9FF, 0xFF43326B, 0xFF6B4FA8),
    SUNSET("sunset", "Sunset", 0xFFFFDFC7, 0xFF633A22, 0xFFB05A2B),
    BERRY("berry", "Berry", 0xFFFFD6E5, 0xFF632842, 0xFFA63A6B);

    companion object {
        fun fromId(id: String?): ChatThemePreset = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

enum class DisappearingTimer(val id: String, val label: String) {
    OFF("off", "Off"),
    HOURS_24("24h", "24 hours"),
    DAYS_7("7d", "7 days"),
    DAYS_90("90d", "90 days");

    companion object {
        fun fromId(id: String?): DisappearingTimer = entries.firstOrNull { it.id == id } ?: OFF
    }
}

enum class MediaVisibilityOption(val id: String, val label: String) {
    DEFAULT("default", "Default (No)"),
    YES("yes", "Yes"),
    NO("no", "No");

    companion object {
        fun fromId(id: String?): MediaVisibilityOption = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

data class UserPreferences(
    val riskAcknowledged: Boolean = false,
    val isLinked: Boolean = false,
    val loggedOutBannerVisible: Boolean = false,
    val appLockEnabled: Boolean = false,
    val lockScreenContentMode: LockScreenContentMode = LockScreenContentMode.FULL,
    val themeMode: ThemeMode = ThemeMode.DYNAMIC,
    val dynamicColor: Boolean = true,
    val amoledBlack: Boolean = false,
    val expressiveGradients: Boolean = true,
    val useSystemFont: Boolean = true,
    val reducedMotion: Boolean = false,
    // Chats settings
    val enterIsSend: Boolean = false,
    val mediaVisibilityDefault: Boolean = false,
    val chatFontSize: ChatFontSize = ChatFontSize.MEDIUM,
    val keepChatsArchived: Boolean = true,
    // Notifications settings
    val conversationTones: Boolean = true,
    val highPriorityNotifications: Boolean = true,
    val reactionNotifications: Boolean = true,
    // Profile
    val profileName: String = "",
    val profileAbout: String = "Hey there! I am using WhatsFork.",
    // Themes & wallpapers
    val defaultChatThemeId: String = ChatThemePreset.DEFAULT.id,
    val defaultWallpaperUri: String? = null,
    val chatThemes: Map<String, String> = emptyMap(),
    val chatWallpapers: Map<String, String> = emptyMap(),
    // Per-chat settings
    val disappearingTimers: Map<String, String> = emptyMap(),
    val chatMediaVisibility: Map<String, String> = emptyMap(),
    val lockedChatJids: Set<String> = emptySet(),
    val mutedStatusJids: Set<String> = emptySet(),
    // Lists & favourites
    val favouriteChatJids: Set<String> = emptySet(),
    val customLists: Map<String, Set<String>> = emptyMap(),
    // Privacy & receipts
    val sendReadReceipts: Boolean = true,
    val sendTypingIndicator: Boolean = true,
    val showOnlinePresence: Boolean = true,
    val disableLinkPreviews: Boolean = false,
    val starredMessageIds: Set<String> = emptySet()
) {
    fun effectiveThemeForChat(jid: String): ChatThemePreset =
        ChatThemePreset.fromId(chatThemes[jid] ?: defaultChatThemeId)

    fun effectiveWallpaperForChat(jid: String): String? =
        chatWallpapers[jid] ?: defaultWallpaperUri

    fun effectiveDisappearingTimer(jid: String): DisappearingTimer =
        DisappearingTimer.fromId(disappearingTimers[jid])

    fun effectiveMediaVisibility(jid: String): MediaVisibilityOption =
        MediaVisibilityOption.fromId(chatMediaVisibility[jid])

    fun shouldExportToGallery(jid: String): Boolean = when (effectiveMediaVisibility(jid)) {
        MediaVisibilityOption.YES -> true
        MediaVisibilityOption.NO -> false
        MediaVisibilityOption.DEFAULT -> mediaVisibilityDefault
    }
}

class UserPrefsRepository(private val context: Context) {
    private object Keys {
        val RISK_ACKNOWLEDGED = booleanPreferencesKey("risk_acknowledged")
        val IS_LINKED = booleanPreferencesKey("is_linked")
        val LOGGED_OUT_BANNER = booleanPreferencesKey("logged_out_banner")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val LOCK_SCREEN_MODE = stringPreferencesKey("lock_screen_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        val EXPRESSIVE_GRADIENTS = booleanPreferencesKey("expressive_gradients")
        val USE_SYSTEM_FONT = booleanPreferencesKey("use_system_font")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val ENTER_IS_SEND = booleanPreferencesKey("enter_is_send")
        val MEDIA_VISIBILITY_DEFAULT = booleanPreferencesKey("media_visibility_default")
        val CHAT_FONT_SIZE = stringPreferencesKey("chat_font_size")
        val KEEP_CHATS_ARCHIVED = booleanPreferencesKey("keep_chats_archived")
        val CONVERSATION_TONES = booleanPreferencesKey("conversation_tones")
        val HIGH_PRIORITY_NOTIF = booleanPreferencesKey("high_priority_notif")
        val REACTION_NOTIF = booleanPreferencesKey("reaction_notif")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val PROFILE_ABOUT = stringPreferencesKey("profile_about")
        val DEFAULT_CHAT_THEME = stringPreferencesKey("default_chat_theme")
        val DEFAULT_WALLPAPER_URI = stringPreferencesKey("default_wallpaper_uri")
        val CHAT_THEMES_JSON = stringPreferencesKey("chat_themes_json")
        val CHAT_WALLPAPERS_JSON = stringPreferencesKey("chat_wallpapers_json")
        val DISAPPEARING_TIMERS_JSON = stringPreferencesKey("disappearing_timers_json")
        val CHAT_MEDIA_VIS_JSON = stringPreferencesKey("chat_media_vis_json")
        val LOCKED_CHATS_JSON = stringPreferencesKey("locked_chats_json")
        val MUTED_STATUS_JSON = stringPreferencesKey("muted_status_json")
        val FAVOURITE_CHATS_JSON = stringPreferencesKey("favourite_chats_json")
        val CUSTOM_LISTS_JSON = stringPreferencesKey("custom_lists_json")
        val SEND_READ_RECEIPTS = booleanPreferencesKey("send_read_receipts")
        val SEND_TYPING_INDICATOR = booleanPreferencesKey("send_typing_indicator")
        val SHOW_ONLINE_PRESENCE = booleanPreferencesKey("show_online_presence")
        val DISABLE_LINK_PREVIEWS = booleanPreferencesKey("disable_link_previews")
        val STARRED_MSGS_JSON = stringPreferencesKey("starred_msgs_json")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            riskAcknowledged = prefs[Keys.RISK_ACKNOWLEDGED] ?: false,
            isLinked = prefs[Keys.IS_LINKED] ?: false,
            loggedOutBannerVisible = prefs[Keys.LOGGED_OUT_BANNER] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
            lockScreenContentMode = runCatching {
                LockScreenContentMode.valueOf(prefs[Keys.LOCK_SCREEN_MODE] ?: "FULL")
            }.getOrDefault(LockScreenContentMode.FULL),
            themeMode = when (prefs[Keys.THEME_MODE]) {
                "LIGHT" -> ThemeMode.LIGHT
                "DARK", "AMOLED" -> ThemeMode.DARK
                else -> ThemeMode.DYNAMIC
            },
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            amoledBlack = prefs[Keys.AMOLED_BLACK] ?: false,
            expressiveGradients = prefs[Keys.EXPRESSIVE_GRADIENTS] ?: true,
            useSystemFont = prefs[Keys.USE_SYSTEM_FONT] ?: true,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            enterIsSend = prefs[Keys.ENTER_IS_SEND] ?: false,
            mediaVisibilityDefault = prefs[Keys.MEDIA_VISIBILITY_DEFAULT] ?: false,
            chatFontSize = runCatching {
                ChatFontSize.valueOf(prefs[Keys.CHAT_FONT_SIZE] ?: "MEDIUM")
            }.getOrDefault(ChatFontSize.MEDIUM),
            keepChatsArchived = prefs[Keys.KEEP_CHATS_ARCHIVED] ?: true,
            conversationTones = prefs[Keys.CONVERSATION_TONES] ?: true,
            highPriorityNotifications = prefs[Keys.HIGH_PRIORITY_NOTIF] ?: true,
            reactionNotifications = prefs[Keys.REACTION_NOTIF] ?: true,
            profileName = prefs[Keys.PROFILE_NAME].orEmpty(),
            profileAbout = prefs[Keys.PROFILE_ABOUT] ?: "Hey there! I am using WhatsFork.",
            defaultChatThemeId = prefs[Keys.DEFAULT_CHAT_THEME] ?: ChatThemePreset.DEFAULT.id,
            defaultWallpaperUri = prefs[Keys.DEFAULT_WALLPAPER_URI]?.takeIf { it.isNotBlank() },
            chatThemes = decodeStringMap(prefs[Keys.CHAT_THEMES_JSON]),
            chatWallpapers = decodeStringMap(prefs[Keys.CHAT_WALLPAPERS_JSON]),
            disappearingTimers = decodeStringMap(prefs[Keys.DISAPPEARING_TIMERS_JSON]),
            chatMediaVisibility = decodeStringMap(prefs[Keys.CHAT_MEDIA_VIS_JSON]),
            lockedChatJids = decodeStringSet(prefs[Keys.LOCKED_CHATS_JSON]),
            mutedStatusJids = decodeStringSet(prefs[Keys.MUTED_STATUS_JSON]),
            favouriteChatJids = decodeStringSet(prefs[Keys.FAVOURITE_CHATS_JSON]),
            customLists = decodeSetMap(prefs[Keys.CUSTOM_LISTS_JSON]),
            sendReadReceipts = prefs[Keys.SEND_READ_RECEIPTS] ?: true,
            sendTypingIndicator = prefs[Keys.SEND_TYPING_INDICATOR] ?: true,
            showOnlinePresence = prefs[Keys.SHOW_ONLINE_PRESENCE] ?: true,
            disableLinkPreviews = prefs[Keys.DISABLE_LINK_PREVIEWS] ?: false,
            starredMessageIds = decodeStringSet(prefs[Keys.STARRED_MSGS_JSON])
        )
    }

    suspend fun setRiskAcknowledged(value: Boolean) {
        context.dataStore.edit { it[Keys.RISK_ACKNOWLEDGED] = value }
    }

    suspend fun setLinked(linked: Boolean, showLoggedOutBanner: Boolean = false) {
        context.dataStore.edit {
            it[Keys.IS_LINKED] = linked
            it[Keys.LOGGED_OUT_BANNER] = showLoggedOutBanner
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.APP_LOCK] = enabled }
    }

    suspend fun setLockScreenContentMode(mode: LockScreenContentMode) {
        context.dataStore.edit { it[Keys.LOCK_SCREEN_MODE] = mode.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AMOLED_BLACK] = enabled }
    }

    suspend fun setExpressiveGradients(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EXPRESSIVE_GRADIENTS] = enabled }
    }

    suspend fun setUseSystemFont(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_SYSTEM_FONT] = enabled }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setEnterIsSend(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ENTER_IS_SEND] = enabled }
    }

    suspend fun setMediaVisibilityDefault(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MEDIA_VISIBILITY_DEFAULT] = enabled }
    }

    suspend fun setChatFontSize(size: ChatFontSize) {
        context.dataStore.edit { it[Keys.CHAT_FONT_SIZE] = size.name }
    }

    suspend fun setKeepChatsArchived(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_CHATS_ARCHIVED] = enabled }
    }

    suspend fun setConversationTones(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CONVERSATION_TONES] = enabled }
    }

    suspend fun setHighPriorityNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIGH_PRIORITY_NOTIF] = enabled }
    }

    suspend fun setReactionNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REACTION_NOTIF] = enabled }
    }

    suspend fun setProfile(name: String, about: String) {
        context.dataStore.edit {
            it[Keys.PROFILE_NAME] = name.trim()
            it[Keys.PROFILE_ABOUT] = about.trim()
        }
    }

    suspend fun setDefaultChatTheme(themeId: String, wallpaperUri: String?) {
        context.dataStore.edit {
            it[Keys.DEFAULT_CHAT_THEME] = themeId
            if (wallpaperUri.isNullOrBlank()) {
                it.remove(Keys.DEFAULT_WALLPAPER_URI)
            } else {
                it[Keys.DEFAULT_WALLPAPER_URI] = wallpaperUri
            }
        }
    }

    suspend fun setChatTheme(chatJid: String, themeId: String?, wallpaperUri: String?) {
        context.dataStore.edit { prefs ->
            val themes = decodeStringMap(prefs[Keys.CHAT_THEMES_JSON]).toMutableMap()
            if (themeId.isNullOrBlank()) themes.remove(chatJid) else themes[chatJid] = themeId
            prefs[Keys.CHAT_THEMES_JSON] = encodeStringMap(themes)

            val walls = decodeStringMap(prefs[Keys.CHAT_WALLPAPERS_JSON]).toMutableMap()
            if (wallpaperUri.isNullOrBlank()) walls.remove(chatJid) else walls[chatJid] = wallpaperUri
            prefs[Keys.CHAT_WALLPAPERS_JSON] = encodeStringMap(walls)
        }
    }

    suspend fun setDisappearingTimer(chatJid: String, timer: DisappearingTimer) {
        context.dataStore.edit { prefs ->
            val map = decodeStringMap(prefs[Keys.DISAPPEARING_TIMERS_JSON]).toMutableMap()
            if (timer == DisappearingTimer.OFF) map.remove(chatJid) else map[chatJid] = timer.id
            prefs[Keys.DISAPPEARING_TIMERS_JSON] = encodeStringMap(map)
        }
    }

    suspend fun setChatMediaVisibility(chatJid: String, option: MediaVisibilityOption) {
        context.dataStore.edit { prefs ->
            val map = decodeStringMap(prefs[Keys.CHAT_MEDIA_VIS_JSON]).toMutableMap()
            if (option == MediaVisibilityOption.DEFAULT) map.remove(chatJid) else map[chatJid] = option.id
            prefs[Keys.CHAT_MEDIA_VIS_JSON] = encodeStringMap(map)
        }
    }

    suspend fun setChatLocked(chatJid: String, locked: Boolean) {
        context.dataStore.edit { prefs ->
            val set = decodeStringSet(prefs[Keys.LOCKED_CHATS_JSON]).toMutableSet()
            if (locked) set.add(chatJid) else set.remove(chatJid)
            prefs[Keys.LOCKED_CHATS_JSON] = encodeStringSet(set)
        }
    }

    suspend fun setStatusMuted(chatJid: String, muted: Boolean) {
        context.dataStore.edit { prefs ->
            val set = decodeStringSet(prefs[Keys.MUTED_STATUS_JSON]).toMutableSet()
            if (muted) set.add(chatJid) else set.remove(chatJid)
            prefs[Keys.MUTED_STATUS_JSON] = encodeStringSet(set)
        }
    }

    suspend fun setChatFavourite(chatJid: String, favourite: Boolean) {
        context.dataStore.edit { prefs ->
            val set = decodeStringSet(prefs[Keys.FAVOURITE_CHATS_JSON]).toMutableSet()
            if (favourite) set.add(chatJid) else set.remove(chatJid)
            prefs[Keys.FAVOURITE_CHATS_JSON] = encodeStringSet(set)
        }
    }

    suspend fun upsertCustomList(name: String, chatJids: Set<String>) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val map = decodeSetMap(prefs[Keys.CUSTOM_LISTS_JSON]).toMutableMap()
            map[clean] = chatJids
            prefs[Keys.CUSTOM_LISTS_JSON] = encodeSetMap(map)
        }
    }

    suspend fun deleteCustomList(name: String) {
        context.dataStore.edit { prefs ->
            val map = decodeSetMap(prefs[Keys.CUSTOM_LISTS_JSON]).toMutableMap()
            map.remove(name)
            prefs[Keys.CUSTOM_LISTS_JSON] = encodeSetMap(map)
        }
    }

    suspend fun setSendReadReceipts(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SEND_READ_RECEIPTS] = enabled }
    }

    suspend fun setSendTypingIndicator(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SEND_TYPING_INDICATOR] = enabled }
    }

    suspend fun setShowOnlinePresence(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_ONLINE_PRESENCE] = enabled }
    }

    suspend fun setDisableLinkPreviews(disabled: Boolean) {
        context.dataStore.edit { it[Keys.DISABLE_LINK_PREVIEWS] = disabled }
    }

    suspend fun setMessageStarred(msgId: String, starred: Boolean) {
        if (msgId.isBlank()) return
        context.dataStore.edit { prefs ->
            val set = decodeStringSet(prefs[Keys.STARRED_MSGS_JSON]).toMutableSet()
            if (starred) set.add(msgId) else set.remove(msgId)
            prefs[Keys.STARRED_MSGS_JSON] = encodeStringSet(set)
        }
    }

    suspend fun replaceFavouriteChats(jids: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FAVOURITE_CHATS_JSON] = encodeStringSet(jids)
        }
    }

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, String>()
            obj.keys().forEach { k -> out[k] = obj.optString(k) }
            out
        }.getOrDefault(emptyMap())
    }

    private fun encodeStringMap(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun decodeStringSet(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i)
                    if (v.isNotBlank()) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }

    private fun encodeStringSet(set: Set<String>): String {
        val arr = JSONArray()
        set.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeSetMap(raw: String?): Map<String, Set<String>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, Set<String>>()
            obj.keys().forEach { k ->
                val arr = obj.optJSONArray(k) ?: JSONArray()
                val s = buildSet {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i)
                        if (v.isNotBlank()) add(v)
                    }
                }
                out[k] = s
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun encodeSetMap(map: Map<String, Set<String>>): String {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            val arr = JSONArray()
            v.forEach { arr.put(it) }
            obj.put(k, arr)
        }
        return obj.toString()
    }
}
