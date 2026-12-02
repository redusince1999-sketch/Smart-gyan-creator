package com.smartcreator.studio.branding

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

enum class CameraShape(val label: String) {
    ROUNDED("Rounded"),
    CIRCLE("Circle"),
    RECTANGLE("Rectangle")
}

enum class AspectRatioPreset(val label: String, val width: Int, val height: Int, val isThinBar: Boolean = false) {
    SD_480P("480p", 480, 854, false),
    HD_720P("720p", 720, 1280, false),
    FHD_1080P("1080p", 1080, 1920, false),
    PORTRAIT_9_16("9:16 Portrait", 1080, 1920, false),
    REEL_VERTICAL_9_16("9:16 Reel", 1080, 1920, false),
    YT_LANDSCAPE_16_9("16:9 YouTube", 1920, 1080, true),
    QHD_1440P("1440p 9:16", 1440, 2560, false),
    LANDSCAPE_16_9("16:9 Landscape", 1920, 1080, true),
    SQUARE_1_1("1:1 Square", 1080, 1080, false)
}

enum class DrawingTool(val label: String) {
    PEN("Pen"),
    HIGHLIGHTER("Highlighter"),
    ERASER("Eraser"),
    ZOOM_PAN("Zoom")
}

data class FontStyleOption(
    val id: String,
    val title: String,
    val isHindi: Boolean,
    val fontFamily: FontFamily,
    val fontWeight: FontWeight = FontWeight.Bold,
    val fontStyle: FontStyle = FontStyle.Normal
)

val HindiFontStyles: List<FontStyleOption> = listOf(
    FontStyleOption("hi_1", "हिंदी 01 बोल्ड", true, FontFamily.SansSerif, FontWeight.ExtraBold),
    FontStyleOption("hi_2", "हिंदी 02 क्लासिक", true, FontFamily.Serif, FontWeight.Bold),
    FontStyleOption("hi_3", "हिंदी 03 इटैलिक", true, FontFamily.Serif, FontWeight.Bold, FontStyle.Italic),
    FontStyleOption("hi_4", "हिंदी 04 क्लीन", true, FontFamily.SansSerif, FontWeight.SemiBold),
    FontStyleOption("hi_5", "हिंदी 05 मोनो", true, FontFamily.Monospace, FontWeight.Bold),
    FontStyleOption("hi_6", "हिंदी 06 स्क्रिप्ट", true, FontFamily.Cursive, FontWeight.Bold),
    FontStyleOption("hi_7", "हिंदी 07 हेवी", true, FontFamily.SansSerif, FontWeight.Black),
    FontStyleOption("hi_8", "हिंदी 08 लाइट", true, FontFamily.SansSerif, FontWeight.Medium),
    FontStyleOption("hi_9", "हिंदी 09 संपादकीय", true, FontFamily.Serif, FontWeight.ExtraBold),
    FontStyleOption("hi_10", "हिंदी 10 टेक", true, FontFamily.Monospace, FontWeight.SemiBold),
    FontStyleOption("hi_11", "हिंदी 11 पोस्टर", true, FontFamily.SansSerif, FontWeight.Black, FontStyle.Italic),
    FontStyleOption("hi_12", "हिंदी 12 बैनर", true, FontFamily.Serif, FontWeight.Normal),
    FontStyleOption("hi_13", "हिंदी 13 मॉडर्न", true, FontFamily.SansSerif, FontWeight.Bold, FontStyle.Italic),
    FontStyleOption("hi_14", "हिंदी 14 रील्स", true, FontFamily.Cursive, FontWeight.SemiBold),
    FontStyleOption("hi_15", "हिंदी 15 प्रो", true, FontFamily.Monospace, FontWeight.ExtraBold)
)

