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
    val email: String = "",
    val avatarUrl: String?
)

data class PagedHomeFeed(
    val items: List<VideoCardItem>,
    val continuationToken: String?
)

data class PagedPlaylistFeed(
    val items: List<PlaylistCardItem>,
    val continuationToken: String?
)

object InnerTubeClient {
    private const val TAG = "KiloTubeInnerTube"
    private const val BASE_URL = "https://www.youtube.com/youtubei/v1"
    private const val ORIGIN = "https://www.youtube.com"
    private const val CLIENT_NAME = "WEB"
    private const val CLIENT_VERSION = "2.20261201.00.00"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    @Volatile
    var languageCode: String = "id"

    private fun buildContext(): JSONObject = JSONObject().put(
        "client",
        JSONObject()
            .put("clientName", CLIENT_NAME)
            .put("clientVersion", CLIENT_VERSION)
            .put("hl", languageCode)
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
                val email = readRunsText(header.optJSONObject("email"))
                val handle = readRunsText(header.optJSONObject("channelHandle"))
                    .ifBlank { email }
                val avatarUrl = pickLargestThumbnail(header.optJSONObject("accountPhoto"))

                AccountProfile(
                    name = name.ifBlank { "Akun YouTube" },
                    handle = handle,
                    email = email,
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

    suspend fun fetchLibraryVideos(
        session: AccountSession,
        browseId: String,
        continuationToken: String? = null
    ): Result<PagedHomeFeed> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().put("context", buildContext()).apply {
                    if (continuationToken.isNullOrBlank()) {
                        put("browseId", browseId)
                    } else {
                        put("continuation", continuationToken)
                    }
                }
                val root = post("browse", payload, session)
                val videos = mutableListOf<VideoCardItem>()
                val seenIds = mutableSetOf<String>()
                collectVideoRenderers(root, videos, seenIds)
                val nextToken = findContinuationToken(root)
                Log.d(TAG, "fetchLibraryVideos($browseId, cont=${!continuationToken.isNullOrBlank()}) -> ${videos.size} items, hasNext=${nextToken != null}")
                PagedHomeFeed(items = videos, continuationToken = nextToken)
            }
        }

    /**
     * Fetches active live streams from the user's subscribed channels (FEsubscriptions).
     * Peeks up to 2 continuation pages so we reliably discover who is currently live.
     */
    suspend fun fetchSubscribedLiveFeed(
        session: AccountSession,
        continuationToken: String? = null
    ): Result<PagedHomeFeed> =
        withContext(Dispatchers.IO) {
            runCatching {
                val liveItems = mutableListOf<VideoCardItem>()
                val seenIds = mutableSetOf<String>()
                var token = continuationToken
                var pagesFetched = 0

                while (pagesFetched < 3) {
                    val payload = JSONObject().put("context", buildContext()).apply {
                        if (token.isNullOrBlank()) {
                            put("browseId", "FEsubscriptions")
                        } else {
                            put("continuation", token)
                        }
                    }
                    val root = post("browse", payload, session)
                    val pageVideos = mutableListOf<VideoCardItem>()
                    collectVideoRenderers(root, pageVideos, seenIds)
                    liveItems.addAll(pageVideos.filter { it.isLive })
                    token = findContinuationToken(root)
                    pagesFetched++
                    if (liveItems.size >= 8 || token.isNullOrBlank()) break
                }

                Log.d(TAG, "fetchSubscribedLiveFeed -> ${liveItems.size} live from subscriptions ($pagesFetched pages)")
                PagedHomeFeed(items = liveItems, continuationToken = token)
            }
        }

