package com.kilotube.app.data

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VideoPlayerState(
    val activeUrl: String? = null,
    val previewCard: VideoCardItem? = null,
    val detail: VideoDetail? = null,
    val selectedStream: VideoStreamOption? = null,
    val selectedAudioTrack: AudioTrackOption? = null,
    val selectedSubtitle: SubtitleOption? = null,
    val playbackSpeed: Float = 1.0f,
    val backgroundAudioEnabled: Boolean = false,
    val isExpanded: Boolean = false,
    val isLoading: Boolean = false,
    val isBuffering: Boolean = false,
    val isPlaying: Boolean = false,
    val isEnded: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
    val isWaitingRoom: Boolean = false,
    val waitingRoomMessage: String? = null,
    val waitingRoomInfo: WaitingRoomInfo? = null,
    val waitingRoomScheduleDeltaSec: Long? = null,
    val waitingRoomLastCheckedMs: Long = 0L,
    val isMembersOnlyGate: Boolean = false,
    val membersOnlyMessage: String? = null,
    val playerError: String? = null,
    val sponsorSegments: List<SponsorSegment> = emptyList(),
    val skippedSegmentStarts: Set<Long> = emptySet(),
    val sponsorToastText: String? = null,
    val dislikeCount: Long? = null,
    val comments: List<CommentItem> = emptyList(),
    val commentsLoading: Boolean = false,
    val commentsLoadedForUrl: String? = null,
    val isLooping: Boolean = false,
    val sleepTimerRemainingSec: Long? = null,
    val sleepTimerEndOfVideo: Boolean = false,
    val queue: List<VideoCardItem> = emptyList(),
    val queueIndex: Int = -1,
    val userRating: String = "NONE", // NONE | LIKE | DISLIKE
    val isSubscribed: Boolean = false
)

/**
 * Persistent process-scoped video controller with:
 * - 9.5 MB chunked DataSource (defeats YouTube throttling & mid-stream 403/Source error)
 * - Generous LoadControl + WAKE_MODE_NETWORK (stops constant buffering & audio crackle)
 * - Auto-retry with fresh stream extraction preserving exact playback position
 * - Non-destructive minimize into VideoMiniPlayer
 */
