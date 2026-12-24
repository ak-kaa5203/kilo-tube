package com.kilotube.app.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import kotlin.math.abs

data class MusicTrack(
    val url: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val durationSeconds: Long
)

data class LyricWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val trailingSpace: Boolean = true
)

data class LyricLine(
    val timestampMs: Long,
    val endMs: Long = 0L,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val isBackground: Boolean = false
)

enum class LyricsSource(val label: String) {
    BETTER_LYRICS_WORD("Better Lyrics • Word-by-word"),
    BETTER_LYRICS_LINE("Better Lyrics • Synced"),
    LRCLIB_SYNCED("LRCLIB • Synced"),
    LRCLIB_PLAIN("LRCLIB • Plain")
}

data class TrackLyrics(
    val syncedLines: List<LyricLine>,
    val plainText: String?,
    val source: LyricsSource = LyricsSource.LRCLIB_SYNCED
)

data class ResolvedAudio(
    val audioUrl: String,
    val bitrateKbps: Int,
    val relatedTracks: List<MusicTrack>
)

data class PagedMusic(
    val items: List<MusicTrack>,
    val nextPage: Page?
)

object YouTubeMusicRepository {
    private const val TAG = "KiloTubeLyrics"
    private val service = ServiceList.YouTube

    suspend fun searchSongsPaged(query: String, nextPage: Page? = null): Result<PagedMusic> =
        withContext(Dispatchers.IO) {
            runCatching {
                val handler = service.searchQHFactory.fromQuery(
                    query,
                    listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
                    ""
                )
                if (nextPage == null) {
                    val extractor = service.getSearchExtractor(handler)
                    extractor.fetchPage()
                    val info = SearchInfo.getInfo(extractor)
                    val songs = info.relatedItems
                        .filterIsInstance<StreamInfoItem>()
                        .map { it.toMusicTrack() }
                    if (songs.isNotEmpty()) {
                        PagedMusic(items = songs, nextPage = info.nextPage)
                    } else {
                        fallbackSearchSongsPaged(query, null)
                    }
                } else {
                    val more = SearchInfo.getMoreItems(service, handler, nextPage)
                    PagedMusic(
                        items = more.items
                            .filterIsInstance<StreamInfoItem>()
                            .map { it.toMusicTrack() },
                        nextPage = more.nextPage
                    )
                }
            }.recoverCatching {
                if (nextPage == null) fallbackSearchSongsPaged(query, null)
                else throw it
            }
        }

    private fun fallbackSearchSongsPaged(query: String, nextPage: Page?): PagedMusic {
        val handler = service.searchQHFactory.fromQuery(
            "$query audio",
            listOf("videos"),
            ""
        )
        return if (nextPage == null) {
            val extractor = service.getSearchExtractor(handler)
            extractor.fetchPage()
            val info = SearchInfo.getInfo(extractor)
            PagedMusic(
                items = info.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .map { it.toMusicTrack() },
                nextPage = info.nextPage
            )
        } else {
            val more = SearchInfo.getMoreItems(service, handler, nextPage)
            PagedMusic(
                items = more.items
                    .filterIsInstance<StreamInfoItem>()
                    .map { it.toMusicTrack() },
                nextPage = more.nextPage
            )
        }
    }

