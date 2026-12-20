package com.example.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import com.example.data.remote.GeneratedImageResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ImageSaver {

    private val downloadClient = OkHttpClient()

    suspend fun cacheGeneratedImage(
        context: Context,
        result: GeneratedImageResult
    ): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
        when (result) {
            is GeneratedImageResult.Base64Data -> {
                val ext = when {
                    result.mimeType.contains("jpeg") || result.mimeType.contains("jpg") -> "jpg"
                    result.mimeType.contains("webp") -> "webp"
                    else -> "png"
                }
                val file = File(dir, "zhurek_${System.currentTimeMillis()}.$ext")
                val bytes = Base64.decode(result.base64, Base64.DEFAULT)
                FileOutputStream(file).use { it.write(bytes) }
                file.absolutePath
            }
            is GeneratedImageResult.RemoteUrl -> {
                // Attempt to cache locally for offline persistence and fast gallery saving
                val file = File(dir, "zhurek_${System.currentTimeMillis()}.png")
                runCatching {
                    val req = Request.Builder().url(result.url).build()
                    downloadClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val bytes = resp.body?.bytes()
                            if (bytes != null && bytes.isNotEmpty()) {
                                FileOutputStream(file).use { it.write(bytes) }
                                return@withContext file.absolutePath
                            }
                        }
                    }
                }
                result.url
            }
        }
    }

    suspend fun saveToGallery(
        context: Context,
        pathOrUrl: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = if (pathOrUrl.startsWith("http")) {
                val req = Request.Builder().url(pathOrUrl).build()
                downloadClient.newCall(req).execute().use { resp ->
                    require(resp.isSuccessful) { "Unable to download image" }
                    resp.body?.bytes() ?: error("Empty image stream")
                }
            } else {
                val file = File(pathOrUrl)
                require(file.exists()) { "Image file not found" }
                FileInputStream(file).use { it.readBytes() }
            }

            val ext = if (pathOrUrl.endsWith(".jpg", true)) "jpg" else "png"
            val mime = if (ext == "jpg") "image/jpeg" else "image/png"
            val fileName = "ZHUREK_AI_${System.currentTimeMillis()}.$ext"

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/ZHUREK AI"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create MediaStore entry")

            resolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
            } ?: error("Could not open gallery output stream")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }

            uri.toString()
        }
    }

    fun deleteLocalCache(pathOrUrl: String) {
        if (!pathOrUrl.startsWith("http")) {
            runCatching { File(pathOrUrl).delete() }
        }
    }
}
