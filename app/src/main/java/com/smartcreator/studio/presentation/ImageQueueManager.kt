package com.smartcreator.studio.presentation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import java.io.File

data class SlideItem(
    val id: String,
    val filePath: String,
    val pageIndex: Int = 0,
    val pageCount: Int = 1,
    val rotationDegrees: Int = 0,
    val cropNormalized: Float = 0f
)

class ImageQueueManager(
    initialSlides: List<SlideItem> = emptyList(),
    initialIndex: Int = 0
) {
    private val _slides = initialSlides.toMutableList()
    val slides: List<SlideItem> get() = _slides

    private val bitmapCache = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024) / 8).toInt().coerceAtLeast(8192)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    var currentIndex: Int = initialIndex.coerceIn(0, (_slides.size - 1).coerceAtLeast(0))
        private set

    fun currentSlide(): SlideItem? = _slides.getOrNull(currentIndex)

    fun rotateCurrentSlide(deltaDegrees: Int = 90): SlideItem? {
        val slide = _slides.getOrNull(currentIndex) ?: return null
        val nextRot = ((slide.rotationDegrees + deltaDegrees) % 360 + 360) % 360
        val updated = slide.copy(rotationDegrees = nextRot)
        _slides[currentIndex] = updated
        return updated
    }

    fun cycleCropCurrentSlide(): SlideItem? {
        val slide = _slides.getOrNull(currentIndex) ?: return null
        val nextCrop = when {
            slide.cropNormalized < 0.05f -> 0.14f
            slide.cropNormalized < 0.20f -> 0.26f
            else -> 0f
        }
        val updated = slide.copy(cropNormalized = nextCrop)
        _slides[currentIndex] = updated
        return updated
    }

    fun expandFileToSlides(filePath: String, baseIdPrefix: String): List<SlideItem> {
        val file = File(filePath)
        if (!file.exists()) return emptyList()
        if (file.extension.equals("pdf", ignoreCase = true)) {
            val pages: Int = getPdfPageCount(file).coerceAtLeast(1)
            return (0 until pages).map { pIdx: Int ->
                SlideItem(
                    id = "${baseIdPrefix}_p$pIdx",
                    filePath = filePath,
                    pageIndex = pIdx,
                    pageCount = pages
                )
            }
        }
        return listOf(
            SlideItem(
                id = baseIdPrefix,
                filePath = filePath,
                pageIndex = 0,
                pageCount = 1
            )
        )
    }

    private fun getPdfPageCount(pdfFile: File): Int {
        return try {
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY) ?: return 1
            pfd.use { fileDescriptor ->
                val renderer = PdfRenderer(fileDescriptor)
                renderer.use { pdfRenderer ->
                    pdfRenderer.pageCount.coerceAtLeast(1)
                }
            }
        } catch (_: Throwable) {
            1
        }
    }

    fun addSlides(newItems: List<SlideItem>) {
        if (newItems.isEmpty()) return
        val wasEmpty = _slides.isEmpty()
        _slides.addAll(newItems)
        if (wasEmpty) currentIndex = 0
    }

    fun clearAllSlides() {
        _slides.clear()
        currentIndex = 0
    }

    fun nextSlide(): SlideItem? {
        if (_slides.isEmpty()) return null
        currentIndex = (currentIndex + 1) % _slides.size
        return currentSlide()
    }

    fun previousSlide(): SlideItem? {
        if (_slides.isEmpty()) return null
        currentIndex = if (currentIndex - 1 < 0) _slides.lastIndex else currentIndex - 1
        return currentSlide()
    }

    fun selectSlide(index: Int): SlideItem? {
        if (index !in _slides.indices) return null
        currentIndex = index
        return currentSlide()
    }

    private fun cacheKey(
        path: String,
        pageIndex: Int,
        rotation: Int,
        cropNormalized: Float,
        maxDim: Int = 1080
    ): String {
        val cropCode = (cropNormalized * 100).toInt()
        return "$path#page=$pageIndex#rot=$rotation#crop=$cropCode#max=$maxDim"
    }

    fun getCachedBitmap(slide: SlideItem, maxDimension: Int = 1080): Bitmap? {
        return bitmapCache.get(
            cacheKey(slide.filePath, slide.pageIndex, slide.rotationDegrees, slide.cropNormalized, maxDimension)
        )
    }

    fun decodeSlideBitmap(slide: SlideItem, maxDimension: Int = 1080): Bitmap? {
        return decodeBitmap(
            path = slide.filePath,
            maxDimension = maxDimension,
            rotationDegrees = slide.rotationDegrees,
            pageIndex = slide.pageIndex,
            cropNormalized = slide.cropNormalized
        )
    }

    fun decodeBitmap(
        path: String,
        maxDimension: Int = 1080,
        rotationDegrees: Int = 0,
        pageIndex: Int = 0,
        cropNormalized: Float = 0f
    ): Bitmap? {
        val key = cacheKey(path, pageIndex, rotationDegrees, cropNormalized, maxDimension)
        bitmapCache.get(key)?.let { return it }

        return runCatching {
            val file = File(path)
            if (!file.exists()) return null
            val raw = if (file.extension.equals("pdf", ignoreCase = true)) {
                renderPdfPage(file, pageIndex, maxDimension)
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                var sample = 1
                while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) {
                    sample *= 2
                }
                BitmapFactory.decodeFile(
                    path,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                )
            } ?: return null

            val cropped = if (cropNormalized > 0.01f && raw.width > 10 && raw.height > 10) {
                val insetX = (raw.width * cropNormalized.coerceIn(0f, 0.35f)).toInt()
                val insetY = (raw.height * cropNormalized.coerceIn(0f, 0.35f)).toInt()
                val cw = (raw.width - insetX * 2).coerceAtLeast(16)
                val ch = (raw.height - insetY * 2).coerceAtLeast(16)
                val rect = Rect(insetX, insetY, (insetX + cw).coerceAtMost(raw.width), (insetY + ch).coerceAtMost(raw.height))
                Bitmap.createBitmap(raw, rect.left, rect.top, rect.width(), rect.height())
            } else {
                raw
            }

            val finalBitmap = if (rotationDegrees % 360 != 0) {
                val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                Bitmap.createBitmap(cropped, 0, 0, cropped.width, cropped.height, matrix, true)
            } else {
                cropped
            }
            bitmapCache.put(key, finalBitmap)
            finalBitmap
        }.getOrNull()
    }

    private fun renderPdfPage(pdfFile: File, pageIndex: Int, maxDimension: Int = 1080): Bitmap? {
        return try {
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY) ?: return null
            pfd.use { fileDescriptor ->
                val renderer = PdfRenderer(fileDescriptor)
                renderer.use { pdfRenderer ->
                    if (pageIndex !in 0 until pdfRenderer.pageCount) return null
                    val page = pdfRenderer.openPage(pageIndex)
                    page.use { pdfPage ->
                        val scale = minOf(
                            maxDimension.toFloat() / pdfPage.width.coerceAtLeast(1),
                            maxDimension.toFloat() / pdfPage.height.coerceAtLeast(1),
                            1.5f
                        )
                        val width = (pdfPage.width * scale).toInt().coerceAtLeast(1)
                        val height = (pdfPage.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
                        pdfPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } catch (_: Throwable) {
            null
        }
    }
}
