package com.kilotube.app.ui.navigation

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.kilotube.app.data.AppSettingsManager
import com.kilotube.app.data.SwipeTransitionStyle
import com.kilotube.app.ui.components.ChompCatSwipeRunner
import com.kilotube.app.ui.components.PortalSwipeTransition
import com.kilotube.app.ui.theme.KiloMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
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

    val appSettings by AppSettingsManager.settings.collectAsState()
    val playerOverlayOpen = videoState.activeUrl != null && (videoState.isExpanded || isInPip)
    val bgBlurRadius by animateDpAsState(
        targetValue = if (playerOverlayOpen && appSettings.motionBlurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 8.dp else 0.dp,
        animationSpec = tween(durationMillis = 420, easing = KiloMotion.Standard),
        label = "bgMotionBlur"
    )
    val showVideoMini = videoState.activeUrl != null && !videoState.isExpanded && !isInPip

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && bgBlurRadius > 0.dp) {
                        Modifier.blur(bgBlurRadius, BlurredEdgeTreatment.Rectangle)
                    } else Modifier
                )
        ) {
            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    enterTransition = {
                        fadeIn(tween(380, easing = KiloMotion.Enter)) +
                            slideInHorizontally(tween(420, easing = KiloMotion.Enter)) { (it * 0.14f).toInt() }
                    },
                    exitTransition = {
                        fadeOut(tween(300, easing = KiloMotion.Exit)) +
                            slideOutHorizontally(tween(380, easing = KiloMotion.Exit)) { -(it * 0.08f).toInt() }
                    },
                    popEnterTransition = {
                        fadeIn(tween(360, easing = KiloMotion.Enter)) +
                            slideInHorizontally(tween(400, easing = KiloMotion.Enter)) { -(it * 0.08f).toInt() }
                    },
                    popExitTransition = {
                        fadeOut(tween(300, easing = KiloMotion.Exit)) +
                            slideOutHorizontally(tween(380, easing = KiloMotion.Exit)) { (it * 0.14f).toInt() }
                    }
                ) {
                    composable(Routes.HOME) {
                        val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
                        val scope = rememberCoroutineScope()

                        // Track continuous swipe progress (0 = Video, 1 = Shorts) & exact direction
                        val rawProgress = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                        var movingForward by remember { mutableStateOf(true) }
                        LaunchedEffect(pagerState.settledPage, pagerState.isScrollInProgress) {
                            if (!pagerState.isScrollInProgress) {
                                // At Home (0), next move is forward (→ Shorts); at Shorts (1), next move is return (→ Video)
                                movingForward = pagerState.settledPage == 0
                            }
                        }

                        // Android back button in Shorts glides smoothly back to Video!
                        BackHandler(enabled = pagerState.currentPage == 1 && !(videoState.activeUrl != null && videoState.isExpanded)) {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page = 0,
                                    animationSpec = tween(durationMillis = 520, easing = KiloMotion.Standard)
                                )
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 0,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                    .coerceIn(-1f, 1f)
                                val absOffset = abs(pageOffset)

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            // Subtle Discord-like depth & gentle parallax scale during swipe
                                            val s = 1f - absOffset * 0.05f
                                            scaleX = s
                                            scaleY = s
                                            alpha = 1f - absOffset * 0.25f
                                        }
                                ) {
                                    if (page == 0) {
                                        HomeScreen(
                                            onSwitchToShorts = {
                                                scope.launch {
                                                    pagerState.animateScrollToPage(
                                                        page = 1,
                                                        animationSpec = tween(durationMillis = 520, easing = KiloMotion.Standard)
                                                    )
                                                }
                                            },
                                            onOpenLibrary = { navController.navigate(Routes.LIBRARY) },
                                            onOpenSearch = { navController.navigate(Routes.SEARCH) },
                                            onOpenLogin = { navController.navigate(Routes.LOGIN) },
                                            onOpenChannel = { chUrl -> navController.navigate(Routes.channel(chUrl)) },
                                            onVideoClick = { item -> VideoPlayerController.openVideo(item.url, item) }
                                        )
                                    } else {
                                        ShortsScreen(
                                            isCoveredByOverlay = (videoState.activeUrl != null && (videoState.isExpanded || isInPip)) ||
                                                rawProgress < 0.35f,
                                            onSwitchToVideo = {
                                                scope.launch {
                                                    pagerState.animateScrollToPage(
                                                        page = 0,
                                                        animationSpec = tween(durationMillis = 520, easing = KiloMotion.Standard)
                                                    )
                                                }
                                            },
                                            onOpenSearch = { navController.navigate(Routes.SEARCH) },
                                            onOpenChannel = { chUrl -> navController.navigate(Routes.channel(chUrl)) },
                                            onOpenFullPlayer = { item -> VideoPlayerController.openVideo(item.url, item) }
                                        )
                                    }
                                }
                            }

                            // Customizable FekaStudio swipe transition synced 1:1 with pager progress!
                            if (rawProgress in 0.01f..0.99f) {
                                when (appSettings.swipeTransitionStyle) {
                                    SwipeTransitionStyle.CHOMPCAT -> ChompCatSwipeRunner(
                                        progress = rawProgress,
                                        movingForward = movingForward,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    SwipeTransitionStyle.PORTAL -> PortalSwipeTransition(
                                        progress = rawProgress,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    SwipeTransitionStyle.MINIMAL -> Unit
                                }
                            }
                        }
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
            enter = slideInVertically(tween(480, easing = KiloMotion.Enter)) { it } +
                fadeIn(tween(320, easing = KiloMotion.Enter)),
            exit = slideOutVertically(tween(400, easing = KiloMotion.Exit)) { it } +
                fadeOut(tween(280, easing = KiloMotion.Exit))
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
