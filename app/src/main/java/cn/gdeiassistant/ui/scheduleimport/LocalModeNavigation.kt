package cn.gdeiassistant.ui.scheduleimport

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import cn.gdeiassistant.ui.navigation.Routes

/** Login-free local mode: the saved timetable and the on-device import flow. */
fun NavGraphBuilder.localModeGraph(navController: NavHostController) {
    composable(Routes.LOCAL_HOME) { LocalHomeScreen(navController = navController) }
    composable(Routes.SCHEDULE_IMPORT) { ScheduleImportScreen(navController = navController) }
}
