package com.smartcreator.studio.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream

class ProjectRepository(
    private val context: Context,
    private val dao: StudioProjectDao
) {
    fun observeProjects(): Flow<List<StudioProjectEntity>> = dao.observeProjects()

    suspend fun saveProject(project: StudioProjectEntity) {
        dao.upsertProject(project.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun deleteProject(project: StudioProjectEntity) {
        dao.deleteProject(project)
    }

    fun copyMediaToLocalCache(uri: Uri, prefix: String = "slide"): String? {
        return runCatching {
            val resolver = context.contentResolver
            val mime = (resolver.getType(uri) ?: "").lowercase()
            val uriStr = uri.toString().lowercase()
            val ext = when {
                mime.contains("pdf") || uriStr.endsWith(".pdf") -> "pdf"
                mime.contains("png") || uriStr.endsWith(".png") -> "png"
                mime.contains("webp") || uriStr.endsWith(".webp") -> "webp"
                else -> "jpg"
            }
            val dir = File(context.filesDir, "studio_media").apply { mkdirs() }
            val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}_${(1000..9999).random()}.$ext")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
        }.getOrNull()
    }

    fun encodePaths(paths: List<String>): String {
        val arr = JSONArray()
        paths.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodePaths(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i)
                    if (item.isNotBlank()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }
}
