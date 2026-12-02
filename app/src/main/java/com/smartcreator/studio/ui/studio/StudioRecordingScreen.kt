package com.smartcreator.studio.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartcreator.studio.branding.AspectRatioPreset
import com.smartcreator.studio.branding.StudioPreferences

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: StudioPreferences,
    onUpdatePreferences: ((StudioPreferences) -> StudioPreferences) -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Video & Studio Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Resolution & Aspect Ratio", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                AspectRatioPreset.HD_720P,
                                AspectRatioPreset.FHD_1080P,
                                AspectRatioPreset.REEL_VERTICAL_9_16
                            ).forEach { preset: AspectRatioPreset ->
                                FilterChip(
                                    selected = preferences.aspectPreset == preset,
                                    onClick = { onUpdatePreferences { p: StudioPreferences -> p.copy(aspectPreset = preset) } },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                AspectRatioPreset.YT_LANDSCAPE_16_9,
                                AspectRatioPreset.QHD_1440P,
                                AspectRatioPreset.SQUARE_1_1
                            ).forEach { preset: AspectRatioPreset ->
                                FilterChip(
                                    selected = preferences.aspectPreset == preset,
                                    onClick = { onUpdatePreferences { p: StudioPreferences -> p.copy(aspectPreset = preset) } },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Frame Rate & Bitrate", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 60).forEach { targetFps: Int ->
                                FilterChip(
                                    selected = preferences.fps == targetFps,
                                    onClick = { onUpdatePreferences { p: StudioPreferences -> p.copy(fps = targetFps) } },
                                    label = { Text("$targetFps FPS") }
                                )
                            }
                        }
                        Text("Bitrate: ${preferences.videoBitrateMbps} Mbps")
                        Slider(
                            value = preferences.videoBitrateMbps.toFloat(),
                            onValueChange = { v: Float ->
                                onUpdatePreferences { p: StudioPreferences -> p.copy(videoBitrateMbps = v.toInt().coerceIn(3, 24)) }
                            },
                            valueRange = 3f..24f
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Microphone Audio")
                            Switch(
                                checked = preferences.micEnabled,
                                onCheckedChange = { checked: Boolean ->
                                    onUpdatePreferences { p: StudioPreferences -> p.copy(micEnabled = checked) }
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Dark Theme")
                            Switch(
                                checked = preferences.darkTheme,
                                onCheckedChange = { checked: Boolean ->
                                    onUpdatePreferences { p: StudioPreferences -> p.copy(darkTheme = checked) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
