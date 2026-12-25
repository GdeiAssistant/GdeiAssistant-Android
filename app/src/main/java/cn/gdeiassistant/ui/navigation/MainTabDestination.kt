package cn.gdeiassistant.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import cn.gdeiassistant.R

data class MainTabDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

object MainTabs {
    val destinations: List<MainTabDestination> = listOf(
        MainTabDestination(Routes.HOME, R.string.tab_home, Icons.Outlined.Home),
        MainTabDestination(Routes.MESSAGES, R.string.tab_messages, Icons.Outlined.NotificationsNone),
        MainTabDestination(Routes.PROFILE, R.string.tab_profile, Icons.Outlined.Person)
    )
}

internal fun NavHostController.returnToLogin() {
    // Tab switches save entries above Home. Popping the active graph alone leaves their ViewModels alive.
    MainTabs.destinations.forEach { tab ->
        if (tab.route != Routes.HOME) clearBackStack(tab.route)
    }
    navigate(Routes.LOGIN) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
