package io.github.maershal.spanigation.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.maershal.spanigation.AppContainer
import io.github.maershal.spanigation.ui.home.HomeScreen

private const val HOME_ROUTE = "home"

/** Navigation root. Add destinations only once their screens really work. */
@Composable
fun SpanigationApp(container: AppContainer) {
    NavHost(navController = rememberNavController(), startDestination = HOME_ROUTE) {
        composable(HOME_ROUTE) { HomeScreen(appInfo = container.appInfo) }
    }
}
