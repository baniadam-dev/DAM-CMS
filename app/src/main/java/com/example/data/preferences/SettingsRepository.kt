package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppThemeAccent
import com.example.data.model.GridLayoutMode
import com.example.data.model.RecordingQuality
import com.example.data.model.StreamQuality
import com.example.data.model.ThemeAppearanceMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sentracam_prefs")

data class CmsSettings(
    val defaultGridMode: GridLayoutMode = GridLayoutMode.QUAD,
    val autoReconnect: Boolean = true,
    val defaultRtspTcp: Boolean = true,
    val burnTimestampHud: Boolean = true,
    val recordingQuality: RecordingQuality = RecordingQuality.HD_720P,
    val defaultStreamQuality: StreamQuality = StreamQuality.HD,
    val muteInMultiView: Boolean = true,
    val appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.DARK,
    val themeAccent: AppThemeAccent = AppThemeAccent.CYAN,
    val useDynamicColor: Boolean = false
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_GRID_MODE = stringPreferencesKey("default_grid_mode")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val DEFAULT_RTSP_TCP = booleanPreferencesKey("default_rtsp_tcp")
        val BURN_TIMESTAMP_HUD = booleanPreferencesKey("burn_timestamp_hud")
        val RECORDING_QUALITY = stringPreferencesKey("recording_quality")
        val DEFAULT_STREAM_QUALITY = stringPreferencesKey("default_stream_quality")
        val MUTE_IN_MULTIVIEW = booleanPreferencesKey("mute_in_multiview")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
        val THEME_ACCENT = stringPreferencesKey("theme_accent")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
    }

    val settingsFlow: Flow<CmsSettings> = context.dataStore.data.map { prefs ->
        val legacyDark = prefs[Keys.DARK_THEME] ?: true
        val appearance = ThemeAppearanceMode.entries.firstOrNull {
            it.name == prefs[Keys.APPEARANCE_MODE]
        } ?: if (legacyDark) ThemeAppearanceMode.DARK else ThemeAppearanceMode.LIGHT

        val accent = AppThemeAccent.entries.firstOrNull {
            it.name == prefs[Keys.THEME_ACCENT]
        } ?: AppThemeAccent.CYAN

        CmsSettings(
            defaultGridMode = GridLayoutMode.entries.firstOrNull {
                it.name == prefs[Keys.DEFAULT_GRID_MODE]
            } ?: GridLayoutMode.QUAD,
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            defaultRtspTcp = prefs[Keys.DEFAULT_RTSP_TCP] ?: true,
            burnTimestampHud = prefs[Keys.BURN_TIMESTAMP_HUD] ?: true,
            recordingQuality = RecordingQuality.entries.firstOrNull {
                it.name == prefs[Keys.RECORDING_QUALITY]
            } ?: RecordingQuality.HD_720P,
            defaultStreamQuality = StreamQuality.entries.firstOrNull {
                it.name == prefs[Keys.DEFAULT_STREAM_QUALITY]
            } ?: StreamQuality.HD,
            muteInMultiView = prefs[Keys.MUTE_IN_MULTIVIEW] ?: true,
            appearanceMode = appearance,
            themeAccent = accent,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false
        )
    }

    suspend fun setDefaultGridMode(mode: GridLayoutMode) {
        context.dataStore.edit { it[Keys.DEFAULT_GRID_MODE] = mode.name }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setDefaultRtspTcp(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_RTSP_TCP] = enabled }
    }

    suspend fun setBurnTimestampHud(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BURN_TIMESTAMP_HUD] = enabled }
    }

    suspend fun setRecordingQuality(quality: RecordingQuality) {
        context.dataStore.edit { it[Keys.RECORDING_QUALITY] = quality.name }
    }

    suspend fun setDefaultStreamQuality(quality: StreamQuality) {
        context.dataStore.edit { it[Keys.DEFAULT_STREAM_QUALITY] = quality.name }
    }

    suspend fun setMuteInMultiView(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MUTE_IN_MULTIVIEW] = enabled }
    }

    suspend fun setAppearanceMode(mode: ThemeAppearanceMode) {
        context.dataStore.edit {
            it[Keys.APPEARANCE_MODE] = mode.name
            it[Keys.DARK_THEME] = mode != ThemeAppearanceMode.LIGHT
        }
    }

    suspend fun setThemeAccent(accent: AppThemeAccent) {
        context.dataStore.edit {
            it[Keys.THEME_ACCENT] = accent.name
            it[Keys.USE_DYNAMIC_COLOR] = false
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }
}
