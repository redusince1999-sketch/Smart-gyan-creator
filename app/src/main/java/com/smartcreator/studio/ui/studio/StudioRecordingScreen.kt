package com.smartcreator.studio.ui.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.smartcreator.studio.branding.AspectRatioPreset
import com.smartcreator.studio.branding.BrandingConfig
import com.smartcreator.studio.branding.DrawingTool
import com.smartcreator.studio.branding.FaceCamConfig
import com.smartcreator.studio.branding.StudioPreferences
import com.smartcreator.studio.drawing.DrawingCanvasEngine
import com.smartcreator.studio.drawing.DrawingStroke
import com.smartcreator.studio.drawing.StrokePoint
import com.smartcreator.studio.presentation.SlideItem
import com.smartcreator.studio.recording.CameraPreviewManager
import com.smartcreator.studio.recording.RecordingPhase
import com.smartcreator.studio.recording.RecordingSessionState
import java.io.File
import kotlin.math.roundToInt

private val HeaderFooterColorPresets = listOf(
    0xFF141821L to "Slate",
    0xFF1E3A8AL to "Navy",
    0xFF7F1D1DL to "Crimson",
    0xFF14532DL to "Forest",
    0xFF4C1D95L to "Violet",
    0xFF0F766EL to "Teal",
    0xFF9A3412L to "Rust",
    0xFF0F172AL to "Dark"
)

