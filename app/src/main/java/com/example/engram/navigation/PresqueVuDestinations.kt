package com.example.engram.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Navigation routes and destinations for Presque Vu.
 */
sealed class Screen(val route: String) {
    data object Dashboard : Screen("dashboard")
    data object ConstantsVault : Screen("constants_vault")
    data object Lexicon : Screen("lexicon")
    data object Palaces : Screen("palaces")
    data object Discover : Screen("discover")

    data object ConstantDetail : Screen("constant_detail/{constantId}") {
        fun createRoute(constantId: String): String = "constant_detail/$constantId"
    }

    data object LexiconDetail : Screen("lexicon_detail/{lexiconId}") {
        fun createRoute(lexiconId: String): String = "lexicon_detail/$lexiconId"
    }

    data object PalaceDetail : Screen("palace_detail/{roomId}") {
        fun createRoute(roomId: String): String = "palace_detail/$roomId"
    }

    data object ProgressHistory : Screen("progress_history")

    data object Profile : Screen("profile")

    data object Auth : Screen("auth/{startOnSignUp}") {
        fun createRoute(startOnSignUp: Boolean = false): String = "auth/$startOnSignUp"
    }

    data object Challenge : Screen("challenge/{isTimedMode}?roomId={roomId}") {
        fun createRoute(isTimedMode: Boolean, roomId: String? = null): String =
            if (roomId != null) {
                "challenge/$isTimedMode?roomId=$roomId"
            } else {
                "challenge/$isTimedMode"
            }
    }
}

/**
 * Top-level destinations represented in the Scaffold's NavigationBar.
 */
data class NavigationItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val contentDescription: String
)

val bottomNavigationItems = listOf(
    NavigationItem(
        route = Screen.Dashboard.route,
        label = "Dashboard",
        icon = Icons.Default.Home,
        contentDescription = "Navigate to Dashboard"
    ),
    NavigationItem(
        route = Screen.ConstantsVault.route,
        label = "Vault",
        icon = Icons.Default.DataObject,
        contentDescription = "Navigate to Constants Vault"
    ),
    NavigationItem(
        route = Screen.Lexicon.route,
        label = "Lexicon",
        icon = Icons.AutoMirrored.Filled.MenuBook,
        contentDescription = "Navigate to Wordsmith Lexicon"
    ),
    NavigationItem(
        route = Screen.Palaces.route,
        label = "Palaces",
        icon = Icons.Default.AccountBalance,
        contentDescription = "Navigate to Memory Palaces"
    ),
    NavigationItem(
        route = Screen.Discover.route,
        label = "Discover",
        icon = Icons.Default.Explore,
        contentDescription = "Navigate to Discover Quotes API"
    )
)
