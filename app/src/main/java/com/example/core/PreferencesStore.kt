package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PrivacyLastSeen
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.rockChatDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rock_chat_preferences"
)

data class LocalPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: String = "English",
    val notificationsEnabled: Boolean = true,
    val readReceiptsEnabled: Boolean = true,
    val privacyLastSeen: PrivacyLastSeen = PrivacyLastSeen.EVERYONE
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val READ_RECEIPTS = booleanPreferencesKey("read_receipts_enabled")
        val PRIVACY_LAST_SEEN = stringPreferencesKey("privacy_last_seen")
    }

    val preferencesFlow: Flow<LocalPreferences> = context.rockChatDataStore.data.map { prefs ->
        LocalPreferences(
            themeMode = ThemeMode.fromWire(prefs[Keys.THEME_MODE]),
            language = prefs[Keys.LANGUAGE] ?: "English",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            readReceiptsEnabled = prefs[Keys.READ_RECEIPTS] ?: true,
            privacyLastSeen = PrivacyLastSeen.fromWire(prefs[Keys.PRIVACY_LAST_SEEN])
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.rockChatDataStore.edit { it[Keys.THEME_MODE] = mode.wireValue }
    }

    suspend fun setLanguage(language: String) {
        context.rockChatDataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.rockChatDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setReadReceiptsEnabled(enabled: Boolean) {
        context.rockChatDataStore.edit { it[Keys.READ_RECEIPTS] = enabled }
    }

    suspend fun setPrivacyLastSeen(privacy: PrivacyLastSeen) {
        context.rockChatDataStore.edit { it[Keys.PRIVACY_LAST_SEEN] = privacy.wireValue }
    }

    suspend fun syncFromCloud(
        themeMode: ThemeMode,
        language: String,
        notificationsEnabled: Boolean,
        readReceiptsEnabled: Boolean,
        privacyLastSeen: PrivacyLastSeen
    ) {
        context.rockChatDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.wireValue
            prefs[Keys.LANGUAGE] = language
            prefs[Keys.NOTIFICATIONS] = notificationsEnabled
            prefs[Keys.READ_RECEIPTS] = readReceiptsEnabled
            prefs[Keys.PRIVACY_LAST_SEEN] = privacyLastSeen.wireValue
        }
    }
}
