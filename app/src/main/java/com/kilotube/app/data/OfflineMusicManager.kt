package com.kilotube.app.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class OfflineTrack(
    val id: String,
    val url: String,
    val title: String,
    val artist: String,
    val durationSeconds: Long,
    val audioPath: String,
    val artworkPath: String?,
    val lyricsPath: String?,
    val sizeBytes: Long,
    val downloadedAtMs: Long
) {
    fun toMusicTrack(): MusicTrack = MusicTrack(
        url = url,
        title = title,
        artist = artist,
        artworkUrl = artworkPath?.takeIf { File(it).exists() }?.let { "file://$it" },
        durationSeconds = durationSeconds
    )
}

object OfflineMusicManager {
    private const val TAG = "KiloTubeOffline"
    private const val DIR_NAME = "offline_music"
    private const val INDEX_FILE = "index.json"
    private const val CHUNK_BYTES = 4L * 1024L * 1024L // 4 MB chunks to avoid YouTube throttling

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = mutableMapOf<String, Job>()

    private lateinit var offlineDir: File
    private lateinit var indexFile: File

    private val _tracks = MutableStateFlow<List<OfflineTrack>>(emptyList())
    val tracks: StateFlow<List<OfflineTrack>> = _tracks.asStateFlow()

    private val _downloading = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloading: StateFlow<Map<String, Float>> = _downloading.asStateFlow()

    private val _errors = MutableStateFlow<Map<String, String>>(emptyMap())
    val errors: StateFlow<Map<String, String>> = _errors.asStateFlow()

    fun init(context: Context) {
        offlineDir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
        indexFile = File(offlineDir, INDEX_FILE)
        loadIndex()
    }

    fun isDownloaded(url: String): Boolean {
        val entry = _tracks.value.firstOrNull { it.url == url } ?: return false
        return File(entry.audioPath).exists() && File(entry.audioPath).length() > 0L
    }

    fun getOfflineTrack(url: String): OfflineTrack? {
        val entry = _tracks.value.firstOrNull { it.url == url } ?: return null
        return if (File(entry.audioPath).exists()) entry else null
    }

    fun totalSizeBytes(): Long = _tracks.value.sumOf { it.sizeBytes }

