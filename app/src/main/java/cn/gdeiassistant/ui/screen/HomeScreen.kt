package cn.gdeiassistant.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.AnnouncementItem
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.ReloadForTranslation
import cn.gdeiassistant.ui.components.TranslationNotice
import cn.gdeiassistant.ui.home.HomeChecklistKind
import cn.gdeiassistant.ui.home.HomeCounts
import cn.gdeiassistant.ui.home.HomeEntriesSection
import cn.gdeiassistant.ui.home.HomeEntry
import cn.gdeiassistant.ui.home.HomeFeatureIcons
import cn.gdeiassistant.ui.home.HomeHero
import cn.gdeiassistant.ui.home.HomeTodayCard
import cn.gdeiassistant.ui.home.HomeViewModel
import cn.gdeiassistant.ui.home.NextTodayClassSelection
import cn.gdeiassistant.ui.home.awaitCourseEnd
import cn.gdeiassistant.ui.home.campusNow
import cn.gdeiassistant.ui.home.selectChecklistItems
import cn.gdeiassistant.ui.home.selectNextTodayClass
import cn.gdeiassistant.ui.navigation.AppFeatureCatalog
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.navigation.supportsService
import cn.gdeiassistant.ui.schedule.presentation.isDateInWeek
import java.util.Locale

private val PagePadding = 20.dp

@Composable
private fun ObserveHomeVisibility(
    onResume: () -> Unit,
    onPause: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnResume by rememberUpdatedState(onResume)
    val latestOnPause by rememberUpdatedState(onPause)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> latestOnResume()
                Lifecycle.Event.ON_PAUSE -> latestOnPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            latestOnPause()
        }
    }
}

