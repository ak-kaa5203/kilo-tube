package com.kilotube.app.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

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
