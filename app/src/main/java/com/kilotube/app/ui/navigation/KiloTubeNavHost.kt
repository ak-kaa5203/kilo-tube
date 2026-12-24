package com.kilotube.app.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kilotube.app.ui.screens.HomeScreen
import com.kilotube.app.ui.screens.LoginScreen
import com.kilotube.app.ui.screens.PlayerScreen
import com.kilotube.app.ui.screens.SearchScreen

private object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LOGIN = "login"
    const val PLAYER = "player?url={url}"
    fun player(url: String) = "player?url=${Uri.encode(url)}"
}

@Composable
fun KiloTubeNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenLogin = { navController.navigate(Routes.LOGIN) },
                onVideoClick = { item -> navController.navigate(Routes.player(item.url)) }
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
            route = Routes.PLAYER,
            arguments = listOf(
                navArgument("url") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val videoUrl = backStackEntry.arguments?.getString("url").orEmpty()
            PlayerScreen(
                initialVideoUrl = Uri.decode(videoUrl),
                onBack = { navController.popBackStack() }
            )
        }
    }
}