@Composable
fun StudioRecordingScreen(
    projectTitle: String,
    branding: BrandingConfig,
    onUpdateBranding: (BrandingConfig) -> Unit,
    onPickHeaderLogo: () -> Unit,
    onPickFooterLogo: () -> Unit,
    faceCam: FaceCamConfig,
    onUpdateFaceCam: (FaceCamConfig) -> Unit,
    preferences: StudioPreferences,
    onUpdatePreferences: ((StudioPreferences) -> StudioPreferences) -> Unit,
    micMuted: Boolean,
    onToggleMicMute: () -> Unit,
    slides: List<SlideItem>,
    currentSlideIndex: Int,
    currentSlideBitmap: Bitmap?,
    onRotateSlide: () -> Unit,
    onCropSlide: () -> Unit,
    drawingEngine: DrawingCanvasEngine,
    recordingState: RecordingSessionState,
    lastExportedPath: String?,
    onShareLastRecording: () -> Unit,
    onPickSlides: () -> Unit,
    onPrevSlide: () -> Unit,
    onNextSlide: () -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onConfirmStop: () -> Unit,
    onSaveProject: () -> Unit,
    onBackToDashboard: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraManager = remember { CameraPreviewManager(context) }

    var activeTool by remember { mutableStateOf(DrawingTool.PEN) }
    var strokeTick by remember { mutableStateOf(0) }
    var slideZoom by remember { mutableFloatStateOf(1f) }
    var slidePan by remember { mutableStateOf(Offset.Zero) }
    var showBrandingDialog by remember { mutableStateOf(false) }
    var showStopConfirmDialog by remember { mutableStateOf(false) }
    var cameraPreviewError by remember { mutableStateOf(false) }

    val livePoints = remember { mutableStateListOf<StrokePoint>() }

    val headerLogoBitmap = remember(branding.headerLogoPath) {
        val path = branding.headerLogoPath
        if (!path.isNullOrBlank() && File(path).exists()) {
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
        } else {
            null
        }
    }

    val footerLogoBitmap = remember(branding.footerLogoPath) {
        val path = branding.footerLogoPath
        if (!path.isNullOrBlank() && File(path).exists()) {
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
        } else {
            null
        }
    }

    DisposableEffect(faceCam.useFrontCamera, faceCam.zoomRatio, faceCam.visible) {
        if (!faceCam.visible) {
            cameraManager.unbind()
            cameraPreviewError = false
        }
        onDispose {
            if (!faceCam.visible) cameraManager.unbind()
        }
    }

    val (outW, outH) = preferences.resolveDimensions()
    val isLandscapeYt = preferences.aspectPreset == AspectRatioPreset.YT_LANDSCAPE_16_9
    val aspectRatioFloat = if (isLandscapeYt) (16f / 9f) else (9f / 16f)
    val isZoomMode = activeTool == DrawingTool.ZOOM_PAN
    val currentSlide = slides.getOrNull(currentSlideIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackToDashboard) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Text(
                    text = projectTitle,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(120.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = { showBrandingDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "Header Footer Colors & Logos",
                        tint = Color(0xFF60A5FA)
                    )
                }
                if (!lastExportedPath.isNullOrBlank()) {
                    IconButton(onClick = onShareLastRecording) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Recording",
                            tint = Color(0xFF60A5FA)
                        )
                    }
                }
                IconButton(onClick = onSaveProject) {
                    Icon(Icons.Default.Save, contentDescription = "Save Project", tint = Color(0xFF94A3B8))
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = if (isLandscapeYt) {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatioFloat)
                } else {
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(aspectRatioFloat)
                }
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0E121A))
                    .border(1.5.dp, Color(0xFF2A3242), RoundedCornerShape(16.dp))
                    .padding(if (isLandscapeYt) 4.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (isLandscapeYt) 4.dp else 8.dp)
            ) {
                if (branding.showHeader) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(branding.headerBgColor())
                            .border(1.dp, Color(0xFF2B3446), RoundedCornerShape(10.dp))
                            .clickable { showBrandingDialog = true }
                            .padding(
                                horizontal = if (isLandscapeYt) 8.dp else 10.dp,
                                vertical = if (isLandscapeYt) 3.dp else 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isLandscapeYt) 22.dp else 34.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color(0xFF1E2638))
                                    .clickable { onPickHeaderLogo() },
                                contentAlignment = Alignment.Center
                            ) {
                                if (headerLogoBitmap != null) {
                                    Image(
                                        bitmap = headerLogoBitmap.asImageBitmap(),
                                        contentDescription = "Header Logo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Image,
                                        contentDescription = "Add Header Logo",
                                        tint = Color.White,
                                        modifier = Modifier.size(if (isLandscapeYt) 13.dp else 18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = branding.channelName,
                                color = branding.headerColor(),
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isLandscapeYt) 11.sp else 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { showBrandingDialog = true },
                            modifier = Modifier.size(if (isLandscapeYt) 20.dp else 28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Branding",
                                tint = branding.headerColor(),
                                modifier = Modifier.size(if (isLandscapeYt) 12.dp else 16.dp)
                            )
                        }
                    }
                }

                // Main image / PDF showing section
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF121722))
                        .border(1.dp, Color(0xFF283042), RoundedCornerShape(12.dp))
                        .then(
                            if (isZoomMode) {
                                Modifier.pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextZoom = (slideZoom * zoom).coerceIn(1f, 4f)
                                        slideZoom = nextZoom
                                        slidePan = if (nextZoom > 1f) {
                                            val maxPanX = size.width * (nextZoom - 1f) * 0.7f
                                            val maxPanY = size.height * (nextZoom - 1f) * 0.7f
                                            Offset(
                                                x = (slidePan.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                                y = (slidePan.y + pan.y).coerceIn(-maxPanY, maxPanY)
                                            )
                                        } else {
                                            Offset.Zero
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = slideZoom
                                scaleY = slideZoom
                                translationX = slidePan.x
                                translationY = slidePan.y
                            }
                    ) {
                        if (currentSlideBitmap != null) {
                            Image(
                                bitmap = currentSlideBitmap.asImageBitmap(),
                                contentDescription = "Main Slide or PDF Page",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = if (isLandscapeYt) "16:9 YouTube" else "9:16 Reel",
                                    color = Color(0xFF60A5FA),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${outW}x${outH}",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (!isZoomMode) {
                                        Modifier.pointerInput(activeTool) {
                                            detectDragGestures(
                                                onDragStart = { offset ->
                                                    if (activeTool == DrawingTool.ERASER) {
                                                        drawingEngine.eraseNear(offset)
                                                        strokeTick++
                                                    } else {
                                                        livePoints.clear()
                                                        livePoints.add(StrokePoint(offset.x, offset.y))
                                                        strokeTick++
                                                    }
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val pos = change.position
                                                    if (activeTool == DrawingTool.ERASER) {
                                                        drawingEngine.eraseNear(pos)
                                                        strokeTick++
                                                    } else {
                                                        livePoints.add(StrokePoint(pos.x, pos.y))
                                                        strokeTick++
                                                    }
                                                },
                                                onDragEnd = {
                                                    if (activeTool != DrawingTool.ERASER && livePoints.isNotEmpty()) {
                                                        drawingEngine.addStroke(
                                                            DrawingStroke(
                                                                id = "st_${System.nanoTime()}",
                                                                tool = activeTool,
                                                                colorHex = if (activeTool == DrawingTool.HIGHLIGHTER) 0xFFFACC15 else 0xFFEF4444,
                                                                strokeWidth = if (activeTool == DrawingTool.HIGHLIGHTER) 16f else 6f,
                                                                alpha = if (activeTool == DrawingTool.HIGHLIGHTER) 0.35f else 1f,
                                                                points = livePoints.toList()
                                                            )
                                                        )
                                                        livePoints.clear()
                                                        strokeTick++
                                                    }
                                                }
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            @Suppress("UNUSED_EXPRESSION")
                            strokeTick
                            drawingEngine.strokes.forEach { st ->
                                if (st.points.size >= 2) {
                                    val p = Path().apply {
                                        moveTo(st.points.first().x, st.points.first().y)
                                        for (i in 1 until st.points.size) {
                                            lineTo(st.points[i].x, st.points[i].y)
                                        }
                                    }
                                    drawPath(
                                        path = p,
                                        color = drawingEngine.effectiveColor(st),
                                        style = Stroke(
                                            width = st.strokeWidth,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }
                            if (livePoints.size >= 2) {
                                val p = Path().apply {
                                    moveTo(livePoints.first().x, livePoints.first().y)
                                    for (i in 1 until livePoints.size) {
                                        lineTo(livePoints[i].x, livePoints[i].y)
                                    }
                                }
                                drawPath(
                                    path = p,
                                    color = Color(0xFFEF4444),
                                    style = Stroke(
                                        width = 6f,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }
                    }

                    // Top 40% opacity mode switch (9:16 Reel vs 16:9 YouTube + page badge)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .alpha(0.4f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0F172A))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(10.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            AspectRatioPreset.REEL_VERTICAL_9_16 to "9:16 Reel",
                            AspectRatioPreset.YT_LANDSCAPE_16_9 to "16:9 YT"
                        ).forEach { (preset, shortLabel) ->
                            val selected = preferences.aspectPreset == preset ||
                                (preset == AspectRatioPreset.REEL_VERTICAL_9_16 &&
                                    (preferences.aspectPreset == AspectRatioPreset.HD_720P || preferences.aspectPreset == AspectRatioPreset.FHD_1080P))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Color(0xFF2563EB) else Color.Transparent)
                                    .clickable {
                                        onUpdatePreferences { p -> p.copy(aspectPreset = preset) }
                                    }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = shortLabel,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (currentSlide != null && currentSlide.pageCount > 1) {
                            Text(
                                text = "P${currentSlide.pageIndex + 1}/${currentSlide.pageCount}",
                                color = Color(0xFF93C5FD),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp)
                            )
                        }
                    }

                    // Movable camera circle (50% opacity) over image showing area
                    if (faceCam.visible) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .offset {
                                    IntOffset(
                                        x = faceCam.offsetX.roundToInt(),
                                        y = faceCam.offsetY.roundToInt()
                                    )
                                }
                                .size(74.dp)
                                .alpha(0.5f)
                                .clip(CircleShape)
                                .background(Color(0xFF1E293B))
                                .border(2.dp, Color.White, CircleShape)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        onUpdateFaceCam(
                                            faceCam.copy(
                                                offsetX = (faceCam.offsetX + dragAmount.x).coerceIn(-240f, 80f),
                                                offsetY = (faceCam.offsetY + dragAmount.y).coerceIn(-20f, 360f)
                                            )
                                        )
                                    }
                                }
                        ) {
                            if (!cameraPreviewError) {
                                AndroidView(
                                    factory = { ctx ->
                                        PreviewView(ctx).apply {
                                            scaleType = PreviewView.ScaleType.FILL_CENTER
                                            cameraManager.bindPreview(
                                                lifecycleOwner = lifecycleOwner,
                                                previewView = this,
                                                useFrontCamera = faceCam.useFrontCamera,
                                                zoomRatio = faceCam.zoomRatio,
                                                onError = { cameraPreviewError = true }
                                            )
                                        }
                                    },
                                    update = { pv ->
                                        cameraManager.bindPreview(
                                            lifecycleOwner = lifecycleOwner,
                                            previewView = pv,
                                            useFrontCamera = faceCam.useFrontCamera,
                                            zoomRatio = faceCam.zoomRatio,
                                            onError = { cameraPreviewError = true }
                                        )
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Camera Circle",
                                tint = Color.White,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(26.dp)
                            )
                            IconButton(
                                onClick = { onUpdateFaceCam(faceCam.copy(useFrontCamera = !faceCam.useFrontCamera)) },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cameraswitch,
                                    contentDescription = "Flip Camera",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }

                    // All controls inside image showing area with 40% opacity
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 5.dp, vertical = 5.dp)
                            .alpha(0.4f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A))
                                .clickable { onPrevSlide() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Prev Page", tint = Color.White, modifier = Modifier.size(17.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A))
                                .clickable { onNextSlide() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next Page", tint = Color.White, modifier = Modifier.size(17.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A))
                                .clickable { onPickSlides() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Add Image or PDF", tint = Color.White, modifier = Modifier.size(16.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A))
                                .clickable { onRotateSlide() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.RotateRight, contentDescription = "Rotate Image", tint = Color.White, modifier = Modifier.size(16.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0F172A))
                                .clickable { onCropSlide() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Crop, contentDescription = "Crop Image", tint = Color.White, modifier = Modifier.size(16.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (faceCam.visible) Color(0xFF22C55E) else Color(0xFF0F172A))
                                .clickable {
                                    val nextVisible = !faceCam.visible
                                    if (!nextVisible) cameraManager.unbind()
                                    onUpdateFaceCam(faceCam.copy(visible = nextVisible))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (faceCam.visible) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                contentDescription = "Camera On Off",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (micMuted) Color(0xFFEF4444) else Color(0xFF0F172A))
                                .clickable { onToggleMicMute() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = "Mic Mute",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        val isRec = recordingState.phase == RecordingPhase.RECORDING
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (isRec) Color(0xFFEAB308) else Color(0xFF22C55E))
                                .clickable {
                                    if (isRec) onPause() else onStartOrResume()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isRec) Icons.Default.Pause else Icons.Default.FiberManualRecord,
                                contentDescription = if (isRec) "Pause Recording" else "Start Recording",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (activeTool == DrawingTool.ZOOM_PAN) Color(0xFF2563EB) else Color(0xFF0F172A))
                                .clickable {
                                    activeTool = if (activeTool == DrawingTool.ZOOM_PAN) DrawingTool.PEN else DrawingTool.ZOOM_PAN
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.OpenWith, contentDescription = "Zoom", tint = Color.White, modifier = Modifier.size(16.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (activeTool == DrawingTool.PEN) Color(0xFF2563EB) else Color(0xFF0F172A))
                                .clickable { activeTool = DrawingTool.PEN },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Brush, contentDescription = "Pen", tint = Color.White, modifier = Modifier.size(16.dp))
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (activeTool == DrawingTool.ERASER) Color(0xFF2563EB) else Color(0xFF0F172A))
                                .clickable { activeTool = DrawingTool.ERASER }
                                .padding(horizontal = 7.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Eraser", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xFF0F172A))
                                .clickable {
                                    drawingEngine.clearAll()
                                    livePoints.clear()
                                    strokeTick++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "Clean Screen", tint = Color.White, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Clean", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (recordingState.phase == RecordingPhase.COUNTDOWN) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(Color(0xCC000000)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = recordingState.countdownValue.toString(),
                                color = Color.White,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Footer (full for 9:16 Reel, thin bar for 16:9 YouTube)
                if (branding.showFooter) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(branding.footerBgColor())
                            .border(1.dp, Color(0xFF2B3446), RoundedCornerShape(10.dp))
                            .clickable { showBrandingDialog = true }
                            .padding(
                                horizontal = if (isLandscapeYt) 8.dp else 10.dp,
                                vertical = if (isLandscapeYt) 3.dp else 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (footerLogoBitmap != null) {
                            Image(
                                bitmap = footerLogoBitmap.asImageBitmap(),
                                contentDescription = "Footer Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(if (isLandscapeYt) 18.dp else 24.dp)
                                    .clip(RoundedCornerShape(5.dp))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = branding.footerText,
                            color = branding.footerColor(),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (isLandscapeYt) 11.sp else branding.footerFontSizeSp.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Bottom Undo/Redo/Stop/Share bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF141821))
                .border(1.dp, Color(0xFF232A38), RoundedCornerShape(14.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalIconButton(
                    onClick = {
                        drawingEngine.undo()
                        strokeTick++
                    },
                    enabled = drawingEngine.canUndo
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                }
                FilledTonalIconButton(
                    onClick = {
                        drawingEngine.redo()
                        strokeTick++
                    },
                    enabled = drawingEngine.canRedo
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (recordingState.phase != RecordingPhase.IDLE) {
                    Button(
                        onClick = { showStopConfirmDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop", fontWeight = FontWeight.Bold)
                    }
                }
                if (!lastExportedPath.isNullOrBlank()) {
                    Button(
                        onClick = onShareLastRecording,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(
                text = "${recordingState.elapsedMillis / 1000}s",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    if (showBrandingDialog) {
        var logoNameInput by remember(branding.channelName) { mutableStateOf(branding.channelName) }
        var footerInput by remember(branding.footerText) { mutableStateOf(branding.footerText) }
        var selectedHeaderHex by remember(branding.headerBgColorHex) { mutableStateOf(branding.headerBgColorHex) }
        var selectedFooterHex by remember(branding.footerBgColorHex) { mutableStateOf(branding.footerBgColorHex) }

        AlertDialog(
            onDismissRequest = { showBrandingDialog = false },
            title = { Text("Header & Footer Style") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = logoNameInput,
                        onValueChange = { logoNameInput = it },
                        label = { Text("Logo Name") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { onPickHeaderLogo() }) {
                            Text("Header Logo", fontSize = 11.sp)
                        }
                        Button(onClick = { onPickFooterLogo() }) {
                            Text("Footer Logo", fontSize = 11.sp)
                        }
                    }
                    Text("Header Color", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeaderFooterColorPresets.forEach { (hex, _) ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selectedHeaderHex == hex) 2.dp else 1.dp,
                                        color = if (selectedHeaderHex == hex) Color.White else Color.Gray,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedHeaderHex = hex }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = footerInput,
                        onValueChange = { footerInput = it },
                        label = { Text("Footer Text") },
                        singleLine = true
                    )
                    Text("Footer Color", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeaderFooterColorPresets.forEach { (hex, _) ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selectedFooterHex == hex) 2.dp else 1.dp,
                                        color = if (selectedFooterHex == hex) Color.White else Color.Gray,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedFooterHex = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateBranding(
                        branding.copy(
                            channelName = logoNameInput.ifBlank { "Logo name" },
                            headerBgColorHex = selectedHeaderHex,
                            footerText = footerInput.ifBlank { "Like = Subscribe" },
                            footerBgColorHex = selectedFooterHex
                        )
                    )
                    showBrandingDialog = false
                }) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBrandingDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showStopConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showStopConfirmDialog = false },
            title = { Text("Stop Recording?") },
            text = { Text("Save recording and share output video?") },
            confirmButton = {
                Button(
                    onClick = {
                        showStopConfirmDialog = false
                        onConfirmStop()
                    }
                ) {
                    Text("Stop & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirmDialog = false }) {
                    Text("Continue")
                }
            }
        )
    }
}