@Composable
fun HomeScreen(navController: NavController) {
    val viewModel: HomeViewModel = hiltViewModel()
    ReloadForTranslation(viewModel::reloadContent)
    val state by viewModel.state.collectAsStateWithLifecycle()

    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        if (!configuration.locales.isEmpty) configuration.locales[0] else Locale.getDefault()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var now by remember { mutableStateOf(campusNow()) }
    var isHomeVisible by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    ObserveHomeVisibility(
        onResume = {
            val resumedNow = campusNow()
            now = resumedNow
            isHomeVisible = true
            viewModel.onHomeResumed(resumedNow.toLocalDate())
        },
        onPause = {
            isHomeVisible = false
        }
    )
    val today = now.toLocalDate()
    // The cached current week is only trustworthy while today is still in the week it was fetched in.
    val weekIsCurrent = isDateInWeek(today, state.weekMonday)
    val scheduleLoading = state.isScheduleLoadingFor(today)
    val classSelection = remember(state.todayCourses, state.sectionTimes, now) {
        selectNextTodayClass(
            courses = state.todayCourses,
            sectionTimes = state.sectionTimes,
            now = now.toLocalTime()
        )
    }
    val nextReevaluationTime = (classSelection as? NextTodayClassSelection.NextClass)
        ?.takeIf { !scheduleLoading && state.scheduleError == null }
        ?.nextReevaluationTime
    LaunchedEffect(isHomeVisible, today, nextReevaluationTime) {
        val targetEndTime = nextReevaluationTime ?: return@LaunchedEffect
        if (!isHomeVisible) return@LaunchedEffect
        val wokeAt = awaitCourseEnd(courseDate = today, courseEndTime = targetEndTime)
        now = wokeAt
        viewModel.onCourseEndTimerFired(wokeAt.toLocalDate())
    }

    var query by rememberSaveable { mutableStateOf("") }
    val school = viewModel.school
    val entries = AppFeatureCatalog.features.filter { school.supportsService(it.route) }.map { feature ->
        HomeEntry(
            route = feature.route,
            title = stringResource(feature.titleRes),
            description = stringResource(feature.subtitleRes),
            group = feature.group
        )
    }
    val checklist = selectChecklistItems(
        deliverySummary = state.deliverySummary,
        interactionUnread = state.interactionUnread,
        serviceUnread = state.serviceUnread,
        // The newest notices are listed right below; a count would repeat them.
        announcementUnread = state.announcementUnread.takeIf { state.notices.isEmpty() }
    )
    val cardBalance = state.cardInfo?.cardBalance?.trim()?.takeIf(String::isNotEmpty)
    val listState = rememberLazyListState()
    val heroScrolledAway by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home.list"),
            state = listState,
            contentPadding = PaddingValues(bottom = 40.dp)
        ) {
            item {
                HomeHero(
                    today = today,
                    locale = locale,
                    currentWeek = state.currentWeek.takeIf {
                        weekIsCurrent && !scheduleLoading && state.scheduleError == null
                    },
                    maxWeeks = state.maxWeeks
                )
            }
            if (school.hasAcademic) item {
                HomeTodayCard(
                    state = state,
                    classSelection = classSelection,
                    isLoading = scheduleLoading,
                    onRetry = viewModel::refresh,
                    onOpenSchedule = { navController.navigate(Routes.SCHEDULE) },
                    modifier = Modifier
                        .offset(y = (-10).dp)
                        .padding(horizontal = 14.dp)
                )
            }
            item { TranslationNotice(modifier = Modifier.padding(start = PagePadding, end = 8.dp)) }
            if (checklist.isNotEmpty() || cardBalance != null) item {
                HomeCounts(
                    checklist = checklist,
                    cardBalance = cardBalance,
                    onOpen = { kind ->
                        navController.navigate(
                            when (kind) {
                                HomeChecklistKind.DELIVERY -> Routes.DELIVERY_MINE
                                HomeChecklistKind.INTERACTION -> Routes.INTERACTION_LIST
                                HomeChecklistKind.SERVICE -> Routes.INTERACTION_LIST
                                HomeChecklistKind.ANNOUNCEMENT -> Routes.NOTICE_LIST
                            }
                        )
                    },
                    onOpenCard = { navController.navigate(Routes.CARD) },
                    modifier = Modifier.padding(start = PagePadding, end = PagePadding, top = 12.dp)
                )
            }
            if (state.notices.isNotEmpty() || !state.noticeError.isNullOrBlank()) item {
                HomeNotices(
                    notices = state.notices,
                    error = state.noticeError,
                    onOpenAll = { navController.navigate(Routes.NOTICE_LIST) },
                    onOpen = { navController.navigate(Routes.noticeDetail(it.id)) },
                    modifier = Modifier.padding(start = PagePadding, end = PagePadding, top = 16.dp)
                )
            }
            item {
                HomeEntriesSection(
                    entries = entries,
                    query = query,
                    onQueryChange = { query = it },
                    iconFor = { HomeFeatureIcons.forRoute(it) ?: Icons.Outlined.Search },
                    onNavigate = { navController.navigate(it) },
                    modifier = Modifier.padding(start = PagePadding, end = PagePadding, top = 28.dp)
                )
            }
        }
        // Keeps scrolled content clear of the status bar.
        if (heroScrolledAway) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(MaterialTheme.colorScheme.background)
            )
        }
    }
}

@Composable
private fun HomeNotices(
    notices: List<AnnouncementItem>,
    error: String?,
    onOpenAll: () -> Unit,
    onOpen: (AnnouncementItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        LingnanSectionTitle(
            title = stringResource(R.string.home_system_notice_title),
            trailing = {
                TextButton(onClick = onOpenAll, contentPadding = PaddingValues(start = 12.dp)) {
                    Text(stringResource(R.string.home_view_all), style = MaterialTheme.typography.bodyMedium)
                }
            }
        )
        if (notices.isEmpty() && !error.isNullOrBlank()) {
            Text(
                text = error,
                modifier = Modifier.padding(vertical = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        notices.take(2).forEach { notice ->
            HairlineListRow(title = notice.title, onClick = { onOpen(notice) })
        }
    }
}
