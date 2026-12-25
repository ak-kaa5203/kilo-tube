package com.kilotube.app.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kilotube.app.MainActivity
import com.kilotube.app.data.VideoPlayerController
import com.kilotube.app.ui.components.VideoMiniPlayer
import com.kilotube.app.ui.screens.ChannelScreen
import com.kilotube.app.ui.screens.HomeScreen
import com.kilotube.app.ui.screens.LibraryScreen
import com.kilotube.app.ui.screens.LoginScreen
import com.kilotube.app.ui.screens.PlayerScreen
import com.kilotube.app.ui.screens.PlaylistScreen
import com.kilotube.app.ui.screens.SearchScreen
import com.kilotube.app.ui.screens.ShortsScreen

private object Routes {
    const val HOME = "home"
    const val SHORTS = "shorts"
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val LOGIN = "login"
    const val CHANNEL = "channel?url={url}"
    const val PLAYLIST = "playlist?id={id}&title={title}"
    fun channel(url: String) = "channel?url=${Uri.encode(url)}"
    fun playlist(id: String, title: String) = "playlist?id=${Uri.encode(id)}&title=${Uri.encode(title)}"
}

@Composable
fun KiloTubeNavHost(activity: MainActivity) {
    val navController = rememberNavController()
    val videoState by VideoPlayerController.state.collectAsState()
    val pendingVideoUrl by activity.pendingVideoUrl.collectAsState()
    val isInPip by activity.isInPip.collectAsState()

    // Open incoming deep links (youtube.com / youtu.be / share sheet) right in the persistent player overlay!
    LaunchedEffect(pendingVideoUrl) {
        val url = pendingVideoUrl ?: return@LaunchedEffect
        activity.consumePendingVideoUrl()
        VideoPlayerController.openVideo(url, preview = null)
    }

    val showVideoMini = videoState.activeUrl != null && !videoState.isExpanded && !isInPip

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            onSwitchToShorts = {
                                navController.navigate(Routes.SHORTS) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenLibrary = { navController.navigate(Routes.LIBRARY) },
                            onOpenSearch = { navController.navigate(Routes.SEARCH) },
                            onOpenLogin = { navController.navigate(Routes.LOGIN) },
                            onOpenChannel = { chUrl -> navController.navigate(Routes.channel(chUrl)) },
                            onVideoClick = { item -> VideoPlayerController.openVideo(item.url, item) }
                        )
                    }

                    composable(Routes.LIBRARY) {
                        LibraryScreen(
                            onBack = { navController.popBackStack() },
                            onOpenLogin = { navController.navigate(Routes.LOGIN) },
                            onOpenPlaylist = { playlist ->
                                navController.navigate(Routes.playlist(playlist.playlistId, playlist.title))
                            },
                            onVideoClick = { item -> VideoPlayerController.openVideo(item.url, item) }
                        )
                    }

                    composable(
                        route = Routes.PLAYLIST,
                        arguments = listOf(
                            navArgument("id") { type = NavType.StringType },
                            navArgument("title") { type = NavType.StringType; defaultValue = "Playlist" }
                        )
                    ) { backStack ->
                        val plId = backStack.arguments?.getString("id").orEmpty()
                        val plTitle = backStack.arguments?.getString("title").orEmpty()
                        PlaylistScreen(
                            playlistId = Uri.decode(plId),
                            playlistTitle = Uri.decode(plTitle),
                            onBack = { navController.popBackStack() },
                            onVideoClick = { item -> VideoPlayerController.openVideo(item.url, item) }
                        )
                    }

                    composable(Routes.SHORTS) {
                        ShortsScreen(
                            isCoveredByOverlay = videoState.activeUrl != null && (videoState.isExpanded || isInPip),
                            onSwitchToVideo = {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenSearch = { navController.navigate(Routes.SEARCH) },
                            onOpenChannel = { chUrl -> navController.navigate(Routes.channel(chUrl)) },
                            onOpenFullPlayer = { item -> VideoPlayerController.openVideo(item.url, item) }
                        )
                    }

                    composable(Routes.SEARCH) {
                        SearchScreen(
                            onBack = { navController.popBackStack() },
                            onVideoClick = { item -> VideoPlayerController.openVideo(item.url, item) }
                        )
                    }

                    composable(Routes.LOGIN) {
                        LoginScreen(
                            onBack = { navController.popBackStack() },
                            onLoginSuccess = {
                                navController.popBackStack(Routes.HOME, inclusive = false)
                            }
                        )
                    }

                    composable(
                        route = Routes.CHANNEL,
                        arguments = listOf(
                            navArgument("url") { type = NavType.StringType }
                        )
                    ) { backStack ->
                        val chUrl = backStack.arguments?.getString("url").orEmpty()
                        ChannelScreen(
                            channelUrl = Uri.decode(chUrl),
                            onBack = { navController.popBackStack() },
                            onVideoClick = { item -> VideoPlayerController.openVideo(item.url, item) }
                        )
                    }
                }
            }

            if (showVideoMini) {
                VideoMiniPlayer(
                    state = videoState,
                    onExpand = { VideoPlayerController.expand() },
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        }

        // Persistent video overlay: Home/Shorts/Search stay alive underneath — NEVER refreshes on return!
        AnimatedVisibility(
            visible = videoState.activeUrl != null && (videoState.isExpanded || isInPip),
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            PlayerScreen(
                activity = activity,
                isInPip = isInPip,
                onOpenChannel = { chUrl -> navController.navigate(Routes.channel(chUrl)) },
                onMinimize = { VideoPlayerController.minimize() }
            )
        }
    }
}
