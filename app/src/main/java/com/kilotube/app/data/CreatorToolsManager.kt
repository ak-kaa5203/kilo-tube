package com.kilotube.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicInteger

data class CreatorTaskStatus(
    val isActive: Boolean = false,
    val label: String = "",
    val progressPercent: Int = 0,
    val message: String? = null
)

/**
 * Lightweight Content Creator suite built entirely on Android OS APIs (zero FFmpeg bloat):
 * - Ranged resumable Download Manager (Video MP4 muxed/adaptive HD or Audio M4A)
 * - Lossless In/Out MP4 Clip Trimmer via MediaExtractor + MediaMuxer
 * - High-res Thumbnail PNG saver into Pictures/FekaTube/
 * - Timestamp share link builder (youtu.be/<id>?t=<sec>)
 */
object CreatorToolsManager {
    private const val CHANNEL_ID = "fekatube_downloads"
    private const val CHUNK_BYTES = 3L * 1024L * 1024L
    private val notifCounter = AtomicInteger(4000)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow(CreatorTaskStatus())
    val status: StateFlow<CreatorTaskStatus> = _status.asStateFlow()

    fun sanitizeFileName(raw: String, maxLen: Int = 48): String {
        return raw.replace(Regex("[^a-zA-Z0-9._\\- ]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(maxLen)
            .ifBlank { "fekatube_media" }
    }

    fun formatMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val m = totalSec / 60L
        val s = totalSec % 60L
        return "%02d:%02d".format(m, s)
    }

    fun buildTimestampUrl(url: String, positionMs: Long): String {
        val vid = YouTubeExtrasApi.extractVideoId(url) ?: return url
        val sec = (positionMs / 1000L).coerceAtLeast(0L)
        return if (sec > 0L) "https://youtu.be/$vid?t=$sec" else "https://youtu.be/$vid"
    }

    fun startDownload(
        context: Context,
        title: String,
        option: VideoStreamOption,
        audioUrl: String?,
        audioOnly: Boolean = false
    ) {
        val appCtx = context.applicationContext
        val notifId = notifCounter.incrementAndGet()
        ensureChannel(appCtx)
        val safeTitle = sanitizeFileName(title)
        val tag = if (audioOnly) "AUDIO" else "${option.height}p"
        val ext = if (audioOnly) "m4a" else "mp4"
        val mime = if (audioOnly) "audio/mp4" else "video/mp4"
        val outName = "${safeTitle}_${tag}.$ext"

        scope.launch {
            val cacheDir = File(appCtx.cacheDir, "creator_tmp").apply { mkdirs() }
            val tempFiles = mutableListOf<File>()
            try {
                updateProgress(appCtx, notifId, "Mengunduh $title", 2, outName)

                val finalFile = if (audioOnly) {
                    val targetUrl = audioUrl ?: option.videoUrl
                    val audioTmp = File(cacheDir, "a_$notifId.m4a").also { tempFiles.add(it) }
                    downloadRangedToFile(targetUrl, audioTmp) { pct ->
                        updateProgress(appCtx, notifId, "Mengunduh Audio ($pct%)", pct, outName)
                    }
                    audioTmp
                } else if (option.isMuxed || audioUrl.isNullOrBlank()) {
                    val vTmp = File(cacheDir, "v_$notifId.mp4").also { tempFiles.add(it) }
                    downloadRangedToFile(option.videoUrl, vTmp) { pct ->
                        updateProgress(appCtx, notifId, "Mengunduh $tag ($pct%)", pct, outName)
                    }
                    vTmp
                } else {
                    val vTmp = File(cacheDir, "v_$notifId.mp4").also { tempFiles.add(it) }
                    val aTmp = File(cacheDir, "a_$notifId.m4a").also { tempFiles.add(it) }
                    val muxTmp = File(cacheDir, "m_$notifId.mp4").also { tempFiles.add(it) }
                    downloadRangedToFile(option.videoUrl, vTmp) { pct ->
                        updateProgress(appCtx, notifId, "Mengunduh Video $tag ($pct%)", (pct * 0.7f).toInt(), outName)
                    }
                    downloadRangedToFile(audioUrl, aTmp) { pct ->
                        updateProgress(appCtx, notifId, "Mengunduh Audio ($pct%)", 70 + (pct * 0.2f).toInt(), outName)
                    }
                    updateProgress(appCtx, notifId, "Menggabungkan Video + Audio...", 92, outName)
                    muxOrTrimMp4(videoFile = vTmp, audioFile = aTmp, outputFile = muxTmp, startUs = -1L, endUs = -1L)
                    muxTmp
                }

                saveToDownloads(appCtx, finalFile, outName, mime)
                completeNotification(appCtx, notifId, "Selesai diunduh", "Downloads/FekaTube/$outName")
                _status.value = CreatorTaskStatus(false, "Selesai!", 100, "Tersimpan di Downloads/FekaTube/$outName")
            } catch (e: Exception) {
                completeNotification(appCtx, notifId, "Gagal mengunduh", e.localizedMessage ?: "Terjadi kesalahan")
                _status.value = CreatorTaskStatus(false, "Gagal", 0, e.localizedMessage ?: "Gagal mengunduh")
            } finally {
                tempFiles.forEach { runCatching { it.delete() } }
            }
        }
    }

    fun startExportClip(
        context: Context,
        title: String,
        option: VideoStreamOption,
        audioUrl: String?,
        startMs: Long,
        endMs: Long
    ) {
        val appCtx = context.applicationContext
        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = endMs.coerceAtLeast(safeStart + 1000L)
        val notifId = notifCounter.incrementAndGet()
        ensureChannel(appCtx)
        val safeTitle = sanitizeFileName(title, 36)
        val outName = "CLIP_${safeTitle}_${formatMs(safeStart).replace(':', 'm')}s-${formatMs(safeEnd).replace(':', 'm')}s.mp4"

        scope.launch {
            val cacheDir = File(appCtx.cacheDir, "creator_tmp").apply { mkdirs() }
            val tempFiles = mutableListOf<File>()
            try {
                val vTmp = File(cacheDir, "cv_$notifId.mp4").also { tempFiles.add(it) }
                val aTmp = if (!option.isMuxed && !audioUrl.isNullOrBlank()) {
                    File(cacheDir, "ca_$notifId.m4a").also { tempFiles.add(it) }
                } else null
                val outTmp = File(cacheDir, "co_$notifId.mp4").also { tempFiles.add(it) }

                updateProgress(appCtx, notifId, "Menyiapkan klip...", 5, outName)
                downloadRangedToFile(option.videoUrl, vTmp) { pct ->
                    updateProgress(appCtx, notifId, "Unduh sumber video ($pct%)", (pct * 0.65f).toInt(), outName)
                }
                if (aTmp != null && !audioUrl.isNullOrBlank()) {
                    downloadRangedToFile(audioUrl, aTmp) { pct ->
                        updateProgress(appCtx, notifId, "Unduh audio ($pct%)", 65 + (pct * 0.2f).toInt(), outName)
                    }
                }
                updateProgress(appCtx, notifId, "Memotong klip ${formatMs(safeStart)}–${formatMs(safeEnd)}...", 88, outName)
                muxOrTrimMp4(
                    videoFile = vTmp,
                    audioFile = aTmp,
                    outputFile = outTmp,
                    startUs = safeStart * 1000L,
                    endUs = safeEnd * 1000L
                )

                saveToDownloads(appCtx, outTmp, outName, "video/mp4")
                completeNotification(appCtx, notifId, "Klip siap!", "Downloads/FekaTube/$outName")
                _status.value = CreatorTaskStatus(false, "Klip selesai!", 100, "Tersimpan: $outName")
            } catch (e: Exception) {
                completeNotification(appCtx, notifId, "Gagal membuat klip", e.localizedMessage ?: "Coba resolusi 360p/muxed")
                _status.value = CreatorTaskStatus(false, "Gagal klip", 0, e.localizedMessage ?: "Gagal memotong klip")
            } finally {
                tempFiles.forEach { runCatching { it.delete() } }
            }
        }
    }

    suspend fun saveThumbnailImage(context: Context, title: String, thumbnailUrl: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(thumbnailUrl).build()
                val bytes = OkHttpDownloader.sharedClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    resp.body?.bytes() ?: error("Empty image")
                }
                val fileName = "${sanitizeFileName(title, 40)}_thumb.jpg"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FekaTube")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("MediaStore gagal")
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("OutputStream gagal")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                } else {
                    val dir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        "FekaTube"
                    ).apply { mkdirs() }
                    File(dir, fileName).writeBytes(bytes)
                }
                "Pictures/FekaTube/$fileName"
            }
        }

    private fun downloadRangedToFile(url: String, dest: File, onProgress: (Int) -> Unit) {
        val client = OkHttpDownloader.playbackClient
        val clen = runCatching { Uri.parse(url).getQueryParameter("clen")?.toLongOrNull() }.getOrNull() ?: -1L
        var offset = 0L

        FileOutputStream(dest).use { out ->
            while (true) {
                val reqBuilder = Request.Builder().url(url)
                if (clen > 0L) {
                    val end = minOf(offset + CHUNK_BYTES - 1L, clen - 1L)
                    if (offset > end) break
                    reqBuilder.header("Range", "bytes=$offset-$end")
                }
                val bytesRead = client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        if (resp.code == 416 && offset > 0L) return@use 0L
                        error("HTTP ${resp.code}")
                    }
                    val stream = resp.body?.byteStream() ?: error("Empty body")
                    val buf = ByteArray(64 * 1024)
                    var count = 0L
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        count += n
                    }
                    count
                }
                if (bytesRead <= 0L) break
                offset += bytesRead
                if (clen > 0L) {
                    onProgress(((offset * 100L) / clen).toInt().coerceIn(0, 100))
                    if (offset >= clen) break
                } else {
                    break
                }
            }
        }
    }

    /**
     * Lossless MediaExtractor + MediaMuxer cutter/muxer.
     * Supports muxing separate video+audio AND trimming exact [startUs..endUs] ranges without re-encoding!
     */
    private fun muxOrTrimMp4(
        videoFile: File,
        audioFile: File?,
        outputFile: File,
        startUs: Long,
        endUs: Long
    ) {
        val vExtractor = MediaExtractor()
        val aExtractor = if (audioFile != null && audioFile.exists()) MediaExtractor() else null
        var muxer: MediaMuxer? = null

        try {
            vExtractor.setDataSource(videoFile.absolutePath)
            var vTrackIdx = -1
            var vFormat: MediaFormat? = null
            for (i in 0 until vExtractor.trackCount) {
                val fmt = vExtractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    vTrackIdx = i
                    vFormat = fmt
                    break
                }
            }
            if (vTrackIdx < 0 || vFormat == null) error("Track video tidak ditemukan")
            vExtractor.selectTrack(vTrackIdx)

            // If muxed single file (audioFile == null), also copy its internal audio track
            var internalAudioIdx = -1
            var internalAudioFmt: MediaFormat? = null
            if (aExtractor == null) {
                for (i in 0 until vExtractor.trackCount) {
                    val fmt = vExtractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        internalAudioIdx = i
                        internalAudioFmt = fmt
                        break
                    }
                }
            }

            var aTrackIdx = -1
            var aFormat: MediaFormat? = null
            if (aExtractor != null && audioFile != null) {
                aExtractor.setDataSource(audioFile.absolutePath)
                for (i in 0 until aExtractor.trackCount) {
                    val fmt = aExtractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        aTrackIdx = i
                        aFormat = fmt
                        break
                    }
                }
                if (aTrackIdx >= 0) aExtractor.selectTrack(aTrackIdx)
            }

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxVTrack = muxer.addTrack(vFormat)
            val muxATrack = when {
                aFormat != null && aTrackIdx >= 0 -> runCatching { muxer.addTrack(aFormat) }.getOrDefault(-1)
                internalAudioFmt != null && internalAudioIdx >= 0 -> runCatching { muxer.addTrack(internalAudioFmt) }.getOrDefault(-1)
                else -> -1
            }
            muxer.start()

            val buffer = ByteBuffer.allocate(1024 * 1024)
            val info = MediaCodec.BufferInfo()

            if (startUs > 0L) {
                vExtractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }
            val actualStartUs = if (startUs > 0L) vExtractor.sampleTime.coerceAtLeast(0L) else 0L

            // Copy video samples
            while (true) {
                val sampleSize = vExtractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val sampleTime = vExtractor.sampleTime
                if (endUs > 0L && sampleTime > endUs) break
                if (sampleTime >= actualStartUs) {
                    info.offset = 0
                    info.size = sampleSize
                    info.presentationTimeUs = (sampleTime - actualStartUs).coerceAtLeast(0L)
                    info.flags = if ((vExtractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    muxer.writeSampleData(muxVTrack, buffer, info)
                }
                vExtractor.advance()
            }

            // Copy external audio track if available
            if (aExtractor != null && muxATrack >= 0) {
                if (actualStartUs > 0L) {
                    aExtractor.seekTo(actualStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                }
                while (true) {
                    val sampleSize = aExtractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val sampleTime = aExtractor.sampleTime
                    if (endUs > 0L && sampleTime > endUs) break
                    if (sampleTime >= actualStartUs) {
                        info.offset = 0
                        info.size = sampleSize
                        info.presentationTimeUs = (sampleTime - actualStartUs).coerceAtLeast(0L)
                        info.flags = 0
                        muxer.writeSampleData(muxATrack, buffer, info)
                    }
                    aExtractor.advance()
                }
            } else if (internalAudioIdx >= 0 && muxATrack >= 0) {
                val internalAudioExt = MediaExtractor()
                try {
                    internalAudioExt.setDataSource(videoFile.absolutePath)
                    internalAudioExt.selectTrack(internalAudioIdx)
                    if (actualStartUs > 0L) {
                        internalAudioExt.seekTo(actualStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    }
                    while (true) {
                        val sampleSize = internalAudioExt.readSampleData(buffer, 0)
                        if (sampleSize < 0) break
                        val sampleTime = internalAudioExt.sampleTime
                        if (endUs > 0L && sampleTime > endUs) break
                        if (sampleTime >= actualStartUs) {
                            info.offset = 0
                            info.size = sampleSize
                            info.presentationTimeUs = (sampleTime - actualStartUs).coerceAtLeast(0L)
                            info.flags = 0
                            muxer.writeSampleData(muxATrack, buffer, info)
                        }
                        internalAudioExt.advance()
                    }
                } finally {
                    internalAudioExt.release()
                }
            }
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { vExtractor.release() }
            runCatching { aExtractor?.release() }
        }
    }

    private fun saveToDownloads(context: Context, sourceFile: File, displayName: String, mimeType: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FekaTube")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore Downloads gagal")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { inp -> inp.copyTo(out) }
            } ?: error("OutputStream gagal")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "FekaTube"
            ).apply { mkdirs() }
            sourceFile.copyTo(File(dir, displayName), overwrite = true)
        }
    }

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "FekaTube Downloads & Clips", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun updateProgress(context: Context, notifId: Int, title: String, pct: Int, text: String) {
        _status.value = CreatorTaskStatus(isActive = true, label = title, progressPercent = pct, message = text)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setProgress(100, pct.coerceIn(0, 100), false)
            .build()
        runCatching { nm.notify(notifId, notif) }
    }

    private fun completeNotification(context: Context, notifId: Int, title: String, text: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(notifId, notif) }
    }
}
