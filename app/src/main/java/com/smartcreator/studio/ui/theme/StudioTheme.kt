package com.smartcreator.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkStudioColors = darkColorScheme(
    primary = Color(0xFF4F8EF7),
    background = Color(0xFF0A0C10),
    surface = Color(0xFF141821)
)

private val LightStudioColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    background = Color(0xFFF1F5F9),
    surface = Color.White
)

@Composable
fun StudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkStudioColors else LightStudioColors,
        content = content
    )
}
