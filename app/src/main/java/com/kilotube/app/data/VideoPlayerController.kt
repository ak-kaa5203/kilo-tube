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
    val commentsLoadedForUrl: String? = null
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
    private var toastJob: Job? = null
    private var hasAutoRetriedForCurrent: Boolean = false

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
                if (isPlaying) startTicker() else stopTicker()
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
                        android.util.Log.i(
                            "KiloTubePlayer",
                            "STATE_ENDED url=${_state.value.activeUrl} pos=${player.currentPosition} dur=${player.duration}"
                        )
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
                    val defaultAudio = fetched.audioTracks.firstOrNull { it.isOriginal }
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

        _state.update {
            it.copy(
                activeUrl = url,
                previewCard = preview ?: it.previewCard?.takeIf { p -> p.url == url },
                detail = null,
                selectedStream = null,
                selectedAudioTrack = null,
                selectedSubtitle = null,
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
                    val defaultAudio = fetched.audioTracks.firstOrNull { it.isOriginal }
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
                        launch {
                            val dislikes = YouTubeExtrasApi.fetchDislikeCount(vid)
                            if (_state.value.activeUrl == url) {
                                _state.update { it.copy(dislikeCount = dislikes) }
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

    fun close() {
        loadJob?.cancel()
        toastJob?.cancel()
        stopTicker()
        stopWaitingRoomPoller()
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
        player.prepare()
        if (resumePos > 0L) {
            player.seekTo(resumePos)
        }
        player.playWhenReady = true
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (true) {
                val player = exoPlayer
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = if (player.duration > 0L) player.duration else _state.value.durationMs
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }

                    val cur = _state.value
                    if (player.isPlaying && cur.sponsorSegments.isNotEmpty()) {
                        val hit = cur.sponsorSegments.firstOrNull { seg ->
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
        // Default to crisp 720p (much lighter & faster on 2.4 GHz Wi-Fi / mobile); users can manually pick 1080p60
        return fetched.streamOptions.firstOrNull { !it.isMuxed && it.height == 720 }
            ?: fetched.streamOptions.firstOrNull { !it.isMuxed && it.height in 480..720 }
            ?: fetched.streamOptions.firstOrNull { !it.isMuxed && it.height <= 1080 }
            ?: fetched.streamOptions.firstOrNull { it.height <= 1080 }
            ?: fetched.streamOptions.firstOrNull()
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }
}
