package cn.gdeiassistant.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import cn.gdeiassistant.ui.components.ProvidePageTranslation
import cn.gdeiassistant.ui.components.scenery.PageScene
import cn.gdeiassistant.ui.components.scenery.ProvidePageScene

/** Route prefixes of the community modules; publish, detail and "mine" pages keep the module's sky. */
private val ModuleScenes = listOf(
    Routes.MARKETPLACE to PageScene.MARKETPLACE,
    Routes.LOST_FOUND to PageScene.LOST_FOUND,
    Routes.SECRET to PageScene.SECRET,
    Routes.EXPRESS to PageScene.EXPRESS,
    Routes.TOPIC to PageScene.TOPIC,
    Routes.DELIVERY to PageScene.DELIVERY,
    Routes.DATING to PageScene.DATING,
    Routes.PHOTOGRAPH to PageScene.PHOTOGRAPH,
    Routes.LIBRARY to PageScene.LIBRARY,
    Routes.YELLOW_PAGE to PageScene.MESSAGES
)

/** The one place that decides which landmark stands on a page. */
internal fun pageSceneFor(route: String): PageScene = when (route) {
    Routes.SCHEDULE, Routes.SPARE, Routes.LOCAL_HOME, Routes.SCHEDULE_IMPORT -> PageScene.TIMETABLE
    Routes.GRADE, Routes.GRADE_DETAIL, Routes.PE -> PageScene.RESULTS
    Routes.CET, Routes.GRADUATE_EXAM -> PageScene.EXAMS
    Routes.EVALUATE -> PageScene.LIBRARY
    Routes.ELECTRICITY_FEES, Routes.CHARGE, Routes.LOST -> PageScene.SERVICES
    Routes.MESSAGES, Routes.NEWS, Routes.NEWS_DETAIL, Routes.NOTICE_LIST, Routes.NOTICE_DETAIL,
    Routes.INTERACTION_LIST -> PageScene.MESSAGES
    Routes.PROFILE, Routes.PROFILE_AVATAR, Routes.PROFILE_FEEDBACK, Routes.SOCIAL_SEARCH, Routes.SOCIAL_USER,
    Routes.SOCIAL_RELATIONS, Routes.ABOUT -> PageScene.PEOPLE
    Routes.PROFILE_PRIVACY, Routes.PROFILE_LOGIN_RECORDS, Routes.PROFILE_BIND_PHONE, Routes.PROFILE_BIND_EMAIL,
    Routes.PROFILE_DOWNLOAD_DATA, Routes.PROFILE_DELETE_ACCOUNT, Routes.PROFILE_SETTINGS, Routes.APPEARANCE,
    Routes.SOCIAL_BLOCKS, Routes.SOCIAL_DM_PRIVACY -> PageScene.SETTINGS
    // The card face carries its own street pattern, and a chat or a web page needs the room.
    Routes.CARD, Routes.SOCIAL_CHAT, Routes.WEB_VIEW -> PageScene.PLAIN
    else -> ModuleScenes.firstOrNull { (prefix, _) -> route.startsWith(prefix) }?.second ?: PageScene.PLAIN
}

/** A destination under the sky that belongs to its route. */
internal fun NavGraphBuilder.page(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit
) {
    composable(route, arguments = arguments) { entry ->
        ProvidePageTranslation(entry) {
            ProvidePageScene(pageSceneFor(route)) { content(entry) }
        }
    }
}