@OptIn(UnstableApi::class)
object VideoPlayerController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var appContext: Context? = null
    private var exoPlayer: ExoPlayer? = null
    private var loadJob: Job? = null
    private var tickerJob: Job? = null
    private var waitingRoomPollJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var toastJob: Job? = null
    private var hasAutoRetriedForCurrent: Boolean = false
    private var tickerTickCount: Int = 0

    private val _state = MutableStateFlow(VideoPlayerState())
    val state: StateFlow<VideoPlayerState> = _state.asStateFlow()

    private val dataSourceFactory by lazy {
        YoutubeChunkedDataSource.Factory(
            OkHttpDataSource.Factory(OkHttpDownloader.playbackClient)
        )
    }

    // Fail fast on HTTP 400/403/404/410 instead of wasting ~4s retrying inside ExoPlayer before falling back
    private val fastFailErrorPolicy = object : DefaultLoadErrorHandlingPolicy() {
        override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            val httpErr = loadErrorInfo.exception as? HttpDataSource.InvalidResponseCodeException
            if (httpErr != null && httpErr.responseCode in listOf(400, 403, 404, 410)) {
                return C.TIME_UNSET
            }
            return super.getRetryDelayMsFor(loadErrorInfo)
        }

        override fun getMinimumLoadableRetryCount(dataType: Int): Int = 2
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun getOrCreatePlayer(context: Context): ExoPlayer {
        appContext = context.applicationContext
        exoPlayer?.let { return it }

        // Balanced buffer: fast startup (600ms) and snappy rebuffer recovery (1.5s) while keeping 20s-60s ahead
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 20_000,
                /* maxBufferMs = */ 60_000,
                /* bufferForPlaybackMs = */ 600,
                /* bufferForPlaybackAfterRebufferMs = */ 1_500
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val player = ExoPlayer.Builder(context.applicationContext)
            .setLoadControl(loadControl)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) {
                    AudioEffectsManager.attach(player.audioSessionId)
                    startTicker()
                } else {
                    stopTicker()
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                AudioEffectsManager.attach(audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> {
                        hasAutoRetriedForCurrent = false
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                isEnded = false,
                                durationMs = if (player.duration > 0L) player.duration else it.durationMs
                            )
                        }
                    }
                    Player.STATE_ENDED -> {
                        stopTicker()
                        val cur = _state.value
                        val curVid = cur.detail?.videoId ?: cur.activeUrl?.let { YouTubeExtrasApi.extractVideoId(it) }
                        WatchHistoryStore.savePosition(curVid, player.duration.coerceAtLeast(0L), player.duration.coerceAtLeast(0L))
                        android.util.Log.i(
                            "KiloTubePlayer",
                            "STATE_ENDED url=${cur.activeUrl} pos=${player.currentPosition} dur=${player.duration}"
                        )
                        if (cur.sleepTimerEndOfVideo) {
                            cancelSleepTimer()
                            _state.update {
                                val finalDuration = if (player.duration > 0L) player.duration else it.durationMs
                                it.copy(
                                    isBuffering = false,
                                    isPlaying = false,
                                    isEnded = true,
                                    durationMs = finalDuration,
                                    positionMs = finalDuration,
                                    sponsorToastText = "Sleep timer selesai"
                                )
                            }
                            return
                        }
                        // Advance playlist queue or auto-play first related video
                        if (cur.queue.isNotEmpty() && cur.queueIndex in 0 until cur.queue.lastIndex) {
                            playNext()
                            return
                        }
                        if (AppSettingsManager.settings.value.autoPlayNext && cur.detail?.isLive != true) {
                            val nextRelated = cur.detail?.relatedVideos?.firstOrNull { !it.isMembersOnly && !it.isLive }
                            if (nextRelated != null) {
                                openVideo(nextRelated.url, nextRelated)
                                return
                            }
                        }
                        _state.update {
                            val finalDuration = if (player.duration > 0L) player.duration else it.durationMs
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                isEnded = true,
                                durationMs = finalDuration,
                                positionMs = finalDuration.coerceAtLeast(player.currentPosition.coerceAtLeast(0L))
                            )
                        }
                    }
                    else -> {
                        _state.update {
                            it.copy(
                                isBuffering = playbackState == Player.STATE_BUFFERING,
                                durationMs = if (player.duration > 0L) player.duration else it.durationMs
                            )
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val cur = _state.value
                val d = cur.detail
                val resumeAt = player.currentPosition.coerceAtLeast(cur.positionMs)
                android.util.Log.w(
                    "KiloTubePlayer",
                    "onPlayerError code=${error.errorCodeName} pos=$resumeAt msg=${error.message}"
                )

                if (d != null) {
                    // 1. Retry without subtitle if subtitle track caused failure
                    if (cur.selectedSubtitle != null) {
                        _state.update { it.copy(selectedSubtitle = null) }
                        playOptionInternal(d, cur.selectedStream, null, cur.selectedAudioTrack, preservePosition = true)
                        return
                    }
                    // 2. Fallback from adaptive video+audio merge to muxed stream
                    if (cur.selectedStream != null && !cur.selectedStream.isMuxed) {
                        val muxedFallback = d.streamOptions.firstOrNull { it.isMuxed }
                        if (muxedFallback != null) {
                            _state.update { it.copy(selectedStream = muxedFallback) }
                            playOptionInternal(d, muxedFallback, null, cur.selectedAudioTrack, preservePosition = true)
                            return
                        }
                    }
                    // 3. Fallback to HLS manifest if provided
                    if (!d.hlsUrl.isNullOrBlank() && cur.selectedStream != null) {
                        _state.update { it.copy(selectedStream = null) }
                        val hlsSource = HlsMediaSource.Factory(dataSourceFactory)
                            .setLoadErrorHandlingPolicy(fastFailErrorPolicy)
                            .createMediaSource(MediaItem.fromUri(d.hlsUrl))
                        player.setMediaSource(hlsSource)
                        player.prepare()
                        if (resumeAt > 0L) player.seekTo(resumeAt)
                        player.playWhenReady = true
                        return
                    }
                }

                // 4. Auto-re-extract once with fresh signed URLs (handles expired / throttled 403 URLs)
                val url = cur.activeUrl
                if (!hasAutoRetriedForCurrent && !url.isNullOrBlank()) {
                    hasAutoRetriedForCurrent = true
                    refreshStreamUrlPreservingPosition(url, resumeAt)
                    return
                }

                _state.update {
                    it.copy(
                        isBuffering = false,
                        playerError = error.localizedMessage ?: "Gagal memutar stream"
                    )
                }
            }
        })

        exoPlayer = player
        return player
    }

    private fun refreshStreamUrlPreservingPosition(url: String, resumeAtMs: Long) {
        loadJob?.cancel()
        loadJob = scope.launch {
            _state.update { it.copy(isBuffering = true, playerError = null) }
            YouTubeRepository.getVideoDetail(url)
                .onSuccess { fetched ->
                    if (_state.value.activeUrl != url) return@onSuccess
                    val preferred = pickDefaultStream(fetched)
                    val defaultAudio = fetched.audioTracks.firstOrNull { it.isOriginal && !it.isDubbed }
                        ?: fetched.audioTracks.firstOrNull { !it.isDubbed }
                        ?: fetched.audioTracks.firstOrNull()
                    _state.update {
                        it.copy(
                            detail = fetched,
                            selectedStream = preferred,
                            selectedAudioTrack = defaultAudio
                        )
                    }
                    playOptionInternal(
                        videoDetail = fetched,
                        option = preferred,
                        subtitle = null,
                        audioOverride = defaultAudio,
                        preservePosition = false,
                        explicitStartPosMs = resumeAtMs
                    )
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            playerError = err.localizedMessage ?: "Gagal memuat ulang stream"
                        )
                    }
                }
        }
    }

    fun openVideo(url: String, preview: VideoCardItem? = null) {
        val ctx = appContext ?: return

        val current = _state.value
        if (current.activeUrl == url && current.detail != null && current.errorMessage == null && current.playerError == null) {
            _state.update { it.copy(isExpanded = true) }
            return
        }

        hasAutoRetriedForCurrent = false
        stopTicker()
        stopWaitingRoomPoller()
        val player = getOrCreatePlayer(ctx)
        player.stop()
        player.clearMediaItems()

        // Persist outgoing video position before switching
        val prevVid = current.detail?.videoId ?: current.activeUrl?.let { YouTubeExtrasApi.extractVideoId(it) }
        if (current.detail?.isLive != true && current.durationMs > 0L) {
            WatchHistoryStore.savePosition(prevVid, player.currentPosition.coerceAtLeast(current.positionMs), current.durationMs)
        }

        _state.update {
            it.copy(
                activeUrl = url,
                previewCard = preview ?: it.previewCard?.takeIf { p -> p.url == url },
                detail = null,
                selectedStream = null,
                selectedAudioTrack = null,
                selectedSubtitle = null,
                userRating = "NONE",
                isSubscribed = false,
                isExpanded = true,
                isLoading = true,
                isBuffering = true,
                isPlaying = false,
                isEnded = false,
                positionMs = 0L,
                durationMs = (preview?.durationSeconds ?: 0L) * 1000L,
                errorMessage = null,
                isWaitingRoom = false,
                waitingRoomMessage = null,
                waitingRoomInfo = null,
                waitingRoomScheduleDeltaSec = null,
                waitingRoomLastCheckedMs = 0L,
                isMembersOnlyGate = false,
                membersOnlyMessage = null,
                playerError = null,
                sponsorSegments = emptyList(),
                skippedSegmentStarts = emptySet(),
                sponsorToastText = null,
                dislikeCount = null,
                comments = emptyList(),
                commentsLoading = false,
                commentsLoadedForUrl = null
            )
        }

        loadJob?.cancel()
        loadJob = scope.launch {
            YouTubeRepository.getVideoDetail(url)
                .onSuccess { fetched ->
                    val preferred = pickDefaultStream(fetched)
                    val defaultAudio = fetched.audioTracks.firstOrNull { it.isOriginal && !it.isDubbed }
                        ?: fetched.audioTracks.firstOrNull { !it.isDubbed }
                        ?: fetched.audioTracks.firstOrNull()

                    _state.update {
                        it.copy(
                            detail = fetched,
                            selectedStream = preferred,
                            selectedAudioTrack = defaultAudio,
                            isLoading = false,
                            durationMs = if (fetched.durationSeconds > 0) fetched.durationSeconds * 1000L else it.durationMs
                        )
                    }

                    playOptionInternal(
                        videoDetail = fetched,
                        option = preferred,
                        subtitle = null,
                        audioOverride = defaultAudio,
                        preservePosition = false
                    )

                    val vid = fetched.videoId
                    if (!vid.isNullOrBlank()) {
                        launch {
                            val segs = YouTubeExtrasApi.fetchSponsorSegments(vid)
                            if (_state.value.activeUrl == url) {
                                _state.update { it.copy(sponsorSegments = segs) }
                            }
                        }
                        if (AppSettingsManager.settings.value.rydEnabled) {
                            launch {
                                val dislikes = YouTubeExtrasApi.fetchDislikeCount(vid)
                                if (_state.value.activeUrl == url) {
                                    _state.update { it.copy(dislikeCount = dislikes) }
                                }
                            }
                        }
                    }
                }
                .onFailure { err ->
                    val raw = err.localizedMessage.orEmpty()
                    val membersMsg = parseMembersOnlyError(raw)
                    val waitingMsg = parseWaitingRoomMessage(raw)
                    if (membersMsg != null) {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = membersMsg,
                                isMembersOnlyGate = true,
                                membersOnlyMessage = membersMsg,
                                isWaitingRoom = false,
                                waitingRoomMessage = null,
                                waitingRoomInfo = null
                            )
                        }
                    } else if (waitingMsg != null) {
                        val vid = YouTubeExtrasApi.extractVideoId(url)
                        val initialInfo = if (!vid.isNullOrBlank()) {
                            YouTubeExtrasApi.fetchWaitingRoomInfo(vid)
                        } else null
                        if (_state.value.activeUrl != url) return@onFailure

                        if (initialInfo?.status == "OK") {
                            // Stream flipped live right between requests!
                            reloadCurrent()
                            return@onFailure
                        }

                        _state.update {
                            it.copy(
                                isLoading = false,
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = waitingMsg,
                                isWaitingRoom = true,
                                waitingRoomMessage = waitingMsg,
                                waitingRoomInfo = initialInfo,
                                waitingRoomScheduleDeltaSec = null,
                                waitingRoomLastCheckedMs = System.currentTimeMillis()
                            )
                        }
                        if (!vid.isNullOrBlank()) {
                            startWaitingRoomPoller(url, vid, initialInfo?.pollDelayMs ?: 15_000L)
                        }
                    } else {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = raw.ifBlank { "Gagal mengambil info video" },
                                isMembersOnlyGate = false,
                                membersOnlyMessage = null,
                                isWaitingRoom = false,
                                waitingRoomMessage = null,
                                waitingRoomInfo = null
                            )
                        }
                    }
                }
        }
    }

    private fun startWaitingRoomPoller(url: String, videoId: String, initialDelayMs: Long) {
        stopWaitingRoomPoller()
        waitingRoomPollJob = scope.launch {
            var delayMs = initialDelayMs.coerceIn(10_000L, 60_000L)
            while (true) {
                delay(delayMs)
                val cur = _state.value
                if (!cur.isWaitingRoom || cur.activeUrl != url) break

                val updated = YouTubeExtrasApi.fetchWaitingRoomInfo(videoId) ?: continue
                if (_state.value.activeUrl != url || !_state.value.isWaitingRoom) break

                if (updated.status == "OK") {
                    android.util.Log.i("KiloTubePlayer", "WaitingRoom went LIVE: $videoId")
                    stopWaitingRoomPoller()
                    reloadCurrent()
                    break
                }

                val prevStart = _state.value.waitingRoomInfo?.scheduledStartEpochSec
                val nextStart = updated.scheduledStartEpochSec
                val newDelta = if (prevStart != null && nextStart != null && nextStart != prevStart) {
                    android.util.Log.i(
                        "KiloTubePlayer",
                        "WaitingRoom rescheduled: $videoId delta=${nextStart - prevStart}s ($prevStart -> $nextStart)"
                    )
                    nextStart - prevStart
                } else {
                    _state.value.waitingRoomScheduleDeltaSec
                }

                delayMs = updated.pollDelayMs.coerceIn(10_000L, 60_000L)
                _state.update {
                    it.copy(
                        waitingRoomInfo = updated,
                        waitingRoomScheduleDeltaSec = newDelta,
                        waitingRoomLastCheckedMs = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    private fun stopWaitingRoomPoller() {
        waitingRoomPollJob?.cancel()
        waitingRoomPollJob = null
    }

    private fun parseMembersOnlyError(raw: String): String? {
        val hit = raw.contains("only available for members", ignoreCase = true) ||
            raw.contains("available for members", ignoreCase = true) ||
            raw.contains("available to this channel's members", ignoreCase = true) ||
            raw.contains("Join this channel to get access", ignoreCase = true) ||
            raw.contains("members-only", ignoreCase = true) ||
            raw.contains("members only", ignoreCase = true) ||
            raw.contains("channel's members", ignoreCase = true) ||
            raw.contains("SPONSORS_ONLY", ignoreCase = true) ||
            raw.contains("BADGE_STYLE_TYPE_MEMBERS_ONLY", ignoreCase = true) ||
            raw.contains("khusus pelanggan", ignoreCase = true) ||
            raw.contains("khusus member", ignoreCase = true) ||
            raw.contains("メンバー限定")
        if (!hit) return null
        return raw.ifBlank { "Video ini khusus untuk member channel." }
    }

    private fun parseWaitingRoomMessage(raw: String): String? {
        if (!raw.contains("LIVE_STREAM_OFFLINE", ignoreCase = true) &&
            !raw.contains("live event will begin", ignoreCase = true) &&
            !raw.contains("Premieres in", ignoreCase = true)
        ) {
            return null
        }

        val quoted = Regex("\"([^\"]+)\"").find(raw)?.groupValues?.getOrNull(1)?.trim()
            ?: raw.substringAfter("LIVE_STREAM_OFFLINE:", missingDelimiterValue = raw).trim()

        val relMatch = Regex("""begin in\s+(\d+)\s+(second|minute|hour|day)s?""", RegexOption.IGNORE_CASE)
            .find(quoted)
        if (relMatch != null) {
            val amount = relMatch.groupValues[1]
            val unitId = when (relMatch.groupValues[2].lowercase()) {
                "second" -> "detik"
                "minute" -> "menit"
                "hour" -> "jam"
                "day" -> "hari"
                else -> relMatch.groupValues[2]
            }
            return "Live belum dimulai — akan dimulai dalam $amount $unitId."
        }

        return if (quoted.isNotBlank()) quoted else "Live streaming ini belum dimulai."
    }

    fun reloadCurrent() {
        val url = _state.value.activeUrl ?: return
        val preview = _state.value.previewCard
        hasAutoRetriedForCurrent = false
        stopWaitingRoomPoller()
        _state.update {
            it.copy(
                detail = null,
                errorMessage = null,
                isWaitingRoom = false,
                waitingRoomMessage = null,
                waitingRoomInfo = null,
                waitingRoomScheduleDeltaSec = null,
                playerError = null
            )
        }
        openVideo(url, preview)
    }

    fun selectStream(option: VideoStreamOption) {
        val d = _state.value.detail ?: return
        _state.update { it.copy(selectedStream = option) }
        playOptionInternal(d, option, _state.value.selectedSubtitle, _state.value.selectedAudioTrack, preservePosition = true)
    }

    fun selectAudioTrack(track: AudioTrackOption) {
        val d = _state.value.detail ?: return
        _state.update { it.copy(selectedAudioTrack = track) }
        playOptionInternal(d, _state.value.selectedStream, _state.value.selectedSubtitle, track, preservePosition = true)
    }

    fun selectSubtitle(subtitle: SubtitleOption?) {
        val d = _state.value.detail ?: return
        _state.update { it.copy(selectedSubtitle = subtitle) }
        playOptionInternal(d, _state.value.selectedStream, subtitle, _state.value.selectedAudioTrack, preservePosition = true)
    }

    fun setPlaybackSpeed(speed: Float) {
        _state.update { it.copy(playbackSpeed = speed) }
        exoPlayer?.playbackParameters = PlaybackParameters(speed)
    }

    fun openQueue(items: List<VideoCardItem>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (items.isEmpty()) return
        val playable = if (shuffle) items.shuffled() else items
        val idx = startIndex.coerceIn(0, playable.lastIndex)
        _state.update { it.copy(queue = playable, queueIndex = idx) }
        val target = playable[idx]
        openVideo(target.url, target)
    }

    fun playNext() {
        val cur = _state.value
        val nextIdx = cur.queueIndex + 1
        if (cur.queue.isNotEmpty() && nextIdx in cur.queue.indices) {
            _state.update { it.copy(queueIndex = nextIdx) }
            val nextItem = cur.queue[nextIdx]
            openVideo(nextItem.url, nextItem)
        } else {
            val nextRel = cur.detail?.relatedVideos?.firstOrNull { !it.isMembersOnly } ?: return
            openVideo(nextRel.url, nextRel)
        }
    }

    fun playPrevious() {
        val cur = _state.value
        val prevIdx = cur.queueIndex - 1
        if (cur.queue.isNotEmpty() && prevIdx in cur.queue.indices) {
            _state.update { it.copy(queueIndex = prevIdx) }
            val prevItem = cur.queue[prevIdx]
            openVideo(prevItem.url, prevItem)
        } else {
            seekTo(0L)
        }
    }

    fun toggleLoop() {
        val next = !_state.value.isLooping
        _state.update { it.copy(isLooping = next) }
        exoPlayer?.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        cancelSleepTimer()
        if (minutes == null || minutes <= 0) return
        val totalSec = minutes * 60L
        _state.update { it.copy(sleepTimerRemainingSec = totalSec, sleepTimerEndOfVideo = false) }
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0L) {
                delay(1_000L)
                remaining -= 1L
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            exoPlayer?.pause()
            _state.update {
                it.copy(
                    sleepTimerRemainingSec = null,
                    sponsorToastText = "Sleep timer aktif — video dijeda"
                )
            }
            showTransientToast("Sleep timer aktif — video dijeda")
        }
    }

    fun setSleepTimerEndOfVideo() {
        cancelSleepTimer()
        _state.update { it.copy(sleepTimerEndOfVideo = true, sleepTimerRemainingSec = null) }
        showTransientToast("Video akan berhenti di akhir")
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _state.update { it.copy(sleepTimerRemainingSec = null, sleepTimerEndOfVideo = false) }
    }

    fun toggleLike() {
        val cur = _state.value
        val vid = cur.detail?.videoId ?: cur.activeUrl?.let { YouTubeExtrasApi.extractVideoId(it) } ?: return
        val session = SessionManager.session.value
        if (!session.isLoggedIn) {
            showTransientToast("Login dulu untuk Like video")
            return
        }
        val prev = cur.userRating
        val next = if (prev == "LIKE") "NONE" else "LIKE"
        _state.update { it.copy(userRating = next) }
        scope.launch {
            val res = if (next == "LIKE") {
                InnerTubeClient.likeVideo(session, vid)
            } else {
                InnerTubeClient.removeLike(session, vid)
            }
            res.onFailure {
                _state.update { it.copy(userRating = prev) }
                showTransientToast("Gagal menyinkronkan Like")
            }
        }
    }

    fun toggleDislike() {
        val cur = _state.value
        val vid = cur.detail?.videoId ?: cur.activeUrl?.let { YouTubeExtrasApi.extractVideoId(it) } ?: return
        val session = SessionManager.session.value
        if (!session.isLoggedIn) {
            showTransientToast("Login dulu untuk Dislike video")
            return
        }
        val prev = cur.userRating
        val next = if (prev == "DISLIKE") "NONE" else "DISLIKE"
        _state.update { it.copy(userRating = next) }
        scope.launch {
            val res = if (next == "DISLIKE") {
                InnerTubeClient.dislikeVideo(session, vid)
            } else {
                InnerTubeClient.removeLike(session, vid)
            }
            res.onFailure {
                _state.update { it.copy(userRating = prev) }
                showTransientToast("Gagal menyinkronkan Dislike")
            }
        }
    }

    fun toggleSubscribe() {
        val cur = _state.value
        val chUrl = cur.detail?.uploaderUrl ?: return
        val chId = Regex("""/channel/(UC[A-Za-z0-9_-]{20,})""").find(chUrl)?.groupValues?.getOrNull(1)
        if (chId.isNullOrBlank()) {
            showTransientToast("ID channel belum tersedia")
            return
        }
        val session = SessionManager.session.value
        if (!session.isLoggedIn) {
            showTransientToast("Login dulu untuk Subscribe")
            return
        }
        val next = !cur.isSubscribed
        _state.update { it.copy(isSubscribed = next) }
        scope.launch {
            val res = if (next) {
                InnerTubeClient.subscribeChannel(session, chId)
            } else {
                InnerTubeClient.unsubscribeChannel(session, chId)
            }
            res.onSuccess {
                showTransientToast(if (next) "Berhasil subscribe" else "Berhenti subscribe")
            }.onFailure {
                _state.update { it.copy(isSubscribed = !next) }
                showTransientToast("Gagal mengubah status subscribe")
            }
        }
    }

    fun enqueueDownload(context: Context, title: String, streamUrl: String, isAudio: Boolean): Boolean {
        return runCatching {
            val safeName = title.replace(Regex("""[\\/:*?"<>|]"""), "_").take(70).ifBlank { "kilotube_media" }
            val ext = if (isAudio) "m4a" else "mp4"
            val req = android.app.DownloadManager.Request(android.net.Uri.parse(streamUrl))
                .setTitle(title)
                .setDescription(if (isAudio) "Audio offline FekaTube" else "Video offline FekaTube")
                .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(
                    android.os.Environment.DIRECTORY_DOWNLOADS,
                    "FekaTube/$safeName.$ext"
                )
                .addRequestHeader("User-Agent", OkHttpDownloader.USER_AGENT)
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            dm.enqueue(req)
            showTransientToast("Mulai mengunduh $safeName.$ext")
            true
        }.getOrDefault(false)
    }

    private fun showTransientToast(msg: String) {
        _state.update { it.copy(sponsorToastText = msg) }
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(2_400L)
            _state.update { it.copy(sponsorToastText = null) }
        }
    }

    fun toggleBackgroundAudio() {
        _state.update { it.copy(backgroundAudioEnabled = !it.backgroundAudioEnabled) }
    }

    fun togglePlayPause() {
        val p = exoPlayer ?: return
        when {
            p.isPlaying -> p.pause()
            p.playbackState == Player.STATE_ENDED -> {
                _state.update { it.copy(isEnded = false, positionMs = 0L) }
                p.seekTo(0L)
                p.play()
            }
            else -> p.play()
        }
    }

    fun pause() {
        exoPlayer?.pause()
    }

    fun seekBy(deltaMs: Long) {
        val p = exoPlayer ?: return
        val target = (p.currentPosition + deltaMs).coerceIn(0L, p.duration.coerceAtLeast(0L))
        p.seekTo(target)
        _state.update { it.copy(positionMs = target, isEnded = false) }
    }

    fun seekTo(targetMs: Long) {
        val p = exoPlayer ?: return
        val target = targetMs.coerceIn(0L, p.duration.coerceAtLeast(0L))
        p.seekTo(target)
        _state.update { it.copy(positionMs = target, isEnded = false) }
    }

    fun loadCommentsIfNeeded() {
        val url = _state.value.activeUrl ?: return
        if (_state.value.commentsLoadedForUrl == url || _state.value.commentsLoading) return
        scope.launch {
            _state.update { it.copy(commentsLoading = true) }
            YouTubeRepository.getComments(url)
                .onSuccess { list ->
                    if (_state.value.activeUrl == url) {
                        _state.update {
                            it.copy(
                                comments = list,
                                commentsLoadedForUrl = url,
                                commentsLoading = false
                            )
                        }
                    }
                }
                .onFailure {
                    _state.update { it.copy(commentsLoading = false) }
                }
        }
    }

    fun minimize() {
        _state.update { it.copy(isExpanded = false) }
    }

    fun expand() {
        if (_state.value.activeUrl != null) {
            _state.update { it.copy(isExpanded = true) }
        }
    }

    fun openLocalMedia(item: OfflineMediaItem) {
        val ctx = appContext ?: return
        hasAutoRetriedForCurrent = true // No remote retry needed for local files
        stopTicker()
        stopWaitingRoomPoller()
        val player = getOrCreatePlayer(ctx)
        player.stop()
        player.clearMediaItems()

        val card = VideoCardItem(
            url = item.uriString,
            title = item.title,
            uploaderName = if (item.isAudio) "Audio Offline" else "Video Offline",
            uploaderAvatarUrl = null,
            thumbnailUrl = null,
            durationSeconds = 0L,
            viewCount = 0L,
            uploadDate = OfflineDownloadsManager.formatBytes(item.sizeBytes),
            isLive = false
        )
        val localDetail = VideoDetail(
            url = item.uriString,
            videoId = null,
            title = item.title,
            uploaderName = if (item.isAudio) "Audio Offline" else "Video Offline",
            uploaderUrl = null,
            uploaderAvatarUrl = null,
            subscriberCount = -1L,
            viewCount = 0L,
            likeCount = -1L,
            uploadDate = OfflineDownloadsManager.formatBytes(item.sizeBytes),
            description = "File lokal tersimpan di Downloads/FekaTube",
            durationSeconds = 0L,
            isLive = false,
            hlsUrl = null,
            dashMpdUrl = null,
            streamOptions = emptyList(),
            audioTracks = emptyList(),
            subtitles = emptyList(),
            chapters = emptyList(),
            relatedVideos = emptyList()
        )
        _state.update {
            VideoPlayerState(
                activeUrl = item.uriString,
                previewCard = card,
                detail = localDetail,
                isExpanded = true,
                isLoading = false,
                isBuffering = false
            )
        }
        val mediaItem = MediaItem.fromUri(Uri.parse(item.uriString))
        player.setMediaItem(mediaItem)
        player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        player.repeatMode = if (_state.value.isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.prepare()
        player.playWhenReady = true
    }

    fun close() {
        loadJob?.cancel()
        toastJob?.cancel()
        stopTicker()
        stopWaitingRoomPoller()
        AudioEffectsManager.release()
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
        _state.value = VideoPlayerState()
    }

    private fun playOptionInternal(
        videoDetail: VideoDetail,
        option: VideoStreamOption?,
        subtitle: SubtitleOption?,
        audioOverride: AudioTrackOption?,
        preservePosition: Boolean,
        explicitStartPosMs: Long = 0L
    ) {
        val player = appContext?.let { getOrCreatePlayer(it) } ?: return
        val resumePos = when {
            explicitStartPosMs > 0L -> explicitStartPosMs
            preservePosition -> player.currentPosition.coerceAtLeast(0L)
            else -> 0L
        }
        _state.update { it.copy(playerError = null, isEnded = false) }

        val effectiveAudioUrl = audioOverride?.url ?: option?.audioUrl
        val baseSource: MediaSource? = when {
            videoDetail.isLive && !videoDetail.hlsUrl.isNullOrBlank() -> {
                HlsMediaSource.Factory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(fastFailErrorPolicy)
                    .createMediaSource(MediaItem.fromUri(videoDetail.hlsUrl))
            }
            option != null && !option.isMuxed && !effectiveAudioUrl.isNullOrBlank() -> {
                val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(fastFailErrorPolicy)
                    .createMediaSource(MediaItem.fromUri(option.videoUrl))
                val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(fastFailErrorPolicy)
                    .createMediaSource(MediaItem.fromUri(effectiveAudioUrl))
                // Use adjustPeriodTimeOffsets = false to prevent audio timestamp drift / crackle!
                MergingMediaSource(false, videoSource, audioSource)
            }
            option != null -> {
                ProgressiveMediaSource.Factory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(fastFailErrorPolicy)
                    .createMediaSource(MediaItem.fromUri(option.videoUrl))
            }
            !videoDetail.hlsUrl.isNullOrBlank() -> {
                HlsMediaSource.Factory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(fastFailErrorPolicy)
                    .createMediaSource(MediaItem.fromUri(videoDetail.hlsUrl))
            }
            else -> null
        }

        if (baseSource == null) {
            _state.update { it.copy(playerError = "Stream video tidak tersedia.") }
            return
        }

        val finalSource: MediaSource = if (subtitle != null && !videoDetail.isLive) {
            val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.url))
                .setMimeType(subtitle.mimeType)
                .setLanguage(subtitle.languageTag)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val subSource = SingleSampleMediaSource.Factory(dataSourceFactory)
                .setLoadErrorHandlingPolicy(fastFailErrorPolicy)
                .createMediaSource(subConfig, C.TIME_UNSET)
            MergingMediaSource(baseSource, subSource)
        } else {
            baseSource
        }

        player.setMediaSource(finalSource)
        player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        player.repeatMode = if (_state.value.isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.prepare()
        val savedResumeMs = if (!preservePosition && explicitStartPosMs == 0L && !videoDetail.isLive) {
            WatchHistoryStore.getResumePositionMs(videoDetail.videoId)
        } else 0L
        val effectiveStartMs = if (resumePos > 0L) resumePos else savedResumeMs
        if (effectiveStartMs > 0L) {
            player.seekTo(effectiveStartMs)
            if (savedResumeMs > 0L) {
                val sec = savedResumeMs / 1000L
                val min = sec / 60L
                val rem = sec % 60L
                showTransientToast("Melanjutkan dari %02d:%02d".format(min, rem))
            }
        }
        player.playWhenReady = true
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerTickCount = 0
        tickerJob = scope.launch {
            while (true) {
                val player = exoPlayer
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = if (player.duration > 0L) player.duration else _state.value.durationMs
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }

                    val cur = _state.value
                    tickerTickCount++
                    if (tickerTickCount % 8 == 0 && cur.detail?.isLive != true && dur > 0L) {
                        val vid = cur.detail?.videoId ?: cur.activeUrl?.let { YouTubeExtrasApi.extractVideoId(it) }
                        WatchHistoryStore.savePosition(vid, pos, dur)
                    }
                    val appCfg = AppSettingsManager.settings.value
                    if (player.isPlaying && appCfg.sponsorBlockEnabled && cur.sponsorSegments.isNotEmpty()) {
                        val hit = cur.sponsorSegments.firstOrNull { seg ->
                            seg.category in appCfg.sponsorCategories &&
                                pos in seg.startMs until (seg.endMs - 400L) &&
                                seg.startMs !in cur.skippedSegmentStarts
                        }
                        if (hit != null) {
                            _state.update {
                                it.copy(
                                    skippedSegmentStarts = it.skippedSegmentStarts + hit.startMs,
                                    sponsorToastText = "${YouTubeExtrasApi.categoryLabel(hit.category)} dilewati"
                                )
                            }
                            player.seekTo(hit.endMs)
                            toastJob?.cancel()
                            toastJob = scope.launch {
                                delay(2200L)
                                _state.update { it.copy(sponsorToastText = null) }
                            }
                        }
                    }
                }
                delay(450L)
            }
        }
    }

    private fun pickDefaultStream(fetched: VideoDetail): VideoStreamOption? {
        val targetH = AppSettingsManager.settings.value.defaultQuality
        return fetched.streamOptions.firstOrNull { !it.isMuxed && it.height == targetH }
            ?: fetched.streamOptions.filter { !it.isMuxed && it.height <= targetH }.maxByOrNull { it.height }
            ?: fetched.streamOptions.filter { it.height <= targetH }.maxByOrNull { it.height }
            ?: fetched.streamOptions.firstOrNull { !it.isMuxed && it.height in 480..720 }
            ?: fetched.streamOptions.firstOrNull { it.height <= 1080 }
            ?: fetched.streamOptions.firstOrNull()
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }
}
