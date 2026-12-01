package com.smartcreator.studio.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.smartcreator.studio.branding.AspectRatioPreset
import com.smartcreator.studio.branding.StudioPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "studio_settings")

class StudioSettingsStore(private val context: Context) {

    private object Keys {
        val ASPECT_PRESET = stringPreferencesKey("aspect_preset")
        val FPS = intPreferencesKey("fps")
        val BITRATE_MBPS = intPreferencesKey("bitrate_mbps")
        val USE_HEVC = booleanPreferencesKey("use_hevc")
        val MIC_ENABLED = booleanPreferencesKey("mic_enabled")
        val COUNTDOWN_SEC = intPreferencesKey("countdown_sec")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioDataStore.data.map { prefs ->
        val presetName = prefs[Keys.ASPECT_PRESET] ?: AspectRatioPreset.PORTRAIT_9_16.name
        val preset = runCatching { AspectRatioPreset.valueOf(presetName) }
            .getOrDefault(AspectRatioPreset.PORTRAIT_9_16)

        StudioPreferences(
            aspectPreset = preset,
            fps = prefs[Keys.FPS] ?: 30,
            videoBitrateMbps = prefs[Keys.BITRATE_MBPS] ?: 8,
            useHevcIfAvailable = prefs[Keys.USE_HEVC] ?: false,
            micEnabled = prefs[Keys.MIC_ENABLED] ?: true,
            countdownSeconds = prefs[Keys.COUNTDOWN_SEC] ?: 3,
            darkTheme = prefs[Keys.DARK_THEME] ?: true
        )
    }

    suspend fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        context.studioDataStore.edit { prefs ->
            val currentPreset = runCatching {
                AspectRatioPreset.valueOf(prefs[Keys.ASPECT_PRESET] ?: AspectRatioPreset.PORTRAIT_9_16.name)
            }.getOrDefault(AspectRatioPreset.PORTRAIT_9_16)

            val current = StudioPreferences(
                aspectPreset = currentPreset,
                fps = prefs[Keys.FPS] ?: 30,
                videoBitrateMbps = prefs[Keys.BITRATE_MBPS] ?: 8,
                useHevcIfAvailable = prefs[Keys.USE_HEVC] ?: false,
                micEnabled = prefs[Keys.MIC_ENABLED] ?: true,
                countdownSeconds = prefs[Keys.COUNTDOWN_SEC] ?: 3,
                darkTheme = prefs[Keys.DARK_THEME] ?: true
            )
            val updated = transform(current)
            prefs[Keys.ASPECT_PRESET] = updated.aspectPreset.name
            prefs[Keys.FPS] = updated.fps
            prefs[Keys.BITRATE_MBPS] = updated.videoBitrateMbps
            prefs[Keys.USE_HEVC] = updated.useHevcIfAvailable
            prefs[Keys.MIC_ENABLED] = updated.micEnabled
            prefs[Keys.COUNTDOWN_SEC] = updated.countdownSeconds
            prefs[Keys.DARK_THEME] = updated.darkTheme
        }
    }
}
