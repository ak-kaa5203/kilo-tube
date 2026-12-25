package com.kilotube.app.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lightweight scanner for media downloaded to Downloads/KiloTube/.
 * Uses MediaStore on Android 10+ and falls back to File listing on older versions.
 */
object OfflineDownloadsManager {

    suspend fun listDownloads(context: Context): List<OfflineMediaItem> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fromMediaStore = queryMediaStore(context)
            if (fromMediaStore.isNotEmpty()) return@withContext fromMediaStore
        }
        listFromDirectory()
    }

    private fun queryMediaStore(context: Context): List<OfflineMediaItem> = runCatching {
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.SIZE,
            MediaStore.Downloads.DATE_MODIFIED,
            MediaStore.Downloads.RELATIVE_PATH
        )
        val selection = "${MediaStore.Downloads.RELATIVE_PATH} LIKE ? OR ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("%FekaTube%", "%KiloTube%")
        val sortOrder = "${MediaStore.Downloads.DATE_MODIFIED} DESC"
        buildList {
            context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_MODIFIED)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val lower = name.lowercase()
                    if (!lower.endsWith(".mp4") && !lower.endsWith(".m4a") && !lower.endsWith(".webm") && !lower.endsWith(".mp3")) {
                        continue
                    }
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    add(
                        OfflineMediaItem(
                            id = "ms_$id",
                            title = name.substringBeforeLast('.'),
                            uriString = contentUri.toString(),
                            sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                            isAudio = lower.endsWith(".m4a") || lower.endsWith(".mp3"),
                            lastModifiedMs = cursor.getLong(modCol) * 1000L
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun listFromDirectory(): List<OfflineMediaItem> = runCatching {
        val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val dirs = listOf(File(base, "FekaTube"), File(base, "KiloTube"))
            .filter { it.exists() && it.isDirectory }
        if (dirs.isEmpty()) return@runCatching emptyList()
        dirs.flatMap { it.listFiles()?.toList().orEmpty() }
            .filter { f ->
                f.isFile && f.extension.lowercase() in setOf("mp4", "m4a", "webm", "mp3")
            }
            .sortedByDescending { it.lastModified() }
            .map { f ->
                OfflineMediaItem(
                    id = "file_${f.absolutePath.hashCode()}",
                    title = f.nameWithoutExtension,
                    uriString = Uri.fromFile(f).toString(),
                    sizeBytes = f.length().coerceAtLeast(0L),
                    isAudio = f.extension.lowercase() in setOf("m4a", "mp3"),
                    lastModifiedMs = f.lastModified()
                )
            }
    }.getOrDefault(emptyList())

    suspend fun deleteDownload(context: Context, item: OfflineMediaItem): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(item.uriString)
            if (uri.scheme == "content") {
                context.contentResolver.delete(uri, null, null) > 0
            } else {
                val path = uri.path ?: return@runCatching false
                File(path).delete()
            }
        }.getOrDefault(false)
    }

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1_073_741_824L -> "%.1f GB".format(bytes / 1_073_741_824.0)
        bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
        bytes >= 1_024L -> "%d KB".format(bytes / 1_024L)
        else -> "$bytes B"
    }
}
