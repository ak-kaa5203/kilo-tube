package com.kilotube.app.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kilotube.app.data.MusicPlayerController
import com.kilotube.app.ui.components.FullMusicPlayerSheet
import com.kilotube.app.ui.components.MusicMiniPlayer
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
    const val PLAYER = "player?url={url}"
    fun player(url: String) = "player?url=${Uri.encode(url)}"
}

@Composable
fun KiloTubeNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val musicState by MusicPlayerController.state.collectAsState()

    val showChrome = currentRoute == Routes.HOME ||
        currentRoute == Routes.MUSIC ||
        currentRoute == Routes.SEARCH

    fun switchTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            onOpenSearch = { switchTab(Routes.SEARCH) },
                            onOpenLogin = { navController.navigate(Routes.LOGIN) },
                            onVideoClick = { item -> navController.navigate(Routes.player(item.url)) }
                        )
                    }

                    composable(Routes.MUSIC) {
                        MusicScreen(
                            onOpenLogin = { navController.navigate(Routes.LOGIN) }
                        )
                    }

                    composable(Routes.SEARCH) {
                        SearchScreen(
                            onBack = { switchTab(Routes.HOME) },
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
                        route = Routes.PLAYER,
                        arguments = listOf(
                            navArgument("url") { type = NavType.StringType }
                        )
                    ) { backStack ->
                        val videoUrl = backStack.arguments?.getString("url").orEmpty()
                        PlayerScreen(
                            initialVideoUrl = Uri.decode(videoUrl),
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }

            if (showChrome) {
                if (musicState.currentTrack != null) {
                    MusicMiniPlayer(
                        state = musicState,
                        onExpand = { MusicPlayerController.setExpanded(true) }
                    )
                }

                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.HOME,
                        onClick = { switchTab(Routes.HOME) },
                        icon = { Icon(Icons.Rounded.Home, contentDescription = "Beranda") },
                        label = { Text("Beranda") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.MUSIC,
                        onClick = { switchTab(Routes.MUSIC) },
                        icon = { Icon(Icons.Rounded.MusicNote, contentDescription = "Musik") },
                        label = { Text("Musik") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.SEARCH,
                        onClick = { switchTab(Routes.SEARCH) },
                        icon = { Icon(Icons.Rounded.Search, contentDescription = "Cari") },
                        label = { Text("Cari") }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = musicState.isExpanded && musicState.currentTrack != null,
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
