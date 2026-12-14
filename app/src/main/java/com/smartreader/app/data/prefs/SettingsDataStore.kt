package com.smartreader.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "smart_reader_settings")

/** Preferências globais do aplicativo (tema, leitura, voz, áudio, atualizações). */
class SettingsDataStore(private val context: Context) {

    data class Settings(
        // Tema
        val themeMode: String = "system",          // system | light | dark
        val readingTheme: String = "light",        // light | dark | sepia
        // Leitura
        val fontSizeSp: Int = 18,
        val lineSpacing: Float = 1.5f,
        val marginDp: Int = 20,
        val fontFamily: String = "serif",          // serif | sans | monospace
        val keepScreenOn: Boolean = false,
        val brightness: Float = -1f,               // -1 = seguir sistema
        // Narração (TTS)
        val ttsSpeed: Float = 1.0f,
        val ttsPitch: Float = 1.0f,
        val ttsVoice: String? = null,
        val ttsSkipPageNumbers: Boolean = true,
        // Música ambiente
        val musicVolume: Float = 0.5f,
        val musicEnabledByDefault: Boolean = false,
        // Biblioteca
        val libraryViewMode: String = "grid",      // grid | list
        val librarySort: String = "recent",        // recent | title | author | added
        // Atualizações / Drive
        val updateCheckEnabled: Boolean = true,
        val lastVersionNotified: String? = null,
        val driveConnected: Boolean = false,
        val driveSyncEnabled: Boolean = false,
    )

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            themeMode = p[KEY_THEME] ?: "system",
            readingTheme = p[KEY_READING_THEME] ?: "light",
            fontSizeSp = p[KEY_FONT_SIZE] ?: 18,
            lineSpacing = p[KEY_LINE_SPACING] ?: 1.5f,
            marginDp = p[KEY_MARGIN] ?: 20,
            fontFamily = p[KEY_FONT_FAMILY] ?: "serif",
            keepScreenOn = p[KEY_KEEP_SCREEN_ON] ?: false,
            brightness = p[KEY_BRIGHTNESS] ?: -1f,
            ttsSpeed = p[KEY_TTS_SPEED] ?: 1.0f,
            ttsPitch = p[KEY_TTS_PITCH] ?: 1.0f,
            ttsVoice = p[KEY_TTS_VOICE],
            ttsSkipPageNumbers = p[KEY_TTS_SKIP] ?: true,
            musicVolume = p[KEY_MUSIC_VOLUME] ?: 0.5f,
            musicEnabledByDefault = p[KEY_MUSIC_DEFAULT] ?: false,
            libraryViewMode = p[KEY_VIEW_MODE] ?: "grid",
            librarySort = p[KEY_SORT] ?: "recent",
            updateCheckEnabled = p[KEY_UPDATE_CHECK] ?: true,
            lastVersionNotified = p[KEY_LAST_VERSION],
            driveConnected = p[KEY_DRIVE_CONNECTED] ?: false,
            driveSyncEnabled = p[KEY_DRIVE_SYNC] ?: false,
        )
    }

    suspend fun set(key: String, value: Any?) {
        context.dataStore.edit { p ->
            when (value) {
                is Boolean -> p[booleanPreferencesKey(key)] = value
                is Int -> p[intPreferencesKey(key)] = value
                is Float -> p[floatPreferencesKey(key)] = value
                is String -> p[stringPreferencesKey(key)] = value
                null -> p.remove(stringPreferencesKey(key))
            }
        }
    }

    suspend fun setThemeMode(v: String) = set(KEY_THEME.name, v)
    suspend fun setReadingTheme(v: String) = set(KEY_READING_THEME.name, v)
    suspend fun setFontSize(v: Int) = set(KEY_FONT_SIZE.name, v)
    suspend fun setLineSpacing(v: Float) = set(KEY_LINE_SPACING.name, v)
    suspend fun setMargin(v: Int) = set(KEY_MARGIN.name, v)
    suspend fun setFontFamily(v: String) = set(KEY_FONT_FAMILY.name, v)
    suspend fun setKeepScreenOn(v: Boolean) = set(KEY_KEEP_SCREEN_ON.name, v)
    suspend fun setBrightness(v: Float) = set(KEY_BRIGHTNESS.name, v)
    suspend fun setTtsSpeed(v: Float) = set(KEY_TTS_SPEED.name, v)
    suspend fun setTtsPitch(v: Float) = set(KEY_TTS_PITCH.name, v)
    suspend fun setTtsVoice(v: String?) = set(KEY_TTS_VOICE.name, v)
    suspend fun setMusicVolume(v: Float) = set(KEY_MUSIC_VOLUME.name, v)
    suspend fun setLibraryViewMode(v: String) = set(KEY_VIEW_MODE.name, v)
    suspend fun setLibrarySort(v: String) = set(KEY_SORT.name, v)
    suspend fun setUpdateCheckEnabled(v: Boolean) = set(KEY_UPDATE_CHECK.name, v)
    suspend fun setLastVersionNotified(v: String) = set(KEY_LAST_VERSION.name, v)
    suspend fun setDriveConnected(v: Boolean) = set(KEY_DRIVE_CONNECTED.name, v)
    suspend fun setDriveSyncEnabled(v: Boolean) = set(KEY_DRIVE_SYNC.name, v)

    companion object {
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_READING_THEME = stringPreferencesKey("reading_theme")
        val KEY_FONT_SIZE = intPreferencesKey("font_size_sp")
        val KEY_LINE_SPACING = floatPreferencesKey("line_spacing")
        val KEY_MARGIN = intPreferencesKey("margin_dp")
        val KEY_FONT_FAMILY = stringPreferencesKey("font_family")
        val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val KEY_BRIGHTNESS = floatPreferencesKey("brightness")
        val KEY_TTS_SPEED = floatPreferencesKey("tts_speed")
        val KEY_TTS_PITCH = floatPreferencesKey("tts_pitch")
        val KEY_TTS_VOICE = stringPreferencesKey("tts_voice")
        val KEY_TTS_SKIP = booleanPreferencesKey("tts_skip_noise")
        val KEY_MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val KEY_MUSIC_DEFAULT = booleanPreferencesKey("music_enabled_default")
        val KEY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val KEY_SORT = stringPreferencesKey("library_sort")
        val KEY_UPDATE_CHECK = booleanPreferencesKey("update_check")
        val KEY_LAST_VERSION = stringPreferencesKey("last_version_notified")
        val KEY_DRIVE_CONNECTED = booleanPreferencesKey("drive_connected")
        val KEY_DRIVE_SYNC = booleanPreferencesKey("drive_sync")
    }
}
