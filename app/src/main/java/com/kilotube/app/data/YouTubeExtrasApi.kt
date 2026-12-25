package com.kilotube.app.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

object YouTubeExtrasApi {
    private const val TAG = "KiloTubeExtras"

    fun extractVideoId(input: String?): String? {
        if (input.isNullOrBlank()) return null
        val patterns = listOf(
            Regex("(?:youtube\\.com/watch\\?.*?v=|youtu\\.be/|youtube\\.com/shorts/|youtube\\.com/live/|youtube\\.com/embed/)([A-Za-z0-9_-]{11})"),
            Regex("^[A-Za-z0-9_-]{11}$")
        )
        for (p in patterns) {
            val match = p.find(input.trim())
            if (match != null) {
                return match.groupValues.getOrNull(1)?.takeIf { it.length == 11 }
                    ?: match.value.takeIf { it.length == 11 }
            }
        }
        return null
    }

    fun extractWatchUrlFromSharedText(text: String?): String? {
        val videoId = extractVideoId(text) ?: return null
        return "https://www.youtube.com/watch?v=$videoId"
    }

    suspend fun fetchSponsorSegments(videoId: String): List<SponsorSegment> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://sponsor.ajay.app/api/skipSegments".toHttpUrl().newBuilder()
                    .addQueryParameter("videoID", videoId)
                    .addQueryParameter(
                        "categories",
                        """["sponsor","intro","outro","selfpromo","interaction","music_offtopic"]"""
                    )
                    .build()

                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "KiloTube/0.5 (Android)")
                    .build()

                OkHttpDownloader.sharedClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching emptyList()
                    val body = resp.body?.string().orEmpty()
                    val arr = JSONArray(body)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val seg = obj.optJSONArray("segment") ?: continue
                            if (seg.length() < 2) continue
                            val startMs = (seg.optDouble(0, 0.0) * 1000.0).toLong()
                            val endMs = (seg.optDouble(1, 0.0) * 1000.0).toLong()
                            val cat = obj.optString("category", "sponsor")
                            if (endMs > startMs + 500L) {
                                add(SponsorSegment(startMs, endMs, cat))
                            }
                        }
                    }.sortedBy { it.startMs }
                }
            }.onFailure {
                Log.d(TAG, "SponsorBlock unavailable: ${it.message}")
            }.getOrDefault(emptyList())
        }

    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val lang = InnerTubeClient.languageCode
            val req = Request.Builder()
                .url("https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&hl=$lang&q=$encoded")
                .header("User-Agent", OkHttpDownloader.USER_AGENT)
                .build()
            OkHttpDownloader.sharedClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val raw = resp.body?.string().orEmpty()
                val arr = JSONArray(raw)
                val sugArr = arr.optJSONArray(1) ?: return@use emptyList()
                buildList {
                    for (i in 0 until sugArr.length().coerceAtMost(8)) {
                        sugArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchDislikeCount(videoId: String): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://returnyoutubedislikeapi.com/votes?videoId=$videoId"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "KiloTube/0.5 (Android)")
                .build()

            OkHttpDownloader.sharedClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string().orEmpty())
                if (json.has("dislikes")) json.optLong("dislikes", -1L).takeIf { it >= 0L } else null
            }
        }.onFailure {
            Log.d(TAG, "RYD unavailable: ${it.message}")
        }.getOrNull()
    }

    suspend fun fetchWaitingRoomInfo(videoId: String): WaitingRoomInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://www.youtube.com/watch?v=$videoId"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", OkHttpDownloader.USER_AGENT)
                    .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
                    .build()

                OkHttpDownloader.sharedClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val html = resp.body?.string().orEmpty()
                    val jsonStr = extractPlayerResponseJson(html) ?: return@runCatching null
                    val root = JSONObject(jsonStr)

                    val playability = root.optJSONObject("playabilityStatus") ?: return@runCatching null
                    val status = playability.optString("status", "UNKNOWN")
                    val reason = playability.optString("reason").takeIf { it.isNotBlank() }

                    val renderer = playability
                        .optJSONObject("liveStreamability")
                        ?.optJSONObject("liveStreamabilityRenderer")
                    val pollDelayMs = renderer
                        ?.optString("pollDelayMs")
                        ?.toLongOrNull()
                        ?.coerceIn(10_000L, 60_000L)
                        ?: 15_000L

                    val offlineSlate = renderer
                        ?.optJSONObject("offlineSlate")
                        ?.optJSONObject("liveStreamOfflineSlateRenderer")

                    val scheduledStartEpochSec = offlineSlate
                        ?.optString("scheduledStartTime")
                        ?.toLongOrNull()
                        ?.takeIf { it > 0L }

                    val mainText = readTextObject(offlineSlate?.optJSONObject("mainText"))
                    val subtitleText = readTextObject(offlineSlate?.optJSONObject("subtitleText"))

                    val videoDetails = root.optJSONObject("videoDetails")
                    val title = videoDetails?.optString("title")?.takeIf { it.isNotBlank() }
                    val channelName = videoDetails?.optString("author")?.takeIf { it.isNotBlank() }

                    val thumbUrl = pickBestThumbnail(offlineSlate?.optJSONObject("thumbnail"))
                        ?: pickBestThumbnail(videoDetails?.optJSONObject("thumbnail"))

                    WaitingRoomInfo(
                        videoId = videoId,
                        status = status,
                        title = title,
                        channelName = channelName,
                        thumbnailUrl = thumbUrl,
                        scheduledStartEpochSec = scheduledStartEpochSec,
                        reasonText = reason,
                        mainText = mainText,
                        subtitleText = subtitleText,
                        pollDelayMs = pollDelayMs
                    )
                }
            }.onFailure {
                Log.d(TAG, "WaitingRoom fetch failed: ${it.message}")
            }.getOrNull()
        }

    private fun extractPlayerResponseJson(html: String): String? {
        val marker = "ytInitialPlayerResponse"
        var searchFrom = 0
        while (true) {
            val idx = html.indexOf(marker, searchFrom)
            if (idx == -1) return null
            val eqIdx = html.indexOf('=', idx + marker.length)
            if (eqIdx == -1) return null
            val braceStart = html.indexOf('{', eqIdx + 1)
            if (braceStart == -1 || braceStart - eqIdx > 20) {
                searchFrom = idx + marker.length
                continue
            }
            var depth = 0
            var inString = false
            var escape = false
            for (i in braceStart until html.length) {
                val c = html[i]
                if (inString) {
                    if (escape) {
                        escape = false
                    } else if (c == '\\') {
                        escape = true
                    } else if (c == '"') {
                        inString = false
                    }
                } else {
                    when (c) {
                        '"' -> inString = true
                        '{' -> depth++
                        '}' -> {
                            depth--
                            if (depth == 0) {
                                return html.substring(braceStart, i + 1)
                            }
                        }
                    }
                }
            }
            return null
        }
    }

    private fun readTextObject(obj: JSONObject?): String? {
        if (obj == null) return null
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            val part = runs.optJSONObject(i)?.optString("text").orEmpty()
            sb.append(part)
        }
        return sb.toString().trim().takeIf { it.isNotEmpty() }
    }

    private fun pickBestThumbnail(thumbContainer: JSONObject?): String? {
        val arr = thumbContainer?.optJSONArray("thumbnails") ?: return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val u = t.optString("url").takeIf { it.isNotBlank() } ?: continue
            val w = t.optInt("width", 0)
            if (w >= bestWidth) {
                bestWidth = w
                bestUrl = u
            }
        }
        return bestUrl
    }

    fun formatCountdown(remainingSec: Long): String {
        if (remainingSec <= 0L) return "Segera dimulai..."
        val days = remainingSec / 86_400L
        val hours = (remainingSec % 86_400L) / 3_600L
        val mins = (remainingSec % 3_600L) / 60L
        val secs = remainingSec % 60L
        return if (days > 0L) {
            "%dh %02d:%02d:%02d".format(days, hours, mins, secs)
        } else {
            "%02d:%02d:%02d".format(hours, mins, secs)
        }
    }

    fun formatScheduleDelta(deltaSec: Long): String {
        val abs = kotlin.math.abs(deltaSec)
        val hours = abs / 3_600L
        val mins = (abs % 3_600L) / 60L
        val secs = abs % 60L
        val amount = buildString {
            if (hours > 0L) append("${hours} jam ")
            if (mins > 0L) append("${mins} menit ")
            if (hours == 0L && mins == 0L) append("${secs} detik")
        }.trim()
        return if (deltaSec > 0L) {
            "Host mengundur jadwal (+$amount)"
        } else {
            "Host memajukan jadwal (-$amount)"
        }
    }

    fun categoryLabel(category: String): String = when (category) {
        "sponsor" -> "Sponsor"
        "intro" -> "Intro"
        "outro" -> "Outro"
        "selfpromo" -> "Promosi"
        "interaction" -> "Ajakan subscribe"
        "music_offtopic" -> "Non-musik"
        else -> "Segmen"
    }
}
