package com.kilotube.app.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class AccountProfile(
    val name: String,
    val handle: String,
    val avatarUrl: String?
)

data class PagedHomeFeed(
    val items: List<VideoCardItem>,
    val continuationToken: String?
)

object InnerTubeClient {
    private const val TAG = "KiloTubeInnerTube"
    private const val BASE_URL = "https://www.youtube.com/youtubei/v1"
    private const val ORIGIN = "https://www.youtube.com"
    private const val CLIENT_NAME = "WEB"
    private const val CLIENT_VERSION = "2.20261201.00.00"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private fun buildContext(): JSONObject = JSONObject().put(
        "client",
        JSONObject()
            .put("clientName", CLIENT_NAME)
            .put("clientVersion", CLIENT_VERSION)
            .put("hl", "id")
            .put("gl", "ID")
    )

    private fun post(endpoint: String, body: JSONObject, session: AccountSession): JSONObject {
        val authHeader = session.buildSapisidHashHeader(ORIGIN)
            ?: throw IllegalStateException("Sesi login tidak valid (SAPISID kosong)")

        val req = Request.Builder()
            .url("$BASE_URL/$endpoint?prettyPrint=false")
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("User-Agent", OkHttpDownloader.USER_AGENT)
            .header("Content-Type", "application/json")
            .header("Origin", ORIGIN)
            .header("Referer", "$ORIGIN/")
            .header("X-Origin", ORIGIN)
            .header("X-Goog-AuthUser", "0")
            .header("X-YouTube-Client-Name", "1")
            .header("X-YouTube-Client-Version", CLIENT_VERSION)
            .header("Authorization", authHeader)
            .header("Cookie", session.cookies)
            .build()

        OkHttpDownloader.sharedClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                Log.w(TAG, "InnerTube $endpoint HTTP ${resp.code}: ${text.take(200)}")
                throw IllegalStateException("YouTube mengembalikan HTTP ${resp.code}")
            }
            return JSONObject(text)
        }
    }

    suspend fun fetchAccountProfile(session: AccountSession): Result<AccountProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().put("context", buildContext())
                val root = post("account/account_menu", payload, session)
                val header = findObjectByKey(root, "activeAccountHeaderRenderer")
                    ?: throw IllegalStateException("Profil akun tidak ditemukan")

                val name = readRunsText(header.optJSONObject("accountName"))
                val handle = readRunsText(header.optJSONObject("channelHandle"))
                    .ifBlank { readRunsText(header.optJSONObject("email")) }
                val avatarUrl = pickLargestThumbnail(header.optJSONObject("accountPhoto"))

                AccountProfile(
                    name = name.ifBlank { "Akun YouTube" },
                    handle = handle,
                    avatarUrl = avatarUrl
                )
            }
        }

    suspend fun fetchHomeFeed(
        session: AccountSession,
        continuationToken: String? = null
    ): Result<PagedHomeFeed> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().put("context", buildContext()).apply {
                    if (continuationToken.isNullOrBlank()) {
                        put("browseId", "FEwhat_to_watch")
                    } else {
                        put("continuation", continuationToken)
                    }
                }
                val root = post("browse", payload, session)
                val videos = mutableListOf<VideoCardItem>()
                val seenIds = mutableSetOf<String>()
                collectVideoRenderers(root, videos, seenIds)
                val nextToken = findContinuationToken(root)
                if (videos.isEmpty() && continuationToken.isNullOrBlank()) {
                    throw IllegalStateException("Feed personal kosong atau sesi perlu login ulang")
                }
                PagedHomeFeed(items = videos, continuationToken = nextToken)
            }
        }

    private fun findContinuationToken(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                if (node.has("continuationCommand")) {
                    val token = node.optJSONObject("continuationCommand")
                        ?.optString("token")
                        ?.takeIf { it.isNotBlank() }
                    if (token != null) return token
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k.contains("adSlot", ignoreCase = true)) continue
                    val found = findContinuationToken(node.opt(k))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in node.length() - 1 downTo 0) {
                    val found = findContinuationToken(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun collectVideoRenderers(
        node: Any?,
        out: MutableList<VideoCardItem>,
        seenIds: MutableSet<String>
    ) {
        when (node) {
            is JSONObject -> {
                if (node.has("videoRenderer")) {
                    parseVideoRenderer(node.optJSONObject("videoRenderer"))?.let { item ->
                        if (seenIds.add(item.url)) out.add(item)
                    }
                    return
                }
                if (node.has("lockupViewModel")) {
                    parseLockupViewModel(node.optJSONObject("lockupViewModel"))?.let { item ->
                        if (seenIds.add(item.url)) out.add(item)
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    // Skip ad slots & shorts shelves
                    if (key.contains("adSlot", ignoreCase = true) ||
                        key.contains("reelShelf", ignoreCase = true) ||
                        key.contains("shorts", ignoreCase = true)
                    ) continue
                    collectVideoRenderers(node.opt(key), out, seenIds)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectVideoRenderers(node.opt(i), out, seenIds)
                }
            }
        }
    }

    private fun parseVideoRenderer(vr: JSONObject?): VideoCardItem? {
        if (vr == null) return null
        val videoId = vr.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = readRunsText(vr.optJSONObject("title")).takeIf { it.isNotBlank() } ?: return null
        val uploader = readRunsText(vr.optJSONObject("ownerText"))
            .ifBlank { readRunsText(vr.optJSONObject("longBylineText")) }
            .ifBlank { "Unknown" }
        val durationText = readRunsText(vr.optJSONObject("lengthText"))
        val isLive = durationText.isBlank() && vr.toString().contains("\"LIVE\"")
        val thumbnailUrl = pickLargestThumbnail(vr.optJSONObject("thumbnail"))
        val avatarUrl = pickLargestThumbnail(
            vr.optJSONObject("channelThumbnailSupportedRenderers")
                ?.optJSONObject("channelThumbnailWithLinkRenderer")
                ?.optJSONObject("thumbnail")
        )
        val viewCountText = readRunsText(vr.optJSONObject("shortViewCountText"))
            .ifBlank { readRunsText(vr.optJSONObject("viewCountText")) }
        val uploadDate = readRunsText(vr.optJSONObject("publishedTimeText")).takeIf { it.isNotBlank() }

        return VideoCardItem(
            url = "https://www.youtube.com/watch?v=$videoId",
            title = title,
            uploaderName = uploader,
            uploaderAvatarUrl = avatarUrl,
            thumbnailUrl = thumbnailUrl,
            durationSeconds = parseDurationToSeconds(durationText),
            viewCount = parseCompactCount(viewCountText),
            uploadDate = uploadDate,
            isLive = isLive
        )
    }

    private fun parseLockupViewModel(vm: JSONObject?): VideoCardItem? {
        if (vm == null) return null
        val contentType = vm.optString("contentType")
        if (contentType.isNotBlank() && contentType != "LOCKUP_CONTENT_TYPE_VIDEO") return null
        val videoId = vm.optString("contentId").takeIf { it.length == 11 } ?: return null

        val metadata = vm.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
        val title = metadata?.optJSONObject("title")?.optString("content").orEmpty()
            .takeIf { it.isNotBlank() } ?: return null

        val rows = metadata
            ?.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
        val uploader = rows?.optJSONObject(0)
            ?.optJSONArray("metadataParts")
            ?.optJSONObject(0)
            ?.optJSONObject("text")
            ?.optString("content")
            ?.ifBlank { "Unknown" } ?: "Unknown"

        val secondRowParts = rows?.optJSONObject(1)?.optJSONArray("metadataParts")
        val viewsText = secondRowParts?.optJSONObject(0)?.optJSONObject("text")?.optString("content")
        val dateText = secondRowParts?.optJSONObject(1)?.optJSONObject("text")?.optString("content")

        val thumbSources = vm.optJSONObject("contentImage")
            ?.optJSONObject("thumbnailViewModel")
            ?.optJSONObject("image")
            ?.optJSONArray("sources")
        val thumbnailUrl = pickLargestFromArray(thumbSources)

        val avatarSources = metadata
            ?.optJSONObject("image")
            ?.optJSONObject("decoratedAvatarViewModel")
            ?.optJSONObject("avatar")
            ?.optJSONObject("avatarViewModel")
            ?.optJSONObject("image")
            ?.optJSONArray("sources")
        val avatarUrl = pickLargestFromArray(avatarSources)

        val overlays = vm.optJSONObject("contentImage")
            ?.optJSONObject("thumbnailViewModel")
            ?.optJSONArray("overlays")
        val durationText = findStringByKey(overlays, "text").orEmpty()
        val isLive = durationText.equals("LIVE", ignoreCase = true)

        return VideoCardItem(
            url = "https://www.youtube.com/watch?v=$videoId",
            title = title,
            uploaderName = uploader,
            uploaderAvatarUrl = avatarUrl,
            thumbnailUrl = thumbnailUrl,
            durationSeconds = if (isLive) 0L else parseDurationToSeconds(durationText),
            viewCount = parseCompactCount(viewsText.orEmpty()),
            uploadDate = dateText?.takeIf { it.isNotBlank() },
            isLive = isLive
        )
    }

    private fun findObjectByKey(node: Any?, targetKey: String): JSONObject? {
        when (node) {
            is JSONObject -> {
                if (node.has(targetKey)) return node.optJSONObject(targetKey)
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findObjectByKey(node.opt(keys.next()), targetKey)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findObjectByKey(node.opt(i), targetKey)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun findStringByKey(node: Any?, targetKey: String): String? {
        when (node) {
            is JSONObject -> {
                if (node.has(targetKey)) {
                    val value = node.optString(targetKey)
                    if (value.isNotBlank()) return value
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findStringByKey(node.opt(keys.next()), targetKey)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findStringByKey(node.opt(i), targetKey)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun readRunsText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val content = obj.optString("content")
        if (content.isNotBlank()) return content
        val runs = obj.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }
    }

    private fun pickLargestThumbnail(obj: JSONObject?): String? =
        pickLargestFromArray(obj?.optJSONArray("thumbnails"))

    private fun pickLargestFromArray(arr: JSONArray?): String? {
        if (arr == null || arr.length() == 0) return null
        var bestUrl: String? = null
        var bestWidth = -1
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val url = item.optString("url").takeIf { it.isNotBlank() } ?: continue
            val width = item.optInt("width", 0)
            if (width >= bestWidth) {
                bestWidth = width
                bestUrl = if (url.startsWith("//")) "https:$url" else url
            }
        }
        return bestUrl
    }

    private fun parseDurationToSeconds(text: String): Long {
        val parts = text.trim().split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0L
        }
    }

    private fun parseCompactCount(text: String): Long {
        if (text.isBlank()) return -1L
        val lower = text.lowercase()
        val isIndonesian = lower.contains("ditonton") ||
            lower.contains("ribu") ||
            lower.contains("juta") ||
            lower.contains("miliar") ||
            lower.contains("rb") ||
            lower.contains("jt")

        val cleaned = lower
            .replace("views", "")
            .replace("view", "")
            .replace("ditonton", "")
            .replace(" x ", " ")
            .replace("×", " ")
            .replace('\u00a0', ' ')
            .trim()

        val match = Regex("""([0-9]+(?:[.,][0-9]+)*)\s*(miliar|billion|juta|million|ribu|thousand|rb|jt|[kmb])?""")
            .find(cleaned) ?: return -1L
        val rawNum = match.groupValues[1]
        val suffix = match.groupValues[2]

        val base = if (suffix.isEmpty()) {
            // No unit suffix: separators are thousands separators (e.g. "1.234.567" or "1,234,567")
            rawNum.replace(".", "").replace(",", "").toDoubleOrNull()
        } else {
            // Unit suffix present: normalize decimal comma/dot (e.g. "22,4 jt" or "22.4M")
            val normalized = when {
                rawNum.contains(',') && rawNum.contains('.') -> rawNum.replace(".", "").replace(",", ".")
                rawNum.contains(',') -> rawNum.replace(",", ".")
                else -> rawNum
            }
            normalized.toDoubleOrNull()
        } ?: return -1L

        val multiplier = when (suffix) {
            "k", "rb", "ribu", "thousand" -> 1_000.0
            "jt", "juta", "million" -> 1_000_000.0
            "b", "miliar", "billion" -> 1_000_000_000.0
            "m" -> if (isIndonesian) 1_000_000_000.0 else 1_000_000.0
            else -> 1.0
        }
        return (base * multiplier).toLong()
    }
}