    suspend fun resolveAudio(watchUrl: String): Result<ResolvedAudio> =
        withContext(Dispatchers.IO) {
            runCatching {
                val info = StreamInfo.getInfo(service, watchUrl)
                val bestAudio = info.audioStreams
                    .filter { it.isUrl && !it.content.isNullOrBlank() }
                    .sortedWith(
                        compareByDescending<AudioStream> {
                            when (it.audioTrackType) {
                                AudioTrackType.ORIGINAL -> 3
                                null -> 2
                                AudioTrackType.DUBBED -> 1
                                else -> 0
                            }
                        }.thenByDescending {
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

    /**
     * Fetches rich word-by-word TTML lyrics from Better Lyrics first (with strict
     * duration matching so wrong-song matches are rejected), falling back cleanly
     * to LRCLIB line-synced or plain lyrics.
     */
    suspend fun fetchLyrics(track: MusicTrack): TrackLyrics? = withContext(Dispatchers.IO) {
        val (parsedArtist, parsedTitle) = splitArtistTitleIfNeeded(track.artist, track.title)
        val cleanTitle = cleanTrackTitle(parsedTitle)
        val cleanArtist = cleanArtistName(parsedArtist)

        Log.d(TAG, "Fetching lyrics: title='$cleanTitle' artist='$cleanArtist' dur=${track.durationSeconds}s")

        // Prefer Better Lyrics when duration matches closely (within 10s)
        fetchFromBetterLyrics(cleanTitle, cleanArtist, track.durationSeconds)?.let {
            Log.d(TAG, "Matched ${it.source.label} (${it.syncedLines.size} lines)")
            return@withContext it
        }

        fetchFromLrcLib(cleanTitle, cleanArtist, track.durationSeconds)?.let {
            Log.d(TAG, "Matched ${it.source.label} (${it.syncedLines.size} lines)")
            return@withContext it
        }

        null
    }

    private fun splitArtistTitleIfNeeded(rawArtist: String, rawTitle: String): Pair<String, String> {
        val separators = listOf(" - ", " – ", " — ")
        for (sep in separators) {
            if (rawTitle.contains(sep)) {
                val left = rawTitle.substringBefore(sep).trim()
                val right = rawTitle.substringAfter(sep).trim()
                if (left.isNotBlank() && right.isNotBlank()) {
                    return left to right
                }
            }
        }
        return rawArtist to rawTitle
    }

    private fun fetchFromBetterLyrics(
        title: String,
        artist: String,
        expectedDurationSec: Long
    ): TrackLyrics? = runCatching {
        val urlBuilder = "https://lyrics-api.boidu.dev/getLyrics".toHttpUrl().newBuilder()
            .addQueryParameter("s", title)
            .addQueryParameter("a", artist)
        if (expectedDurationSec > 0) {
            urlBuilder.addQueryParameter("d", expectedDurationSec.toString())
        }

        val req = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", "KiloTube/0.3 (Android)")
            .build()

        OkHttpDownloader.sharedClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@runCatching null
            val json = JSONObject(body)
            val ttml = json.optString("ttml").takeIf { it.isNotBlank() && it != "null" }
                ?: return@runCatching null

            val parsed = parseTtml(ttml)
            if (parsed.lines.isEmpty()) return@runCatching null

            // Reject mismatched songs when TTML reports a very different duration (> 12s off)
            if (expectedDurationSec > 0 && parsed.durationMs > 0) {
                val diffSec = abs(expectedDurationSec - parsed.durationMs / 1000L)
                if (diffSec > 12L) {
                    Log.w(TAG, "Rejecting Better Lyrics mismatch: diff=${diffSec}s (expected=${expectedDurationSec}s, got=${parsed.durationMs / 1000L}s)")
                    return@runCatching null
                }
            }

            val hasWords = parsed.lines.any { it.words.isNotEmpty() }
            TrackLyrics(
                syncedLines = parsed.lines,
                plainText = null,
                source = if (hasWords) LyricsSource.BETTER_LYRICS_WORD else LyricsSource.BETTER_LYRICS_LINE
            )
        }
    }.getOrNull()

    private fun fetchFromLrcLib(title: String, artist: String, durationSeconds: Long): TrackLyrics? =
        runCatching {
            val urlBuilder = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title)
                .addQueryParameter("artist_name", artist)
            if (durationSeconds > 0) {
                urlBuilder.addQueryParameter("duration", durationSeconds.toString())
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
                when {
                    lines.isNotEmpty() -> TrackLyrics(
                        syncedLines = lines,
                        plainText = plain,
                        source = LyricsSource.LRCLIB_SYNCED
                    )
                    !plain.isNullOrBlank() -> TrackLyrics(
                        syncedLines = emptyList(),
                        plainText = plain,
                        source = LyricsSource.LRCLIB_PLAIN
                    )
                    else -> null
                }
            }
        }.getOrNull()

    private data class ParsedTtml(
        val lines: List<LyricLine>,
        val durationMs: Long
    )

    private fun parseTtml(ttml: String): ParsedTtml {
        val result = mutableListOf<LyricLine>()
        var bodyDurationMs = 0L

        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser().apply { setInput(StringReader(ttml)) }

        var inP = false
        var pBeginMs = 0L
        var pEndMs = 0L
        var pIsBg = false
        val pText = StringBuilder()
        val pWords = mutableListOf<LyricWord>()

        var inSpan = false
        var spanBeginMs = 0L
        var spanEndMs = 0L
        var spanIsBg = false
        val spanText = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase()) {
                        "body" -> {
                            bodyDurationMs = parseTtmlTimeMs(parser.getAttributeValue(null, "dur")) ?: 0L
                        }
                        "p" -> {
                            inP = true
                            pBeginMs = parseTtmlTimeMs(parser.getAttributeValue(null, "begin")) ?: 0L
                            pEndMs = parseTtmlTimeMs(parser.getAttributeValue(null, "end")) ?: 0L
                            val role = parser.getAttributeValue(null, "ttm:role")
                            pIsBg = role == "x-bg"
                            pText.clear()
                            pWords.clear()
                        }
                        "span" if inP -> {
                            val role = parser.getAttributeValue(null, "ttm:role")
                            val begin = parseTtmlTimeMs(parser.getAttributeValue(null, "begin"))
                            val end = parseTtmlTimeMs(parser.getAttributeValue(null, "end"))
                            if (begin != null && end != null) {
                                inSpan = true
                                spanBeginMs = begin
                                spanEndMs = end
                                spanIsBg = role == "x-bg"
                                spanText.clear()
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = parser.text.orEmpty()
                    if (inSpan) {
                        spanText.append(txt)
                    } else if (inP) {
                        if (txt.any { it.isWhitespace() } && pWords.isNotEmpty()) {
                            val last = pWords.removeAt(pWords.lastIndex)
                            pWords.add(last.copy(trailingSpace = true))
                        }
                        pText.append(txt)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name.lowercase()) {
                        "span" if inSpan -> {
                            val rawWord = spanText.toString()
                            val wordText = rawWord.trim()
                            if (wordText.isNotEmpty() && !spanIsBg) {
                                pWords.add(
                                    LyricWord(
                                        startMs = spanBeginMs,
                                        endMs = spanEndMs.coerceAtLeast(spanBeginMs + 40L),
                                        text = wordText,
                                        trailingSpace = rawWord.lastOrNull()?.isWhitespace() == true
                                    )
                                )
                                if (pText.isNotEmpty() && !pText.last().isWhitespace()) {
                                    pText.append(" ")
                                }
                                pText.append(wordText)
                            }
                            inSpan = false
                        }
                        "p" if inP -> {
                            val lineText = if (pWords.isNotEmpty()) {
                                buildString {
                                    pWords.forEachIndexed { idx, w ->
                                        append(w.text)
                                        if (idx < pWords.lastIndex && w.trailingSpace) append(" ")
                                    }
                                }.trim()
                            } else {
                                pText.toString().trim().replace(Regex("\\s+"), " ")
                            }

                            if (lineText.isNotEmpty()) {
                                result.add(
                                    LyricLine(
                                        timestampMs = pBeginMs,
                                        endMs = pEndMs,
                                        text = lineText,
                                        words = pWords.toList(),
                                        isBackground = pIsBg
                                    )
                                )
                            }
                            inP = false
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return ParsedTtml(
            lines = result.sortedBy { it.timestampMs },
            durationMs = bodyDurationMs
        )
    }

    private fun parseTtmlTimeMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val s = raw.trim().removeSuffix("s")
        val parts = s.split(":")
        return runCatching {
            when (parts.size) {
                1 -> (parts[0].toDouble() * 1000.0).toLong()
                2 -> ((parts[0].toLong() * 60.0) + parts[1].toDouble()).let { (it * 1000.0).toLong() }
                3 -> ((parts[0].toLong() * 3600.0) + (parts[1].toLong() * 60.0) + parts[2].toDouble())
                    .let { (it * 1000.0).toLong() }
                else -> null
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

    private fun cleanTrackTitle(title: String): String =
        title.replace(
            Regex("\\s*[\\[(](official|lyric|lyrics|audio|video|hd|4k|mv|visualizer|music video|lirik|remaster).*?[\\])]", RegexOption.IGNORE_CASE),
            ""
        ).replace(Regex("\\s*(feat\\.|ft\\.).*$", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { title }

    private fun cleanArtistName(artist: String): String =
        artist.replace(" - Topic", "")
            .replace("VEVO", "", ignoreCase = true)
            .replace(Regex("\\s*official.*$", RegexOption.IGNORE_CASE), "")
            .substringBefore(",")
            .substringBefore("&")
            .substringBefore("feat.")
            .substringBefore("ft.")
            .substringBefore(" x ")
            .trim()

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
