package com.kilotube.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryTab(val label: String, val browseId: String) {
    HISTORY("Riwayat", "FEhistory"),
    WATCH_LATER("Tonton Nanti", "VLWL"),
    LIKED("Disukai", "VLLL"),
    PLAYLISTS("Playlist", "FEplaylist_aggregation"),
    SUBSCRIPTIONS("Subscription", "FEsubscriptions"),
    DOWNLOADS("Offline", "LOCAL_DOWNLOADS")
}

data class LibraryState(
    val selectedTab: LibraryTab = LibraryTab.HISTORY,
    val videosByTab: Map<LibraryTab, List<VideoCardItem>> = emptyMap(),
    val playlists: List<PlaylistCardItem> = emptyList(),
    val nextTokenByTab: Map<LibraryTab, String?> = emptyMap(),
    val loadedTabs: Set<LibraryTab> = emptySet(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorByTab: Map<LibraryTab, String?> = emptyMap()
) {
    val currentVideos: List<VideoCardItem>
        get() = videosByTab[selectedTab].orEmpty()

    val currentError: String?
        get() = errorByTab[selectedTab]

    val canLoadMore: Boolean
        get() = !nextTokenByTab[selectedTab].isNullOrBlank()
}

/**
 * Process-scoped store for the signed-in Google/YouTube account Library.
 * Immediately clears cached personal items whenever cookies change or user logs out.
 */
object LibraryStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    private var lastAuthCookieHash: Int = 0

    fun syncAuthState(session: AccountSession) {
        val currentHash = if (session.isLoggedIn) session.cookies.hashCode() else 0
        if (currentHash == lastAuthCookieHash) return
        lastAuthCookieHash = currentHash
        _state.value = LibraryState()
    }

    fun selectTab(tab: LibraryTab, session: AccountSession) {
        _state.update { it.copy(selectedTab = tab) }
        if (tab != LibraryTab.DOWNLOADS && session.isLoggedIn) {
            ensureLoaded(session, tab = tab, forceRefresh = false)
        }
    }

    fun ensureLoaded(
        session: AccountSession,
        tab: LibraryTab = _state.value.selectedTab,
        forceRefresh: Boolean = false
    ) {
        if (tab == LibraryTab.DOWNLOADS) return
        if (!session.isLoggedIn) return
        syncAuthState(session)

        val cur = _state.value
        val alreadyLoaded = tab in cur.loadedTabs
        if (!forceRefresh && alreadyLoaded) return
        if (cur.isLoading || cur.isRefreshing) return

        val hasExisting = if (tab == LibraryTab.PLAYLISTS) {
            cur.playlists.isNotEmpty()
        } else {
            cur.videosByTab[tab]?.isNotEmpty() == true
        }

        scope.launch {
            _state.update {
                it.copy(
                    isLoading = !hasExisting,
                    isRefreshing = forceRefresh && hasExisting,
                    isLoadingMore = false,
                    errorByTab = it.errorByTab - tab
                )
            }
            if (tab == LibraryTab.PLAYLISTS) {
                InnerTubeClient.fetchLibraryPlaylists(session, continuationToken = null)
                    .onSuccess { page ->
                        _state.update { st ->
                            st.copy(
                                playlists = page.items,
                                nextTokenByTab = st.nextTokenByTab + (tab to page.continuationToken),
                                loadedTabs = st.loadedTabs + tab,
                                isLoading = false,
                                isRefreshing = false,
                                errorByTab = st.errorByTab - tab
                            )
                        }
                    }
                    .onFailure { err ->
                        _state.update { st ->
                            st.copy(
                                isLoading = false,
                                isRefreshing = false,
                                errorByTab = st.errorByTab + (tab to (err.localizedMessage ?: "Gagal memuat playlist"))
                            )
                        }
                    }
            } else {
                InnerTubeClient.fetchLibraryVideos(session, browseId = tab.browseId, continuationToken = null)
                    .onSuccess { page ->
                        _state.update { st ->
                            st.copy(
                                videosByTab = st.videosByTab + (tab to page.items),
                                nextTokenByTab = st.nextTokenByTab + (tab to page.continuationToken),
                                loadedTabs = st.loadedTabs + tab,
                                isLoading = false,
                                isRefreshing = false,
                                errorByTab = st.errorByTab - tab
                            )
                        }
                    }
                    .onFailure { err ->
                        _state.update { st ->
                            st.copy(
                                isLoading = false,
                                isRefreshing = false,
                                errorByTab = st.errorByTab + (tab to (err.localizedMessage ?: "Gagal memuat ${tab.label}"))
                            )
                        }
                    }
            }
        }
    }

    fun removeVideoLocally(tab: LibraryTab, videoUrl: String) {
        _state.update { st ->
            val current = st.videosByTab[tab].orEmpty()
            st.copy(videosByTab = st.videosByTab + (tab to current.filterNot { it.url == videoUrl }))
        }
    }

    suspend fun createPlaylist(
        session: AccountSession,
        title: String,
        privacy: PlaylistPrivacy,
        description: String = "",
        initialVideoIds: List<String> = emptyList()
    ): Result<String> {
        val result = InnerTubeClient.createPlaylist(session, title, privacy, description, initialVideoIds)
        if (result.isSuccess) {
            val newId = result.getOrThrow()
            val newItem = PlaylistCardItem(
                playlistId = newId,
                title = title.trim(),
                subtitle = "${privacy.label} • Playlist",
                videoCountText = if (initialVideoIds.isNotEmpty()) "${initialVideoIds.size} video" else "0 video",
                thumbnailUrl = null,
                isPrivate = privacy == PlaylistPrivacy.PRIVATE,
                privacy = privacy
            )
            _state.update { st ->
                st.copy(
                    playlists = (listOf(newItem) + st.playlists).distinctBy { it.playlistId },
                    loadedTabs = st.loadedTabs + LibraryTab.PLAYLISTS
                )
            }
            // Keep optimistic item pinned right at the top; YouTube's FEplaylist_aggregation
            // can lag a few seconds before indexing a freshly created playlist.
        }
        return result
    }

    suspend fun editPlaylist(
        session: AccountSession,
        playlistId: String,
        newTitle: String,
        newDescription: String? = null,
        newPrivacy: PlaylistPrivacy
    ): Result<Unit> {
        val cleanId = playlistId.removePrefix("VL")
        val result = InnerTubeClient.editPlaylist(session, cleanId, newTitle, newDescription, newPrivacy)
        if (result.isSuccess) {
            _state.update { st ->
                st.copy(
                    playlists = st.playlists.map { item ->
                        if (item.cleanId == cleanId) {
                            item.copy(
                                title = newTitle.trim(),
                                subtitle = "${newPrivacy.label} • Playlist",
                                isPrivate = newPrivacy == PlaylistPrivacy.PRIVATE,
                                privacy = newPrivacy
                            )
                        } else item
                    }
                )
            }
        }
        return result
    }

    suspend fun deletePlaylist(
        session: AccountSession,
        playlistId: String
    ): Result<Unit> {
        val cleanId = playlistId.removePrefix("VL")
        val result = InnerTubeClient.deletePlaylist(session, cleanId)
        if (result.isSuccess) {
            _state.update { st ->
                st.copy(playlists = st.playlists.filterNot { it.cleanId == cleanId })
            }
        }
        return result
    }

    suspend fun addVideoToPlaylist(
        session: AccountSession,
        playlistId: String,
        videoId: String
    ): Result<Unit> {
        val result = InnerTubeClient.addVideoToPlaylist(session, playlistId, videoId)
        if (result.isSuccess) {
            val cleanId = playlistId.removePrefix("VL")
            if (cleanId == "WL") {
                ensureLoaded(session, LibraryTab.WATCH_LATER, forceRefresh = true)
            }
        }
        return result
    }

    suspend fun removeVideoFromTab(
        session: AccountSession,
        tab: LibraryTab,
        item: VideoCardItem
    ): Result<Unit> {
        val videoId = YouTubeExtrasApi.extractVideoId(item.url)
            ?: return Result.failure(IllegalArgumentException("ID video tidak valid"))
        val result = when (tab) {
            LibraryTab.WATCH_LATER -> InnerTubeClient.removeVideoFromPlaylist(session, "WL", videoId, item.setVideoId)
            LibraryTab.LIKED -> InnerTubeClient.removeLike(session, videoId)
            else -> return Result.failure(IllegalArgumentException("Aksi tidak didukung di tab ini"))
        }
        if (result.isSuccess) {
            removeVideoLocally(tab, item.url)
        }
        return result
    }

    fun loadMore(session: AccountSession) {
        if (!session.isLoggedIn) return
        val cur = _state.value
        val tab = cur.selectedTab
        if (cur.isLoading || cur.isRefreshing || cur.isLoadingMore) return
        val token = cur.nextTokenByTab[tab] ?: return

        scope.launch {
            _state.update { it.copy(isLoadingMore = true) }
            if (tab == LibraryTab.PLAYLISTS) {
                InnerTubeClient.fetchLibraryPlaylists(session, continuationToken = token)
                    .onSuccess { page ->
                        _state.update { st ->
                            st.copy(
                                playlists = (st.playlists + page.items).distinctBy { it.playlistId },
                                nextTokenByTab = st.nextTokenByTab + (tab to page.continuationToken),
                                isLoadingMore = false
                            )
                        }
                    }
                    .onFailure {
                        _state.update { it.copy(isLoadingMore = false) }
                    }
            } else {
                InnerTubeClient.fetchLibraryVideos(session, browseId = tab.browseId, continuationToken = token)
                    .onSuccess { page ->
                        _state.update { st ->
                            val existing = st.videosByTab[tab].orEmpty()
                            st.copy(
                                videosByTab = st.videosByTab + (tab to (existing + page.items).distinctBy { it.url }),
                                nextTokenByTab = st.nextTokenByTab + (tab to page.continuationToken),
                                isLoadingMore = false
                            )
                        }
                    }
                    .onFailure {
                        _state.update { it.copy(isLoadingMore = false) }
                    }
            }
        }
    }
}
