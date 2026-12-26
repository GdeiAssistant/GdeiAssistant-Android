package cn.gdeiassistant.ui.scheduleimport

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.navigation.page

/** Login-free local mode: the saved timetable and the on-device import flow. */
fun NavGraphBuilder.localModeGraph(navController: NavHostController) {
    page(Routes.LOCAL_HOME) { LocalHomeScreen(navController = navController) }
    page(Routes.SCHEDULE_IMPORT) { ScheduleImportScreen(navController = navController) }
}
