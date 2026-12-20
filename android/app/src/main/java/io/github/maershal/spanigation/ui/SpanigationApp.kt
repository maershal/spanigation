package io.github.maershal.spanigation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.maershal.spanigation.AppContainer
import io.github.maershal.spanigation.ui.home.HomeScreen
import io.github.maershal.spanigation.ui.home.HomeViewModel

private const val HOME_ROUTE = "home"

/** Navigation root. Add destinations only once their screens really work. */
@Composable
fun SpanigationApp(container: AppContainer) {
    NavHost(navController = rememberNavController(), startDestination = HOME_ROUTE) {
        composable(HOME_ROUTE) {
            val viewModel = viewModel {
                HomeViewModel(container.appInfo, container.library, container.starterDeck, container.settings)
            }
            val state by viewModel.state.collectAsStateWithLifecycle()
            HomeScreen(state, onThemeChange = viewModel::setTheme)
        }
    }
}
