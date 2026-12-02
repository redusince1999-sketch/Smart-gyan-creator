package com.smartcreator.studio.presentation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import java.io.File

data class SlideItem(
    val id: String,
    val filePath: String,
    val pageIndex: Int = 0,
    val pageCount: Int = 1,
    val rotationDegrees: Int = 0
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
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count: Int = renderer.pageCount
                    if (count > 0) count else 1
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

    private fun cacheKey(path: String, pageIndex: Int, rotation: Int, maxDim: Int = 1080): String {
        return "$path#page=$pageIndex#rot=$rotation#max=$maxDim"
    }

    fun getCachedBitmap(slide: SlideItem, maxDimension: Int = 1080): Bitmap? {
        return bitmapCache.get(cacheKey(slide.filePath, slide.pageIndex, slide.rotationDegrees, maxDimension))
    }

    fun decodeSlideBitmap(slide: SlideItem, maxDimension: Int = 1080): Bitmap? {
        return decodeBitmap(
            path = slide.filePath,
            maxDimension = maxDimension,
            rotationDegrees = slide.rotationDegrees,
            pageIndex = slide.pageIndex
        )
    }

    fun decodeBitmap(
        path: String,
        maxDimension: Int = 1080,
        rotationDegrees: Int = 0,
        pageIndex: Int = 0
    ): Bitmap? {
        val key = cacheKey(path, pageIndex, rotationDegrees, maxDimension)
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

            val finalBitmap = if (rotationDegrees % 360 != 0) {
                val matrix = android.graphics.Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            } else {
                raw
            }
            bitmapCache.put(key, finalBitmap)
            finalBitmap
        }.getOrNull()
    }

    private fun renderPdfPage(pdfFile: File, pageIndex: Int, maxDimension: Int = 1080): Bitmap? {
        return runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = minOf(
                            maxDimension.toFloat() / page.width.coerceAtLeast(1),
                            maxDimension.toFloat() / page.height.coerceAtLeast(1),
                            1.5f
                        )
                        val width = (page.width * scale).toInt().coerceAtLeast(1)
                        val height = (page.height * scale).toInt().coerceAtLeast(1)
                        Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565).also { bmp ->
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }
            }
        }.getOrNull()
    }
}
