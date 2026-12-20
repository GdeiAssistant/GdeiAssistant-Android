package cn.gdeiassistant.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.res.stringResource
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import cn.gdeiassistant.R
import cn.gdeiassistant.model.SessionSchool
import cn.gdeiassistant.ui.components.LazyScreen

internal val LocalSchool = compositionLocalOf { SessionSchool() }

/** The service graph is opt-in for other schools. Community routes use the platform account. */
internal fun SessionSchool.supportsService(route: String): Boolean = isDefault || when (route) {
    Routes.GRADE, Routes.GRADE_DETAIL, Routes.SCHEDULE -> hasAcademic
    Routes.DISCOVERY, Routes.ABOUT,
    Routes.DELIVERY, Routes.MARKETPLACE, Routes.LOST_FOUND,
    Routes.SECRET, Routes.TOPIC, Routes.EXPRESS, Routes.DATING, Routes.PHOTOGRAPH -> true
    else -> false
}

/** Guard restored and direct navigation before creating a screen or starting its requests. */
internal fun NavGraphBuilder.schoolDestination(
    navController: NavHostController,
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable () -> Unit
) {
    composable(route, arguments = arguments) {
        if (LocalSchool.current.supportsService(route)) content()
        else SchoolUnavailableScreen(navController)
    }
}

@Composable
internal fun SchoolUnavailableScreen(
    navController: NavHostController,
    message: String = stringResource(R.string.school_feature_unavailable)
) {
    LazyScreen(title = "", onBack = { navController.popBackStack() }) {
        item {
            Text(
                message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
