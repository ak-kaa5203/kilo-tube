package com.kilotube.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.util.Locale

object YouTubeRepository {
    private val service = ServiceList.YouTube

    suspend fun getTrending(): Result<List<VideoCardItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val kioskList = service.kioskList
            val defaultKioskId = kioskList.defaultKioskId
            val extractor = kioskList.getExtractorById(defaultKioskId, null)
            extractor.fetchPage()
            val info = KioskInfo.getInfo(extractor)
            val items = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filterNot { it.isShortFormContent }
                .map { it.toCardItem() }
            if (items.isNotEmpty()) items else searchVideosSync("musik indonesia terbaru")
        }.recoverCatching {
            searchVideosSync("trending indonesia")
        }
    }

    suspend fun searchVideos(query: String): Result<List<VideoCardItem>> = withContext(Dispatchers.IO) {
        runCatching {
            searchVideosSync(query)
        }
    }

    private fun searchVideosSync(query: String): List<VideoCardItem> {
        val searchHandler = service.searchQHFactory.fromQuery(
            query,
            listOf("videos"),
            ""
        )
        val extractor = service.getSearchExtractor(searchHandler)
        extractor.fetchPage()
        val info = SearchInfo.getInfo(extractor)
        return info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .map { it.toCardItem() }
    }

    suspend fun getVideoDetail(videoUrl: String): Result<VideoDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val info = StreamInfo.getInfo(service, videoUrl)
            val isLive = info.streamType == StreamType.LIVE_STREAM ||
                info.streamType == StreamType.AUDIO_LIVE_STREAM

            val bestAudio = info.audioStreams
                .filter { it.isUrl && !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.AudioStream> {
                        it.format?.suffix.equals("m4a", ignoreCase = true)
                    }.thenByDescending { it.averageBitrate }
                )
                .firstOrNull()

            val options = mutableListOf<VideoStreamOption>()

            // Adaptive video-only streams paired with best audio (supports 1080p, 1440p, 4K)
            if (bestAudio != null) {
                val adaptive = info.videoOnlyStreams
                    .filter { it.isUrl && !it.content.isNullOrBlank() && it.height > 0 }
                    .sortedWith(
                        compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> { it.height }
                            .thenByDescending { it.fps }
                            .thenByDescending {
                                it.format?.suffix.equals("mp4", ignoreCase = true)
                            }
                    )
                val seenLabels = mutableSetOf<String>()
                for (vs in adaptive) {
                    val fpsSuffix = if (vs.fps > 30) "${vs.fps}" else ""
                    val label = "${vs.height}p$fpsSuffix"
                    if (seenLabels.add(label)) {
                        options.add(
                            VideoStreamOption(
                                label = label,
                                height = vs.height,
                                fps = vs.fps,
                                videoUrl = vs.content,
                                audioUrl = bestAudio.content,
                                isMuxed = false
                            )
                        )
                    }
                }
            }

            // Fallback muxed streams (usually 360p/720p)
            val muxed = info.videoStreams
                .filter { it.isUrl && !it.content.isNullOrBlank() }
                .sortedByDescending { it.height }
            for (vs in muxed) {
                val label = "${vs.height}p (muxed)"
                options.add(
                    VideoStreamOption(
                        label = label,
                        height = vs.height,
                        fps = vs.fps,
                        videoUrl = vs.content,
                        audioUrl = null,
                        isMuxed = true
                    )
                )
            }

            val related = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filterNot { it.isShortFormContent }
                .map { it.toCardItem() }

            VideoDetail(
                url = info.url,
                title = info.name,
                uploaderName = info.uploaderName,
                uploaderAvatarUrl = bestImageUrl(info.uploaderAvatars),
                subscriberCount = info.uploaderSubscriberCount,
                viewCount = info.viewCount,
                likeCount = info.likeCount,
                uploadDate = info.textualUploadDate,
                description = info.description?.content.orEmpty(),
                durationSeconds = info.duration,
                isLive = isLive,
                hlsUrl = info.hlsUrl?.takeIf { it.isNotBlank() },
                dashMpdUrl = info.dashMpdUrl?.takeIf { it.isNotBlank() },
                streamOptions = options.sortedByDescending { it.height },
                relatedVideos = related
            )
        }
    }

    private fun StreamInfoItem.toCardItem(): VideoCardItem = VideoCardItem(
        url = url,
        title = name,
        uploaderName = uploaderName ?: "Unknown",
        uploaderAvatarUrl = bestImageUrl(uploaderAvatars),
        thumbnailUrl = bestImageUrl(thumbnails),
        durationSeconds = duration,
        viewCount = viewCount,
        uploadDate = textualUploadDate,
        isLive = streamType == StreamType.LIVE_STREAM
    )

    private fun bestImageUrl(images: List<Image>?): String? {
        if (images.isNullOrEmpty()) return null
        return images.maxByOrNull { it.width }?.url ?: images.firstOrNull()?.url
    }
}

fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return ""
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

fun formatCount(count: Long): String {
    if (count < 0) return ""
    return when {
        count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0)
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }
}
