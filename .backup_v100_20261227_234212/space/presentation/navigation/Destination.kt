package com.markali.space.presentation.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.ui.graphics.vector.ImageVector

enum class Destination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME(route = "home", label = "Home", icon = Icons.Rounded.Home),
    APPS(route = "apps", label = "Apps", icon = Icons.Rounded.Apps),
    SPACE(route = "space", label = "Space", icon = Icons.Rounded.Workspaces),
    NETWORK(route = "network", label = "Network", icon = Icons.Rounded.Public),
    SETTINGS(route = "settings", label = "Settings", icon = Icons.Rounded.Settings)
}