    suspend fun fetchLiveFeed(
        session: AccountSession,
        continuationToken: String? = null
    ): Result<PagedHomeFeed> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().put("context", buildContext()).apply {
                    if (continuationToken.isNullOrBlank()) {
                        put("browseId", "UC4R8DWoMoI7CAwX8_LjQHig")
                    } else {
                        put("continuation", continuationToken)
                    }
                }
                val root = post("browse", payload, session)
                val videos = mutableListOf<VideoCardItem>()
                val seenIds = mutableSetOf<String>()
                collectVideoRenderers(root, videos, seenIds)
                val liveOnly = videos.filter { it.isLive }
                val finalItems = liveOnly.ifEmpty { videos }
                val nextToken = findContinuationToken(root)
                Log.d(TAG, "fetchLiveFeed -> ${finalItems.size} items (${liveOnly.size} live), hasNext=${nextToken != null}")
                PagedHomeFeed(items = finalItems, continuationToken = nextToken)
            }
        }

    /**
     * Generic authenticated InnerTube hub loader for official YouTube algorithmic pages:
     * - FEtrending (Trending)
     * - UC-9-kyTW8ZkZNDHQJ6FgpwQ (Music Hub)
     * - UCOpNcN46UbXVtpKMrmU4Abg (Gaming Hub)
     * - FEpodcasts_destination (Podcasts Hub)
     */
    suspend fun fetchHubFeed(
        session: AccountSession,
        browseId: String,
        continuationToken: String? = null
    ): Result<PagedHomeFeed> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().put("context", buildContext()).apply {
                    if (continuationToken.isNullOrBlank()) {
                        put("browseId", browseId)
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
                    throw IllegalStateException("Hub $browseId kosong")
                }
                Log.d(TAG, "fetchHubFeed($browseId) -> ${videos.size} items, hasNext=${nextToken != null}")
                PagedHomeFeed(items = videos, continuationToken = nextToken)
            }
        }

    /**
     * Fetches personalized topic feed by matching YouTube's live Home chip bar
     * (e.g., "Teknologi", "Tech", "Gadgets") inside FEwhat_to_watch.
     */
    suspend fun fetchHomeChipTopicFeed(
        session: AccountSession,
        keywords: List<String>
    ): Result<PagedHomeFeed> =
        withContext(Dispatchers.IO) {
            runCatching {
                val homePayload = JSONObject()
                    .put("context", buildContext())
                    .put("browseId", "FEwhat_to_watch")
                val homeRoot = post("browse", homePayload, session)
                val chipToken = findChipContinuationToken(homeRoot, keywords)
                    ?: throw IllegalStateException("Chip topik tidak ditemukan")
                val topicPayload = JSONObject()
                    .put("context", buildContext())
                    .put("continuation", chipToken)
                val topicRoot = post("browse", topicPayload, session)
                val videos = mutableListOf<VideoCardItem>()
                val seenIds = mutableSetOf<String>()
                collectVideoRenderers(topicRoot, videos, seenIds)
                val nextToken = findContinuationToken(topicRoot)
                if (videos.isEmpty()) throw IllegalStateException("Topic chip kosong")
                Log.d(TAG, "fetchHomeChipTopicFeed($keywords) -> ${videos.size} items, hasNext=${nextToken != null}")
                PagedHomeFeed(items = videos, continuationToken = nextToken)
            }
        }

    /**
     * Fetches personalized Shorts straight from the logged-in account's Home reel shelves
     * and continuation pages (true YouTube Shorts recommendation algorithm!).
     */
    suspend fun fetchPersonalizedShorts(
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
                val shorts = mutableListOf<VideoCardItem>()
                val seenIds = mutableSetOf<String>()
                collectShortsRenderers(root, shorts, seenIds)
                var nextToken = findContinuationToken(root)

                // If first page didn't have enough Shorts shelves, peek one continuation page automatically
                if (shorts.size < 10 && !nextToken.isNullOrBlank()) {
                    runCatching {
                        val morePayload = JSONObject()
                            .put("context", buildContext())
                            .put("continuation", nextToken)
                        val moreRoot = post("browse", morePayload, session)
                        collectShortsRenderers(moreRoot, shorts, seenIds)
                        nextToken = findContinuationToken(moreRoot)
                    }
                }

                Log.d(TAG, "fetchPersonalizedShorts -> ${shorts.size} shorts, hasNext=${nextToken != null}")
                PagedHomeFeed(items = shorts, continuationToken = nextToken)
            }
        }

    private fun findChipContinuationToken(node: Any?, keywords: List<String>): String? {
        when (node) {
            is JSONObject -> {
                if (node.has("chipCloudChipRenderer")) {
                    val chip = node.optJSONObject("chipCloudChipRenderer")
                    val label = readRunsText(chip?.optJSONObject("text")).lowercase()
                    if (label.isNotBlank() && keywords.any { label.contains(it.lowercase()) }) {
                        val token = chip?.optJSONObject("navigationEndpoint")
                            ?.optJSONObject("continuationCommand")
                            ?.optString("token")
                            ?.takeIf { it.isNotBlank() }
                        if (token != null) return token
                    }
                    return null
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k.contains("adSlot", ignoreCase = true)) continue
                    val found = findChipContinuationToken(node.opt(k), keywords)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findChipContinuationToken(node.opt(i), keywords)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun collectShortsRenderers(
        node: Any?,
        out: MutableList<VideoCardItem>,
        seenIds: MutableSet<String>
    ) {
        when (node) {
            is JSONObject -> {
                if (node.has("reelItemRenderer")) {
                    parseReelItemRenderer(node.optJSONObject("reelItemRenderer"))?.let { item ->
                        if (seenIds.add(item.url)) out.add(item)
                    }
                    return
                }
                if (node.has("shortsLockupViewModel")) {
                    parseShortsLockupViewModel(node.optJSONObject("shortsLockupViewModel"))?.let { item ->
                        if (seenIds.add(item.url)) out.add(item)
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key.contains("adSlot", ignoreCase = true)) continue
                    collectShortsRenderers(node.opt(key), out, seenIds)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectShortsRenderers(node.opt(i), out, seenIds)
                }
            }
        }
    }

    private fun parseReelItemRenderer(rr: JSONObject?): VideoCardItem? {
        if (rr == null) return null
        val videoId = rr.optString("videoId").takeIf { it.length == 11 } ?: return null
        val title = readRunsText(rr.optJSONObject("headline")).ifBlank { "Short" }
        val viewsText = readRunsText(rr.optJSONObject("viewCountText"))
        val thumb = pickLargestThumbnail(rr.optJSONObject("thumbnail"))
        return VideoCardItem(
            url = "https://www.youtube.com/shorts/$videoId",
            title = title,
            uploaderName = "YouTube Shorts",
            uploaderAvatarUrl = null,
            thumbnailUrl = thumb,
            durationSeconds = 0L,
            viewCount = parseCompactCount(viewsText),
            uploadDate = null,
            isLive = false
        )
    }

    private fun parseShortsLockupViewModel(vm: JSONObject?): VideoCardItem? {
        if (vm == null) return null
        val videoId = vm.optJSONObject("onTap")
            ?.optJSONObject("innertubeCommand")
            ?.optJSONObject("reelWatchEndpoint")
            ?.optString("videoId")
            ?.takeIf { it.length == 11 }
            ?: vm.optString("entityId").substringAfterLast("shorts-shelf-item-", "").takeIf { it.length == 11 }
            ?: return null

        val overlay = vm.optJSONObject("overlayMetadata")
        val primaryTitle = overlay?.optJSONObject("primaryText")?.optString("content").orEmpty()
        val secondaryViews = overlay?.optJSONObject("secondaryText")?.optString("content").orEmpty()
        val title = primaryTitle.ifBlank { vm.optString("accessibilityText").substringBefore(",").trim() }
            .ifBlank { "Short" }
        val thumbSources = vm.optJSONObject("thumbnail")?.optJSONArray("sources")
            ?: vm.optJSONObject("thumbnailViewModel")?.optJSONObject("image")?.optJSONArray("sources")
        val thumb = pickLargestFromArray(thumbSources)

        return VideoCardItem(
            url = "https://www.youtube.com/shorts/$videoId",
            title = title,
            uploaderName = "YouTube Shorts",
            uploaderAvatarUrl = null,
            thumbnailUrl = thumb,
            durationSeconds = 0L,
            viewCount = parseCompactCount(secondaryViews),
            uploadDate = null,
            isLive = false
        )
    }

    suspend fun fetchPlaylistVideos(
        session: AccountSession,
        playlistId: String,
        continuationToken: String? = null
    ): Result<PagedHomeFeed> {
        val browseId = if (playlistId.startsWith("VL")) playlistId else "VL$playlistId"
        return fetchLibraryVideos(session, browseId, continuationToken)
    }

    suspend fun fetchLibraryPlaylists(
        session: AccountSession,
        continuationToken: String? = null
    ): Result<PagedPlaylistFeed> =
        withContext(Dispatchers.IO) {
            runCatching {
                val primaryPayload = JSONObject().put("context", buildContext()).apply {
                    if (continuationToken.isNullOrBlank()) {
                        put("browseId", "FEplaylist_aggregation")
                    } else {
                        put("continuation", continuationToken)
                    }
                }
                val root = post("browse", primaryPayload, session)
                val playlists = mutableListOf<PlaylistCardItem>()
                val seenIds = mutableSetOf<String>()
                collectPlaylistRenderers(root, playlists, seenIds)
                var nextToken = findContinuationToken(root)

                // Fallback to FElibrary if FEplaylist_aggregation returns no playlists on initial load
                if (playlists.isEmpty() && continuationToken.isNullOrBlank()) {
                    val fallbackPayload = JSONObject()
                        .put("context", buildContext())
                        .put("browseId", "FElibrary")
                    val fbRoot = post("browse", fallbackPayload, session)
                    collectPlaylistRenderers(fbRoot, playlists, seenIds)
                    nextToken = null
                    Log.d(TAG, "fetchLibraryPlaylists fallback(FElibrary) -> ${playlists.size} playlists")
                } else {
                    Log.d(TAG, "fetchLibraryPlaylists(FEplaylist_aggregation) -> ${playlists.size} playlists, hasNext=${nextToken != null}")
                }
                PagedPlaylistFeed(items = playlists, continuationToken = nextToken)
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
                if (node.has("nextContinuationData")) {
                    val token = node.optJSONObject("nextContinuationData")
                        ?.optString("continuation")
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
                if (node.has("playlistVideoRenderer")) {
                    parsePlaylistVideoRenderer(node.optJSONObject("playlistVideoRenderer"))?.let { item ->
                        if (seenIds.add(item.url)) out.add(item)
                    }
                    return
                }
                if (node.has("gridVideoRenderer")) {
                    parseVideoRenderer(node.optJSONObject("gridVideoRenderer"))?.let { item ->
                        if (seenIds.add(item.url)) out.add(item)
                    }
                    return
                }
                if (node.has("compactVideoRenderer")) {
                    parseVideoRenderer(node.optJSONObject("compactVideoRenderer"))?.let { item ->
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

    private fun parsePlaylistVideoRenderer(pvr: JSONObject?): VideoCardItem? {
        if (pvr == null) return null
        val videoId = pvr.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = readRunsText(pvr.optJSONObject("title")).takeIf { it.isNotBlank() } ?: return null
        val uploader = readRunsText(pvr.optJSONObject("shortBylineText"))
            .ifBlank { readRunsText(pvr.optJSONObject("longBylineText")) }
            .ifBlank { "Unknown" }
        val durationText = readRunsText(pvr.optJSONObject("lengthText"))
        val isLive = durationText.isBlank() && pvr.optJSONArray("thumbnailOverlays")?.toString()?.contains("\"LIVE\"") == true
        val thumbnailUrl = pickLargestThumbnail(pvr.optJSONObject("thumbnail"))
        val videoInfoText = readRunsText(pvr.optJSONObject("videoInfo"))
        val infoParts = videoInfoText.split("•", "·").map { it.trim() }.filter { it.isNotBlank() }
        val viewsText = infoParts.firstOrNull().orEmpty()
        val dateText = infoParts.getOrNull(1)
        val uploaderUrl = extractChannelUrl(pvr.optJSONObject("shortBylineText"))
        val setVideoId = pvr.optString("setVideoId").takeIf { it.isNotBlank() }
        val isMembers = detectMembersOnly(pvr, title)

        return VideoCardItem(
            url = "https://www.youtube.com/watch?v=$videoId",
            title = title,
            uploaderName = uploader,
            uploaderUrl = uploaderUrl,
            uploaderAvatarUrl = null,
            thumbnailUrl = thumbnailUrl,
            durationSeconds = if (isLive) 0L else parseDurationToSeconds(durationText),
            viewCount = parseCompactCount(viewsText),
            uploadDate = dateText,
            isLive = isLive,
            setVideoId = setVideoId,
            isMembersOnly = isMembers
        )
    }

    private fun collectPlaylistRenderers(
        node: Any?,
        out: MutableList<PlaylistCardItem>,
        seenIds: MutableSet<String>
    ) {
        when (node) {
            is JSONObject -> {
                for (key in listOf("playlistRenderer", "gridPlaylistRenderer", "compactPlaylistRenderer")) {
                    if (node.has(key)) {
                        parsePlaylistRenderer(node.optJSONObject(key))?.let { item ->
                            if (seenIds.add(item.playlistId)) out.add(item)
                        }
                        return
                    }
                }
                if (node.has("lockupViewModel")) {
                    parsePlaylistLockupViewModel(node.optJSONObject("lockupViewModel"))?.let { item ->
                        if (seenIds.add(item.playlistId)) out.add(item)
                    }
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key.contains("adSlot", ignoreCase = true)) continue
                    collectPlaylistRenderers(node.opt(key), out, seenIds)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectPlaylistRenderers(node.opt(i), out, seenIds)
                }
            }
        }
    }

    private fun parsePlaylistRenderer(pr: JSONObject?): PlaylistCardItem? {
        if (pr == null) return null
        val playlistId = pr.optString("playlistId").takeIf { it.isNotBlank() } ?: return null
        val title = readRunsText(pr.optJSONObject("title")).takeIf { it.isNotBlank() } ?: return null
        val subtitle = readRunsText(pr.optJSONObject("shortBylineText"))
            .ifBlank { readRunsText(pr.optJSONObject("longBylineText")) }
            .ifBlank { readRunsText(pr.optJSONObject("publishedTimeText")) }
            .ifBlank { "Playlist" }
        val countText = readRunsText(pr.optJSONObject("videoCountShortText"))
            .ifBlank { readRunsText(pr.optJSONObject("videoCountText")) }
            .takeIf { it.isNotBlank() }
        val thumb = pickLargestThumbnail(pr.optJSONObject("thumbnail"))
            ?: pr.optJSONArray("thumbnails")?.optJSONObject(0)?.let { pickLargestThumbnail(it) }
        val isPrivate = pr.optJSONArray("badges")?.toString()?.contains("PRIVATE", ignoreCase = true) == true

        return PlaylistCardItem(
            playlistId = playlistId,
            title = title,
            subtitle = subtitle,
            videoCountText = countText,
            thumbnailUrl = thumb,
            isPrivate = isPrivate
        )
    }

    private fun parsePlaylistLockupViewModel(vm: JSONObject?): PlaylistCardItem? {
        if (vm == null) return null
        val contentType = vm.optString("contentType")
        if (contentType != "LOCKUP_CONTENT_TYPE_PLAYLIST" && contentType != "LOCKUP_CONTENT_TYPE_PODCAST") return null
        val playlistId = vm.optString("contentId").takeIf { it.isNotBlank() } ?: return null

        val metadata = vm.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
        val title = metadata?.optJSONObject("title")?.optString("content").orEmpty()
            .takeIf { it.isNotBlank() } ?: return null

        val rows = metadata
            ?.optJSONObject("metadata")
            ?.optJSONObject("contentMetadataViewModel")
            ?.optJSONArray("metadataRows")
        val subtitleParts = mutableListOf<String>()
        if (rows != null) {
            for (r in 0 until rows.length()) {
                val parts = rows.optJSONObject(r)?.optJSONArray("metadataParts") ?: continue
                for (p in 0 until parts.length()) {
                    val txt = parts.optJSONObject(p)?.optJSONObject("text")?.optString("content").orEmpty()
                    if (txt.isNotBlank() &&
                        !txt.contains("Lihat daftar putar", ignoreCase = true) &&
                        !txt.contains("Lihat playlist lengkap", ignoreCase = true) &&
                        !txt.contains("View full playlist", ignoreCase = true)
                    ) {
                        subtitleParts.add(txt)
                    }
                }
            }
        }
        val subtitle = subtitleParts.joinToString(" • ").ifBlank { "Playlist" }

        val thumbModel = vm.optJSONObject("contentImage")
            ?.optJSONObject("collectionThumbnailViewModel")
            ?.optJSONObject("primaryThumbnail")
            ?.optJSONObject("thumbnailViewModel")
            ?: vm.optJSONObject("contentImage")?.optJSONObject("thumbnailViewModel")
        val thumb = pickLargestFromArray(thumbModel?.optJSONObject("image")?.optJSONArray("sources"))
        val badgeText = findStringByKey(thumbModel?.optJSONArray("overlays"), "text")
            ?.takeIf { it.isNotBlank() }
        val isPrivate = subtitle.contains("Pribadi", ignoreCase = true) || subtitle.contains("Private", ignoreCase = true)
        val privacy = when {
            isPrivate -> PlaylistPrivacy.PRIVATE
            subtitle.contains("Tidak publik", ignoreCase = true) || subtitle.contains("Unlisted", ignoreCase = true) -> PlaylistPrivacy.UNLISTED
            else -> PlaylistPrivacy.PUBLIC
        }

        return PlaylistCardItem(
            playlistId = playlistId,
            title = title,
            subtitle = subtitle,
            videoCountText = badgeText,
            thumbnailUrl = thumb,
            isPrivate = isPrivate,
            privacy = privacy
        )
    }

    // -------------------- Library / Playlist Mutations --------------------

    suspend fun createPlaylist(
        session: AccountSession,
        title: String,
        privacy: PlaylistPrivacy = PlaylistPrivacy.PRIVATE,
        description: String = "",
        initialVideoIds: List<String> = emptyList()
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = title.trim()
            if (cleanTitle.isEmpty()) throw IllegalArgumentException("Nama playlist tidak boleh kosong")
            val payload = JSONObject()
                .put("context", buildContext())
                .put("title", cleanTitle)
                .put("privacyStatus", privacy.apiValue)
                .apply {
                    if (description.isNotBlank()) put("description", description.trim())
                    if (initialVideoIds.isNotEmpty()) {
                        put("videoIds", JSONArray(initialVideoIds))
                    }
                }
            val root = post("playlist/create", payload, session)
            val newId = root.optString("playlistId").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Playlist gagal dibuat di YouTube")
            Log.d(TAG, "createPlaylist -> id=$newId privacy=${privacy.apiValue}")
            newId
        }
    }

    suspend fun editPlaylist(
        session: AccountSession,
        playlistId: String,
        newTitle: String? = null,
        newDescription: String? = null,
        newPrivacy: PlaylistPrivacy? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val actions = JSONArray()
            if (newTitle != null) {
                val trimmed = newTitle.trim()
                if (trimmed.isEmpty()) throw IllegalArgumentException("Nama playlist tidak boleh kosong")
                actions.put(
                    JSONObject()
                        .put("action", "ACTION_SET_PLAYLIST_NAME")
                        .put("playlistName", trimmed)
                )
            }
            if (newDescription != null) {
                actions.put(
                    JSONObject()
                        .put("action", "ACTION_SET_PLAYLIST_DESCRIPTION")
                        .put("playlistDescription", newDescription.trim())
                )
            }
            if (newPrivacy != null) {
                actions.put(
                    JSONObject()
                        .put("action", "ACTION_SET_PLAYLIST_PRIVACY")
                        .put("playlistPrivacy", newPrivacy.apiValue)
                )
            }
            if (actions.length() == 0) return@runCatching
            val payload = JSONObject()
                .put("context", buildContext())
                .put("playlistId", cleanId)
                .put("actions", actions)
            post("browse/edit_playlist", payload, session)
            Log.d(TAG, "editPlaylist($cleanId) -> OK (${actions.length()} actions)")
            Unit
        }
    }

    suspend fun deletePlaylist(
        session: AccountSession,
        playlistId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            if (cleanId == "WL" || cleanId == "LL" || cleanId == "HL") {
                throw IllegalArgumentException("Playlist sistem YouTube tidak bisa dihapus")
            }
            val payload = JSONObject()
                .put("context", buildContext())
                .put("playlistId", cleanId)
            post("playlist/delete", payload, session)
            Log.d(TAG, "deletePlaylist($cleanId) -> OK")
            Unit
        }
    }

    suspend fun addVideoToPlaylist(
        session: AccountSession,
        playlistId: String,
        videoId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val actions = JSONArray().put(
                JSONObject()
                    .put("action", "ACTION_ADD_VIDEO")
                    .put("addedVideoId", videoId)
            )
            val payload = JSONObject()
                .put("context", buildContext())
                .put("playlistId", cleanId)
                .put("actions", actions)
            post("browse/edit_playlist", payload, session)
            Log.d(TAG, "addVideoToPlaylist($cleanId, $videoId) -> OK")
            Unit
        }
    }

    suspend fun removeVideoFromPlaylist(
        session: AccountSession,
        playlistId: String,
        videoId: String,
        setVideoId: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = playlistId.removePrefix("VL")
            val action = if (!setVideoId.isNullOrBlank()) {
                JSONObject()
                    .put("action", "ACTION_REMOVE_VIDEO")
                    .put("setVideoId", setVideoId)
            } else {
                JSONObject()
                    .put("action", "ACTION_REMOVE_VIDEO_BY_VIDEO_ID")
                    .put("removedVideoId", videoId)
            }
            val payload = JSONObject()
                .put("context", buildContext())
                .put("playlistId", cleanId)
                .put("actions", JSONArray().put(action))
            post("browse/edit_playlist", payload, session)
            Log.d(TAG, "removeVideoFromPlaylist($cleanId, $videoId, hasSetId=${!setVideoId.isNullOrBlank()}) -> OK")
            Unit
        }
    }

    suspend fun likeVideo(
        session: AccountSession,
        videoId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("context", buildContext())
                .put("target", JSONObject().put("videoId", videoId))
            post("like/like", payload, session)
            Log.d(TAG, "likeVideo($videoId) -> OK")
            Unit
        }
    }

    suspend fun dislikeVideo(
        session: AccountSession,
        videoId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("context", buildContext())
                .put("target", JSONObject().put("videoId", videoId))
            post("like/dislike", payload, session)
            Log.d(TAG, "dislikeVideo($videoId) -> OK")
            Unit
        }
    }

    suspend fun removeLike(
        session: AccountSession,
        videoId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("context", buildContext())
                .put("target", JSONObject().put("videoId", videoId))
            post("like/removelike", payload, session)
            Log.d(TAG, "removeLike($videoId) -> OK")
            Unit
        }
    }

    suspend fun subscribeChannel(
        session: AccountSession,
        channelId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("context", buildContext())
                .put("channelIds", JSONArray().put(channelId))
                .put("params", "EgIIAhgA")
            post("subscription/subscribe", payload, session)
            Log.d(TAG, "subscribeChannel($channelId) -> OK")
            Unit
        }
    }

    suspend fun unsubscribeChannel(
        session: AccountSession,
        channelId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject()
                .put("context", buildContext())
                .put("channelIds", JSONArray().put(channelId))
            post("subscription/unsubscribe", payload, session)
            Log.d(TAG, "unsubscribeChannel($channelId) -> OK")
            Unit
        }
    }

    /**
     * Posts a top-level comment on a YouTube video/Short using the signed-in account.
     * Fetches createCommentParams from the `next` endpoint automatically.
     */
    suspend fun postComment(
        session: AccountSession,
        videoId: String,
        commentText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = commentText.trim()
            if (clean.isEmpty()) throw IllegalArgumentException("Komentar tidak boleh kosong")
            val nextPayload = JSONObject()
                .put("context", buildContext())
                .put("videoId", videoId)
            val nextRoot = post("next", nextPayload, session)
            val contToken = findStringByKey(nextRoot, "createCommentParams")
                ?: findStringByKey(
                    findObjectByKey(nextRoot, "createCommentEndpoint"),
                    "createCommentParams"
                )
            // Fallback: request the comments continuation section if params weren't on page 1
            val finalParams = contToken ?: run {
                val commentsSectionToken = findCommentSectionToken(nextRoot)
                if (commentsSectionToken != null) {
                    val cRoot = post(
                        "next",
                        JSONObject().put("context", buildContext()).put("continuation", commentsSectionToken),
                        session
                    )
                    findStringByKey(cRoot, "createCommentParams")
                } else null
            } ?: throw IllegalStateException("Token komentar tidak tersedia untuk video ini")

            val payload = JSONObject()
                .put("context", buildContext())
                .put("createCommentParams", finalParams)
                .put("commentText", clean)
            post("comment/create_comment", payload, session)
            Log.d(TAG, "postComment($videoId) -> OK")
            Unit
        }
    }

    private fun findCommentSectionToken(node: Any?): String? {
        when (node) {
            is JSONObject -> {
                if (node.optString("targetId") == "comments-section") {
                    return findContinuationToken(node)
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val found = findCommentSectionToken(node.opt(keys.next()))
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val found = findCommentSectionToken(node.opt(i))
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun extractChannelUrl(textObj: JSONObject?): String? {
        val runs = textObj?.optJSONArray("runs") ?: return null
        val url = runs.optJSONObject(0)
            ?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("commandMetadata")
            ?.optJSONObject("webCommandMetadata")
            ?.optString("url")
            ?.takeIf { it.startsWith("/") } ?: return null
        return "https://www.youtube.com$url"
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
        val isMembers = detectMembersOnly(vr, title)

        return VideoCardItem(
            url = "https://www.youtube.com/watch?v=$videoId",
            title = title,
            uploaderName = uploader,
            uploaderAvatarUrl = avatarUrl,
            thumbnailUrl = thumbnailUrl,
            durationSeconds = parseDurationToSeconds(durationText),
            viewCount = parseCompactCount(viewCountText),
            uploadDate = uploadDate,
            isLive = isLive,
            isMembersOnly = isMembers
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
        val isMembers = detectMembersOnly(vm, title)

        return VideoCardItem(
            url = "https://www.youtube.com/watch?v=$videoId",
            title = title,
            uploaderName = uploader,
            uploaderAvatarUrl = avatarUrl,
            thumbnailUrl = thumbnailUrl,
            durationSeconds = if (isLive) 0L else parseDurationToSeconds(durationText),
            viewCount = parseCompactCount(viewsText.orEmpty()),
            uploadDate = dateText?.takeIf { it.isNotBlank() },
            isLive = isLive,
            isMembersOnly = isMembers
        )
    }

    private fun detectMembersOnly(obj: JSONObject, title: String): Boolean {
        // Check explicit badge objects only (never full obj.toString(), which can false-positive on menus/metadata!)
        val badgeText = obj.optJSONArray("badges")?.toString().orEmpty() +
            obj.optJSONObject("contentImage")?.optJSONObject("thumbnailViewModel")?.optJSONArray("overlays")?.toString().orEmpty()
        if (badgeText.contains("BADGE_STYLE_TYPE_MEMBERS_ONLY", ignoreCase = true) ||
            badgeText.contains("SPONSORS_ONLY", ignoreCase = true) ||
            badgeText.contains("\"Members only\"", ignoreCase = true) ||
            badgeText.contains("\"Khusus pelanggan\"", ignoreCase = true) ||
            badgeText.contains("\"Khusus member\"", ignoreCase = true) ||
            badgeText.contains("\"メンバー限定\"")
        ) return true
        return title.contains("【メンバー限定】") ||
            title.contains("メン限") ||
            title.contains("[MEMBERSHIP]", ignoreCase = true) ||
            title.contains("【MEMBERSHIP】", ignoreCase = true) ||
            title.contains("MEMBERS ONLY", ignoreCase = true)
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
