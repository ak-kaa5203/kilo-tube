package com.kilotube.app.data

import androidx.core.text.HtmlCompat
import androidx.media3.common.MimeTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.Description
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.util.Locale

data class PagedVideos(
    val items: List<VideoCardItem>,
    val nextPage: Page?
)

object YouTubeRepository {
    private val service = ServiceList.YouTube

    suspend fun getTrendingPaged(nextPage: Page? = null): Result<PagedVideos> =
        withContext(Dispatchers.IO) {
            runCatching {
                val kioskList = service.kioskList
                // Avoid YouTube's "Live" kiosk (which NewPipe v0.27 uses as defaultKioskId after Trending retired!)
                val nonLiveKioskId = kioskList.availableKiosks
                    .firstOrNull { id -> !id.contains("live", ignoreCase = true) && !id.contains("shorts", ignoreCase = true) }
                    ?: "Trending"
                if (nextPage == null) {
                    val items = runCatching {
                        val extractor = kioskList.getExtractorById(nonLiveKioskId, null)
                        extractor.fetchPage()
                        val info = KioskInfo.getInfo(extractor)
                        info.relatedItems
                            .filterIsInstance<StreamInfoItem>()
                            .filterNot { it.isShortFormContent }
                            .map { it.toCardItem() }
                            .filterNot { it.isLive }
                            .let { list -> return@runCatching PagedVideos(items = list, nextPage = info.nextPage) }
                    }.getOrNull()
                    if (items != null && items.items.isNotEmpty()) {
                        items
                    } else {
                        val fallback = searchVideosSyncPaged("trending indonesia hari ini", null)
                        val nonLive = fallback.items.filterNot { it.isLive }
                            .sortedByDescending { it.viewCount }
                        PagedVideos(items = nonLive.ifEmpty { fallback.items }, nextPage = fallback.nextPage)
                    }
                } else {
                    val handler = kioskList.getListLinkHandlerFactoryByType(nonLiveKioskId)
                        .fromId(nonLiveKioskId)
                    val more = KioskInfo.getMoreItems(service, handler.url, nextPage)
                    PagedVideos(
                        items = more.items
                            .filterNot { it.isShortFormContent }
                            .map { it.toCardItem() }
                            .filterNot { it.isLive },
                        nextPage = more.nextPage
                    )
                }
            }.recoverCatching {
                if (nextPage == null) {
                    val fallback = searchVideosSyncPaged("trending indonesia hari ini", null)
                    val nonLive = fallback.items.filterNot { it.isLive }
                        .sortedByDescending { it.viewCount }
                    PagedVideos(items = nonLive.ifEmpty { fallback.items }, nextPage = fallback.nextPage)
                } else throw it
            }
        }

    suspend fun searchVideosPaged(query: String, nextPage: Page? = null): Result<PagedVideos> =
        withContext(Dispatchers.IO) {
            runCatching {
                searchVideosSyncPaged(query, nextPage)
            }
        }

    private fun searchVideosSyncPaged(query: String, nextPage: Page?): PagedVideos {
        val searchHandler = service.searchQHFactory.fromQuery(
            query,
            listOf("videos"),
            ""
        )
        return if (nextPage == null) {
            val extractor = service.getSearchExtractor(searchHandler)
            extractor.fetchPage()
            val info = SearchInfo.getInfo(extractor)
            PagedVideos(
                items = info.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .map { it.toCardItem() },
                nextPage = info.nextPage
            )
        } else {
            val more = SearchInfo.getMoreItems(service, searchHandler, nextPage)
            PagedVideos(
                items = more.items
                    .filterIsInstance<StreamInfoItem>()
                    .map { it.toCardItem() },
                nextPage = more.nextPage
            )
        }
    }

    suspend fun searchVideos(query: String): Result<List<VideoCardItem>> =
        searchVideosPaged(query, null).map { it.items }

    suspend fun getVideoDetail(videoUrl: String): Result<VideoDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val info = StreamInfo.getInfo(service, videoUrl)
            val isLive = info.streamType == StreamType.LIVE_STREAM ||
                info.streamType == StreamType.AUDIO_LIVE_STREAM

            val validAudio = info.audioStreams
                .filter { it.isUrl && !it.content.isNullOrBlank() }
                .sortedWith(
                    compareByDescending<AudioStream> { audioTrackPriority(it) }
                        .thenByDescending { it.format?.suffix.equals("m4a", ignoreCase = true) }
                        .thenByDescending { it.averageBitrate }
                )

            // Always pick ORIGINAL (base video) audio track first, never auto-dubbed!
            val bestAudio = validAudio.firstOrNull()
            val hasExplicitOriginal = validAudio.any { isExplicitOriginalAudio(it) }

