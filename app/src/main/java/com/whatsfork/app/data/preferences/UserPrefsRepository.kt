package com.whatsfork.app.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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

data class UserPreferences(
    val riskAcknowledged: Boolean = false,
    val isLinked: Boolean = false,
    val loggedOutBannerVisible: Boolean = false,
    val appLockEnabled: Boolean = false,
    val lockScreenContentMode: LockScreenContentMode = LockScreenContentMode.FULL,
    val themeMode: ThemeMode = ThemeMode.DYNAMIC,
    val reducedMotion: Boolean = false
)

class UserPrefsRepository(private val context: Context) {
    private object Keys {
        val RISK_ACKNOWLEDGED = booleanPreferencesKey("risk_acknowledged")
        val IS_LINKED = booleanPreferencesKey("is_linked")
        val LOGGED_OUT_BANNER = booleanPreferencesKey("logged_out_banner")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val LOCK_SCREEN_MODE = stringPreferencesKey("lock_screen_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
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
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false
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

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }
}
