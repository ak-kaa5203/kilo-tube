package com.kilotube.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

data class MusicTrack(
    val url: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val durationSeconds: Long
)

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class TrackLyrics(
    val syncedLines: List<LyricLine>,
    val plainText: String?
)

data class ResolvedAudio(
    val audioUrl: String,
    val bitrateKbps: Int,
    val relatedTracks: List<MusicTrack>
)

object YouTubeMusicRepository {
    private val service = ServiceList.YouTube

    suspend fun searchSongs(query: String): Result<List<MusicTrack>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val handler = service.searchQHFactory.fromQuery(
                    query,
                    listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
                    ""
                )
                val extractor = service.getSearchExtractor(handler)
                extractor.fetchPage()
                val info = SearchInfo.getInfo(extractor)
                val songs = info.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .map { it.toMusicTrack() }
                if (songs.isNotEmpty()) songs else fallbackSearchSongs(query)
            }.recoverCatching {
                fallbackSearchSongs(query)
            }
        }

    private fun fallbackSearchSongs(query: String): List<MusicTrack> {
        val handler = service.searchQHFactory.fromQuery(
            "$query audio",
            listOf("videos"),
            ""
        )
        val extractor = service.getSearchExtractor(handler)
        extractor.fetchPage()
        val info = SearchInfo.getInfo(extractor)
        return info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .map { it.toMusicTrack() }
    }

    suspend fun resolveAudio(watchUrl: String): Result<ResolvedAudio> =
        withContext(Dispatchers.IO) {
            runCatching {
                val info = StreamInfo.getInfo(service, watchUrl)
                val bestAudio = info.audioStreams
                    .filter { it.isUrl && !it.content.isNullOrBlank() }
                    .sortedWith(
                        compareByDescending<AudioStream> {
                            it.format?.suffix.equals("m4a", ignoreCase = true)
                        }.thenByDescending { it.averageBitrate }
                    )
                    .firstOrNull()
                    ?: throw IllegalStateException("Stream audio tidak tersedia")

                val related = info.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .filterNot { it.isShortFormContent }
                    .map { it.toMusicTrack() }

                ResolvedAudio(
                    audioUrl = bestAudio.content,
                    bitrateKbps = bestAudio.averageBitrate,
                    relatedTracks = related
                )
            }
        }

    suspend fun fetchLyrics(track: MusicTrack): TrackLyrics? = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = track.title
                .replace(Regex("\\s*[\\[(](official|lyric|lyrics|audio|video|hd|4k|mv).*?[\\])]", RegexOption.IGNORE_CASE), "")
                .trim()
            val cleanArtist = track.artist
                .replace(" - Topic", "")
                .substringBefore(",")
                .substringBefore("&")
                .trim()

            val urlBuilder = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", cleanTitle.ifBlank { track.title })
                .addQueryParameter("artist_name", cleanArtist)
            if (track.durationSeconds > 0) {
                urlBuilder.addQueryParameter("duration", track.durationSeconds.toString())
            }

            val req = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", "KiloTube/0.3 (Android)")
                .build()

            OkHttpDownloader.sharedClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string().orEmpty())
                val synced = json.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
                val plain = json.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
                val lines = synced?.let { parseLrc(it) }.orEmpty()
                if (lines.isEmpty() && plain.isNullOrBlank()) null
                else TrackLyrics(syncedLines = lines, plainText = plain)
            }
        }.getOrNull()
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val pattern = Regex("^\\[(\\d{2}):(\\d{2})(?:\\.(\\d{1,3}))?]\\s*(.*)$")
        return lrc.lines().mapNotNull { raw ->
            val m = pattern.matchEntire(raw.trim()) ?: return@mapNotNull null
            val min = m.groupValues[1].toLongOrNull() ?: 0L
            val sec = m.groupValues[2].toLongOrNull() ?: 0L
            val fracStr = m.groupValues[3]
            val ms = when (fracStr.length) {
                0 -> 0L
                1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                else -> fracStr.take(3).toLongOrNull() ?: 0L
            }
            val text = m.groupValues[4].trim()
            if (text.isBlank()) null
            else LyricLine(timestampMs = min * 60_000L + sec * 1_000L + ms, text = text)
        }
    }

    private fun StreamInfoItem.toMusicTrack(): MusicTrack = MusicTrack(
        url = url,
        title = name,
        artist = (uploaderName ?: "Unknown").replace(" - Topic", ""),
        artworkUrl = bestImageUrl(thumbnails),
        durationSeconds = duration
    )

    private fun bestImageUrl(images: List<Image>?): String? {
        if (images.isNullOrEmpty()) return null
        return images.maxByOrNull { it.width }?.url ?: images.firstOrNull()?.url
    }
}
