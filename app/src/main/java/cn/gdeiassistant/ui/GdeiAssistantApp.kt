package cn.gdeiassistant.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cn.gdeiassistant.R
import cn.gdeiassistant.event.GlobalEvent
import cn.gdeiassistant.event.GlobalEventManager
import cn.gdeiassistant.model.CollectionBorrowItem
import cn.gdeiassistant.model.Grade
import cn.gdeiassistant.ui.about.AboutScreen
import cn.gdeiassistant.ui.card.CardScreen
import cn.gdeiassistant.ui.cet.CetScreen
import cn.gdeiassistant.ui.charge.ChargeScreen
import cn.gdeiassistant.ui.components.ReloadsForTranslation
import cn.gdeiassistant.ui.components.TrackOpenPage
import cn.gdeiassistant.ui.datacenter.ElectricityFeesScreen
import cn.gdeiassistant.ui.datacenter.YellowPageDetailScreen
import cn.gdeiassistant.ui.datacenter.YellowPageScreen
import cn.gdeiassistant.ui.dating.DatingCenterScreen
import cn.gdeiassistant.ui.dating.DatingDetailScreen
import cn.gdeiassistant.ui.dating.DatingDetailViewModel
import cn.gdeiassistant.ui.dating.DatingFeedViewModel
import cn.gdeiassistant.ui.dating.DatingPublishScreen
import cn.gdeiassistant.ui.dating.DatingScreen
import cn.gdeiassistant.ui.delivery.DeliveryDetailScreen
import cn.gdeiassistant.ui.delivery.DeliveryDetailViewModel
import cn.gdeiassistant.ui.delivery.DeliveryMineScreen
import cn.gdeiassistant.ui.delivery.DeliveryPublishScreen
import cn.gdeiassistant.ui.delivery.DeliveryScreen
import cn.gdeiassistant.ui.delivery.DeliveryViewModel
import cn.gdeiassistant.ui.evaluate.EvaluateScreen
import cn.gdeiassistant.ui.express.ExpressDetailScreen
import cn.gdeiassistant.ui.express.ExpressDetailViewModel
import cn.gdeiassistant.ui.express.ExpressProfileScreen
import cn.gdeiassistant.ui.express.ExpressPublishScreen
import cn.gdeiassistant.ui.express.ExpressScreen
import cn.gdeiassistant.ui.express.ExpressViewModel
import cn.gdeiassistant.ui.grade.GradeDetailArgs
import cn.gdeiassistant.ui.grade.GradeDetailScreen
import cn.gdeiassistant.ui.grade.GradeScreen
import cn.gdeiassistant.ui.graduateExam.GraduateExamScreen
import cn.gdeiassistant.ui.library.CollectionDetailScreen
import cn.gdeiassistant.ui.library.LibraryDetailScreen
import cn.gdeiassistant.ui.library.LibraryScreen
import cn.gdeiassistant.ui.login.LoginScreen
import cn.gdeiassistant.ui.lost.LostScreen
import cn.gdeiassistant.ui.lostfound.LostFoundDetailScreen
import cn.gdeiassistant.ui.lostfound.LostFoundDetailViewModel
import cn.gdeiassistant.ui.lostfound.LostFoundEditScreen
import cn.gdeiassistant.ui.lostfound.LostFoundProfileScreen
import cn.gdeiassistant.ui.lostfound.LostFoundPublishScreen
import cn.gdeiassistant.ui.lostfound.LostFoundScreen
import cn.gdeiassistant.ui.lostfound.LostFoundViewModel
import cn.gdeiassistant.ui.marketplace.MarketplaceDetailScreen
import cn.gdeiassistant.ui.marketplace.MarketplaceDetailViewModel
import cn.gdeiassistant.ui.marketplace.MarketplaceEditScreen
import cn.gdeiassistant.ui.marketplace.MarketplaceProfileScreen
import cn.gdeiassistant.ui.marketplace.MarketplacePublishScreen
import cn.gdeiassistant.ui.marketplace.MarketplaceScreen
import cn.gdeiassistant.ui.marketplace.MarketplaceViewModel
import cn.gdeiassistant.ui.messages.InteractionListScreen
import cn.gdeiassistant.ui.messages.MessagesScreen
import cn.gdeiassistant.ui.navigation.MainTabs
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.navigation.page
import cn.gdeiassistant.ui.navigation.returnToLogin
import cn.gdeiassistant.ui.navigation.schoolDestination
import cn.gdeiassistant.ui.news.NewsDetailScreen
import cn.gdeiassistant.ui.news.NewsScreen
import cn.gdeiassistant.ui.notice.NoticeDetailScreen
import cn.gdeiassistant.ui.notice.NoticeListScreen
import cn.gdeiassistant.ui.pe.PeGuideScreen
import cn.gdeiassistant.ui.photograph.PhotographDetailScreen
import cn.gdeiassistant.ui.photograph.PhotographDetailViewModel
import cn.gdeiassistant.ui.photograph.PhotographProfileScreen
import cn.gdeiassistant.ui.photograph.PhotographPublishScreen
import cn.gdeiassistant.ui.photograph.PhotographScreen
import cn.gdeiassistant.ui.photograph.PhotographViewModel
import cn.gdeiassistant.ui.profile.AppearanceScreen
import cn.gdeiassistant.ui.profile.AvatarEditScreen
import cn.gdeiassistant.ui.profile.BindEmailScreen
import cn.gdeiassistant.ui.profile.BindPhoneScreen
import cn.gdeiassistant.ui.profile.DeleteAccountScreen
import cn.gdeiassistant.ui.profile.DownloadDataScreen
import cn.gdeiassistant.ui.profile.FeedbackScreen
import cn.gdeiassistant.ui.profile.LoginRecordsScreen
import cn.gdeiassistant.ui.profile.PrivacySettingsScreen
import cn.gdeiassistant.ui.profile.ProfileScreen
import cn.gdeiassistant.ui.profile.ProfileSettingsScreen
import cn.gdeiassistant.ui.schedule.ScheduleScreen
import cn.gdeiassistant.ui.schedule.ScheduleViewModel
import cn.gdeiassistant.ui.scheduleimport.localModeGraph
import cn.gdeiassistant.ui.scheduleimport.startRoute
import cn.gdeiassistant.ui.screen.HomeScreen
import cn.gdeiassistant.ui.screen.WebScreen
import cn.gdeiassistant.ui.secret.SecretDetailScreen
import cn.gdeiassistant.ui.secret.SecretDetailViewModel
import cn.gdeiassistant.ui.secret.SecretProfileScreen
import cn.gdeiassistant.ui.secret.SecretPublishScreen
import cn.gdeiassistant.ui.secret.SecretScreen
import cn.gdeiassistant.ui.secret.SecretViewModel
import cn.gdeiassistant.ui.social.ChatScreen
import cn.gdeiassistant.ui.social.SocialBlockListScreen
import cn.gdeiassistant.ui.social.SocialDmPrivacyScreen
import cn.gdeiassistant.ui.social.SocialProfileScreen
import cn.gdeiassistant.ui.social.SocialRelationListScreen
import cn.gdeiassistant.ui.social.SocialSearchScreen
import cn.gdeiassistant.ui.spare.SpareScreen
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.topic.TopicDetailScreen
import cn.gdeiassistant.ui.topic.TopicDetailViewModel
import cn.gdeiassistant.ui.topic.TopicProfileScreen
import cn.gdeiassistant.ui.topic.TopicPublishScreen
import cn.gdeiassistant.ui.topic.TopicScreen
import kotlinx.coroutines.flow.first
import cn.gdeiassistant.ui.topic.TopicViewModel

