package com.sentryai.app.navigation

enum class Destination(val route: String, val title: String, val phase: Int) {
    Dashboard("dashboard", "Dashboard", 2),
    Scanner("scanner", "Live Scanner", 3),
    Intelligence("intelligence", "Intelligence", 5),
    Assistant("assistant", "AI Assistant", 7),
    History("history", "Event History", 6),
    Settings("settings", "Settings", 2),
    Insights("insights", "Insights", 10),
    Photo("photo", "Check a Photo", 10),
}