val EnglishFontStyles: List<FontStyleOption> = listOf(
    FontStyleOption("en_1", "EN 01 Sans Bold", false, FontFamily.SansSerif, FontWeight.ExtraBold),
    FontStyleOption("en_2", "EN 02 Serif Classic", false, FontFamily.Serif, FontWeight.Bold),
    FontStyleOption("en_3", "EN 03 Serif Italic", false, FontFamily.Serif, FontWeight.Bold, FontStyle.Italic),
    FontStyleOption("en_4", "EN 04 Mono Code", false, FontFamily.Monospace, FontWeight.Bold),
    FontStyleOption("en_5", "EN 05 Cursive Flow", false, FontFamily.Cursive, FontWeight.Bold),
    FontStyleOption("en_6", "EN 06 Heavy Impact", false, FontFamily.SansSerif, FontWeight.Black),
    FontStyleOption("en_7", "EN 07 Crisp Medium", false, FontFamily.SansSerif, FontWeight.Medium),
    FontStyleOption("en_8", "EN 08 Editorial Serif", false, FontFamily.Serif, FontWeight.ExtraBold),
    FontStyleOption("en_9", "EN 09 Tech Mono", false, FontFamily.Monospace, FontWeight.Medium),
    FontStyleOption("en_10", "EN 10 Slant Sans", false, FontFamily.SansSerif, FontWeight.Bold, FontStyle.Italic),
    FontStyleOption("en_11", "EN 11 Slant Black", false, FontFamily.SansSerif, FontWeight.Black, FontStyle.Italic),
    FontStyleOption("en_12", "EN 12 Book Serif", false, FontFamily.Serif, FontWeight.Normal),
    FontStyleOption("en_13", "EN 13 Script Italic", false, FontFamily.Cursive, FontWeight.Bold, FontStyle.Italic),
    FontStyleOption("en_14", "EN 14 Studio Bold", false, FontFamily.SansSerif, FontWeight.SemiBold),
    FontStyleOption("en_15", "EN 15 Mono Italic", false, FontFamily.Monospace, FontWeight.Bold, FontStyle.Italic)
)

val AllFontStyles: List<FontStyleOption> = HindiFontStyles + EnglishFontStyles

fun findFontStyleOption(id: String?): FontStyleOption {
    return AllFontStyles.firstOrNull { it.id == id } ?: EnglishFontStyles.first()
}

data class BrandingConfig(
    val channelName: String = "Logo name",
    val tagline: String = "Your custom branding",
    val headerLogoPath: String? = null,
    val footerLogoPath: String? = null,
    val headerBgColorHex: Long = 0xFF141821L,
    val headerTextColorHex: Long = 0xFFFFFFFFL,
    val headerFontId: String = "en_1",
    val showHeader: Boolean = true,
    val footerText: String = "Like = Subscribe",
    val footerSubtext: String = "Custom footer branding",
    val footerBgColorHex: Long = 0xFF141821L,
    val footerTextColorHex: Long = 0xFFFFFFFFL,
    val footerFontId: String = "en_1",
    val footerFontSizeSp: Float = 15f,
    val showFooter: Boolean = true
) {
    fun footerColor(): Color = Color(footerTextColorHex)
    fun footerBgColor(): Color = Color(footerBgColorHex)
    fun headerColor(): Color = Color(headerTextColorHex)
    fun headerBgColor(): Color = Color(headerBgColorHex)
}

data class FaceCamConfig(
    val visible: Boolean = true,
    val useFrontCamera: Boolean = true,
    val shape: CameraShape = CameraShape.CIRCLE,
    val borderColorHex: Long = 0xFFFFFFFFL,
    val borderWidthDp: Float = 2f,
    val zoomRatio: Float = 1f,
    val alpha: Float = 0.5f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val locked: Boolean = false
)

data class StudioPreferences(
    val aspectPreset: AspectRatioPreset = AspectRatioPreset.REEL_VERTICAL_9_16,
    val fps: Int = 30,
    val videoBitrateMbps: Int = 8,
    val useHevcIfAvailable: Boolean = false,
    val micEnabled: Boolean = true,
    val countdownSeconds: Int = 2,
    val darkTheme: Boolean = true
) {
    fun resolveDimensions(): Pair<Int, Int> {
        return aspectPreset.width to aspectPreset.height
    }
}
