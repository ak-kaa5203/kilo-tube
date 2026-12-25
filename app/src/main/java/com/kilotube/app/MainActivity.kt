package com.kilotube.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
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
import androidx.core.content.ContextCompat
import com.kilotube.app.data.AppLanguageManager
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

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* User choice respected; playback continues either way */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        requestNotificationPermissionIfNeeded()
        // Keep the screen awake whenever KiloTube is open in the foreground
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        setContent {
            val currentLang by AppLanguageManager.language.collectAsState()
            val appStrings = stringsFor(currentLang)
            CompositionLocalProvider(LocalAppStrings provides appStrings) {
                KiloTubeTheme {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        KiloTubeNavHost(activity = this)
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

    fun enterVideoPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (pipEnabledForPlayer) {
            enterVideoPip()
        }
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
