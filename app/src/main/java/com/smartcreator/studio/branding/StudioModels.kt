package com.smartcreator.studio.branding

import androidx.compose.ui.graphics.Color

enum class CameraShape(val label: String) {
    ROUNDED("Rounded"),
    CIRCLE("Circle"),
    RECTANGLE("Rectangle")
}

enum class AspectRatioPreset(val label: String, val width: Int, val height: Int) {
    HD_720P("720p", 720, 1280),
    FHD_1080P("1080p", 1080, 1920),
    PORTRAIT_9_16("9:16 Portrait", 1080, 1920),
    QHD_1440P("1440p 9:16", 1440, 2560),
    LANDSCAPE_16_9("16:9 Landscape", 1920, 1080),
    SQUARE_1_1("1:1 Square", 1080, 1080)
}

enum class DrawingTool(val label: String) {
    PEN("Pen"),
    HIGHLIGHTER("Highlighter"),
    ERASER("Eraser"),
    ZOOM_PAN("Zoom")
}

data class BrandingConfig(
    val channelName: String = "YOUR CHANNEL NAME",
    val tagline: String = "Your custom branding",
    val showHeader: Boolean = true,
    val footerText: String = "LIKE · SUBSCRIBE · SHARE",
    val footerSubtext: String = "Custom footer text and branding",
    val footerBgColorHex: Long = 0xFF141821,
    val footerTextColorHex: Long = 0xFFFFFFFF,
    val footerFontSizeSp: Float = 15f,
    val showFooter: Boolean = true
) {
    fun footerColor(): Color = Color(footerTextColorHex)
    fun footerBgColor(): Color = Color(footerBgColorHex)
    fun headerBgColor(): Color = Color(0xFF141821).copy(alpha = 0.95f)
}

data class FaceCamConfig(
    val visible: Boolean = true,
    val useFrontCamera: Boolean = true,
    val shape: CameraShape = CameraShape.ROUNDED,
    val borderColorHex: Long = 0xFF2D3548,
    val borderWidthDp: Float = 2f,
    val zoomRatio: Float = 1f,
    val offsetRatioX: Float = 0f,
    val offsetRatioY: Float = 0f,
    val locked: Boolean = false
)

data class StudioPreferences(
    val aspectPreset: AspectRatioPreset = AspectRatioPreset.HD_720P,
    val fps: Int = 30,
    val videoBitrateMbps: Int = 6,
    val useHevcIfAvailable: Boolean = false,
    val micEnabled: Boolean = false,
    val countdownSeconds: Int = 2,
    val darkTheme: Boolean = true
) {
    fun resolveDimensions(): Pair<Int, Int> {
        return when (aspectPreset) {
            AspectRatioPreset.HD_720P -> 720 to 1280
            AspectRatioPreset.FHD_1080P -> 1080 to 1920
            AspectRatioPreset.PORTRAIT_9_16 -> 1080 to 1920
            AspectRatioPreset.QHD_1440P -> 1440 to 2560
            AspectRatioPreset.LANDSCAPE_16_9 -> 1920 to 1080
            AspectRatioPreset.SQUARE_1_1 -> 1080 to 1080
        }
    }
}
