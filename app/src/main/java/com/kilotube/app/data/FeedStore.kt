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

data class HomeFeedState(
    val selectedCategory: String = "Trending",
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
    val currentVideos: List<VideoCardItem>
        get() = videosByCategory[selectedCategory].orEmpty()

    val canLoadMore: Boolean
        get() = if (selectedCategory == FeedStore.CATEGORY_PERSONAL || selectedCategory == FeedStore.CATEGORY_LIVE) {
            !nextTokenByCategory[selectedCategory].isNullOrBlank() || nextPageByCategory[selectedCategory] != null
        } else {
            nextPageByCategory[selectedCategory] != null
        }
}

data class ShortsFeedState(
    val items: List<VideoCardItem> = emptyList(),
    val nextPage: Page? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val activeIndex: Int = 0
)

/**
 * Process-scoped reactive stores with infinite-scroll pagination support so navigating
 * to Player/Channel/Search or switching Video <-> Shorts never wipes loaded feeds or
 * resets scroll positions. Refreshes only on pull-to-refresh, logo tap, or auth change.
 */
object FeedStore {
    const val CATEGORY_PERSONAL = "Untuk Kamu"
    const val CATEGORY_TRENDING = "Trending"
    const val CATEGORY_LIVE = "Live"

    val homeCategoryQueries: Map<String, String?> = mapOf(
        CATEGORY_PERSONAL to null,
        CATEGORY_TRENDING to null,
        CATEGORY_LIVE to "live stream",
        "Musik" to "musik indonesia terbaru",
        "Gaming" to "gaming indonesia",
        "Tech" to "review gadget indonesia",
        "Podcast" to "podcast indonesia"
    )

