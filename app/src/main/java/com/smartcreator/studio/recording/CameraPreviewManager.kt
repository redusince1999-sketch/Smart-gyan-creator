package com.smartcreator.studio.recording

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner

class CameraPreviewManager(private val context: Context) {
    private var cameraProvider: ProcessCameraProvider? = null

    fun bindPreview(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        useFrontCamera: Boolean,
        zoomRatio: Float = 1f,
        onError: (String) -> Unit = {}
    ) {
        runCatching {
            val providerFuture = ProcessCameraProvider.getInstance(context)
            providerFuture.addListener({
                runCatching {
                    val provider = providerFuture.get()
                    cameraProvider = provider
                    val selector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    provider.unbindAll()
                    val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview)
                    val minZoom = camera.cameraInfo.zoomState.value?.minZoomRatio ?: 1f
                    val maxZoom = camera.cameraInfo.zoomState.value?.maxZoomRatio ?: 4f
                    camera.cameraControl.setZoomRatio(zoomRatio.coerceIn(minZoom, maxZoom))
                }.onFailure { err ->
                    onError(err.localizedMessage ?: "Camera preview unavailable")
                }
            }, ContextCompat.getMainExecutor(context))
        }.onFailure { err ->
            onError(err.localizedMessage ?: "Camera init failed")
        }
    }

    fun unbind() {
        runCatching { cameraProvider?.unbindAll() }
    }
}
