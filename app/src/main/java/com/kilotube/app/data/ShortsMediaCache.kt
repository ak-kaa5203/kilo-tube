package com.kilotube.app.data

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

/**
 * Process-scoped 64 MB LRU cache used exclusively by YouTube Shorts so the opening
 * ~1.5 MB of upcoming Shorts can be pre-warmed in the background for instant swipe playback.
 */
@OptIn(UnstableApi::class)
object ShortsMediaCache {
    private const val CACHE_DIR_NAME = "shorts_media_cache"
    private const val MAX_CACHE_BYTES = 64L * 1024L * 1024L
    private const val PREFETCH_VIDEO_BYTES = 1_536L * 1024L // 1.5 MB
    private const val PREFETCH_AUDIO_BYTES = 512L * 1024L   // 512 KB

    @Volatile
    private var cache: SimpleCache? = null

    private fun getOrCreateCache(context: Context): SimpleCache {
        return cache ?: synchronized(this) {
            cache ?: run {
                val dir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
                val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
                val dbProvider = StandaloneDatabaseProvider(context.applicationContext)
                SimpleCache(dir, evictor, dbProvider).also { cache = it }
            }
        }
    }

    fun createDataSourceFactory(context: Context): DataSource.Factory {
        val upstream = YoutubeChunkedDataSource.Factory(
            OkHttpDataSource.Factory(OkHttpDownloader.playbackClient)
        )
        return CacheDataSource.Factory()
            .setCache(getOrCreateCache(context))
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    suspend fun prefetchStreamHead(context: Context, detail: VideoDetail) =
        withContext(Dispatchers.IO) {
            val factory = createDataSourceFactory(context)
            val preferred = pickPreferredStream(detail) ?: return@withContext
            val audio = detail.audioTracks.firstOrNull { it.isOriginal }
                ?: detail.audioTracks.firstOrNull()
            val audioUrl = audio?.url ?: preferred.audioUrl

            runCatching {
                val videoUri = Uri.parse(preferred.videoUrl)
                val videoClen = videoUri.getQueryParameter("clen")?.toLongOrNull()
                val videoLen = if (videoClen != null && videoClen > 0L) {
                    minOf(PREFETCH_VIDEO_BYTES, videoClen)
                } else {
                    PREFETCH_VIDEO_BYTES
                }
                val videoSpec = DataSpec.Builder()
                    .setUri(videoUri)
                    .setPosition(0L)
                    .setLength(videoLen)
                    .build()
                val ds = factory.createDataSource() as CacheDataSource
                val writer = CacheWriter(ds, videoSpec, ByteArray(64 * 1024), null)
                runCancellableCacheWriter(writer)
            }

            if (!preferred.isMuxed && !audioUrl.isNullOrBlank()) {
                runCatching {
                    val audioUri = Uri.parse(audioUrl)
                    val audioClen = audioUri.getQueryParameter("clen")?.toLongOrNull()
                    val audioLen = if (audioClen != null && audioClen > 0L) {
                        minOf(PREFETCH_AUDIO_BYTES, audioClen)
                    } else {
                        PREFETCH_AUDIO_BYTES
                    }
                    val audioSpec = DataSpec.Builder()
                        .setUri(audioUri)
                        .setPosition(0L)
                        .setLength(audioLen)
                        .build()
                    val ds = factory.createDataSource() as CacheDataSource
                    val writer = CacheWriter(ds, audioSpec, ByteArray(32 * 1024), null)
                    runCancellableCacheWriter(writer)
                }
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun runCancellableCacheWriter(writer: CacheWriter) {
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { writer.cancel() }
            try {
                writer.cache()
            } finally {
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    fun pickPreferredStream(detail: VideoDetail): VideoStreamOption? {
        return detail.streamOptions.firstOrNull { !it.isMuxed && it.height in 480..720 }
            ?: detail.streamOptions.firstOrNull { !it.isMuxed && it.height in 360..1080 }
            ?: detail.streamOptions.firstOrNull { it.height <= 1080 }
            ?: detail.streamOptions.firstOrNull()
    }
}