            val audioTracks = validAudio
                .groupBy {
                    val baseId = it.audioTrackId ?: it.audioLocale?.toLanguageTag() ?: "default"
                    val roleKey = if (isDubbedAudio(it)) "dub" else if (isExplicitOriginalAudio(it)) "orig" else "std"
                    "$baseId|$roleKey"
                }
                .values
                .mapNotNull { group ->
                    val pick = group.firstOrNull() ?: return@mapNotNull null
                    val rawLabel = pick.audioTrackName?.takeIf { it.isNotBlank() }
                        ?: pick.audioLocale?.getDisplayLanguage(Locale.forLanguageTag("id"))
                            ?.takeIf { it.isNotBlank() }
                        ?: "Audio Asli"
                    val isDub = isDubbedAudio(pick)
                    val isOrig = !isDub && (
                        isExplicitOriginalAudio(pick) ||
                            (pick.audioTrackType == null && !hasExplicitOriginal && !isDescriptiveAudio(pick))
                        )
                    val finalLabel = when {
                        isOrig && !rawLabel.contains("asli", ignoreCase = true) && !rawLabel.contains("original", ignoreCase = true) ->
                            "$rawLabel (Asli)"
                        isDub && !rawLabel.contains("dub", ignoreCase = true) -> "$rawLabel (Dubbing)"
                        else -> rawLabel
                    }
                    AudioTrackOption(
                        id = pick.audioTrackId ?: rawLabel,
                        label = finalLabel,
                        url = pick.content,
                        isOriginal = isOrig,
                        languageTag = pick.audioLocale?.toLanguageTag()?.takeIf { it.isNotBlank() },
                        isDubbed = isDub
                    )
                }
                .sortedWith(
                    compareByDescending<AudioTrackOption> { it.isOriginal }
                        .thenBy { it.isDubbed }
                )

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
                                isMuxed = false,
                                width = vs.width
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
                        isMuxed = true,
                        width = vs.width
                    )
                )
            }

            // Extract subtitle/CC streams (preferring manual over auto-generated)
            val subtitles = info.subtitles
                .filter { it.isUrl && !it.content.isNullOrBlank() }
                .map { sub ->
                    val ext = sub.extension?.lowercase().orEmpty()
                    val mime = when {
                        ext.contains("ttml") -> MimeTypes.APPLICATION_TTML
                        ext.contains("srt") -> MimeTypes.APPLICATION_SUBRIP
                        else -> MimeTypes.TEXT_VTT
                    }
                    val baseName = sub.displayLanguageName?.takeIf { it.isNotBlank() }
                        ?: sub.languageTag.orEmpty()
                    val label = if (sub.isAutoGenerated) "$baseName (Otomatis)" else baseName
                    SubtitleOption(
                        label = label.ifBlank { "CC" },
                        languageTag = sub.languageTag.orEmpty().ifBlank { "und" },
                        url = sub.content,
                        mimeType = mime,
                        isAutoGenerated = sub.isAutoGenerated
                    )
                }
                .distinctBy { "${it.languageTag}-${it.isAutoGenerated}" }
                .sortedWith(
                    compareBy<SubtitleOption> { it.isAutoGenerated }
                        .thenByDescending { it.languageTag.startsWith("id") || it.languageTag.startsWith("en") }
                        .thenBy { it.label }
                )

            val chapters = runCatching {
                info.streamSegments
                    .filter { !it.title.isNullOrBlank() && it.startTimeSeconds >= 0 }
                    .map { seg ->
                        VideoChapter(
                            title = seg.title.trim(),
                            startMs = seg.startTimeSeconds * 1000L,
                            thumbnailUrl = seg.previewUrl?.takeIf { it.isNotBlank() }
                        )
                    }
                    .sortedBy { it.startMs }
            }.getOrDefault(emptyList())

            val related = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filterNot { it.isShortFormContent }
                .map { it.toCardItem() }

            VideoDetail(
                url = info.url,
                videoId = YouTubeExtrasApi.extractVideoId(info.url),
                title = info.name,
                uploaderName = info.uploaderName,
                uploaderUrl = info.uploaderUrl?.takeIf { it.isNotBlank() },
                uploaderAvatarUrl = bestImageUrl(info.uploaderAvatars),
                subscriberCount = info.uploaderSubscriberCount,
                viewCount = info.viewCount,
                likeCount = info.likeCount,
                uploadDate = info.textualUploadDate,
                description = formatDescriptionText(info.description),
                durationSeconds = info.duration,
                isLive = isLive,
                hlsUrl = info.hlsUrl?.takeIf { it.isNotBlank() },
                dashMpdUrl = info.dashMpdUrl?.takeIf { it.isNotBlank() },
                streamOptions = options.sortedByDescending { it.height },
                audioTracks = audioTracks,
                subtitles = subtitles,
                chapters = chapters,
                relatedVideos = related
            )
        }
    }

    suspend fun getComments(videoUrl: String): Result<List<CommentItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val info = CommentsInfo.getInfo(service, videoUrl)
                if (info.isCommentsDisabled) return@runCatching emptyList()
                info.relatedItems
                    .filterIsInstance<CommentsInfoItem>()
                    .map { c ->
                        CommentItem(
                            id = c.commentId ?: "${c.uploaderName}-${c.hashCode()}",
                            authorName = c.uploaderName ?: "User",
                            authorUrl = c.uploaderUrl?.takeIf { it.isNotBlank() },
                            authorAvatarUrl = bestImageUrl(c.uploaderAvatars),
                            text = formatDescriptionText(c.commentText),
                            uploadDate = c.textualUploadDate,
                            likeText = c.textualLikeCount?.takeIf { it.isNotBlank() }
                                ?: if (c.likeCount > 0) formatCount(c.likeCount.toLong()) else "",
                            replyCount = c.replyCount,
                            isPinned = c.isPinned,
                            isHearted = c.isHeartedByUploader,
                            isChannelOwner = c.isChannelOwner
                        )
                    }
            }
        }

    suspend fun getChannelTabVideos(channelUrl: String, tabFilter: String): Result<List<VideoCardItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val info = ChannelInfo.getInfo(service, channelUrl)
                val targetTab = info.tabs.firstOrNull { tab ->
                    tab.contentFilters.any { it.equals(tabFilter, ignoreCase = true) }
                } ?: return@runCatching emptyList()
                val tabInfo = ChannelTabInfo.getInfo(service, targetTab)
                tabInfo.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .map { it.toCardItem() }
            }
        }

    suspend fun getChannelDetail(channelUrl: String): Result<ChannelDetail> =
        withContext(Dispatchers.IO) {
            runCatching {
                val info = ChannelInfo.getInfo(service, channelUrl)
                val videoTab = info.tabs.firstOrNull { tab ->
                    tab.contentFilters.any { it.equals("videos", ignoreCase = true) }
                } ?: info.tabs.firstOrNull()

                val videos = if (videoTab != null) {
                    runCatching {
                        val tabInfo = ChannelTabInfo.getInfo(service, videoTab)
                        tabInfo.relatedItems
                            .filterIsInstance<StreamInfoItem>()
                            .map { it.toCardItem() }
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }

                ChannelDetail(
                    url = info.url,
                    name = info.name ?: "Channel",
                    avatarUrl = bestImageUrl(info.avatars),
                    bannerUrl = bestImageUrl(info.banners),
                    subscriberCount = info.subscriberCount,
                    description = formatPlainText(info.description),
                    isVerified = info.isVerified,
                    videos = videos
                )
            }
        }

    private fun StreamInfoItem.toCardItem(): VideoCardItem = VideoCardItem(
        url = url,
        title = name,
        uploaderName = uploaderName ?: "Unknown",
        uploaderUrl = uploaderUrl?.takeIf { it.isNotBlank() },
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

    private fun isDubbedAudio(stream: AudioStream): Boolean {
        if (stream.audioTrackType == AudioTrackType.DUBBED) return true
        val name = stream.audioTrackName.orEmpty().lowercase()
        val id = stream.audioTrackId.orEmpty().lowercase()
        val url = stream.content.orEmpty().lowercase()
        return name.contains("dubbed") ||
            name.contains("auto-dub") ||
            name.contains("dubbing") ||
            id.contains("dub") ||
            url.contains("acont=dubbed")
    }

    private fun isDescriptiveAudio(stream: AudioStream): Boolean {
        if (stream.audioTrackType == AudioTrackType.DESCRIPTIVE) return true
        val name = stream.audioTrackName.orEmpty().lowercase()
        val url = stream.content.orEmpty().lowercase()
        return name.contains("descriptive") ||
            name.contains("audio description") ||
            url.contains("acont=descriptive")
    }

    private fun isExplicitOriginalAudio(stream: AudioStream): Boolean {
        if (isDubbedAudio(stream) || isDescriptiveAudio(stream)) return false
        if (stream.audioTrackType == AudioTrackType.ORIGINAL) return true
        val name = stream.audioTrackName.orEmpty().lowercase()
        val id = stream.audioTrackId.orEmpty().lowercase()
        val url = stream.content.orEmpty().lowercase()
        return name.contains("original") ||
            name.contains("asli") ||
            id.contains("original") ||
            url.contains("acont=original")
    }

    private fun audioTrackPriority(stream: AudioStream): Int = when {
        isExplicitOriginalAudio(stream) -> 100
        isDubbedAudio(stream) -> 10
        isDescriptiveAudio(stream) -> 5
        stream.audioTrackType == AudioTrackType.SECONDARY -> 30
        stream.audioTrackType == null -> 60
        else -> 20
    }

    private fun formatDescriptionText(description: Description?): String {
        if (description == null) return ""
        val raw = description.content.orEmpty()
        if (raw.isBlank()) return ""
        return formatPlainText(raw)
    }

    private fun formatPlainText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val stripped = if (raw.contains("<") || raw.contains("&")) {
            HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
        } else {
            raw
        }
        return stripped
            .replace('\u00A0', ' ')
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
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
