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
        get() = if (selectedCategory == FeedStore.CATEGORY_PERSONAL) {
            !nextTokenByCategory[selectedCategory].isNullOrBlank()
        } else {
            nextPageByCategory[selectedCategory] != null
        }
}

data class MusicFeedState(
    val selectedMood: String = "Pop Indo",
    val searchQuery: String = "",
    val isSearchMode: Boolean = false,
    val tracksByKey: Map<String, List<MusicTrack>> = emptyMap(),
    val nextPageByKey: Map<String, Page?> = emptyMap(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0
) {
    val currentKey: String
        get() = if (isSearchMode) "search:$searchQuery" else "mood:$selectedMood"
    val currentTracks: List<MusicTrack>
        get() = tracksByKey[currentKey].orEmpty()
    val canLoadMore: Boolean
        get() = nextPageByKey[currentKey] != null
}

/**
 * Process-scoped reactive stores with infinite-scroll pagination support so navigating
 * to Player/Channel/Search or switching Video <-> Musik never wipes loaded feeds or
 * resets scroll positions. Refreshes only on pull-to-refresh, logo tap, or auth change.
 */
object FeedStore {
    const val CATEGORY_PERSONAL = "Untuk Kamu"
    const val CATEGORY_TRENDING = "Trending"
    const val MOOD_OFFLINE = "Tersimpan"

    val homeCategoryQueries: Map<String, String?> = mapOf(
        CATEGORY_PERSONAL to null,
        CATEGORY_TRENDING to null,
        "Musik" to "musik indonesia terbaru",
        "Gaming" to "gaming indonesia",
        "Tech" to "review gadget indonesia",
        "Podcast" to "podcast indonesia"
    )

    val musicMoodQueries: List<Pair<String, String>> = listOf(
        "Pop Indo" to "lagu pop indonesia terbaru",
        "Trending" to "top songs indonesia 2026",
        "Galau" to "lagu galau indonesia",
        "Santai" to "lagu santai akustik indonesia",
        "Lo-Fi" to "lofi chill beats",
        "J-Pop" to "jpop popular hits",
        "Rock" to "rock hits",
        "EDM" to "electronic dance music hits"
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _home = MutableStateFlow(HomeFeedState())
    val home: StateFlow<HomeFeedState> = _home.asStateFlow()

    private val _music = MutableStateFlow(MusicFeedState())
    val music: StateFlow<MusicFeedState> = _music.asStateFlow()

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

    fun selectMusicMood(mood: String) {
        _music.update {
            it.copy(
                selectedMood = mood,
                searchQuery = "",
                isSearchMode = false,
                scrollIndex = 0,
                scrollOffset = 0,
                errorMessage = null
            )
        }
        if (mood != MOOD_OFFLINE) {
            ensureMusicLoaded(forceRefresh = false)
        }
    }

    fun updateMusicSearchQuery(query: String) {
        _music.update { it.copy(searchQuery = query) }
    }

    fun searchMusic(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        _music.update {
            it.copy(
                searchQuery = trimmed,
                isSearchMode = true,
                scrollIndex = 0,
                scrollOffset = 0,
                errorMessage = null
            )
        }
        ensureMusicLoaded(forceRefresh = true)
    }

    fun resetMusicSearch() {
        _music.update { it.copy(searchQuery = "", isSearchMode = false, errorMessage = null) }
        if (_music.value.selectedMood != MOOD_OFFLINE) {
            ensureMusicLoaded(forceRefresh = false)
        }
    }

    fun ensureMusicLoaded(forceRefresh: Boolean) {
        val state = _music.value
        if (!state.isSearchMode && state.selectedMood == MOOD_OFFLINE) return
        val key = state.currentKey
        val cached = state.tracksByKey[key]
        if (!forceRefresh && !cached.isNullOrEmpty()) return
        if (state.isLoading || state.isRefreshing) return

        val query = if (state.isSearchMode) {
            state.searchQuery
        } else {
            musicMoodQueries.firstOrNull { it.first == state.selectedMood }?.second ?: state.selectedMood
        }

        scope.launch {
            _music.update {
                it.copy(
                    isLoading = cached.isNullOrEmpty(),
                    isRefreshing = forceRefresh && !cached.isNullOrEmpty(),
                    isLoadingMore = false,
                    errorMessage = null
                )
            }
            YouTubeMusicRepository.searchSongsPaged(query, nextPage = null)
                .onSuccess { page ->
                    _music.update { s ->
                        s.copy(
                            tracksByKey = s.tracksByKey + (key to page.items),
                            nextPageByKey = s.nextPageByKey + (key to page.nextPage),
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _music.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.localizedMessage ?: "Gagal memuat musik"
                        )
                    }
                }
        }
    }

    fun loadMoreMusic() {
        val state = _music.value
        if (!state.isSearchMode && state.selectedMood == MOOD_OFFLINE) return
        if (state.isLoading || state.isRefreshing || state.isLoadingMore) return
        val key = state.currentKey
        val nextPage = state.nextPageByKey[key] ?: return

        val query = if (state.isSearchMode) {
            state.searchQuery
        } else {
            musicMoodQueries.firstOrNull { it.first == state.selectedMood }?.second ?: state.selectedMood
        }

        scope.launch {
            _music.update { it.copy(isLoadingMore = true) }
            YouTubeMusicRepository.searchSongsPaged(query, nextPage)
                .onSuccess { page ->
                    _music.update { cur ->
                        val existing = cur.tracksByKey[key].orEmpty()
                        val merged = (existing + page.items).distinctBy { it.url }
                        cur.copy(
                            tracksByKey = cur.tracksByKey + (key to merged),
                            nextPageByKey = cur.nextPageByKey + (key to page.nextPage),
                            isLoadingMore = false
                        )
                    }
                }
                .onFailure {
                    _music.update { it.copy(isLoadingMore = false) }
                }
        }
    }

    fun saveMusicScroll(index: Int, offset: Int) {
        _music.update { it.copy(scrollIndex = index, scrollOffset = offset) }
    }
}
