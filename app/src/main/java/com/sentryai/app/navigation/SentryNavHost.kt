package com.sentryai.app.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sentryai.app.R
import com.sentryai.app.features.assistant.AssistantRoute
import com.sentryai.app.features.dashboard.DashboardRoute
import com.sentryai.app.features.history.HistoryRoute
import com.sentryai.app.features.insights.InsightsRoute
import com.sentryai.app.features.intelligence.IntelligenceRoute
import com.sentryai.app.features.photo.PhotoRoute
import com.sentryai.app.features.scanner.ScannerRoute
import com.sentryai.app.features.settings.SettingsRoute

private data class Tab(val destination: Destination, val label: String, val icon: Int)

private val tabs = listOf(
    Tab(Destination.Dashboard, "Home", R.drawable.ic_nav_home),
    Tab(Destination.Scanner, "Scanner", R.drawable.ic_nav_camera),
    Tab(Destination.Assistant, "Ask", R.drawable.ic_nav_assistant),
    Tab(Destination.History, "History", R.drawable.ic_nav_history),
    Tab(Destination.Settings, "Settings", R.drawable.ic_nav_settings),
)

private fun NavHostController.open(destination: Destination) {
    // Home is always the bottom of the stack, so go back to it instead of restoring state.
    if (destination == Destination.Dashboard) {
        popBackStack(Destination.Dashboard.route, inclusive = false)
        return
    }
    // Screens without a tab are simply stacked on top.
    if (tabs.none { it.destination == destination }) {
        navigate(destination.route) { launchSingleTop = true }
        return
    }
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun SentryNavHost() {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = entry?.destination?.route == tab.destination.route,
                        onClick = { navController.open(tab.destination) },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Dashboard.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() },
        ) {
            composable(Destination.Dashboard.route) {
                DashboardRoute(onOpen = navController::open)
            }
            composable(Destination.Scanner.route) { ScannerRoute() }
            composable(Destination.Settings.route) { SettingsRoute() }
            composable(Destination.Intelligence.route) { IntelligenceRoute() }
            composable(Destination.Assistant.route) { AssistantRoute() }
            composable(Destination.History.route) { HistoryRoute() }
            composable(Destination.Insights.route) { InsightsRoute() }
            composable(Destination.Photo.route) { PhotoRoute() }
        }
    }
}
