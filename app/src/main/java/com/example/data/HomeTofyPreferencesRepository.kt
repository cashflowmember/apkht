package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BookmarkItem
import com.example.model.HomeTofySection
import com.example.model.ThemeMode
import com.example.model.WebThemePalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.homeTofyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hometofy_preferences",
)

data class HomeTofyPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val startSection: HomeTofySection = HomeTofySection.HOME,
    val keepScreenAwake: Boolean = true,
    val desktopMode: Boolean = false,
    val compactHeader: Boolean = false,
    val syncWebColors: Boolean = true,
    val autoHideHeader: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val notificationSoundEnabled: Boolean = true,
    val notificationVibrationEnabled: Boolean = true,
    val inviteUsername: String = "",
    val inviteUsernamePromptDismissed: Boolean = false,
    val cachedWebPalette: WebThemePalette? = null,
    val bookmarks: List<BookmarkItem> = emptyList(),
)

class HomeTofyPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val START_SECTION = stringPreferencesKey("start_section")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        val COMPACT_HEADER = booleanPreferencesKey("compact_header")
        val SYNC_WEB_COLORS = booleanPreferencesKey("sync_web_colors")
        val AUTO_HIDE_HEADER = booleanPreferencesKey("auto_hide_header")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFICATION_SOUND = booleanPreferencesKey("notification_sound")
        val NOTIFICATION_VIBRATION = booleanPreferencesKey("notification_vibration")
        val INVITE_USERNAME = stringPreferencesKey("invite_username")
        val INVITE_PROMPT_DISMISSED = booleanPreferencesKey("invite_prompt_dismissed")
        val CACHED_PALETTE_JSON = stringPreferencesKey("cached_palette_json")
        val BOOKMARKS_JSON = stringPreferencesKey("bookmarks_json")
    }

    val preferencesFlow: Flow<HomeTofyPreferences> = context.homeTofyDataStore.data.map { prefs ->
        HomeTofyPreferences(
            themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
            startSection = HomeTofySection.fromId(prefs[Keys.START_SECTION]),
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
            desktopMode = prefs[Keys.DESKTOP_MODE] ?: false,
            compactHeader = prefs[Keys.COMPACT_HEADER] ?: false,
            syncWebColors = prefs[Keys.SYNC_WEB_COLORS] ?: true,
            autoHideHeader = prefs[Keys.AUTO_HIDE_HEADER] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            notificationSoundEnabled = prefs[Keys.NOTIFICATION_SOUND] ?: true,
            notificationVibrationEnabled = prefs[Keys.NOTIFICATION_VIBRATION] ?: true,
            inviteUsername = prefs[Keys.INVITE_USERNAME].orEmpty(),
            inviteUsernamePromptDismissed = prefs[Keys.INVITE_PROMPT_DISMISSED] ?: false,
            cachedWebPalette = decodePalette(prefs[Keys.CACHED_PALETTE_JSON]),
            bookmarks = decodeBookmarks(prefs[Keys.BOOKMARKS_JSON]),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.homeTofyDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setStartSection(section: HomeTofySection) {
        context.homeTofyDataStore.edit { it[Keys.START_SECTION] = section.id }
    }

    suspend fun setKeepScreenAwake(enabled: Boolean) {
        context.homeTofyDataStore.edit { it[Keys.KEEP_SCREEN_AWAKE] = enabled }
    }

    suspend fun setDesktopMode(enabled: Boolean) {
        context.homeTofyDataStore.edit { it[Keys.DESKTOP_MODE] = enabled }
    }

    suspend fun setCompactHeader(enabled: Boolean) {
        context.homeTofyDataStore.edit { it[Keys.COMPACT_HEADER] = enabled }
    }

    suspend fun setSyncWebColors(enabled: Boolean) {
        context.homeTofyDataStore.edit { it[Keys.SYNC_WEB_COLORS] = enabled }
    }

    suspend fun setAutoHideHeader(enabled: Boolean) {
        context.homeTofyDataStore.edit { it[Keys.AUTO_HIDE_HEADER] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.homeTofyDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setNotificationSoundEnabled(enabled: Boolean) {
        context.homeTofyDataStore.edit { it[Keys.NOTIFICATION_SOUND] = enabled }
    }

    suspend fun setNotificationVibrationEnabled(enabled: Boolean) {
        context.homeTofyDataStore.edit { it[Keys.NOTIFICATION_VIBRATION] = enabled }
    }

    suspend fun setInviteUsername(username: String) {
        val sanitized = HomeTofySection.sanitizeInviteUsername(username)
        context.homeTofyDataStore.edit {
            it[Keys.INVITE_USERNAME] = sanitized
            if (sanitized.isNotEmpty()) {
                it[Keys.INVITE_PROMPT_DISMISSED] = true
            }
        }
    }

    suspend fun setInviteUsernamePromptDismissed(dismissed: Boolean) {
        context.homeTofyDataStore.edit { it[Keys.INVITE_PROMPT_DISMISSED] = dismissed }
    }

    suspend fun saveCachedWebPalette(palette: WebThemePalette) {
        context.homeTofyDataStore.edit {
            it[Keys.CACHED_PALETTE_JSON] = encodePalette(palette)
        }
    }

    suspend fun toggleBookmark(item: BookmarkItem): Boolean {
        var added = false
        context.homeTofyDataStore.edit { prefs ->
            val current = decodeBookmarks(prefs[Keys.BOOKMARKS_JSON]).toMutableList()
            val normalizedTarget = item.url.trimEnd('/')
            val existingIndex = current.indexOfFirst { it.url.trimEnd('/') == normalizedTarget }
            if (existingIndex >= 0) {
                current.removeAt(existingIndex)
                added = false
            } else {
                current.add(0, item)
                added = true
            }
            prefs[Keys.BOOKMARKS_JSON] = encodeBookmarks(current)
        }
        return added
    }

    suspend fun removeBookmark(url: String) {
        val normalized = url.trimEnd('/')
        context.homeTofyDataStore.edit { prefs ->
            val updated = decodeBookmarks(prefs[Keys.BOOKMARKS_JSON])
                .filterNot { it.url.trimEnd('/') == normalized }
            prefs[Keys.BOOKMARKS_JSON] = encodeBookmarks(updated)
        }
    }

    private fun decodePalette(raw: String?): WebThemePalette? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            WebThemePalette(
                backgroundArgb = obj.getInt("bg"),
                surfaceArgb = obj.getInt("surface"),
                accentArgb = obj.getInt("accent"),
                textArgb = obj.getInt("text"),
                isDark = obj.optBoolean("isDark", true),
            )
        }.getOrNull()
    }

    private fun encodePalette(palette: WebThemePalette): String =
        JSONObject().apply {
            put("bg", palette.backgroundArgb)
            put("surface", palette.surfaceArgb)
            put("accent", palette.accentArgb)
            put("text", palette.textArgb)
            put("isDark", palette.isDark)
        }.toString()

    private fun decodeBookmarks(raw: String?): List<BookmarkItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val url = obj.optString("url")
                    if (url.isBlank()) continue
                    add(
                        BookmarkItem(
                            url = url,
                            title = obj.optString("title").ifBlank { HomeTofySection.formatDisplayPath(url) },
                            sectionId = obj.optString("sectionId").ifBlank { HomeTofySection.HOME.id },
                            savedAtMillis = obj.optLong("savedAtMillis", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeBookmarks(items: List<BookmarkItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("url", item.url)
                    put("title", item.title)
                    put("sectionId", item.sectionId)
                    put("savedAtMillis", item.savedAtMillis)
                },
            )
        }
        return array.toString()
    }
}
