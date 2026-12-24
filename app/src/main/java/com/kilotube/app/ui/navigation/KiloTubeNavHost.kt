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
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kilotube.app.MainActivity
import com.kilotube.app.data.MusicPlayerController
import com.kilotube.app.ui.components.FullMusicPlayerSheet
import com.kilotube.app.ui.components.MusicMiniPlayer
import com.kilotube.app.ui.screens.ChannelScreen
import com.kilotube.app.ui.screens.HomeScreen
import com.kilotube.app.ui.screens.LoginScreen
import com.kilotube.app.ui.screens.MusicScreen
import com.kilotube.app.ui.screens.PlayerScreen
import com.kilotube.app.ui.screens.SearchScreen

private object Routes {
    const val HOME = "home"
    const val MUSIC = "music"
    const val SEARCH = "search"
    const val LOGIN = "login"
    const val CHANNEL = "channel?url={url}"
    const val PLAYER = "player?url={url}"
    fun channel(url: String) = "channel?url=${Uri.encode(url)}"
    fun player(url: String) = "player?url=${Uri.encode(url)}"
}

@Composable
fun KiloTubeNavHost(activity: MainActivity) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val musicState by MusicPlayerController.state.collectAsState()
    val pendingVideoUrl by activity.pendingVideoUrl.collectAsState()
    val isInPip by activity.isInPip.collectAsState()

    // Open incoming deep links (youtube.com / youtu.be / share sheet) directly in PlayerScreen
    LaunchedEffect(pendingVideoUrl) {
        val url = pendingVideoUrl ?: return@LaunchedEffect
        activity.consumePendingVideoUrl()
        navController.navigate(Routes.player(url))
    }

    val isPlayerRoute = currentRoute?.startsWith("player") == true
    val showMiniPlayer = !isPlayerRoute && !isInPip && musicState.currentTrack != null

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            onSwitchToMusic = {
                                navController.navigate(Routes.MUSIC) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenSearch = { navController.navigate(Routes.SEARCH) },
                            onOpenLogin = { navController.navigate(Routes.LOGIN) },
                            onOpenChannel = { chUrl -> navController.navigate(Routes.channel(chUrl)) },
                            onVideoClick = { item -> navController.navigate(Routes.player(item.url)) }
                        )
                    }

                    composable(Routes.MUSIC) {
                        MusicScreen(
                            onSwitchToVideo = {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenLogin = { navController.navigate(Routes.LOGIN) }
                        )
                    }

                    composable(Routes.SEARCH) {
                        SearchScreen(
                            onBack = { navController.popBackStack() },
                            onVideoClick = { item -> navController.navigate(Routes.player(item.url)) }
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
                            onVideoClick = { item -> navController.navigate(Routes.player(item.url)) }
                        )
                    }

                    composable(
                        route = Routes.PLAYER,
                        arguments = listOf(
                            navArgument("url") { type = NavType.StringType }
                        )
                    ) { backStack ->
                        val videoUrl = backStack.arguments?.getString("url").orEmpty()
                        PlayerScreen(
                            initialVideoUrl = Uri.decode(videoUrl),
                            activity = activity,
                            isInPip = isInPip,
                            onOpenChannel = { chUrl -> navController.navigate(Routes.channel(chUrl)) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }

            // Floating mini-player ONLY when music is active — no bulky bottom nav bar!
            if (showMiniPlayer) {
                MusicMiniPlayer(
                    state = musicState,
                    onExpand = { MusicPlayerController.setExpanded(true) },
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        }

        AnimatedVisibility(
            visible = musicState.isExpanded && musicState.currentTrack != null && !isInPip,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            FullMusicPlayerSheet(
                state = musicState,
                onCollapse = { MusicPlayerController.setExpanded(false) }
            )
        }
    }
}
