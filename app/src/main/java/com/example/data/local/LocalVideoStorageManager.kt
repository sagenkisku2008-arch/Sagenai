package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class LocalStorageStats(
    val videoFileCount: Int = 0,
    val totalSizeBytes: Long = 0L
) {
    val formattedSize: String
        get() = when {
            totalSizeBytes < 1024L -> "$totalSizeBytes B"
            totalSizeBytes < 1024L * 1024L -> String.format("%.1f KB", totalSizeBytes / 1024.0)
            else -> String.format("%.1f MB", totalSizeBytes / (1024.0 * 1024.0))
        }
}

class LocalVideoStorageManager(private val context: Context) {

    private val videosDir: File
        get() = File(context.filesDir, "videos").apply {
            if (!exists()) mkdirs()
        }

    fun getLocalVideoFile(jobId: String): File {
        val safeId = jobId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(videosDir, "sagen_$safeId.mp4")
    }

    suspend fun saveResponseBodyToLocalFile(jobId: String, body: ResponseBody): File =
        withContext(Dispatchers.IO) {
            val targetFile = getLocalVideoFile(jobId)
            val tempFile = File(videosDir, "${targetFile.name}.tmp")
            try {
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                targetFile
            } catch (e: Exception) {
                if (tempFile.exists()) tempFile.delete()
                throw e
            }
        }

    /**
     * Saves a locally cached MP4 to the device's public Movies/SagenAIVideo gallery folder
     * using Android MediaStore (zero storage permissions required on Android 10+).
     */
    suspend fun exportVideoToDeviceGallery(localFile: File, displayBaseName: String): Uri =
        withContext(Dispatchers.IO) {
            require(localFile.exists() && localFile.length() > 0L) {
                "Local video file does not exist or is empty."
            }
            val safeName = displayBaseName
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .take(40)
                .ifBlank { "sagen_video" }
            val fileName = "${safeName}_${System.currentTimeMillis()}.mp4"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MOVIES}/SagenAIVideo"
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val itemUri = resolver.insert(collection, values)
                    ?: throw IllegalStateException("Failed to create MediaStore video entry.")

                try {
                    resolver.openOutputStream(itemUri)?.use { output ->
                        FileInputStream(localFile).use { input ->
                            input.copyTo(output, bufferSize = 16 * 1024)
                        }
                    } ?: throw IllegalStateException("Unable to open MediaStore output stream.")

                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                    itemUri
                } catch (e: Exception) {
                    resolver.delete(itemUri, null, null)
                    throw e
                }
            } else {
                val externalMovies = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                    ?: videosDir
                val exportDir = File(externalMovies, "SagenAIVideo").apply {
                    if (!exists()) mkdirs()
                }
                val dest = File(exportDir, fileName)
                localFile.copyTo(dest, overwrite = true)
                Uri.fromFile(dest)
            }
        }

    fun buildShareIntent(localFile: File, promptCaption: String): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            localFile
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(
                Intent.EXTRA_TEXT,
                "Generated with Sagen AI Video: ${promptCaption.take(140)}"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun readUriBytes(uri: Uri): Pair<ByteArray, String> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: "image/jpeg"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Could not read selected image from device.")
        bytes to mimeType
    }

    suspend fun deleteLocalVideo(path: String?) = withContext(Dispatchers.IO) {
        if (!path.isNullOrBlank()) {
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    suspend fun calculateStorageStats(): LocalStorageStats = withContext(Dispatchers.IO) {
        val files = videosDir.listFiles { f -> f.isFile && f.extension.equals("mp4", ignoreCase = true) }
            ?: emptyArray()
        LocalStorageStats(
            videoFileCount = files.size,
            totalSizeBytes = files.sumOf { it.length() }
        )
    }
}
