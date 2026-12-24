package com.kilotube.app.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import java.io.File
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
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

data class MusicPlayerState(
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isLoadingTrack: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val bitrateKbps: Int = 0,
    val isPlayingOffline: Boolean = false,
    val errorMessage: String? = null,
    val lyrics: TrackLyrics? = null,
    val isLoadingLyrics: Boolean = false,
    val isExpanded: Boolean = false
)

@OptIn(UnstableApi::class)
object MusicPlayerController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var appContext: Context? = null
    private var exoPlayer: ExoPlayer? = null
    private var resolveJob: Job? = null
    private var lyricsJob: Job? = null
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private val dataSourceFactory by lazy {
        YoutubeChunkedDataSource.Factory(
            OkHttpDataSource.Factory(OkHttpDownloader.playbackClient)
        )
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun getOrCreatePlayer(context: Context): ExoPlayer {
        appContext = context.applicationContext
        exoPlayer?.let { return it }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(20_000, 60_000, 1_200, 3_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val player = ExoPlayer.Builder(context.applicationContext)
            .setLoadControl(loadControl)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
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
                _state.update {
                    it.copy(
                        isBuffering = playbackState == Player.STATE_BUFFERING,
                        durationMs = if (player.duration > 0L) player.duration else it.durationMs
                    )
                }
                if (playbackState == Player.STATE_ENDED) {
                    if (_state.value.repeatMode == Player.REPEAT_MODE_ONE) {
                        player.seekTo(0L)
                        player.play()
                    } else {
                        playNext()
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _state.update {
                    it.copy(
                        isLoadingTrack = false,
                        isBuffering = false,
                        errorMessage = error.localizedMessage ?: "Gagal memutar audio"
                    )
                }
            }
        })

        exoPlayer = player
        return player
    }

    fun playTrack(
        track: MusicTrack,
        queue: List<MusicTrack> = listOf(track),
        openFullPlayer: Boolean = false
    ) {
        val ctx = appContext ?: return
        VideoPlayerController.pause()
        val normalizedQueue = queue.ifEmpty { listOf(track) }
        val index = normalizedQueue.indexOfFirst { it.url == track.url }.takeIf { it >= 0 } ?: 0

        _state.update {
            it.copy(
                currentTrack = track,
                queue = normalizedQueue,
                currentIndex = index,
                isLoadingTrack = true,
                isBuffering = true,
                positionMs = 0L,
                durationMs = if (track.durationSeconds > 0) track.durationSeconds * 1000L else 0L,
                errorMessage = null,
                lyrics = null,
                isLoadingLyrics = false,
                isExpanded = openFullPlayer || it.isExpanded
            )
        }

        resolveJob?.cancel()
        resolveJob = scope.launch {
            // Instant offline playback when the song has been saved by the user
            val offlineEntry = OfflineMusicManager.getOfflineTrack(track.url)
            if (offlineEntry != null) {
                val player = getOrCreatePlayer(ctx)
                val localUri = Uri.fromFile(File(offlineEntry.audioPath))
                val artUri = offlineEntry.artworkPath
                    ?.takeIf { File(it).exists() }
                    ?.let { Uri.fromFile(File(it)) }
                val metadata = MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setArtworkUri(artUri)
                    .build()
                val item = MediaItem.Builder()
                    .setUri(localUri)
                    .setMediaId(track.url)
                    .setMediaMetadata(metadata)
                    .build()
                val localSource = ProgressiveMediaSource.Factory(DefaultDataSource.Factory(ctx))
                    .createMediaSource(item)

                player.setMediaSource(localSource)
                player.prepare()
                player.playWhenReady = true

                runCatching {
                    ctx.startService(Intent(ctx, MusicPlaybackService::class.java))
                }

                val offlineLyrics = OfflineMusicManager.loadOfflineLyrics(track.url)
                _state.update {
                    it.copy(
                        currentTrack = offlineEntry.toMusicTrack(),
                        isLoadingTrack = false,
                        isBuffering = false,
                        isPlayingOffline = true,
                        bitrateKbps = 0,
                        lyrics = offlineLyrics
                    )
                }
                if (offlineLyrics == null) {
                    loadLyricsFor(track)
                }
                return@launch
            }

            YouTubeMusicRepository.resolveAudio(track.url)
                .onSuccess { resolved ->
                    val player = getOrCreatePlayer(ctx)
                    val metadata = MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setArtworkUri(track.artworkUrl?.let { Uri.parse(it) })
                        .build()
                    val item = MediaItem.Builder()
                        .setUri(resolved.audioUrl)
                        .setMediaId(track.url)
                        .setMediaMetadata(metadata)
                        .build()
                    val source = ProgressiveMediaSource.Factory(dataSourceFactory)
                        .createMediaSource(item)

                    player.setMediaSource(source)
                    player.prepare()
                    player.playWhenReady = true

                    // Connect MediaSessionService smoothly without risking ForegroundService timeout
                    runCatching {
                        val intent = Intent(ctx, MusicPlaybackService::class.java)
                        ctx.startService(intent)
                    }

                    // If queue only had this single track, populate Up Next from related tracks
                    val updatedQueue = if (_state.value.queue.size <= 1 && resolved.relatedTracks.isNotEmpty()) {
                        listOf(track) + resolved.relatedTracks.filterNot { it.url == track.url }
                    } else {
                        _state.value.queue
                    }

                    _state.update {
                        it.copy(
                            isLoadingTrack = false,
                            isPlayingOffline = false,
                            bitrateKbps = resolved.bitrateKbps,
                            queue = updatedQueue
                        )
                    }
                    loadLyricsFor(track)
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isLoadingTrack = false,
                            isBuffering = false,
                            errorMessage = err.localizedMessage ?: "Gagal mengambil stream audio"
                        )
                    }
                }
        }
    }

    private fun loadLyricsFor(track: MusicTrack) {
        lyricsJob?.cancel()
        lyricsJob = scope.launch {
            _state.update { it.copy(isLoadingLyrics = true, lyrics = null) }
            val result = YouTubeMusicRepository.fetchLyrics(track)
            if (_state.value.currentTrack?.url == track.url) {
                _state.update { it.copy(lyrics = result, isLoadingLyrics = false) }
            }
        }
    }

    fun playNext() {
        val current = _state.value
        val q = current.queue
        if (q.isEmpty()) return
        val nextIndex = when {
            current.shuffleEnabled && q.size > 1 -> {
                val candidates = q.indices.filter { it != current.currentIndex }
                candidates.random()
            }
            current.currentIndex + 1 < q.size -> current.currentIndex + 1
            current.repeatMode == Player.REPEAT_MODE_ALL -> 0
            else -> return
        }
        playTrack(q[nextIndex], q, openFullPlayer = false)
    }

    fun playPrevious() {
        val player = exoPlayer
        if (player != null && player.currentPosition > 3500L) {
            player.seekTo(0L)
            _state.update { it.copy(positionMs = 0L) }
            return
        }
        val current = _state.value
        val q = current.queue
        if (q.isEmpty()) return
        val prevIndex = if (current.currentIndex > 0) current.currentIndex - 1 else q.lastIndex
        playTrack(q[prevIndex], q, openFullPlayer = false)
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun pause() {
        exoPlayer?.pause()
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        player.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        _state.update { it.copy(repeatMode = next) }
    }

    fun setExpanded(expanded: Boolean) {
        _state.update { it.copy(isExpanded = expanded) }
    }

    fun stopAndDismiss() {
        resolveJob?.cancel()
        lyricsJob?.cancel()
        stopTicker()
        exoPlayer?.stop()
        _state.value = MusicPlayerState()
        appContext?.let { ctx ->
            runCatching { ctx.stopService(Intent(ctx, MusicPlaybackService::class.java)) }
        }
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (true) {
                val player = exoPlayer
                if (player != null) {
                    _state.update {
                        it.copy(
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            durationMs = if (player.duration > 0L) player.duration else it.durationMs
                        )
                    }
                }
                delay(if (_state.value.isExpanded) 60L else 400L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }
}
