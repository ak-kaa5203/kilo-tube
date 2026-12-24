package com.kilotube.app.data

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import java.io.IOException
import kotlin.math.min

/**
 * Splits unbounded YouTube /videoplayback requests into 9.5 MB ranged chunks while
 * presenting the full stream length (`clen`) transparently to Media3 ExoPlayer.
 * This defeats googlevideo.com open-ended throttling, eliminates mid-stream buffering,
 * and drastically reduces HTTP 403 / Source error disconnects.
 */
@OptIn(UnstableApi::class)
class YoutubeChunkedDataSource(
    private val delegate: OkHttpDataSource
) : DataSource {

    private var originalSpec: DataSpec? = null
    private var currentUri: Uri? = null
    private var isVideoPlayback: Boolean = false
    private var totalLength: Long = C.LENGTH_UNSET.toLong()
    private var nextChunkStart: Long = 0L
    private var bytesRemainingInStream: Long = C.LENGTH_UNSET.toLong()
    private var bytesRemainingInChunk: Long = 0L
    private var chunkOpened: Boolean = false

    override fun addTransferListener(transferListener: TransferListener) {
        delegate.addTransferListener(transferListener)
    }

    @Throws(IOException::class)
    override fun open(dataSpec: DataSpec): Long {
        originalSpec = dataSpec
        currentUri = dataSpec.uri
        val path = dataSpec.uri.path.orEmpty()
        isVideoPlayback = path.startsWith("/videoplayback")

        // Non-videoplayback requests (HLS live manifests/segments, local files, etc.) pass straight through
        if (!isVideoPlayback) {
            return delegate.open(dataSpec).also { chunkOpened = true }
        }

        val clen = dataSpec.uri.getQueryParameter("clen")?.toLongOrNull()
        totalLength = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.position + dataSpec.length
            clen != null && clen > 0L -> clen
            else -> C.LENGTH_UNSET.toLong()
        }

        nextChunkStart = dataSpec.position
        bytesRemainingInStream = if (totalLength != C.LENGTH_UNSET.toLong()) {
            (totalLength - dataSpec.position).coerceAtLeast(0L)
        } else {
            C.LENGTH_UNSET.toLong()
        }

        openNextChunk()
        return bytesRemainingInStream
    }

    @Throws(IOException::class)
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (!isVideoPlayback) {
            return delegate.read(buffer, offset, length)
        }
        if (length == 0) return 0
        if (bytesRemainingInStream == 0L) return C.RESULT_END_OF_INPUT

        val readResult = delegate.read(buffer, offset, length)
        if (readResult == C.RESULT_END_OF_INPUT) {
            // Reached end of current chunk -> seamlessly open the next chunk if more data remains
            if (bytesRemainingInStream == C.LENGTH_UNSET.toLong() || bytesRemainingInStream > 0L) {
                safeCloseDelegate()
                val opened = openNextChunk()
                if (!opened) return C.RESULT_END_OF_INPUT
                return delegate.read(buffer, offset, length)
            }
            return C.RESULT_END_OF_INPUT
        }

        if (readResult > 0) {
            nextChunkStart += readResult
            if (bytesRemainingInStream != C.LENGTH_UNSET.toLong()) {
                bytesRemainingInStream = (bytesRemainingInStream - readResult).coerceAtLeast(0L)
            }
            if (bytesRemainingInChunk != C.LENGTH_UNSET.toLong()) {
                bytesRemainingInChunk = (bytesRemainingInChunk - readResult).coerceAtLeast(0L)
            }
        }
        return readResult
    }

    override fun getUri(): Uri? = delegate.uri ?: currentUri

    override fun getResponseHeaders(): Map<String, List<String>> = delegate.responseHeaders

    @Throws(IOException::class)
    override fun close() {
        safeCloseDelegate()
        originalSpec = null
        currentUri = null
    }

    @Throws(IOException::class)
    private fun openNextChunk(): Boolean {
        val base = originalSpec ?: return false
        if (bytesRemainingInStream == 0L) return false

        val chunkSize = if (bytesRemainingInStream != C.LENGTH_UNSET.toLong()) {
            min(CHUNK_SIZE_BYTES, bytesRemainingInStream)
        } else {
            CHUNK_SIZE_BYTES
        }
        if (chunkSize <= 0L) return false

        val chunkSpec = base.buildUpon()
            .setPosition(nextChunkStart)
            .setLength(chunkSize)
            .build()

        var lastError: IOException? = null
        for (attempt in 0..1) {
            try {
                val openedLen = delegate.open(chunkSpec)
                chunkOpened = true
                bytesRemainingInChunk = openedLen
                if (openedLen == 0L) {
                    bytesRemainingInStream = 0L
                    return false
                }
                return true
            } catch (e: IOException) {
                lastError = e
                safeCloseDelegate()
                if (attempt == 1) throw e
            }
        }
        throw lastError ?: IOException("Failed to open videoplayback chunk")
    }

    private fun safeCloseDelegate() {
        if (chunkOpened) {
            chunkOpened = false
            runCatching { delegate.close() }
        }
    }

    class Factory(
        private val okHttpFactory: OkHttpDataSource.Factory
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            return YoutubeChunkedDataSource(okHttpFactory.createDataSource())
        }
    }

    companion object {
        // 9.5 MB matches YouTube's sweet spot for fast, unthrottled videoplayback fetches
        private const val CHUNK_SIZE_BYTES = 9L * 1024L * 1024L + 512L * 1024L
    }
}
