package com.kilotube.app

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.kilotube.app.data.VideoPlayerController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.kilotube.app.data.AppLanguageManager
import com.kilotube.app.data.AppSettingsManager
import com.kilotube.app.data.LocalAppStrings
import com.kilotube.app.data.YouTubeExtrasApi
import com.kilotube.app.data.stringsFor
import com.kilotube.app.ui.navigation.KiloTubeNavHost
import com.kilotube.app.ui.theme.KiloTubeTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : ComponentActivity() {

    private val _pendingVideoUrl = MutableStateFlow<String?>(null)
    val pendingVideoUrl: StateFlow<String?> = _pendingVideoUrl.asStateFlow()

    private val _isInPip = MutableStateFlow(false)
    val isInPip: StateFlow<Boolean> = _isInPip.asStateFlow()

    @Volatile
    var pipEnabledForPlayer: Boolean = false

    private var pipReceiverRegistered = false
    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_REWIND -> VideoPlayerController.seekBy(-10_000L)
                ACTION_PIP_PLAY_PAUSE -> VideoPlayerController.togglePlayPause()
                ACTION_PIP_FORWARD -> VideoPlayerController.seekBy(10_000L)
            }
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* User choice respected; playback continues either way */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        requestNotificationPermissionIfNeeded()
        registerPipReceiver()
        // Keep the screen awake whenever KiloTube is open in the foreground
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        setContent {
            val currentLang by AppLanguageManager.language.collectAsState()
            val appSettings by AppSettingsManager.settings.collectAsState()
            val appStrings = stringsFor(currentLang)
            CompositionLocalProvider(LocalAppStrings provides appStrings) {
                KiloTubeTheme(
                    themeMode = appSettings.themeMode,
                    colorPalette = appSettings.colorPalette
                ) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        KiloTubeNavHost(activity = this@MainActivity)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    fun consumePendingVideoUrl() {
        _pendingVideoUrl.value = null
    }

    override fun onDestroy() {
        if (pipReceiverRegistered) {
            runCatching { unregisterReceiver(pipActionReceiver) }
            pipReceiverRegistered = false
        }
        super.onDestroy()
    }

    private fun registerPipReceiver() {
        if (pipReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_REWIND)
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_FORWARD)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(pipActionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(pipActionReceiver, filter)
        }
        pipReceiverRegistered = true
    }

    private fun buildPipParams(isPlaying: Boolean): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val rewPi = PendingIntent.getBroadcast(
            this, 101, Intent(ACTION_PIP_REWIND).setPackage(packageName), flags
        )
        val playPausePi = PendingIntent.getBroadcast(
            this, 102, Intent(ACTION_PIP_PLAY_PAUSE).setPackage(packageName), flags
        )
        val fwdPi = PendingIntent.getBroadcast(
            this, 103, Intent(ACTION_PIP_FORWARD).setPackage(packageName), flags
        )
        val actions = listOf(
            RemoteAction(
                Icon.createWithResource(this, android.R.drawable.ic_media_rew),
                "Mundur 10d",
                "Mundur 10 detik",
                rewPi
            ),
            RemoteAction(
                Icon.createWithResource(
                    this,
                    if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
                ),
                if (isPlaying) "Jeda" else "Putar",
                if (isPlaying) "Jeda video" else "Putar video",
                playPausePi
            ),
            RemoteAction(
                Icon.createWithResource(this, android.R.drawable.ic_media_ff),
                "Maju 10d",
                "Maju 10 detik",
                fwdPi
            )
        )
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(actions)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val autoPip = pipEnabledForPlayer && AppSettingsManager.settings.value.autoPipEnabled
            builder.setAutoEnterEnabled(autoPip)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    fun updatePipParams(isPlaying: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                buildPipParams(isPlaying)?.let { setPictureInPictureParams(it) }
            }
        }
    }

    fun enterVideoPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = buildPipParams(VideoPlayerController.state.value.isPlaying) ?: return
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (pipEnabledForPlayer && AppSettingsManager.settings.value.autoPipEnabled) {
            enterVideoPip()
        }
    }

    companion object {
        const val ACTION_PIP_REWIND = "com.kilotube.app.PIP_REWIND"
        const val ACTION_PIP_PLAY_PAUSE = "com.kilotube.app.PIP_PLAY_PAUSE"
        const val ACTION_PIP_FORWARD = "com.kilotube.app.PIP_FORWARD"
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        _isInPip.value = isInPictureInPictureMode
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) return

        val prefs = getSharedPreferences("kilotube_app_prefs", MODE_PRIVATE)
        if (prefs.getBoolean("notification_permission_asked", false)) return

        prefs.edit().putBoolean("notification_permission_asked", true).apply()
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val candidateText = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        }
        val watchUrl = YouTubeExtrasApi.extractWatchUrlFromSharedText(candidateText)
        if (watchUrl != null) {
            _pendingVideoUrl.value = watchUrl
        }
    }
}
