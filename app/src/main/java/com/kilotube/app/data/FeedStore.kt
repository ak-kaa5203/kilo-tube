package com.kilotube.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

enum class LiveFilterMode {
    SUBSCRIBED,
    RANDOM
}

data class HomeFeedState(
    val selectedCategory: String = "Trending",
    val liveFilterMode: LiveFilterMode = LiveFilterMode.SUBSCRIBED,
    val videosByCategory: Map<String, List<VideoCardItem>> = emptyMap(),
    val nextPageByCategory: Map<String, Page?> = emptyMap(),
    val nextTokenByCategory: Map<String, String?> = emptyMap(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0
) {
    val activeCacheKey: String
        get() = if (selectedCategory == FeedStore.CATEGORY_LIVE) {
            "Live:${liveFilterMode.name}"
        } else selectedCategory

    val currentVideos: List<VideoCardItem>
        get() = videosByCategory[activeCacheKey].orEmpty()

    val canLoadMore: Boolean
        get() = !nextTokenByCategory[activeCacheKey].isNullOrBlank() ||
            nextPageByCategory[activeCacheKey] != null
}

data class ShortsFeedState(
    val items: List<VideoCardItem> = emptyList(),
    val nextPage: Page? = null,
    val nextToken: String? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val activeIndex: Int = 0,
    val refreshGeneration: Int = 0,
    val activeTopicLabel: String? = null
)

/**
 * Process-scoped reactive stores backed by real authenticated YouTube InnerTube
 * algorithmic feeds with separate Live modes (Subscribed vs Random discovery)
 * and a true "New to you" off-algorithm discovery tab.
 */
object FeedStore {
    const val CATEGORY_PERSONAL = "Untuk Kamu"
    const val CATEGORY_TRENDING = "Trending"
    const val CATEGORY_LIVE = "Live"
    const val CATEGORY_NEW_TO_YOU = "New to you"

    private val hubBrowseIds: Map<String, String> = mapOf(
        "Musik" to "UC-9-kyTW8ZkZNDHQJ6FgpwQ",
        "Gaming" to "UCOpNcN46UbXVtpKMrmU4Abg"
    )

    private val chipTopicKeywords: Map<String, List<String>> = mapOf(
        CATEGORY_NEW_TO_YOU to listOf("new to you", "baru untuk anda", "baru untukmu", "discover", "jelajahi"),
        "Tech" to listOf("tech", "teknologi", "gadget", "science", "sains", "computer"),
        "Podcast" to listOf("podcast", "obrolan", "talk", "diskusi", "interview"),
        "Musik" to listOf("music", "musik", "lagu", "song"),
        "Gaming" to listOf("gaming", "game")
    )

    private val discoveryQueryPool = listOf(
        "dokumenter menarik dunia",
        "eksperimen sains unik",
        "sejarah misteri dunia",
        "arsitektur menakjubkan",
        "travel vlog alam indonesia",
        "memasak chef profesional",
        "astronomi luar angkasa",
        "wildlife nature documentary",
        "craftsmanship woodworking",
        "essay film sinema",
        "musik akustik dunia",
        "fakta unik geografi"
    )
    private var discoveryCursor = 0

    val homeCategoryQueries: Map<String, String?> = mapOf(
        CATEGORY_PERSONAL to null,
        CATEGORY_TRENDING to null,
        CATEGORY_LIVE to "live stream",
        CATEGORY_NEW_TO_YOU to null,
        "Musik" to "musik indonesia terbaru",
        "Gaming" to "gaming indonesia",
        "Tech" to "review gadget tech",
        "Podcast" to "podcast indonesia"
    )

    private val shortsTopicPool = listOf(
        "Komedi" to "#shorts komedi lucu",
        "Kucing & Hewan" to "#shorts cat funny cute",
        "Sains" to "#shorts science experiment",
        "Kuliner" to "#shorts street food cooking",
        "Gaming" to "#shorts gaming clutch",
        "Musik" to "#shorts music cover acoustic",
        "Teknologi" to "#shorts tech gadget review",
        "Fakta Unik" to "#shorts fakta unik dunia",
        "Travel" to "#shorts travel hidden gem",
        "Anime" to "#shorts anime edit funny",
        "DIY & Craft" to "#shorts woodworking satisfying",
        "Olahraga" to "#shorts sports insane moments",
        "Sejarah" to "#shorts history facts",
        "Alam" to "#shorts wildlife nature 4k",
        "Seni" to "#shorts drawing speedpaint art",
        "Film" to "#shorts movie trivia cinema",
        "Luar Angkasa" to "#shorts space astronomy",
        "Arsitektur" to "#shorts architecture design"
    )
    private var lastTopicIndex = -1
    private val seenShortsUrls = LinkedHashSet<String>()
    private val seenHomeUrlsByCategory = mutableMapOf<String, LinkedHashSet<String>>()

    private fun recordSeenHome(cacheKey: String, items: List<VideoCardItem>) {
        val set = seenHomeUrlsByCategory.getOrPut(cacheKey) { LinkedHashSet() }
        if (set.size > 240) {
            val iter = set.iterator()
            var removed = 0
            while (iter.hasNext() && removed < 80) {
                iter.next()
                iter.remove()
                removed++
            }
        }
        items.forEach { set.add(it.url) }
    }

    private fun freshAndShuffled(cacheKey: String, items: List<VideoCardItem>): List<VideoCardItem> {
        val seen = seenHomeUrlsByCategory[cacheKey].orEmpty()
        val distinct = items.distinctBy { it.url }
        val fresh = distinct.filterNot { it.url in seen }.shuffled()
        val old = distinct.filter { it.url in seen }.shuffled()
        return (fresh + old).also { recordSeenHome(cacheKey, fresh.ifEmpty { distinct }) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _home = MutableStateFlow(HomeFeedState())
    val home: StateFlow<HomeFeedState> = _home.asStateFlow()

    private val _shorts = MutableStateFlow(ShortsFeedState())
    val shorts: StateFlow<ShortsFeedState> = _shorts.asStateFlow()

    private var lastAuthCookieHash: Int = 0

    fun syncAuthState(session: AccountSession) {
        val currentHash = if (session.isLoggedIn) session.cookies.hashCode() else 0
        if (currentHash == lastAuthCookieHash) return
        lastAuthCookieHash = currentHash

        _home.update { state ->
            val nextCategory = if (session.isLoggedIn) {
                CATEGORY_PERSONAL
            } else if (state.selectedCategory == CATEGORY_PERSONAL) {
                CATEGORY_TRENDING
            } else {
                state.selectedCategory
            }
            val nextLiveMode = if (session.isLoggedIn) LiveFilterMode.SUBSCRIBED else LiveFilterMode.RANDOM
            state.copy(
                selectedCategory = nextCategory,
                liveFilterMode = nextLiveMode,
                videosByCategory = emptyMap(),
                nextTokenByCategory = emptyMap(),
                nextPageByCategory = emptyMap(),
                scrollIndex = 0,
                scrollOffset = 0,
                errorMessage = null
            )
        }
        seenShortsUrls.clear()
        _shorts.value = ShortsFeedState()
    }

    fun selectHomeCategory(category: String, session: AccountSession) {
        val targetKey = if (category == CATEGORY_LIVE) {
            "Live:${_home.value.liveFilterMode.name}"
        } else category
        if (_home.value.selectedCategory == category && _home.value.videosByCategory[targetKey]?.isNotEmpty() == true) {
            return
        }
        _home.update {
            it.copy(
                selectedCategory = category,
                scrollIndex = 0,
                scrollOffset = 0,
                errorMessage = null
            )
        }
        ensureHomeLoaded(session, forceRefresh = false)
    }

    fun selectLiveFilter(mode: LiveFilterMode, session: AccountSession) {
        if (_home.value.liveFilterMode == mode && _home.value.videosByCategory["Live:${mode.name}"]?.isNotEmpty() == true) {
            return
        }
        _home.update {
            it.copy(
                liveFilterMode = mode,
                scrollIndex = 0,
                scrollOffset = 0,
                errorMessage = null
            )
        }
        ensureHomeLoaded(session, forceRefresh = false)
    }

    private fun nextDiscoveryQuery(): String {
        val q = discoveryQueryPool[discoveryCursor % discoveryQueryPool.size]
        discoveryCursor++
        return q
    }

    fun ensureHomeLoaded(session: AccountSession, forceRefresh: Boolean) {
        val stateSnap = _home.value
        val category = stateSnap.selectedCategory
        val cacheKey = stateSnap.activeCacheKey
        val cached = stateSnap.videosByCategory[cacheKey]
        if (!forceRefresh && !cached.isNullOrEmpty()) return
        if (stateSnap.isLoading || stateSnap.isRefreshing) return

        val query = homeCategoryQueries[category]
        val hubId = hubBrowseIds[category]
        val liveMode = stateSnap.liveFilterMode

        scope.launch {
            _home.update {
                it.copy(
                    isLoading = cached.isNullOrEmpty(),
                    isRefreshing = forceRefresh && !cached.isNullOrEmpty(),
                    isLoadingMore = false,
                    errorMessage = null
                )
            }

            // 1. Authenticated "Untuk Kamu" algorithm feed
            // On Refresh: advance YouTube's continuation token to get genuinely NEW algorithmic picks!
            if (category == CATEGORY_PERSONAL && session.isLoggedIn) {
                val existingToken = if (forceRefresh) stateSnap.nextTokenByCategory[cacheKey] else null
                var nextFeed: PagedHomeFeed? = null

                if (!existingToken.isNullOrBlank()) {
                    val contRes = InnerTubeClient.fetchHomeFeed(session, continuationToken = existingToken)
                    if (contRes.isSuccess) {
                        val page = contRes.getOrThrow()
                        val unseen = page.items.filterNot { it.url in seenHomeUrlsByCategory[cacheKey].orEmpty() }
                        if (unseen.size >= 4) {
                            nextFeed = page.copy(items = freshAndShuffled(cacheKey, page.items))
                        }
                    }
                }

                if (nextFeed == null) {
                    val res = InnerTubeClient.fetchHomeFeed(session, continuationToken = null)
                    if (res.isSuccess) {
                        val page = res.getOrThrow()
                        val arranged = if (forceRefresh) {
                            freshAndShuffled(cacheKey, page.items)
                        } else {
                            page.items.also { recordSeenHome(cacheKey, it) }
                        }
                        // If top batch was mostly repeats after refresh, fetch one continuation page too!
                        var combined = arranged
                        var finalToken = page.continuationToken
                        if (forceRefresh && !finalToken.isNullOrBlank()) {
                            val seenNow = seenHomeUrlsByCategory[cacheKey].orEmpty()
                            val freshCount = page.items.count { it.url !in seenNow }
                            if (freshCount < 4) {
                                InnerTubeClient.fetchHomeFeed(session, continuationToken = finalToken)
                                    .onSuccess { p2 ->
                                        val extra = p2.items.filterNot { it.url in seenNow }.shuffled()
                                        if (extra.isNotEmpty()) {
                                            combined = (extra + arranged).distinctBy { it.url }
                                            finalToken = p2.continuationToken
                                            recordSeenHome(cacheKey, extra)
                                        }
                                    }
                            }
                        }
                        nextFeed = page.copy(items = combined, continuationToken = finalToken)
                    } else {
                        applyHomeError(res.exceptionOrNull()?.localizedMessage ?: "Gagal memuat feed")
                        return@launch
                    }
                }

                applyHubSuccess(cacheKey, nextFeed)
                return@launch
            }

            // 2. LIVE tab with 2 modes: Subscribed vs Random discovery
            if (category == CATEGORY_LIVE) {
                if (liveMode == LiveFilterMode.SUBSCRIBED) {
                    if (!session.isLoggedIn) {
                        _home.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                videosByCategory = it.videosByCategory + (cacheKey to emptyList()),
                                errorMessage = "Login dulu untuk melihat live dari channel yang kamu subscribe."
                            )
                        }
                        return@launch
                    }
                    InnerTubeClient.fetchSubscribedLiveFeed(session, continuationToken = null)
                        .onSuccess { page ->
                            applyHubSuccess(cacheKey, page)
                        }
                        .onFailure { err ->
                            applyHomeError(err.localizedMessage ?: "Gagal memuat live subscription")
                        }
                    return@launch
                } else {
                    if (session.isLoggedIn) {
                        val existingToken = if (forceRefresh) stateSnap.nextTokenByCategory[cacheKey] else null
                        val res = InnerTubeClient.fetchLiveFeed(session, continuationToken = existingToken)
                            .let { r -> if (r.isSuccess && r.getOrThrow().items.isNotEmpty()) r else InnerTubeClient.fetchLiveFeed(session, null) }
                        if (res.isSuccess && res.getOrThrow().items.isNotEmpty()) {
                            val page = res.getOrThrow()
                            applyHubSuccess(cacheKey, page.copy(items = freshAndShuffled(cacheKey, page.items)))
                            return@launch
                        }
                    }
                    YouTubeRepository.searchVideosPaged("live stream", nextPage = null)
                        .onSuccess { page ->
                            val liveShuffled = page.items.filter { it.isLive }.shuffled()
                                .ifEmpty { page.items.shuffled() }
                            applyPagedSuccess(cacheKey, page.copy(items = liveShuffled))
                        }
                        .onFailure { err -> applyHomeError(err.localizedMessage ?: "Gagal memuat live random") }
                    return@launch
                }
            }

            // 3. "New to you" — intentionally surfaces topics OUTSIDE the user's algorithm!
            if (category == CATEGORY_NEW_TO_YOU) {
                val algoUrls = _home.value.videosByCategory[CATEGORY_PERSONAL]
                    .orEmpty()
                    .map { it.url }
                    .toSet()
                if (session.isLoggedIn && !forceRefresh) {
                    val chipRes = InnerTubeClient.fetchHomeChipTopicFeed(
                        session,
                        chipTopicKeywords[CATEGORY_NEW_TO_YOU].orEmpty()
                    )
                    if (chipRes.isSuccess) {
                        val page = chipRes.getOrThrow()
                        val filtered = page.items
                            .filterNot { it.isLive || it.url in algoUrls }
                            .shuffled()
                        if (filtered.size >= 6) {
                            applyHubSuccess(cacheKey, page.copy(items = filtered))
                            return@launch
                        }
                    }
                }
                // Rotate across completely fresh discovery topics outside usual feed
                val q1 = nextDiscoveryQuery()
                val q2 = nextDiscoveryQuery()
                val collected = mutableListOf<VideoCardItem>()
                var nextPg: Page? = null
                YouTubeRepository.searchVideosPaged(q1, null).onSuccess { p ->
                    collected.addAll(p.items.filterNot { it.isLive || it.url in algoUrls })
                    nextPg = p.nextPage
                }
                YouTubeRepository.searchVideosPaged(q2, null).onSuccess { p ->
                    collected.addAll(p.items.filterNot { it.isLive || it.url in algoUrls })
                }
                val finalItems = collected.distinctBy { it.url }.shuffled()
                if (finalItems.isNotEmpty()) {
                    applyPagedSuccess(cacheKey, PagedVideos(items = finalItems, nextPage = nextPg))
                } else {
                    applyHomeError("Gagal memuat video baru untukmu")
                }
                return@launch
            }

            // 4. Official YouTube algorithmic hubs (Musik, Gaming)
            if (hubId != null && session.isLoggedIn) {
                val hubRes = InnerTubeClient.fetchHubFeed(session, browseId = hubId, continuationToken = null)
                if (hubRes.isSuccess && hubRes.getOrThrow().items.isNotEmpty()) {
                    applyHubSuccess(cacheKey, hubRes.getOrThrow())
                    return@launch
                }
            }

            // 5. Authenticated Home chip topics (Tech, Podcast, fallback)
            val keywords = chipTopicKeywords[category]
            if (keywords != null && session.isLoggedIn) {
                val chipRes = InnerTubeClient.fetchHomeChipTopicFeed(session, keywords)
                if (chipRes.isSuccess && chipRes.getOrThrow().items.isNotEmpty()) {
                    applyHubSuccess(cacheKey, chipRes.getOrThrow())
                    return@launch
                }
            }

            // 6. Trending (strictly non-live popular VODs!) & search fallbacks
            when {
                category == CATEGORY_TRENDING || query == null -> {
                    YouTubeRepository.getTrendingPaged(nextPage = null)
                        .onSuccess { page ->
                            val nonLive = page.items.filterNot { it.isLive }
                            applyPagedSuccess(cacheKey, page.copy(items = nonLive.ifEmpty { page.items }))
                        }
                        .onFailure { err -> applyHomeError(err.localizedMessage ?: "Gagal memuat trending") }
                }
                else -> {
                    YouTubeRepository.searchVideosPaged(query, nextPage = null)
                        .onSuccess { page -> applyPagedSuccess(cacheKey, page) }
                        .onFailure { err -> applyHomeError(err.localizedMessage ?: "Gagal memuat feed") }
                }
            }
        }
    }

    fun loadMoreHome(session: AccountSession) {
        val state = _home.value
        if (state.isLoading || state.isRefreshing || state.isLoadingMore) return
        val category = state.selectedCategory
        val cacheKey = state.activeCacheKey
        if (!state.canLoadMore) return

        val query = homeCategoryQueries[category]
        val token = state.nextTokenByCategory[cacheKey]
        val hubId = hubBrowseIds[category]
        val liveMode = state.liveFilterMode
        scope.launch {
            _home.update { it.copy(isLoadingMore = true) }
            when {
                !token.isNullOrBlank() && session.isLoggedIn -> {
                    val res = when {
                        category == CATEGORY_LIVE && liveMode == LiveFilterMode.SUBSCRIBED ->
                            InnerTubeClient.fetchSubscribedLiveFeed(session, continuationToken = token)
                        category == CATEGORY_LIVE ->
                            InnerTubeClient.fetchLiveFeed(session, continuationToken = token)
                        category == CATEGORY_PERSONAL ->
                            InnerTubeClient.fetchHomeFeed(session, continuationToken = token)
                        hubId != null ->
                            InnerTubeClient.fetchHubFeed(session, browseId = hubId, continuationToken = token)
                        else ->
                            InnerTubeClient.fetchHomeFeed(session, continuationToken = token)
                    }
                    res.onSuccess { page ->
                        _home.update { cur ->
                            val existing = cur.videosByCategory[cacheKey].orEmpty()
                            val merged = (existing + page.items).distinctBy { it.url }
                            cur.copy(
                                videosByCategory = cur.videosByCategory + (cacheKey to merged),
                                nextTokenByCategory = cur.nextTokenByCategory + (cacheKey to page.continuationToken),
                                isLoadingMore = false
                            )
                        }
                    }.onFailure {
                        _home.update { it.copy(isLoadingMore = false) }
                    }
                }
                category == CATEGORY_NEW_TO_YOU -> {
                    val nextQ = nextDiscoveryQuery()
                    YouTubeRepository.searchVideosPaged(nextQ, null)
                        .onSuccess { page ->
                            val algoUrls = _home.value.videosByCategory[CATEGORY_PERSONAL].orEmpty().map { it.url }.toSet()
                            val fresh = page.items.filterNot { it.isLive || it.url in algoUrls }.shuffled()
                            appendPagedSuccess(cacheKey, page.copy(items = fresh))
                        }
                        .onFailure { _home.update { it.copy(isLoadingMore = false) } }
                }
                query == null -> {
                    YouTubeRepository.getTrendingPaged(state.nextPageByCategory[cacheKey])
                        .onSuccess { page -> appendPagedSuccess(cacheKey, page) }
                        .onFailure { _home.update { it.copy(isLoadingMore = false) } }
                }
                else -> {
                    YouTubeRepository.searchVideosPaged(query, state.nextPageByCategory[cacheKey])
                        .onSuccess { page -> appendPagedSuccess(cacheKey, page) }
                        .onFailure { _home.update { it.copy(isLoadingMore = false) } }
                }
            }
        }
    }

    private fun applyHubSuccess(cacheKey: String, page: PagedHomeFeed) {
        _home.update { state ->
            state.copy(
                videosByCategory = state.videosByCategory + (cacheKey to page.items),
                nextTokenByCategory = state.nextTokenByCategory + (cacheKey to page.continuationToken),
                nextPageByCategory = state.nextPageByCategory - cacheKey,
                isLoading = false,
                isRefreshing = false,
                errorMessage = null
            )
        }
    }

    private fun applyPagedSuccess(cacheKey: String, page: PagedVideos) {
        _home.update { state ->
            state.copy(
                videosByCategory = state.videosByCategory + (cacheKey to page.items),
                nextPageByCategory = state.nextPageByCategory + (cacheKey to page.nextPage),
                nextTokenByCategory = state.nextTokenByCategory - cacheKey,
                isLoading = false,
                isRefreshing = false,
                errorMessage = null
            )
        }
    }

    private fun appendPagedSuccess(cacheKey: String, page: PagedVideos) {
        _home.update { cur ->
            val existing = cur.videosByCategory[cacheKey].orEmpty()
            val merged = (existing + page.items).distinctBy { it.url }
            cur.copy(
                videosByCategory = cur.videosByCategory + (cacheKey to merged),
                nextPageByCategory = cur.nextPageByCategory + (cacheKey to page.nextPage),
                isLoadingMore = false
            )
        }
    }

    private fun applyHomeError(msg: String) {
        _home.update {
            it.copy(
                isLoading = false,
                isRefreshing = false,
                errorMessage = msg
            )
        }
    }

    fun saveHomeScroll(index: Int, offset: Int) {
        _home.update { it.copy(scrollIndex = index, scrollOffset = offset) }
    }

    private fun nextShortsTopic(): Pair<String, String> {
        val candidates = shortsTopicPool.indices.filter { it != lastTopicIndex }
        val idx = candidates.random()
        lastTopicIndex = idx
        return shortsTopicPool[idx]
    }

    private fun nextShortsQuery(): String = nextShortsTopic().second

    private fun recordSeenShorts(list: List<VideoCardItem>) {
        if (seenShortsUrls.size > 400) {
            val iter = seenShortsUrls.iterator()
            var removed = 0
            while (iter.hasNext() && removed < 120) {
                iter.next()
                iter.remove()
                removed++
            }
        }
        list.forEach { seenShortsUrls.add(it.url) }
    }

    fun ensureShortsLoaded(forceRefresh: Boolean) {
        val state = _shorts.value
        if (!forceRefresh && state.items.isNotEmpty()) return
        if (state.isLoading) return

        val session = SessionManager.session.value
        val previousUrls = state.items.map { it.url }.toSet()
        val previousToken = state.nextToken

        scope.launch {
            _shorts.update {
                it.copy(
                    isLoading = true,
                    isLoadingMore = false,
                    errorMessage = null,
                    activeIndex = if (forceRefresh) 0 else it.activeIndex
                )
            }

            val collected = mutableListOf<VideoCardItem>()
            // Preserve previous continuation token so repeated refreshes keep advancing YouTube's algorithm!
            var token: String? = previousToken
            var fallbackPage: Page? = null
            val usedLabels = mutableListOf<String>()

            if (session.isLoggedIn) {
                // First pull fresh personalized Shorts using the advancing continuation token!
                val startToken = if (forceRefresh) previousToken else null
                InnerTubeClient.fetchPersonalizedShorts(session, continuationToken = startToken)
                    .onSuccess { page ->
                        val realShorts = filterShorts(page.items)
                        val unseen = realShorts.filterNot { it.url in seenShortsUrls || it.url in previousUrls }
                        if (unseen.isNotEmpty()) {
                            collected.addAll(unseen.shuffled())
                            usedLabels.add("Untuk Kamu")
                        }
                        if (!page.continuationToken.isNullOrBlank()) {
                            token = page.continuationToken
                        }
                    }
            }

            // Always mix in fresh random topics on Refresh (and retry up to 3 topics until >= 10 unseen Shorts!)
            var attempts = 0
            val targetCount = if (forceRefresh) 12 else 10
            while ((forceRefresh && attempts < 2) || (collected.size < targetCount && attempts < 3)) {
                attempts++
                val (label, query) = nextShortsTopic()
                YouTubeRepository.searchVideosPaged(query, nextPage = null)
                    .onSuccess { page ->
                        val realShorts = filterShorts(page.items)
                        val unseen = realShorts.filterNot { it.url in seenShortsUrls || it.url in previousUrls }
                        if (unseen.isNotEmpty()) {
                            collected.addAll(unseen.shuffled().take(10))
                            if (label !in usedLabels) usedLabels.add(label)
                            fallbackPage = page.nextPage
                        }
                    }
            }

            // Last-resort fallback only if every single topic & personalized page was exhausted
            if (collected.isEmpty() && session.isLoggedIn) {
                InnerTubeClient.fetchPersonalizedShorts(session, continuationToken = null)
                    .onSuccess { page ->
                        val fresh = filterShorts(page.items).filterNot { it.url in previousUrls }.shuffled()
                        collected.addAll(fresh.ifEmpty { filterShorts(page.items).shuffled() })
                        token = page.continuationToken
                        if (usedLabels.isEmpty()) usedLabels.add("Untuk Kamu")
                    }
            }

            val finalItems = collected.distinctBy { it.url }.shuffled()
            if (finalItems.isEmpty()) {
                _shorts.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Belum ada Shorts baru. Coba tarik untuk refresh."
                    )
                }
                return@launch
            }
            recordSeenShorts(finalItems)
            val topicLabel = usedLabels.take(2).joinToString(" • ").ifBlank { "Untuk Kamu" }
            _shorts.update {
                it.copy(
                    items = finalItems,
                    nextToken = token,
                    nextPage = fallbackPage,
                    isLoading = false,
                    errorMessage = null,
                    activeIndex = 0,
                    refreshGeneration = if (forceRefresh) it.refreshGeneration + 1 else it.refreshGeneration,
                    activeTopicLabel = topicLabel
                )
            }
        }
    }

    fun loadMoreShorts() {
        val state = _shorts.value
        if (state.isLoading || state.isLoadingMore) return
        val session = SessionManager.session.value

        scope.launch {
            _shorts.update { it.copy(isLoadingMore = true) }
            val existingUrls = state.items.map { it.url }.toSet()
            val added = mutableListOf<VideoCardItem>()
            var nextTok = state.nextToken
            var nextPg = state.nextPage

            if (session.isLoggedIn && !nextTok.isNullOrBlank()) {
                InnerTubeClient.fetchPersonalizedShorts(session, continuationToken = nextTok)
                    .onSuccess { page ->
                        added.addAll(page.items.filterNot { it.url in existingUrls })
                        nextTok = page.continuationToken
                    }
            }

            if (added.size < 4) {
                val query = nextShortsQuery()
                YouTubeRepository.searchVideosPaged(query, nextPage = null)
                    .onSuccess { page ->
                        val filtered = filterShorts(page.items)
                        added.addAll(filtered.filterNot { it.url in existingUrls }.shuffled())
                        nextPg = page.nextPage
                    }
            }

            val distinctNew = added.distinctBy { it.url }
            recordSeenShorts(distinctNew)
            _shorts.update { cur ->
                cur.copy(
                    items = (cur.items + distinctNew).distinctBy { it.url },
                    nextToken = nextTok,
                    nextPage = nextPg,
                    isLoadingMore = false
                )
            }
        }
    }

    fun saveShortsIndex(index: Int) {
        _shorts.update { it.copy(activeIndex = index) }
    }

    private fun filterShorts(list: List<VideoCardItem>): List<VideoCardItem> {
        return list.filter { item ->
            !item.isLive && (item.url.contains("/shorts/") || item.durationSeconds in 1L..75L)
        }
    }
}