    private const val SHORTS_QUERY = "#shorts indonesia"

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
            state.copy(
                selectedCategory = nextCategory,
                videosByCategory = state.videosByCategory - CATEGORY_PERSONAL,
                nextTokenByCategory = state.nextTokenByCategory - CATEGORY_PERSONAL,
                scrollIndex = 0,
                scrollOffset = 0,
                errorMessage = null
            )
        }
    }

    fun selectHomeCategory(category: String, session: AccountSession) {
        if (_home.value.selectedCategory == category && _home.value.videosByCategory[category]?.isNotEmpty() == true) {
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

    fun ensureHomeLoaded(session: AccountSession, forceRefresh: Boolean) {
        val category = _home.value.selectedCategory
        val cached = _home.value.videosByCategory[category]
        if (!forceRefresh && !cached.isNullOrEmpty()) return
        if (_home.value.isLoading || _home.value.isRefreshing) return

        val query = homeCategoryQueries[category]
        scope.launch {
            _home.update {
                it.copy(
                    isLoading = cached.isNullOrEmpty(),
                    isRefreshing = forceRefresh && !cached.isNullOrEmpty(),
                    isLoadingMore = false,
                    errorMessage = null
                )
            }
            when {
                category == CATEGORY_LIVE -> {
                    if (session.isLoggedIn) {
                        InnerTubeClient.fetchLiveFeed(session, continuationToken = null)
                            .onSuccess { page ->
                                _home.update { state ->
                                    state.copy(
                                        videosByCategory = state.videosByCategory + (category to page.items),
                                        nextTokenByCategory = state.nextTokenByCategory + (category to page.continuationToken),
                                        isLoading = false,
                                        isRefreshing = false
                                    )
                                }
                            }
                            .onFailure {
                                // Fallback to guest live search if YouTube Live hub fails
                                YouTubeRepository.searchVideosPaged("live stream", nextPage = null)
                                    .onSuccess { page ->
                                        val liveFirst = page.items.sortedByDescending { it.isLive }
                                        _home.update { state ->
                                            state.copy(
                                                videosByCategory = state.videosByCategory + (category to liveFirst),
                                                nextPageByCategory = state.nextPageByCategory + (category to page.nextPage),
                                                isLoading = false,
                                                isRefreshing = false
                                            )
                                        }
                                    }
                                    .onFailure { err ->
                                        _home.update {
                                            it.copy(
                                                isLoading = false,
                                                isRefreshing = false,
                                                errorMessage = err.localizedMessage ?: "Gagal memuat live"
                                            )
                                        }
                                    }
                            }
                    } else {
                        YouTubeRepository.searchVideosPaged("live stream", nextPage = null)
                            .onSuccess { page ->
                                val liveFirst = page.items.sortedByDescending { it.isLive }
                                _home.update { state ->
                                    state.copy(
                                        videosByCategory = state.videosByCategory + (category to liveFirst),
                                        nextPageByCategory = state.nextPageByCategory + (category to page.nextPage),
                                        isLoading = false,
                                        isRefreshing = false
                                    )
                                }
                            }
                            .onFailure { err ->
                                _home.update {
                                    it.copy(
                                        isLoading = false,
                                        isRefreshing = false,
                                        errorMessage = err.localizedMessage ?: "Gagal memuat live"
                                    )
                                }
                            }
                    }
                }
                category == CATEGORY_PERSONAL && session.isLoggedIn -> {
                    InnerTubeClient.fetchHomeFeed(session, continuationToken = null)
                        .onSuccess { page ->
                            _home.update { state ->
                                state.copy(
                                    videosByCategory = state.videosByCategory + (category to page.items),
                                    nextTokenByCategory = state.nextTokenByCategory + (category to page.continuationToken),
                                    isLoading = false,
                                    isRefreshing = false
                                )
                            }
                        }
                        .onFailure { err ->
                            _home.update {
                                it.copy(
                                    isLoading = false,
                                    isRefreshing = false,
                                    errorMessage = err.localizedMessage ?: "Gagal memuat feed"
                                )
                            }
                        }
                }
                query == null -> {
                    YouTubeRepository.getTrendingPaged(nextPage = null)
                        .onSuccess { page ->
                            _home.update { state ->
                                state.copy(
                                    videosByCategory = state.videosByCategory + (category to page.items),
                                    nextPageByCategory = state.nextPageByCategory + (category to page.nextPage),
                                    isLoading = false,
                                    isRefreshing = false
                                )
                            }
                        }
                        .onFailure { err ->
                            _home.update {
                                it.copy(
                                    isLoading = false,
                                    isRefreshing = false,
                                    errorMessage = err.localizedMessage ?: "Gagal memuat feed"
                                )
                            }
                        }
                }
                else -> {
                    YouTubeRepository.searchVideosPaged(query, nextPage = null)
                        .onSuccess { page ->
                            _home.update { state ->
                                state.copy(
                                    videosByCategory = state.videosByCategory + (category to page.items),
                                    nextPageByCategory = state.nextPageByCategory + (category to page.nextPage),
                                    isLoading = false,
                                    isRefreshing = false
                                )
                            }
                        }
                        .onFailure { err ->
                            _home.update {
                                it.copy(
                                    isLoading = false,
                                    isRefreshing = false,
                                    errorMessage = err.localizedMessage ?: "Gagal memuat feed"
                                )
                            }
                        }
                }
            }
        }
    }

    fun loadMoreHome(session: AccountSession) {
        val state = _home.value
        if (state.isLoading || state.isRefreshing || state.isLoadingMore) return
        val category = state.selectedCategory
        if (!state.canLoadMore) return

        val query = homeCategoryQueries[category]
        scope.launch {
            _home.update { it.copy(isLoadingMore = true) }
            when {
                category == CATEGORY_LIVE && session.isLoggedIn && !state.nextTokenByCategory[category].isNullOrBlank() -> {
                    val token = state.nextTokenByCategory[category]
                    InnerTubeClient.fetchLiveFeed(session, continuationToken = token)
                        .onSuccess { page ->
                            _home.update { cur ->
                                val existing = cur.videosByCategory[category].orEmpty()
                                val merged = (existing + page.items).distinctBy { it.url }
                                cur.copy(
                                    videosByCategory = cur.videosByCategory + (category to merged),
                                    nextTokenByCategory = cur.nextTokenByCategory + (category to page.continuationToken),
                                    isLoadingMore = false
                                )
                            }
                        }
                        .onFailure {
                            _home.update { it.copy(isLoadingMore = false) }
                        }
                }
                category == CATEGORY_PERSONAL && session.isLoggedIn -> {
                    val token = state.nextTokenByCategory[category]
                    InnerTubeClient.fetchHomeFeed(session, continuationToken = token)
                        .onSuccess { page ->
                            _home.update { cur ->
                                val existing = cur.videosByCategory[category].orEmpty()
                                val merged = (existing + page.items).distinctBy { it.url }
                                cur.copy(
                                    videosByCategory = cur.videosByCategory + (category to merged),
                                    nextTokenByCategory = cur.nextTokenByCategory + (category to page.continuationToken),
                                    isLoadingMore = false
                                )
                            }
                        }
                        .onFailure {
                            _home.update { it.copy(isLoadingMore = false) }
                        }
                }
                query == null -> {
                    val nextPage = state.nextPageByCategory[category]
                    YouTubeRepository.getTrendingPaged(nextPage)
                        .onSuccess { page ->
                            _home.update { cur ->
                                val existing = cur.videosByCategory[category].orEmpty()
                                val merged = (existing + page.items).distinctBy { it.url }
                                cur.copy(
                                    videosByCategory = cur.videosByCategory + (category to merged),
                                    nextPageByCategory = cur.nextPageByCategory + (category to page.nextPage),
                                    isLoadingMore = false
                                )
                            }
                        }
                        .onFailure {
                            _home.update { it.copy(isLoadingMore = false) }
                        }
                }
                else -> {
                    val nextPage = state.nextPageByCategory[category]
                    YouTubeRepository.searchVideosPaged(query, nextPage)
                        .onSuccess { page ->
                            _home.update { cur ->
                                val existing = cur.videosByCategory[category].orEmpty()
                                val merged = (existing + page.items).distinctBy { it.url }
                                cur.copy(
                                    videosByCategory = cur.videosByCategory + (category to merged),
                                    nextPageByCategory = cur.nextPageByCategory + (category to page.nextPage),
                                    isLoadingMore = false
                                )
                            }
                        }
                        .onFailure {
                            _home.update { it.copy(isLoadingMore = false) }
                        }
                }
            }
        }
    }

    fun saveHomeScroll(index: Int, offset: Int) {
        _home.update { it.copy(scrollIndex = index, scrollOffset = offset) }
    }

    fun ensureShortsLoaded(forceRefresh: Boolean) {
        val state = _shorts.value
        if (!forceRefresh && state.items.isNotEmpty()) return
        if (state.isLoading) return

        scope.launch {
            _shorts.update {
                it.copy(
                    isLoading = true,
                    isLoadingMore = false,
                    errorMessage = null,
                    activeIndex = if (forceRefresh) 0 else it.activeIndex
                )
            }
            YouTubeRepository.searchVideosPaged(SHORTS_QUERY, nextPage = null)
                .onSuccess { page ->
                    val filtered = filterShorts(page.items)
                    _shorts.update {
                        it.copy(
                            items = filtered.ifEmpty { page.items },
                            nextPage = page.nextPage,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _shorts.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Gagal memuat Shorts"
                        )
                    }
                }
        }
    }

    fun loadMoreShorts() {
        val state = _shorts.value
        if (state.isLoading || state.isLoadingMore) return
        val nextPage = state.nextPage ?: return

        scope.launch {
            _shorts.update { it.copy(isLoadingMore = true) }
            YouTubeRepository.searchVideosPaged(SHORTS_QUERY, nextPage)
                .onSuccess { page ->
                    val filtered = filterShorts(page.items).ifEmpty { page.items }
                    _shorts.update { cur ->
                        cur.copy(
                            items = (cur.items + filtered).distinctBy { it.url },
                            nextPage = page.nextPage,
                            isLoadingMore = false
                        )
                    }
                }
                .onFailure {
                    _shorts.update { it.copy(isLoadingMore = false) }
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
