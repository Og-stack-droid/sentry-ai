package com.sentryai.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sentryai.app.features.dashboard.DashboardRoute
import com.sentryai.app.features.pending.PendingScreen

@Composable
fun SentryNavHost() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Destination.Dashboard.route) {
        composable(Destination.Dashboard.route) {
            DashboardRoute(
                onOpen = { destination ->
                    navController.navigate(destination.route) { launchSingleTop = true }
                },
            )
        }
        Destination.entries
            .filter { it != Destination.Dashboard }
            .forEach { destination ->
                composable(destination.route) {
                    PendingScreen(destination, onBack = { navController.popBackStack() })
                }
            }
    }
}