private object AppNavGraphs {
    const val SERVICE = "service_graph"
    const val ACCOUNT = "account_graph"
    const val COMMUNITY = "community_graph"
    const val INFORMATION = "information_graph"
}

private fun resolveUiTestInitialRoute(route: String): String? = when (route) {
    "grade", Routes.GRADE -> Routes.GRADE
    "schedule", Routes.SCHEDULE -> Routes.SCHEDULE
    "webview", Routes.WEB_VIEW_BASE -> Routes.WEB_VIEW_BASE
    Routes.HOME -> Routes.HOME
    Routes.MESSAGES -> Routes.MESSAGES
    Routes.PROFILE -> Routes.PROFILE
    Routes.MARKETPLACE -> Routes.MARKETPLACE
    else -> null
}

@Composable
fun GdeiAssistantApp(
    navController: NavHostController = rememberNavController(),
    initialRoute: String? = null,
    hasActiveSession: Boolean = false,
    messagesUnreadCount: Int = 0,
    localMode: Boolean = false
) {
    val context = LocalContext.current
    val loginExpiredToast by rememberUpdatedState(stringResource(R.string.login_expired_toast))
    TrackOpenPage(navController)
    val startDestination = startRoute(hasAccount = hasActiveSession, localMode = localMode)

    LaunchedEffect(initialRoute) {
        val route = resolveUiTestInitialRoute(initialRoute?.trim().orEmpty()) ?: return@LaunchedEffect
        if (route == startDestination) {
            return@LaunchedEffect
        }

        navController.currentBackStackEntryFlow.first()

        when (route) {
            "grade" -> navController.navigate(Routes.GRADE)
            "schedule" -> navController.navigate(Routes.SCHEDULE)
            "webview" -> navController.navigate(Routes.WEB_VIEW_BASE)
            else -> navController.navigate(route)
        }
    }

    LaunchedEffect(Unit) {
        GlobalEventManager.events.collect { event ->
            when (event) {
                is GlobalEvent.Unauthorized -> {
                    navController.returnToLogin()
                    Toast.makeText(context, loginExpiredToast, Toast.LENGTH_LONG).show()
                }
                is GlobalEvent.ShowToast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val mainTabRoutes = setOf(Routes.HOME, Routes.MESSAGES, Routes.PROFILE)
    val showBottomBar = currentRoute in mainTabRoutes

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        val navItemColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MainTabs.destinations.forEach { destination ->
                            val selected = currentRoute == destination.route
                            val badgeCount = if (destination.route == Routes.MESSAGES) {
                                messagesUnreadCount
                            } else {
                                0
                            }
                            NavigationBarItem(
                                selected = selected,
                                modifier = Modifier.testTag("tab.${destination.route}"),
                                colors = navItemColors,
                                onClick = {
                                    if (!selected) {
                                        navController.navigate(destination.route) {
                                            popUpTo(Routes.HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge(
                                                    containerColor = MaterialTheme.extendedColors.warmAccent,
                                                    contentColor = MaterialTheme.colorScheme.surface
                                                ) {
                                                    Text(text = if (badgeCount > 99) "99+" else badgeCount.toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = destination.icon,
                                            contentDescription = stringResource(destination.labelRes)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            page(Routes.HOME) { HomeScreen(navController = navController) }
            page(Routes.MESSAGES) { MessagesScreen(navController = navController) }
            page(Routes.PROFILE) { ProfileScreen(navController = navController) }
            page(Routes.LOGIN) { LoginScreen(navController = navController) }
            serviceGraph(navController)
            accountGraph(navController)
            communityGraph(navController)
            informationGraph(navController)
            localModeGraph(navController)
        }
    }
}

private fun NavGraphBuilder.serviceGraph(navController: NavHostController) {
    navigation(
        startDestination = Routes.SCHEDULE,
        route = AppNavGraphs.SERVICE
    ) {
        schoolDestination(navController, Routes.GRADE) { GradeScreen(navController = navController) }
        schoolDestination(navController, Routes.SCHEDULE) { ReloadsForTranslation(ScheduleViewModel::refresh) { ScheduleScreen(navController = navController) } }
        schoolDestination(navController, Routes.CET) { CetScreen(navController = navController) }
        schoolDestination(navController, Routes.EVALUATE) { EvaluateScreen(navController = navController) }
        schoolDestination(navController, Routes.PE) { PeGuideScreen(navController = navController) }
        schoolDestination(navController, Routes.SPARE) { SpareScreen(navController = navController) }
        schoolDestination(navController, Routes.GRADUATE_EXAM) { GraduateExamScreen(navController = navController) }
        schoolDestination(navController, Routes.LIBRARY) { LibraryScreen(navController = navController) }
        schoolDestination(navController, Routes.CARD) { CardScreen(navController = navController) }
        schoolDestination(navController, Routes.CHARGE) { ChargeScreen(navController = navController) }
        schoolDestination(navController, Routes.LOST) { LostScreen(navController = navController) }
        schoolDestination(navController, Routes.ABOUT) { AboutScreen(navController = navController) }
        schoolDestination(navController, Routes.ELECTRICITY_FEES) { ElectricityFeesScreen(navController = navController) }
        schoolDestination(navController, Routes.YELLOW_PAGE) { YellowPageScreen(navController = navController) }
        schoolDestination(navController, Routes.YELLOW_PAGE_DETAIL) { YellowPageDetailScreen(navController = navController) }
        schoolDestination(navController, Routes.GRADE_DETAIL) {
            val grade = navController.previousBackStackEntry
                ?.savedStateHandle
                ?.get<Grade>(Routes.GRADE_DETAIL_GRADE)
            val termLabelResId = navController.previousBackStackEntry
                ?.savedStateHandle
                ?.get<Int>(Routes.GRADE_DETAIL_TERM_LABEL)
            val args = if (grade != null && termLabelResId != null) {
                GradeDetailArgs(grade = grade, termLabelResId = termLabelResId)
            } else {
                null
            }
            GradeDetailScreen(navController = navController, args = args)
        }
        schoolDestination(navController, Routes.LIBRARY_DETAIL) {
            val book = navController.previousBackStackEntry
                ?.savedStateHandle
                ?.get<CollectionBorrowItem>(Routes.LIBRARY_DETAIL_BOOK)
            LibraryDetailScreen(navController = navController, book = book)
        }
        schoolDestination(
            navController,
            route = Routes.LIBRARY_COLLECTION_DETAIL,
            arguments = listOf(
                navArgument(Routes.LIBRARY_COLLECTION_DETAIL_URL) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) {
            CollectionDetailScreen(navController = navController)
        }
    }
}

private fun NavGraphBuilder.accountGraph(navController: NavHostController) {
    navigation(
        startDestination = Routes.PROFILE_PRIVACY,
        route = AppNavGraphs.ACCOUNT
    ) {
        page(Routes.PROFILE_PRIVACY) { PrivacySettingsScreen(navController = navController) }
        page(Routes.SOCIAL_DM_PRIVACY) { SocialDmPrivacyScreen(navController = navController) }
        page(Routes.SOCIAL_BLOCKS) { SocialBlockListScreen(navController = navController) }
        page(Routes.SOCIAL_SEARCH) { SocialSearchScreen(navController = navController) }
        page(
            route = Routes.SOCIAL_USER,
            arguments = listOf(navArgument(Routes.SOCIAL_USER_ID) { type = NavType.StringType })
        ) { SocialProfileScreen(navController = navController) }
        page(
            route = Routes.SOCIAL_RELATIONS,
            arguments = listOf(
                navArgument(Routes.SOCIAL_USER_ID) { type = NavType.StringType },
                navArgument(Routes.SOCIAL_RELATION_KIND) { type = NavType.StringType }
            )
        ) { SocialRelationListScreen(navController = navController) }
        page(Routes.PROFILE_LOGIN_RECORDS) { LoginRecordsScreen(navController = navController) }
        page(Routes.PROFILE_BIND_PHONE) { BindPhoneScreen(navController = navController) }
        page(Routes.PROFILE_BIND_EMAIL) { BindEmailScreen(navController = navController) }
        page(Routes.PROFILE_AVATAR) { AvatarEditScreen(navController = navController) }
        page(Routes.PROFILE_DOWNLOAD_DATA) { DownloadDataScreen(navController = navController) }
        page(Routes.PROFILE_FEEDBACK) { FeedbackScreen(navController = navController) }
        schoolDestination(navController, Routes.PROFILE_DELETE_ACCOUNT) { DeleteAccountScreen(navController = navController) }
        page(Routes.PROFILE_SETTINGS) { ProfileSettingsScreen(navController = navController) }
        page(Routes.APPEARANCE) {
            AppearanceScreen(onBack = { navController.popBackStack() })
        }
    }
}

private fun NavGraphBuilder.communityGraph(navController: NavHostController) {
    navigation(
        startDestination = Routes.MARKETPLACE,
        route = AppNavGraphs.COMMUNITY
    ) {
        page(Routes.MARKETPLACE) { ReloadsForTranslation(MarketplaceViewModel::refresh) { MarketplaceScreen(navController = navController) } }
        page(Routes.MARKETPLACE_PROFILE) { MarketplaceProfileScreen(navController = navController) }
        page(Routes.MARKETPLACE_PUBLISH) { MarketplacePublishScreen(navController = navController) }
        page(
            route = Routes.MARKETPLACE_EDIT,
            arguments = listOf(navArgument(Routes.MARKETPLACE_EDIT_ITEM_ID) { type = NavType.StringType })
        ) { MarketplaceEditScreen(navController = navController) }
        page(Routes.LOST_FOUND) { ReloadsForTranslation(LostFoundViewModel::refresh) { LostFoundScreen(navController = navController) } }
        page(Routes.LOST_FOUND_PROFILE) { LostFoundProfileScreen(navController = navController) }
        page(Routes.LOST_FOUND_PUBLISH) { LostFoundPublishScreen(navController = navController) }
        page(
            route = Routes.LOST_FOUND_EDIT,
            arguments = listOf(navArgument(Routes.LOST_FOUND_EDIT_ITEM_ID) { type = NavType.StringType })
        ) { LostFoundEditScreen(navController = navController) }
        page(Routes.SECRET) { ReloadsForTranslation(SecretViewModel::refresh) { SecretScreen(navController = navController) } }
        page(Routes.SECRET_PROFILE) { SecretProfileScreen(navController = navController) }
        page(Routes.SECRET_PUBLISH) { SecretPublishScreen(navController = navController) }
        page(Routes.DATING) {
            ReloadsForTranslation(DatingFeedViewModel::refresh) { DatingScreen(navController = navController) }
        }
        page(
            route = Routes.DATING_CENTER_ROUTE,
            arguments = listOf(navArgument(Routes.DATING_CENTER_TAB) {
                type = NavType.StringType
                defaultValue = ""
                nullable = true
            })
        ) { DatingCenterScreen(navController = navController) }
        page(Routes.DATING_PUBLISH) { DatingPublishScreen(navController = navController) }
        page(Routes.EXPRESS) { ReloadsForTranslation(ExpressViewModel::refresh) { ExpressScreen(navController = navController) } }
        page(Routes.EXPRESS_PROFILE) { ExpressProfileScreen(navController = navController) }
        page(Routes.EXPRESS_PUBLISH) { ExpressPublishScreen(navController = navController) }
        page(Routes.TOPIC) { ReloadsForTranslation(TopicViewModel::refresh) { TopicScreen(navController = navController) } }
        page(Routes.TOPIC_PROFILE) { TopicProfileScreen(navController = navController) }
        page(Routes.TOPIC_PUBLISH) { TopicPublishScreen(navController = navController) }
        page(Routes.DELIVERY) { ReloadsForTranslation(DeliveryViewModel::refresh) { DeliveryScreen(navController = navController) } }
        page(Routes.DELIVERY_MINE) { DeliveryMineScreen(navController = navController) }
        page(Routes.DELIVERY_PUBLISH) { DeliveryPublishScreen(navController = navController) }
        page(Routes.PHOTOGRAPH) { ReloadsForTranslation(PhotographViewModel::refresh) { PhotographScreen(navController = navController) } }
        page(Routes.PHOTOGRAPH_PROFILE) { PhotographProfileScreen(navController = navController) }
        page(Routes.PHOTOGRAPH_PUBLISH) { PhotographPublishScreen(navController = navController) }
        page(
            route = Routes.MARKETPLACE_DETAIL,
            arguments = listOf(navArgument(Routes.MARKETPLACE_ITEM_ID) { type = NavType.StringType })
        ) {
            ReloadsForTranslation(MarketplaceDetailViewModel::refresh) { MarketplaceDetailScreen(navController = navController) }
        }
        page(
            route = Routes.LOST_FOUND_DETAIL,
            arguments = listOf(navArgument(Routes.LOST_FOUND_ITEM_ID) { type = NavType.StringType })
        ) {
            ReloadsForTranslation(LostFoundDetailViewModel::refresh) { LostFoundDetailScreen(navController = navController) }
        }
        page(
            route = Routes.SECRET_DETAIL,
            arguments = listOf(navArgument(Routes.SECRET_POST_ID) { type = NavType.StringType })
        ) {
            ReloadsForTranslation(SecretDetailViewModel::refresh) { SecretDetailScreen(navController = navController) }
        }
        page(
            route = Routes.DATING_DETAIL,
            arguments = listOf(navArgument(Routes.DATING_PROFILE_ID) { type = NavType.StringType })
        ) {
            ReloadsForTranslation(DatingDetailViewModel::refresh) { DatingDetailScreen(navController = navController) }
        }
        page(
            route = Routes.EXPRESS_DETAIL,
            arguments = listOf(navArgument(Routes.EXPRESS_POST_ID) { type = NavType.StringType })
        ) {
            ReloadsForTranslation(ExpressDetailViewModel::refresh) { ExpressDetailScreen(navController = navController) }
        }
        page(
            route = Routes.TOPIC_DETAIL,
            arguments = listOf(navArgument(Routes.TOPIC_POST_ID) { type = NavType.StringType })
        ) {
            ReloadsForTranslation(TopicDetailViewModel::refresh) { TopicDetailScreen(navController = navController) }
        }
        page(
            route = Routes.DELIVERY_DETAIL,
            arguments = listOf(navArgument(Routes.DELIVERY_ORDER_ID) { type = NavType.StringType })
        ) {
            ReloadsForTranslation(DeliveryDetailViewModel::refresh) { DeliveryDetailScreen(navController = navController) }
        }
        page(
            route = Routes.PHOTOGRAPH_DETAIL,
            arguments = listOf(navArgument(Routes.PHOTOGRAPH_POST_ID) { type = NavType.StringType })
        ) {
            ReloadsForTranslation(PhotographDetailViewModel::refresh) { PhotographDetailScreen(navController = navController) }
        }
    }
}

private fun NavGraphBuilder.informationGraph(navController: NavHostController) {
    navigation(
        startDestination = Routes.NEWS,
        route = AppNavGraphs.INFORMATION
    ) {
        page(Routes.NEWS) { NewsScreen(navController = navController) }
        page(
            route = Routes.NEWS_DETAIL,
            arguments = listOf(navArgument(Routes.NEWS_DETAIL_ID) { type = NavType.StringType })
        ) {
            NewsDetailScreen(navController = navController)
        }
        page(Routes.INTERACTION_LIST) { InteractionListScreen(navController = navController) }
        page(
            route = Routes.SOCIAL_CHAT,
            arguments = listOf(navArgument(Routes.SOCIAL_CONVERSATION_ID) { type = NavType.StringType })
        ) { ChatScreen(navController = navController) }
        page(Routes.NOTICE_LIST) {
            NoticeListScreen(
                navController = navController,
                onOpenNotice = { notice -> navController.navigate(Routes.noticeDetail(notice.id)) }
            )
        }
        page(
            route = Routes.NOTICE_DETAIL,
            arguments = listOf(navArgument("noticeId") { type = NavType.StringType })
        ) {
            NoticeDetailScreen(navController = navController)
        }
        page(
            route = Routes.WEB_VIEW,
            arguments = listOf(
                navArgument(Routes.WEB_VIEW_TITLE) {
                    type = NavType.StringType
                    defaultValue = ""
                    nullable = true
                },
                navArgument(Routes.WEB_VIEW_URL) {
                    type = NavType.StringType
                    defaultValue = "about:blank"
                },
                navArgument(Routes.WEB_VIEW_ALLOW_JAVASCRIPT) {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val defaultWebTitle = stringResource(R.string.web_title_default)
            WebScreen(
                title = backStackEntry.arguments?.getString(Routes.WEB_VIEW_TITLE).orEmpty().ifBlank { defaultWebTitle },
                url = backStackEntry.arguments?.getString(Routes.WEB_VIEW_URL).orEmpty().ifBlank { "about:blank" },
                navController = navController,
                allowJavaScript = backStackEntry.arguments?.getBoolean(Routes.WEB_VIEW_ALLOW_JAVASCRIPT) == true
            )
        }
    }
}
