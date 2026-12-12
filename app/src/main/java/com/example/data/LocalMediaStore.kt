package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class LocalMediaStore(context: Context) {
    private val appContext = context.applicationContext
    private val projectsRoot = File(appContext.filesDir, "projects").apply { mkdirs() }
    private val avatarsRoot = File(appContext.filesDir, "avatars").apply { mkdirs() }
    private val exportsRoot = File(appContext.filesDir, "exports").apply { mkdirs() }
    private val previewRoot = File(appContext.cacheDir, "voice_previews").apply { mkdirs() }

    fun projectDir(projectId: String): File =
        File(projectsRoot, sanitizeId(projectId)).apply { mkdirs() }

    fun sceneImageFile(projectId: String, sceneIndex: Int): File =
        File(projectDir(projectId), "scene_${sceneIndex}.png")

    fun sceneAudioFile(projectId: String, sceneIndex: Int): File =
        File(projectDir(projectId), "scene_${sceneIndex}.wav")

    fun customAvatarFile(avatarId: String): File =
        File(avatarsRoot, "${sanitizeId(avatarId)}.png")

    fun exportFile(projectId: String): File =
        File(exportsRoot, "cineguion_${sanitizeId(projectId)}.mp4")

    fun previewAudioFile(name: String): File =
        File(previewRoot, "${sanitizeId(name)}.wav")

    suspend fun saveBitmap(file: File, bitmap: Bitmap): File = withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        file
    }

    suspend fun loadBitmap(file: File): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        BitmapFactory.decodeFile(file.absolutePath)
    }

    fun listCustomAvatarIds(): List<Pair<String, String>> {
        return avatarsRoot.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".png") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                file.nameWithoutExtension to file.absolutePath
            }
            ?: emptyList()
    }

    fun deleteProjectMedia(projectId: String) {
        projectDir(projectId).deleteRecursively()
        val export = exportFile(projectId)
        if (export.exists()) export.delete()
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "default" }
}
