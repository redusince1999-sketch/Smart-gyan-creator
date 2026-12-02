package com.smartcreator.studio.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.smartcreator.studio.branding.AspectRatioPreset
import com.smartcreator.studio.branding.BrandingConfig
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

        val CHANNEL_NAME = stringPreferencesKey("branding_channel_name")
        val TAGLINE = stringPreferencesKey("branding_tagline")
        val HEADER_LOGO = stringPreferencesKey("branding_header_logo")
        val FOOTER_LOGO = stringPreferencesKey("branding_footer_logo")
        val HEADER_BG = longPreferencesKey("branding_header_bg")
        val HEADER_TEXT_COLOR = longPreferencesKey("branding_header_text_color")
        val HEADER_FONT_ID = stringPreferencesKey("branding_header_font_id")
        val FOOTER_TEXT = stringPreferencesKey("branding_footer_text")
        val FOOTER_BG = longPreferencesKey("branding_footer_bg")
        val FOOTER_TEXT_COLOR = longPreferencesKey("branding_footer_text_color")
        val FOOTER_FONT_ID = stringPreferencesKey("branding_footer_font_id")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioDataStore.data.map { prefs ->
        val presetName = prefs[Keys.ASPECT_PRESET] ?: AspectRatioPreset.REEL_VERTICAL_9_16.name
        val preset = runCatching { AspectRatioPreset.valueOf(presetName) }
            .getOrDefault(AspectRatioPreset.REEL_VERTICAL_9_16)

        StudioPreferences(
            aspectPreset = preset,
            fps = prefs[Keys.FPS] ?: 30,
            videoBitrateMbps = prefs[Keys.BITRATE_MBPS] ?: 8,
            useHevcIfAvailable = prefs[Keys.USE_HEVC] ?: false,
            micEnabled = prefs[Keys.MIC_ENABLED] ?: true,
            countdownSeconds = prefs[Keys.COUNTDOWN_SEC] ?: 2,
            darkTheme = prefs[Keys.DARK_THEME] ?: true
        )
    }

    val brandingFlow: Flow<BrandingConfig> = context.studioDataStore.data.map { prefs ->
        BrandingConfig(
            channelName = prefs[Keys.CHANNEL_NAME] ?: "Logo name",
            tagline = prefs[Keys.TAGLINE] ?: "Your custom branding",
            headerLogoPath = prefs[Keys.HEADER_LOGO],
            footerLogoPath = prefs[Keys.FOOTER_LOGO],
            headerBgColorHex = prefs[Keys.HEADER_BG] ?: 0xFF141821L,
            headerTextColorHex = prefs[Keys.HEADER_TEXT_COLOR] ?: 0xFFFFFFFFL,
            headerFontId = prefs[Keys.HEADER_FONT_ID] ?: "en_1",
            footerText = prefs[Keys.FOOTER_TEXT] ?: "Like = Subscribe",
            footerBgColorHex = prefs[Keys.FOOTER_BG] ?: 0xFF141821L,
            footerTextColorHex = prefs[Keys.FOOTER_TEXT_COLOR] ?: 0xFFFFFFFFL,
            footerFontId = prefs[Keys.FOOTER_FONT_ID] ?: "en_1"
        )
    }

    suspend fun updatePreferences(transform: (StudioPreferences) -> StudioPreferences) {
        context.studioDataStore.edit { prefs ->
            val currentPreset = runCatching {
                AspectRatioPreset.valueOf(prefs[Keys.ASPECT_PRESET] ?: AspectRatioPreset.REEL_VERTICAL_9_16.name)
            }.getOrDefault(AspectRatioPreset.REEL_VERTICAL_9_16)

            val current = StudioPreferences(
                aspectPreset = currentPreset,
                fps = prefs[Keys.FPS] ?: 30,
                videoBitrateMbps = prefs[Keys.BITRATE_MBPS] ?: 8,
                useHevcIfAvailable = prefs[Keys.USE_HEVC] ?: false,
                micEnabled = prefs[Keys.MIC_ENABLED] ?: true,
                countdownSeconds = prefs[Keys.COUNTDOWN_SEC] ?: 2,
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

    suspend fun saveBranding(branding: BrandingConfig) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.CHANNEL_NAME] = branding.channelName
            prefs[Keys.TAGLINE] = branding.tagline
            if (branding.headerLogoPath != null) {
                prefs[Keys.HEADER_LOGO] = branding.headerLogoPath
            } else {
                prefs.remove(Keys.HEADER_LOGO)
            }
            if (branding.footerLogoPath != null) {
                prefs[Keys.FOOTER_LOGO] = branding.footerLogoPath
            } else {
                prefs.remove(Keys.FOOTER_LOGO)
            }
            prefs[Keys.HEADER_BG] = branding.headerBgColorHex
            prefs[Keys.HEADER_TEXT_COLOR] = branding.headerTextColorHex
            prefs[Keys.HEADER_FONT_ID] = branding.headerFontId
            prefs[Keys.FOOTER_TEXT] = branding.footerText
            prefs[Keys.FOOTER_BG] = branding.footerBgColorHex
            prefs[Keys.FOOTER_TEXT_COLOR] = branding.footerTextColorHex
            prefs[Keys.FOOTER_FONT_ID] = branding.footerFontId
        }
    }
}
