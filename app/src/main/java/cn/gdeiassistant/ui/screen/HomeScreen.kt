package cn.gdeiassistant.ui.screen

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import cn.gdeiassistant.R
import cn.gdeiassistant.data.actualLessonLabel
import cn.gdeiassistant.model.AnnouncementItem
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.KnockoutDate
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.RoomSeal
import cn.gdeiassistant.ui.components.ShimmerBox
import cn.gdeiassistant.ui.components.ShimmerScreen
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.gdeiPressScale
import cn.gdeiassistant.ui.home.CommonServiceRoutes
import cn.gdeiassistant.ui.home.GreetingPeriod
import cn.gdeiassistant.ui.home.HomeChecklistKind
import cn.gdeiassistant.ui.home.HomeChecklistSection
import cn.gdeiassistant.ui.home.HomeEntriesSection
import cn.gdeiassistant.ui.home.HomeEntry
import cn.gdeiassistant.ui.home.HomeEntryCategory
import cn.gdeiassistant.ui.home.HomeFeatureIcons
import cn.gdeiassistant.ui.home.HomeGreetingCopy
import cn.gdeiassistant.ui.home.HomeUiState
import cn.gdeiassistant.ui.home.HomeViewModel
import cn.gdeiassistant.ui.home.NextTodayClassSelection
import cn.gdeiassistant.ui.home.campusNow
import cn.gdeiassistant.ui.home.delayMillisUntilCourseEnd
import cn.gdeiassistant.ui.home.formatSectionClockTime
import cn.gdeiassistant.ui.home.greetingPeriodForHour
import cn.gdeiassistant.ui.home.homeCourseMeta
import cn.gdeiassistant.ui.home.homeGreetingText
import cn.gdeiassistant.ui.home.selectChecklistItems
import cn.gdeiassistant.ui.home.selectNextTodayClass
import cn.gdeiassistant.ui.navigation.AppFeatureCatalog
import cn.gdeiassistant.ui.navigation.AppFeatureGroup
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.schedule.presentation.isDateInWeek
import cn.gdeiassistant.ui.schedule.presentation.sectionDisplay
import cn.gdeiassistant.ui.schedule.presentation.splitRoomPlate
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.withTabularNumbers
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val CommonServiceTileShape = RoundedCornerShape(14.dp)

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
    val currentHour = now.hour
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
        while (true) {
            val currentNow = campusNow()
            if (currentNow.toLocalDate() != today || !targetEndTime.isAfter(currentNow.toLocalTime())) {
                now = currentNow
                viewModel.onCourseEndTimerFired(currentNow.toLocalDate())
                break
            }
            val delayMs = delayMillisUntilCourseEnd(
                now = currentNow,
                courseDate = today,
                courseEndTime = targetEndTime
            )
            delay(delayMs.coerceAtLeast(1L) + 50L)
        }
    }

    var query by rememberSaveable { mutableStateOf("") }
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
    val category = HomeEntryCategory.entries[categoryIndex.coerceIn(0, HomeEntryCategory.entries.lastIndex)]

    val entries = AppFeatureCatalog.features.map { feature ->
        HomeEntry(
            route = feature.route,
            title = stringResource(feature.titleRes),
            description = stringResource(feature.subtitleRes),
            category = if (feature.group == AppFeatureGroup.SERVICE) {
                HomeEntryCategory.SERVICE
            } else {
                HomeEntryCategory.LIFE
            }
        )
    }
    val entryIcons = remember {
        AppFeatureCatalog.features.associate { it.route to it.icon }
    }
    val checklist = selectChecklistItems(
        deliverySummary = state.deliverySummary,
        interactionUnread = state.interactionUnread,
        serviceUnread = state.serviceUnread,
        announcementUnread = state.announcementUnread
    )
    val greetingWord = stringResource(
        when (greetingPeriodForHour(currentHour)) {
            GreetingPeriod.MORNING -> R.string.home_greeting_morning
            GreetingPeriod.NOON -> R.string.home_greeting_noon
            GreetingPeriod.AFTERNOON -> R.string.home_greeting_afternoon
            GreetingPeriod.EVENING -> R.string.home_greeting_evening
            GreetingPeriod.NIGHT -> R.string.home_greeting_night
        }
    )
    val greetingCopy = HomeGreetingCopy(
        clauseWithName = stringResource(R.string.home_greeting_clause_with_name),
        clauseWithoutName = stringResource(R.string.home_greeting_clause_without_name),
        coursesNone = stringResource(R.string.home_greeting_courses_none),
        coursesOne = stringResource(R.string.home_greeting_courses_one),
        coursesMany = stringResource(R.string.home_greeting_courses_many),
        combinedSentence = stringResource(R.string.home_greeting_sentence)
    )
    val greetingLine = homeGreetingText(
        greeting = greetingWord,
        displayName = state.displayName,
        courseCount = state.greetingCourseCountFor(today),
        copy = greetingCopy,
        locale = locale
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
    ) { innerPadding ->
        if (state.isLoading) {
            ShimmerScreen(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val wide = maxWidth >= 760.dp
                val knockoutFontSize = if (maxWidth < 360.dp) 126.dp else 148.dp

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home.list"),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 12.dp,
                        bottom = 32.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    item {
                        HomeDateMasthead(
                            today = today,
                            locale = locale,
                            currentWeek = state.currentWeek.takeIf { weekIsCurrent && !scheduleLoading && state.scheduleError == null },
                            maxWeeks = state.maxWeeks,
                            greetingLine = greetingLine,
                            knockoutFontSize = knockoutFontSize
                        )
                    }
                    item {
                        HomeTodayCourseCard(
                            state = state,
                            classSelection = classSelection,
                            isLoading = scheduleLoading,
                            onRetry = viewModel::refresh,
                            onOpenSchedule = { navController.navigate(Routes.SCHEDULE) }
                        )
                    }
                    if (checklist.isNotEmpty()) {
                        item {
                            HomeChecklistSection(
                                items = checklist,
                                onOpen = { kind ->
                                    navController.navigate(
                                        when (kind) {
                                            HomeChecklistKind.DELIVERY -> Routes.DELIVERY_MINE
                                            HomeChecklistKind.INTERACTION -> Routes.INTERACTION_LIST
                                            HomeChecklistKind.SERVICE -> Routes.MESSAGES
                                            HomeChecklistKind.ANNOUNCEMENT -> Routes.NOTICE_LIST
                                        }
                                    )
                                }
                            )
                        }
                    }
                    item {
                        HomeCommonServicesSection(
                            columns = if (wide) 6 else 3,
                            iconFor = { route ->
                                HomeFeatureIcons.forRoute(route)
                                    ?: entryIcons[route]
                                    ?: Icons.Rounded.Search
                            },
                            onNavigate = { navController.navigate(it) }
                        )
                    }
                    item {
                        HomeEntriesSection(
                            entries = entries,
                            category = category,
                            categoryIndex = categoryIndex,
                            query = query,
                            onQueryChange = { query = it },
                            onCategoryChange = { categoryIndex = it },
                            iconFor = { route ->
                                HomeFeatureIcons.forRoute(route)
                                    ?: entryIcons[route]
                                    ?: Icons.Rounded.Search
                            },
                            onNavigate = { navController.navigate(it) }
                        )
                    }
                    if (state.notices.isNotEmpty() || !state.noticeError.isNullOrBlank()) {
                        item {
                            HomeNoticeSection(
                                notices = state.notices,
                                noticeError = state.noticeError,
                                onOpenAll = { navController.navigate(Routes.NOTICE_LIST) },
                                onOpenNotice = { notice ->
                                    navController.navigate(Routes.noticeDetail(notice.id))
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDateMasthead(
    today: LocalDate,
    locale: Locale,
    currentWeek: Int?,
    maxWeeks: Int,
    greetingLine: String,
    knockoutFontSize: Dp
) {
    val monthPattern = stringResource(R.string.home_month_format)
    val weekdayPattern = stringResource(R.string.home_weekday_format)
    val monthLabel = remember(today, monthPattern, locale) {
        today.format(DateTimeFormatter.ofPattern(monthPattern, locale))
    }
    val weekdayLabel = remember(today, weekdayPattern, locale) {
        today.format(DateTimeFormatter.ofPattern(weekdayPattern, locale))
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            KnockoutDate(
                date = today,
                fontSizeDp = knockoutFontSize,
                modifier = Modifier.testTag("home.knockoutDate")
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = weekdayLabel,
                    style = LingnanTypography.weekday,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (currentWeek != null) {
                    val totalWeeks = if (maxWeeks > 0) maxWeeks else 20
                    Text(
                        text = stringResource(R.string.home_week_summary, currentWeek, totalWeeks),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp).withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = greetingLine,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                lineHeight = 22.sp
            ).withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeTodayCourseCard(
    state: HomeUiState,
    classSelection: NextTodayClassSelection,
    isLoading: Boolean,
    onRetry: () -> Unit,
    onOpenSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sectionUnit = stringResource(R.string.home_section_unit)
    val roomFallback = stringResource(R.string.home_room_fallback)

    when {
        isLoading -> {
            SurfaceCard(modifier = modifier.testTag("home.todayCourseLoadingCard")) {
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.32f), height = 14.dp)
                Spacer(modifier = Modifier.height(8.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.68f), height = 22.dp)
                Spacer(modifier = Modifier.height(6.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.84f), height = 16.dp)
            }
        }
        state.scheduleError != null -> {
            SurfaceCard(modifier = modifier.testTag("home.scheduleErrorCard")) {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.scheduleError,
                    icon = Icons.Rounded.Refresh
                )
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.grade_retry))
                }
            }
        }
        classSelection is NextTodayClassSelection.NoCourses -> {
            HomeEmptyScheduleCard(
                title = stringResource(R.string.home_today_schedule_empty_title),
                body = stringResource(R.string.home_today_schedule_empty_body),
                onOpenSchedule = onOpenSchedule,
                modifier = modifier
            )
        }
        classSelection is NextTodayClassSelection.AllEnded -> {
            HomeEmptyScheduleCard(
                title = stringResource(R.string.home_today_classes_ended_title),
                body = stringResource(R.string.home_today_classes_ended_body),
                onOpenSchedule = onOpenSchedule,
                modifier = modifier
            )
        }
        else -> {
            val kicker: String
            val featuredCourse: Schedule
            val remaining: List<Schedule>
            when (classSelection) {
                is NextTodayClassSelection.NextClass -> {
                    kicker = stringResource(
                        R.string.home_next_class_kicker_with_time,
                        formatSectionClockTime(classSelection.startTime)
                    )
                    featuredCourse = classSelection.course
                    remaining = classSelection.remainingCourses
                }
                is NextTodayClassSelection.FallbackFirstClass -> {
                    kicker = stringResource(R.string.home_first_class_kicker)
                    featuredCourse = classSelection.firstClass
                    remaining = classSelection.remainingCourses
                }
                else -> return
            }
            val firstPlate = splitRoomPlate(featuredCourse.scheduleLocation, roomFallback, homeSeal = true)
            val firstSectionText = formatCourseSection(featuredCourse, sectionUnit)
            val firstMeta = homeCourseMeta(featuredCourse, firstSectionText)

            SurfaceCard(
                modifier = modifier.testTag("home.todayCourseCard"),
                onClick = onOpenSchedule
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = kicker,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp).withTabularNumbers(),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = featuredCourse.scheduleName?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.schedule_course_unnamed),
                            style = LingnanTypography.cardTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (firstMeta.isNotBlank()) {
                            Text(
                                text = firstMeta,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp).withTabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    firstPlate?.let { plate ->
                        RoomSeal(
                            code = plate.code,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                if (remaining.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        remaining.forEachIndexed { index, course ->
                            RemainingCourseRow(
                                course = course,
                                sectionUnit = sectionUnit,
                                showLeadLabel = index == 0
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeEmptyScheduleCard(
    title: String,
    body: String,
    onOpenSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    SurfaceCard(
        modifier = modifier.testTag("home.todayCourseCard"),
        onClick = onOpenSchedule
    ) {
        Text(
            text = stringResource(R.string.home_today_schedule_title),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = LingnanTypography.cardTitle,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RemainingCourseRow(
    course: Schedule,
    sectionUnit: String,
    showLeadLabel: Boolean
) {
    val section = sectionDisplay(
        row = course.row,
        length = course.scheduleLength,
        lessonLabel = actualLessonLabel(course),
        unit = sectionUnit
    )
    val sectionShort = section?.let { s ->
        if (s.unit != null) "${s.numbers} ${s.unit}" else s.numbers
    }
    val courseName = course.scheduleName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.schedule_course_unnamed)
    val summary = listOfNotNull(sectionShort, courseName).joinToString(" ")
    val location = course.scheduleLocation?.trim().orEmpty()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showLeadLabel) {
            Text(
                text = stringResource(R.string.home_remaining_courses),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Text(
            text = summary,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            ).withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (location.isNotEmpty()) {
            Text(
                text = location,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp).withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun formatCourseSection(course: Schedule, sectionUnit: String): String? {
    val section = sectionDisplay(
        row = course.row,
        length = course.scheduleLength,
        lessonLabel = actualLessonLabel(course),
        unit = sectionUnit
    ) ?: return null
    return if (section.unit != null) {
        stringResource(R.string.home_section_numbered, section.numbers)
    } else {
        section.numbers
    }
}

@Composable
private fun HomeCommonServicesSection(
    columns: Int,
    iconFor: (String) -> ImageVector,
    onNavigate: (String) -> Unit
) {
    val tiles = CommonServiceRoutes.map { route ->
        Triple(route, commonServiceLabel(route), iconFor(route))
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        LingnanSectionTitle(title = stringResource(R.string.home_common_services_title))
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(columns).forEach { rowTiles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowTiles.forEach { (route, label, icon) ->
                        CommonServiceTile(
                            label = label,
                            icon = icon,
                            onClick = { onNavigate(route) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home.common.$route")
                        )
                    }
                    repeat(columns - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CommonServiceTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.gdeiPressScale(interactionSource),
        shape = CommonServiceTileShape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        interactionSource = interactionSource
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    lineHeight = 17.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun commonServiceLabel(route: String): String = when (route) {
    Routes.SCHEDULE -> stringResource(R.string.home_service_schedule)
    Routes.GRADE -> stringResource(R.string.home_service_grade)
    Routes.LIBRARY -> stringResource(R.string.home_service_library)
    Routes.CARD -> stringResource(R.string.home_service_card)
    Routes.SPARE -> stringResource(R.string.home_service_spare)
    Routes.CET -> stringResource(R.string.home_service_cet)
    else -> route
}

@Composable
private fun HomeNoticeSection(
    notices: List<AnnouncementItem>,
    noticeError: String?,
    onOpenAll: () -> Unit,
    onOpenNotice: (AnnouncementItem) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LingnanSectionTitle(
            title = stringResource(R.string.home_system_notice_title),
            trailing = {
                TextButton(onClick = onOpenAll) {
                    Text(stringResource(R.string.home_view_all))
                }
            }
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (notices.isEmpty() && !noticeError.isNullOrBlank()) {
            Text(
                text = noticeError,
                modifier = Modifier.padding(vertical = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        } else {
            notices.take(4).forEach { notice ->
                HairlineListRow(
                    title = notice.title,
                    subtitle = notice.publishTime.takeIf { it.isNotBlank() },
                    showChevron = true,
                    showBottomDivider = true,
                    onClick = { onOpenNotice(notice) }
                )
            }
        }
    }
}
