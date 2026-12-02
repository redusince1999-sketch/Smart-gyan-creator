package com.smartcreator.studio

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.smartcreator.studio.branding.BrandingConfig
import com.smartcreator.studio.branding.FaceCamConfig
import com.smartcreator.studio.branding.StudioPreferences
import com.smartcreator.studio.data.ProjectRepository
import com.smartcreator.studio.data.StudioDatabase
import com.smartcreator.studio.data.StudioProjectEntity
import com.smartcreator.studio.data.StudioSettingsStore
import com.smartcreator.studio.drawing.DrawingCanvasEngine
import com.smartcreator.studio.export.GalleryExportManager
import com.smartcreator.studio.presentation.ImageQueueManager
import com.smartcreator.studio.presentation.SlideItem
import com.smartcreator.studio.recording.RecordingEngine
import com.smartcreator.studio.recording.RecordingPhase
import com.smartcreator.studio.recording.ScreenCaptureService
import com.smartcreator.studio.ui.dashboard.DashboardScreen
import com.smartcreator.studio.ui.settings.SettingsScreen
import com.smartcreator.studio.ui.studio.StudioRecordingScreen
import com.smartcreator.studio.ui.theme.StudioTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = StudioDatabase.getInstance(this)
        val repository = ProjectRepository(this, db.projectDao())
        val settingsStore = StudioSettingsStore(this)
        val exportManager = GalleryExportManager(this)

        setContent {
            val scope = rememberCoroutineScope()
            val projects by repository.observeProjects().collectAsState(initial = emptyList())
            val preferences by settingsStore.preferencesFlow.collectAsState(initial = StudioPreferences())
            val savedBranding by settingsStore.brandingFlow.collectAsState(initial = BrandingConfig())

            val recordingEngine = remember { RecordingEngine(this, lifecycleScope) }
            val recordingState by recordingEngine.state.collectAsState()

            var currentRoute by remember { mutableStateOf("dashboard") }
            var activeProject by remember { mutableStateOf<StudioProjectEntity?>(null) }

            var branding by remember { mutableStateOf(savedBranding) }
            var brandingInitialized by remember { mutableStateOf(false) }
            LaunchedEffect(savedBranding) {
                if (!brandingInitialized) {
                    branding = savedBranding
                    brandingInitialized = true
                }
            }

            var faceCam by remember { mutableStateOf(FaceCamConfig()) }
            var micMuted by remember { mutableStateOf(false) }
            var lastExportedPath by remember { mutableStateOf<String?>(null) }

            val queueManager = remember { ImageQueueManager() }
            val slidesState = remember { mutableStateListOf<SlideItem>() }
            var currentSlideIndex by remember { mutableStateOf(0) }
            var currentSlideBitmap by remember { mutableStateOf<Bitmap?>(null) }
            var slideLoadToken by remember { mutableStateOf(0) }

            val drawingEngine = remember { DrawingCanvasEngine() }

            fun applyAndPersistBranding(updated: BrandingConfig) {
                branding = updated
                scope.launch(Dispatchers.IO) {
                    settingsStore.saveBranding(updated)
                }
            }

            fun shareVideoFile(filePath: String?) {
                if (filePath.isNullOrBlank()) return
                val file = File(filePath)
                if (!file.exists() || file.length() <= 1024L) {
                    Toast.makeText(this, "No playable recording available to share", Toast.LENGTH_SHORT).show()
                    return
                }
                runCatching {
                    val uri = FileProvider.getUriForFile(
                        this,
                        "${packageName}.fileprovider",
                        file
                    )
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "video/mp4"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(sendIntent, "Share Recorded Video"))
                }.onFailure {
                    Toast.makeText(this, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
                }
            }

            fun startRecorderService(outFile: File) {
                runCatching {
                    val (w, h) = preferences.resolveDimensions()
                    val hasMicPerm = ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                        action = ScreenCaptureService.ACTION_START
                        putExtra(ScreenCaptureService.EXTRA_WIDTH, w)
                        putExtra(ScreenCaptureService.EXTRA_HEIGHT, h)
                        putExtra(ScreenCaptureService.EXTRA_FPS, preferences.fps)
                        putExtra(ScreenCaptureService.EXTRA_BITRATE, preferences.videoBitrateMbps)
                        putExtra(ScreenCaptureService.EXTRA_HEVC, preferences.useHevcIfAvailable)
                        putExtra(ScreenCaptureService.EXTRA_RECORD_MIC, preferences.micEnabled && hasMicPerm)
                        putExtra(ScreenCaptureService.EXTRA_MIC_MUTED, micMuted)
                        putExtra(ScreenCaptureService.EXTRA_OUTPUT_PATH, outFile.absolutePath)
                    }
                    ContextCompat.startForegroundService(this, serviceIntent)
                }.onFailure {
                    Toast.makeText(this, "Recorder service fallback active", Toast.LENGTH_SHORT).show()
                }
            }

            var pendingOutputFile by remember { mutableStateOf<File?>(null) }

            val runtimePermissionsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { grants ->
                val cameraGranted = grants[Manifest.permission.CAMERA] == true ||
                    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (!cameraGranted && faceCam.visible) {
                    Toast.makeText(this, "Camera permission needed for Face Cam", Toast.LENGTH_SHORT).show()
                }
                pendingOutputFile?.let { outFile ->
                    startRecorderService(outFile)
                }
            }

            fun requestPermissionsAndStartRecorder(outFile: File) {
                pendingOutputFile = outFile
                val needed = buildList {
                    if (faceCam.visible && ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        add(Manifest.permission.CAMERA)
                    }
                    if (preferences.micEnabled && ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        add(Manifest.permission.RECORD_AUDIO)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                if (needed.isEmpty()) {
                    startRecorderService(outFile)
                } else {
                    runtimePermissionsLauncher.launch(needed.toTypedArray())
                }
            }

            val headerLogoPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val copiedPath = withContext(Dispatchers.IO) {
                            repository.copyMediaToLocalCache(uri, prefix = "header_logo")
                        }
                        if (copiedPath != null) {
                            applyAndPersistBranding(branding.copy(headerLogoPath = copiedPath))
                        }
                    }
                }
            }

            val footerLogoPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val copiedPath = withContext(Dispatchers.IO) {
                            repository.copyMediaToLocalCache(uri, prefix = "footer_logo")
                        }
                        if (copiedPath != null) {
                            applyAndPersistBranding(branding.copy(footerLogoPath = copiedPath))
                        }
                    }
                }
            }

            LaunchedEffect(currentSlideIndex, slidesState.size, slideLoadToken) {
                val activeSlide = queueManager.currentSlide()
                if (activeSlide == null) {
                    currentSlideBitmap = null
                    return@LaunchedEffect
                }
                queueManager.getCachedBitmap(activeSlide)?.let { cached ->
                    currentSlideBitmap = cached
                }
                val decoded = withContext(Dispatchers.IO) {
                    queueManager.decodeSlideBitmap(activeSlide)
                }
                if (decoded != null) {
                    currentSlideBitmap = decoded
                }
            }

            fun syncSlidesFromQueue() {
                slidesState.clear()
                slidesState.addAll(queueManager.slides)
                currentSlideIndex = queueManager.currentIndex
                slideLoadToken++
            }

            fun persistCurrentProject() {
                val proj = activeProject ?: return
                scope.launch(Dispatchers.IO) {
                    val updated = proj.copy(
                        channelName = branding.channelName,
                        tagline = branding.tagline,
                        footerText = branding.footerText,
                        slideUrisJson = repository.encodePaths(queueManager.slides.map { it.filePath }.distinct()),
                        lastSlideIndex = queueManager.currentIndex,
                        lastRecordingPath = recordingState.outputFilePath ?: proj.lastRecordingPath
                    )
                    repository.saveProject(updated)
                    withContext(Dispatchers.Main) {
                        activeProject = updated
                    }
                }
            }

            val mediaPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments()
            ) { uris ->
                if (uris.isNotEmpty()) {
                    scope.launch {
                        val added = withContext(Dispatchers.IO) {
                            uris.flatMap { uri ->
                                val copied = repository.copyMediaToLocalCache(uri, prefix = "slide")
                                if (copied != null) {
                                    queueManager.expandFileToSlides(copied, UUID.randomUUID().toString())
                                } else {
                                    emptyList()
                                }
                            }
                        }
                        queueManager.addSlides(added)
                        syncSlidesFromQueue()
                        persistCurrentProject()
                    }
                }
            }

            StudioTheme(darkTheme = preferences.darkTheme) {
                when (currentRoute) {
                    "dashboard" -> {
                        DashboardScreen(
                            projects = projects,
                            onCreateProject = { title: String, channel: String, tagline: String ->
                                scope.launch {
                                    val entity = StudioProjectEntity(
                                        id = UUID.randomUUID().toString(),
                                        title = title,
                                        channelName = branding.channelName.ifBlank { channel },
                                        tagline = branding.tagline.ifBlank { tagline },
                                        footerText = branding.footerText.ifBlank { "Like = Subscribe" },
                                        slideUrisJson = "[]"
                                    )
                                    repository.saveProject(entity)
                                    activeProject = entity
                                    queueManager.clearAllSlides()
                                    syncSlidesFromQueue()
                                    drawingEngine.clearAll()
                                    currentRoute = "studio"
                                }
                            },
                            onOpenProject = { project: StudioProjectEntity ->
                                activeProject = project
                                val paths = repository.decodePaths(project.slideUrisJson)
                                val restored = paths.flatMapIndexed { idx: Int, p: String ->
                                    queueManager.expandFileToSlides(p, "proj_$idx")
                                }
                                queueManager.clearAllSlides()
                                queueManager.addSlides(restored)
                                queueManager.selectSlide(project.lastSlideIndex)
                                syncSlidesFromQueue()
                                currentRoute = "studio"
                            },
                            onDeleteProject = { project: StudioProjectEntity ->
                                scope.launch { repository.deleteProject(project) }
                            },
                            onOpenSettings = { currentRoute = "settings" }
                        )
                    }

                    "settings" -> {
                        SettingsScreen(
                            preferences = preferences,
                            onUpdatePreferences = { updater: (StudioPreferences) -> StudioPreferences ->
                                scope.launch { settingsStore.updatePreferences(updater) }
                            },
                            onBack = { currentRoute = if (activeProject != null) "studio" else "dashboard" }
                        )
                    }

                    else -> {
                        StudioRecordingScreen(
                            projectTitle = activeProject?.title ?: "Title",
                            branding = branding,
                            onUpdateBranding = { updated: BrandingConfig ->
                                applyAndPersistBranding(updated)
                            },
                            onPickHeaderLogo = { headerLogoPicker.launch(arrayOf("image/*")) },
                            onPickFooterLogo = { footerLogoPicker.launch(arrayOf("image/*")) },
                            faceCam = faceCam,
                            onUpdateFaceCam = { updatedCam: FaceCamConfig ->
                                faceCam = updatedCam
                            },
                            preferences = preferences,
                            onUpdatePreferences = { updater: (StudioPreferences) -> StudioPreferences ->
                                scope.launch { settingsStore.updatePreferences(updater) }
                            },
                            micMuted = micMuted,
                            onToggleMicMute = {
                                val nextMuted = !micMuted
                                micMuted = nextMuted
                                if (recordingState.phase == RecordingPhase.RECORDING || recordingState.phase == RecordingPhase.PAUSED) {
                                    runCatching {
                                        val micIntent = Intent(this, ScreenCaptureService::class.java).apply {
                                            action = ScreenCaptureService.ACTION_SET_MIC_MUTED
                                            putExtra(ScreenCaptureService.EXTRA_MIC_MUTED, nextMuted)
                                        }
                                        startService(micIntent)
                                    }
                                }
                                Toast.makeText(
                                    this,
                                    if (nextMuted) "Mic muted" else "Mic unmuted",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            slides = slidesState,
                            currentSlideIndex = currentSlideIndex,
                            currentSlideBitmap = currentSlideBitmap,
                            onRotateSlide = {
                                queueManager.rotateCurrentSlide(90)
                                syncSlidesFromQueue()
                            },
                            onCropSlide = {
                                queueManager.cycleCropCurrentSlide()
                                syncSlidesFromQueue()
                            },
                            drawingEngine = drawingEngine,
                            recordingState = recordingState,
                            lastExportedPath = lastExportedPath,
                            onShareLastRecording = { shareVideoFile(lastExportedPath) },
                            onPickSlides = {
                                mediaPickerLauncher.launch(arrayOf("image/*", "application/pdf"))
                            },
                            onPrevSlide = {
                                queueManager.previousSlide()
                                syncSlidesFromQueue()
                            },
                            onNextSlide = {
                                queueManager.nextSlide()
                                syncSlidesFromQueue()
                            },
                            onStartOrResume = {
                                if (recordingState.phase == RecordingPhase.PAUSED) {
                                    recordingEngine.togglePauseResume()
                                    runCatching {
                                        val resumeIntent = Intent(this, ScreenCaptureService::class.java).apply {
                                            action = ScreenCaptureService.ACTION_RESUME
                                        }
                                        startService(resumeIntent)
                                    }
                                } else {
                                    recordingEngine.startRecordingWithCountdown(preferences.countdownSeconds) { outFile: File ->
                                        requestPermissionsAndStartRecorder(outFile)
                                    }
                                }
                            },
                            onPause = {
                                recordingEngine.togglePauseResume()
                                runCatching {
                                    val pauseIntent = Intent(this, ScreenCaptureService::class.java).apply {
                                        action = ScreenCaptureService.ACTION_PAUSE
                                    }
                                    startService(pauseIntent)
                                }
                            },
                            onConfirmStop = {
                                recordingEngine.stopRecording { path: String? ->
                                    runCatching {
                                        val stopIntent = Intent(this, ScreenCaptureService::class.java).apply {
                                            action = ScreenCaptureService.ACTION_STOP
                                        }
                                        startService(stopIntent)
                                    }
                                    if (!path.isNullOrBlank()) {
                                        scope.launch {
                                            val file = File(path)
                                            var attempts = 0
                                            while (attempts < 16 && (!file.exists() || file.length() <= 1024L)) {
                                                delay(250L)
                                                attempts++
                                            }
                                            if (file.exists() && file.length() > 1024L) {
                                                lastExportedPath = file.absolutePath
                                                withContext(Dispatchers.IO) {
                                                    exportManager.exportVideoToGallery(file)
                                                }
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    "Saved to Gallery. Tap Share to send video.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                                shareVideoFile(file.absolutePath)
                                            } else {
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    "Recording finished; no video frames written yet.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    }
                                    persistCurrentProject()
                                }
                            },
                            onSaveProject = {
                                persistCurrentProject()
                                Toast.makeText(this, "Project saved", Toast.LENGTH_SHORT).show()
                            },
                            onBackToDashboard = { currentRoute = "dashboard" }
                        )
                    }
                }
            }
        }
    }
}