    fun loadOfflineLyrics(url: String): TrackLyrics? {
        val entry = getOfflineTrack(url) ?: return null
        val path = entry.lyricsPath ?: return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val json = JSONObject(file.readText())
            val source = runCatching {
                LyricsSource.valueOf(json.optString("source"))
            }.getOrDefault(LyricsSource.BETTER_LYRICS_LINE)
            val plain = json.optString("plainText").takeIf { it.isNotBlank() && it != "null" }
            val linesArr = json.optJSONArray("lines") ?: JSONArray()
            val lines = buildList {
                for (i in 0 until linesArr.length()) {
                    val obj = linesArr.optJSONObject(i) ?: continue
                    val wordsArr = obj.optJSONArray("words") ?: JSONArray()
                    val words = buildList {
                        for (j in 0 until wordsArr.length()) {
                            val w = wordsArr.optJSONObject(j) ?: continue
                            add(
                                LyricWord(
                                    startMs = w.optLong("s"),
                                    endMs = w.optLong("e"),
                                    text = w.optString("t"),
                                    trailingSpace = w.optBoolean("sp", true)
                                )
                            )
                        }
                    }
                    add(
                        LyricLine(
                            timestampMs = obj.optLong("ts"),
                            endMs = obj.optLong("end"),
                            text = obj.optString("text"),
                            words = words,
                            isBackground = obj.optBoolean("bg", false)
                        )
                    )
                }
            }
            if (lines.isEmpty() && plain.isNullOrBlank()) null
            else TrackLyrics(syncedLines = lines, plainText = plain, source = source)
        }.getOrNull()
    }

    fun downloadTrack(track: MusicTrack) {
        if (isDownloaded(track.url) || activeJobs[track.url]?.isActive == true) return
        val id = hashUrl(track.url)
        _errors.update { it - track.url }
        _downloading.update { it + (track.url to 0f) }

        val job = scope.launch {
            val tempAudio = File(offlineDir, "$id.part")
            val finalAudio = File(offlineDir, "$id.m4a")
            try {
                val resolved = YouTubeMusicRepository.resolveAudio(track.url).getOrThrow()
                val audioUrl = resolved.audioUrl
                val clen = audioUrl.toHttpUrlOrNull()?.queryParameter("clen")?.toLongOrNull() ?: 0L

                downloadChunked(audioUrl, tempAudio, clen) { progress ->
                    _downloading.update { it + (track.url to progress) }
                }

                if (tempAudio.length() <= 0L) {
                    throw IllegalStateException("File audio kosong")
                }
                if (finalAudio.exists()) finalAudio.delete()
                if (!tempAudio.renameTo(finalAudio)) {
                    tempAudio.copyTo(finalAudio, overwrite = true)
                    tempAudio.delete()
                }

                // Save cover artwork for offline display
                var artworkPath: String? = null
                if (!track.artworkUrl.isNullOrBlank() && track.artworkUrl.startsWith("http")) {
                    val artFile = File(offlineDir, "$id.jpg")
                    runCatching {
                        val req = Request.Builder().url(track.artworkUrl).build()
                        OkHttpDownloader.sharedClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                resp.body?.bytes()?.let { bytes ->
                                    artFile.writeBytes(bytes)
                                    artworkPath = artFile.absolutePath
                                }
                            }
                        }
                    }
                }

                // Save Better Lyrics / LRCLIB offline
                var lyricsPath: String? = null
                runCatching {
                    val lyrics = YouTubeMusicRepository.fetchLyrics(track)
                    if (lyrics != null) {
                        val lyrFile = File(offlineDir, "$id.lyrics.json")
                        saveLyricsJson(lyrFile, lyrics)
                        lyricsPath = lyrFile.absolutePath
                    }
                }

                val entry = OfflineTrack(
                    id = id,
                    url = track.url,
                    title = track.title,
                    artist = track.artist,
                    durationSeconds = track.durationSeconds,
                    audioPath = finalAudio.absolutePath,
                    artworkPath = artworkPath,
                    lyricsPath = lyricsPath,
                    sizeBytes = finalAudio.length(),
                    downloadedAtMs = System.currentTimeMillis()
                )
                _tracks.update { list ->
                    (listOf(entry) + list.filterNot { it.url == track.url })
                }
                saveIndex()
                Log.d(TAG, "Downloaded '${track.title}' (${finalAudio.length() / 1024} KB)")
            } catch (e: Exception) {
                tempAudio.delete()
                Log.w(TAG, "Failed downloading '${track.title}': ${e.message}")
                _errors.update { it + (track.url to (e.localizedMessage ?: "Download gagal")) }
            } finally {
                _downloading.update { it - track.url }
                activeJobs.remove(track.url)
            }
        }
        activeJobs[track.url] = job
    }

    fun cancelOrRemove(url: String) {
        activeJobs[url]?.cancel()
        activeJobs.remove(url)
        _downloading.update { it - url }
        _errors.update { it - url }

        val existing = _tracks.value.firstOrNull { it.url == url }
        if (existing != null) {
            runCatching { File(existing.audioPath).delete() }
            existing.artworkPath?.let { runCatching { File(it).delete() } }
            existing.lyricsPath?.let { runCatching { File(it).delete() } }
            _tracks.update { list -> list.filterNot { it.url == url } }
            saveIndex()
        }
    }

    fun clearAll() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        _downloading.value = emptyMap()
        _errors.value = emptyMap()
        runCatching {
            offlineDir.listFiles()?.forEach { it.delete() }
        }
        _tracks.value = emptyList()
        saveIndex()
    }

    private suspend fun downloadChunked(
        url: String,
        target: File,
        expectedTotalBytes: Long,
        onProgress: (Float) -> Unit
    ) = withContext(Dispatchers.IO) {
        FileOutputStream(target).use { out ->
            if (expectedTotalBytes > 0L) {
                var offset = 0L
                while (offset < expectedTotalBytes) {
                    val end = (offset + CHUNK_BYTES - 1L).coerceAtMost(expectedTotalBytes - 1L)
                    val req = Request.Builder()
                        .url(url)
                        .header("Range", "bytes=$offset-$end")
                        .build()
                    OkHttpDownloader.playbackClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("HTTP ${resp.code} saat mengunduh audio")
                        }
                        val bytes = resp.body?.byteStream()
                            ?: throw IllegalStateException("Response audio kosong")
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        while (bytes.read(buffer).also { read = it } != -1) {
                            out.write(buffer, 0, read)
                            offset += read
                            onProgress((offset.toFloat() / expectedTotalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            } else {
                val req = Request.Builder().url(url).build()
                OkHttpDownloader.playbackClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code} saat mengunduh audio")
                    }
                    val total = resp.body?.contentLength()?.takeIf { it > 0L } ?: 0L
                    val bytes = resp.body?.byteStream()
                        ?: throw IllegalStateException("Response audio kosong")
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    var downloaded = 0L
                    while (bytes.read(buffer).also { read = it } != -1) {
                        out.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
        }
    }

    private fun saveLyricsJson(file: File, lyrics: TrackLyrics) {
        val linesArr = JSONArray()
        lyrics.syncedLines.forEach { line ->
            val wordsArr = JSONArray()
            line.words.forEach { w ->
                wordsArr.put(
                    JSONObject()
                        .put("s", w.startMs)
                        .put("e", w.endMs)
                        .put("t", w.text)
                        .put("sp", w.trailingSpace)
                )
            }
            linesArr.put(
                JSONObject()
                    .put("ts", line.timestampMs)
                    .put("end", line.endMs)
                    .put("text", line.text)
                    .put("bg", line.isBackground)
                    .put("words", wordsArr)
            )
        }
        val root = JSONObject()
            .put("source", lyrics.source.name)
            .put("plainText", lyrics.plainText)
            .put("lines", linesArr)
        file.writeText(root.toString())
    }

    private fun loadIndex() {
        if (!indexFile.exists()) {
            _tracks.value = emptyList()
            return
        }
        runCatching {
            val arr = JSONArray(indexFile.readText())
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val audioPath = o.optString("audioPath")
                    if (audioPath.isBlank() || !File(audioPath).exists()) continue
                    add(
                        OfflineTrack(
                            id = o.optString("id"),
                            url = o.optString("url"),
                            title = o.optString("title"),
                            artist = o.optString("artist"),
                            durationSeconds = o.optLong("durationSeconds"),
                            audioPath = audioPath,
                            artworkPath = o.optString("artworkPath").takeIf { it.isNotBlank() && it != "null" },
                            lyricsPath = o.optString("lyricsPath").takeIf { it.isNotBlank() && it != "null" },
                            sizeBytes = o.optLong("sizeBytes", File(audioPath).length()),
                            downloadedAtMs = o.optLong("downloadedAtMs")
                        )
                    )
                }
            }
            _tracks.value = list
        }.onFailure {
            _tracks.value = emptyList()
        }
    }

    private fun saveIndex() {
        val arr = JSONArray()
        _tracks.value.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("url", t.url)
                    .put("title", t.title)
                    .put("artist", t.artist)
                    .put("durationSeconds", t.durationSeconds)
                    .put("audioPath", t.audioPath)
                    .put("artworkPath", t.artworkPath)
                    .put("lyricsPath", t.lyricsPath)
                    .put("sizeBytes", t.sizeBytes)
                    .put("downloadedAtMs", t.downloadedAtMs)
            )
        }
        runCatching {
            indexFile.writeText(arr.toString())
        }
    }

    private fun hashUrl(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}
