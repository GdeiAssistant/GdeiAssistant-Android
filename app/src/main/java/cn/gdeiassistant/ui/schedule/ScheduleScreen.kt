package cn.gdeiassistant.ui.schedule

import android.content.ContentResolver
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Image as ImageIcon
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.data.actualLessonLabel
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.SectionTimesResult
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.ReloadForTranslation
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.WeekRuler
import cn.gdeiassistant.ui.components.scenery.LingnanPageHeader
import cn.gdeiassistant.ui.home.NextTodayClassSelection
import cn.gdeiassistant.ui.home.awaitCourseEnd
import cn.gdeiassistant.ui.home.campusNow
import cn.gdeiassistant.ui.home.courseStartClockText
import cn.gdeiassistant.ui.home.selectNextTodayClass
import cn.gdeiassistant.ui.navigation.SchoolUnavailableScreen
import cn.gdeiassistant.ui.schedule.presentation.EmptyDayKind
import cn.gdeiassistant.ui.schedule.presentation.emptyDayKind
import cn.gdeiassistant.ui.schedule.presentation.emptyScheduleTextRes
import cn.gdeiassistant.ui.schedule.presentation.isAllWeeks
import cn.gdeiassistant.ui.schedule.presentation.scheduleGridLayout
import cn.gdeiassistant.ui.schedule.presentation.sectionDisplay
import cn.gdeiassistant.ui.schedule.presentation.splitRoomPlate
import cn.gdeiassistant.ui.schedule.presentation.weekBadgeRes
import cn.gdeiassistant.ui.schedule.presentation.weekDates
import cn.gdeiassistant.ui.theme.AppShapes
import cn.gdeiassistant.ui.theme.AppSpacing
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ScheduleScreen(navController: NavHostController) {
    val viewModel: ScheduleViewModel = hiltViewModel()
    ReloadForTranslation(viewModel::refresh)
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.schoolUnavailable) return SchoolUnavailableScreen(navController)
    val context = LocalContext.current
    val backgroundPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            viewModel.setBackgroundImageUri(uri.toString())
        }
    }

    ScheduleContent(
        state = state,
        onBack = navController::popBackStack,
        onWeekChange = viewModel::setWeek,
        onRetry = viewModel::refresh,
        onScreenResumed = viewModel::ensureSectionTimesLoaded,
        onSelectBackground = { backgroundPicker.launch(arrayOf("image/*")) },
        onClearBackground = { viewModel.setBackgroundImageUri(null) }
    )
}

@Composable
private fun ScheduleContent(
    state: ScheduleUiState,
    onBack: () -> Unit,
    onWeekChange: (Int) -> Unit,
    onRetry: () -> Unit,
    onScreenResumed: () -> Unit,
    onSelectBackground: () -> Unit,
    onClearBackground: () -> Unit
) {
    var selectedCourse by remember { mutableStateOf<Schedule?>(null) }
    var showWeekPicker by remember { mutableStateOf(false) }
    var showBackgroundDialog by remember { mutableStateOf(false) }
    var showCompactWeekGrid by rememberSaveable { mutableStateOf(false) }
    val dayLabels = remember {
        listOf(
            R.string.schedule_weekday_monday, R.string.schedule_weekday_tuesday,
            R.string.schedule_weekday_wednesday, R.string.schedule_weekday_thursday,
            R.string.schedule_weekday_friday, R.string.schedule_weekday_saturday,
            R.string.schedule_weekday_sunday
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnScreenResumed by rememberUpdatedState(onScreenResumed)
    var now by remember { mutableStateOf(campusNow()) }
    var isScreenVisible by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    now = campusNow()
                    isScreenVisible = true
                    latestOnScreenResumed()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isScreenVisible = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            isScreenVisible = false
        }
    }
    val today = now.toLocalDate()
    val todayIndex = today.dayOfWeek.value - 1
    var selectedDay by remember(state.selectedWeek, state.currentWeek) {
        mutableStateOf(todayIndex)
    }
    val dates = weekDates(
        currentWeek = state.currentWeek,
        selectedWeek = state.selectedWeek,
        today = today,
        currentWeekMonday = state.currentWeekMonday
    )
    // Dates are null when the cached week is stale (or unknown); then the week is not "current"
    // for the badge, the dates or today's highlight.
    val isLiveCurrentWeek =
        dates != null && state.currentWeek != null && state.selectedWeek == state.currentWeek
    val currentDayIndex = if (isLiveCurrentWeek) todayIndex else null
    val backgroundImage = rememberScheduleBackgroundImage(state.backgroundImageUri)
    val focusCourses = state.coursesForDay(selectedDay)
    val todayCourses = remember(state.scheduleList, currentDayIndex) {
        currentDayIndex?.let(state::coursesForDay).orEmpty()
    }
    val todaySelection = remember(todayCourses, state.sectionTimes, now) {
        if (todayCourses.isEmpty()) {
            NextTodayClassSelection.NoCourses
        } else {
            selectNextTodayClass(todayCourses, state.sectionTimes, now.toLocalTime())
        }
    }
    val highlightedTodayCourse = remember(todaySelection, currentDayIndex, selectedDay) {
        if (currentDayIndex != selectedDay) {
            null
        } else {
            when (todaySelection) {
                is NextTodayClassSelection.NextClass -> todaySelection.course
                else -> null
            }
        }
    }
    val nextReevaluationTime = (todaySelection as? NextTodayClassSelection.NextClass)
        ?.takeIf { isLiveCurrentWeek }
        ?.nextReevaluationTime
    LaunchedEffect(isScreenVisible, today, nextReevaluationTime) {
        val targetEndTime = nextReevaluationTime ?: return@LaunchedEffect
        if (!isScreenVisible) return@LaunchedEffect
        now = awaitCourseEnd(courseDate = today, courseEndTime = targetEndTime)
    }
    val tones = remember(state.scheduleList) { courseToneIndexes(state.scheduleList) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactLayout = maxWidth < 760.dp

        LazyScreen(
            title = "",
            onBack = onBack,
            actions = {
                if (isCompactLayout) {
                    TextButton(onClick = { showCompactWeekGrid = !showCompactWeekGrid }) {
                        Text(
                            text = stringResource(
                                if (showCompactWeekGrid) R.string.schedule_day_view_action else R.string.schedule_week_view_action
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = { showBackgroundDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.ImageIcon,
                        contentDescription = stringResource(R.string.schedule_background_action),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            },
            showLoadingPlaceholder = state.isLoading && state.scheduleList.isEmpty(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                LingnanPageHeader(
                    title = stringResource(R.string.schedule_title),
                    action = {
                        WeekSelector(
                            selectedWeek = state.selectedWeek,
                            maxWeeks = state.maxWeeks,
                            badge = stringResource(weekBadgeRes(state.showsAllWeeks, isLiveCurrentWeek)),
                            onOpenPicker = { showWeekPicker = true }
                        )
                    }
                )
            }
            if (!state.error.isNullOrBlank()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusBanner(
                            title = stringResource(R.string.load_failed),
                            body = state.error.orEmpty(),
                            icon = Icons.Rounded.CalendarMonth
                        )
                        TextButton(onClick = onRetry) {
                            Text(stringResource(R.string.grade_retry))
                        }
                    }
                }
            }
            item {
                if (isCompactLayout) {
                    if (showCompactWeekGrid) {
                        ScheduleGridCard(
                            state = state,
                            dayLabels = dayLabels,
                            currentDayIndex = currentDayIndex,
                            backgroundImage = backgroundImage,
                            onCourseClick = { selectedCourse = it }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AppShapes.card)
                        ) {
                            backgroundImage?.let { bitmap ->
                                ScheduleBackground(bitmap = bitmap, modifier = Modifier.matchParentSize())
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(if (backgroundImage != null) 12.dp else 0.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                ScheduleDayStrip(
                                    dayLabels = dayLabels,
                                    dates = dates,
                                    selectedDay = selectedDay,
                                    hasClasses = { day -> state.coursesForDay(day).isNotEmpty() },
                                    translucent = backgroundImage != null,
                                    onSelectDay = { day ->
                                        now = campusNow()
                                        selectedDay = day
                                    }
                                )
                                SelectedDaySection(
                                    courses = focusCourses,
                                    tones = tones,
                                    nextCourse = highlightedTodayCourse,
                                    sectionTimes = state.sectionTimes,
                                    isCurrentWeek = isLiveCurrentWeek,
                                    isToday = currentDayIndex == selectedDay,
                                    onCourseClick = { selectedCourse = it },
                                    showsAllWeeks = state.showsAllWeeks
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ScheduleGridCard(
                            state = state,
                            dayLabels = dayLabels,
                            currentDayIndex = currentDayIndex,
                            backgroundImage = backgroundImage,
                            onCourseClick = { selectedCourse = it }
                        )
                        ScheduleListCard(
                            state = state,
                            dayLabels = dayLabels,
                            onCourseClick = { selectedCourse = it }
                        )
                    }
                }
            }
        }
    }

    if (showWeekPicker) {
        WeekPickerDialog(
            selectedWeek = state.selectedWeek,
            maxWeeks = state.maxWeeks,
            onDismiss = { showWeekPicker = false },
            onWeekSelected = { showWeekPicker = false; onWeekChange(it) },
            includeAllWeeks = state.weekUnknown
        )
    }
    if (showBackgroundDialog) {
        BackgroundDialog(
            hasBackground = state.hasCustomBackground,
            onDismiss = { showBackgroundDialog = false },
            onSelect = { showBackgroundDialog = false; onSelectBackground() },
            onClear = { showBackgroundDialog = false; onClearBackground() }
        )
    }
    selectedCourse?.let { course ->
        CourseDetailDialog(course = course, onDismiss = { selectedCourse = null })
    }
}

/** Week shown by the page, under its title: tap to choose another one. */
@Composable
internal fun WeekSelector(
    selectedWeek: Int,
    maxWeeks: Int,
    badge: String,
    onOpenPicker: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .testTag("schedule.week")
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.schedule_select_week_title),
                    onClick = onOpenPicker
                )
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.schedule_week_header_subtitle, weekTitle(selectedWeek), badge),
                style = MaterialTheme.typography.titleSmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onBackground
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        if (!isAllWeeks(selectedWeek)) WeekRuler(selectedWeek, maxWeeks)
    }
}

/** The seven days on one white card; a dot marks days with classes. */
@Composable
internal fun ScheduleDayStrip(
    dayLabels: List<Int>,
    dates: List<LocalDate>?,
    selectedDay: Int,
    hasClasses: (Int) -> Boolean,
    translucent: Boolean,
    onSelectDay: (Int) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.card,
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (translucent) 0.76f else 1f)
    ) {
        Row(modifier = Modifier.padding(5.dp).selectableGroup()) {
            dayLabels.forEachIndexed { index, labelRes ->
                val selected = index == selectedDay
                val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(AppShapes.small)
                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelectDay(index) })
                        .heightIn(min = 52.dp)
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) content else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    dates?.getOrNull(index)?.let { date ->
                        Text(
                            text = date.dayOfMonth.toString(),
                            style = LingnanTypography.barTitle,
                            color = content
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(4.dp)
                            .background(
                                when {
                                    !hasClasses(index) -> Color.Transparent
                                    selected -> content
                                    else -> MaterialTheme.extendedColors.warmAccent
                                },
                                CircleShape
                            )
                    )
                }
            }
        }
    }
}

@Composable
internal fun SelectedDaySection(
    courses: List<Schedule>,
    tones: Map<String, Int>,
    nextCourse: Schedule?,
    sectionTimes: SectionTimesResult?,
    isCurrentWeek: Boolean,
    isToday: Boolean,
    onCourseClick: (Schedule) -> Unit,
    showsAllWeeks: Boolean = false,
    showsWeeks: Boolean = true
) {
    if (courses.isEmpty()) {
        Text(
            text = stringResource(
                when (emptyDayKind(isToday = isToday, isCurrentWeek = isCurrentWeek, showsAllWeeks = showsAllWeeks)) {
                    EmptyDayKind.TODAY -> R.string.schedule_focus_empty_current
                    EmptyDayKind.SELECTED_DAY -> R.string.schedule_focus_empty_day
                    EmptyDayKind.WEEK -> R.string.schedule_focus_empty_other
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 56.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        courses.forEach { course ->
            DayCourseCard(
                course = course,
                tone = courseTone(course, tones),
                sectionTimes = sectionTimes,
                isNext = course == nextCourse,
                weeks = if (showsWeeks) knownCourseWeeksText(course) else null,
                onClick = { onCourseClick(course) }
            )
        }
    }
}

@Composable
private fun DayCourseCard(
    course: Schedule,
    tone: CourseTone,
    sectionTimes: SectionTimesResult?,
    isNext: Boolean,
    weeks: String?,
    onClick: () -> Unit
) {
    val section = sectionDisplay(
        row = course.row,
        length = course.scheduleLength,
        lessonLabel = actualLessonLabel(course),
        unit = stringResource(R.string.home_section_unit)
    )
    val sectionText = section?.let {
        if (it.unit != null) stringResource(R.string.home_section_numbered, it.numbers) else it.numbers
    }
    val eyebrow = listOfNotNull(
        sectionText,
        courseStartClockText(course, sectionTimes),
        if (isNext) stringResource(R.string.schedule_next_class) else null
    ).joinToString(" \u00B7 ")
    val room = splitRoomPlate(course.scheduleLocation, stringResource(R.string.home_room_fallback), homeSeal = true)

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.card,
        color = tone.container,
        contentColor = tone.content
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (eyebrow.isNotEmpty()) {
                    Text(text = eyebrow, style = MaterialTheme.typography.labelLarge.withTabularNumbers())
                }
                Text(
                    text = course.scheduleName?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.schedule_course_unnamed),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                course.scheduleTeacher?.trim()?.takeIf(String::isNotEmpty)?.let { teacher ->
                    Text(text = teacher, style = MaterialTheme.typography.bodyMedium)
                }
                if (weeks != null) {
                    Text(text = weeks, style = MaterialTheme.typography.bodyMedium.withTabularNumbers())
                }
            }
            if (room != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = room.code, style = LingnanTypography.figure.copy(fontSize = 22.sp, lineHeight = 28.sp))
                    Text(text = room.label, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
internal fun ScheduleGridCard(
    state: ScheduleUiState,
    dayLabels: List<Int>,
    currentDayIndex: Int?,
    backgroundImage: ImageBitmap?,
    onCourseClick: (Schedule) -> Unit
) {
    val sectionLabelWidth = 28.dp
    val cellHeight = 72.dp

    val gridLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val headerFill = MaterialTheme.colorScheme.surface
    val todayHeaderFill = MaterialTheme.colorScheme.primaryContainer
    val todayColumnFill = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val tones = remember(state.scheduleList) { courseToneIndexes(state.scheduleList) }
    val gridLayout = remember(state.scheduleList, state.totalSections, dayLabels.size) {
        scheduleGridLayout(state.scheduleList, state.totalSections, dayLabels.size)
    }

    Column(modifier = Modifier.fillMaxWidth().testTag("schedule.grid")) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = AppShapes.card,
            color = MaterialTheme.colorScheme.surface
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val dayColumnWidth = (maxWidth - sectionLabelWidth - AppSpacing.xs * 2) / dayLabels.size
                val gridWidth = dayColumnWidth * dayLabels.size
                Column(modifier = Modifier.padding(AppSpacing.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(sectionLabelWidth)
                                .height(36.dp)
                                .border(0.5.dp, gridLine)
                                .background(headerFill)
                        )
                        dayLabels.forEachIndexed { index, labelRes ->
                            val isToday = index == currentDayIndex
                            Box(
                                modifier = Modifier
                                    .width(dayColumnWidth)
                                    .height(36.dp)
                                    .border(0.5.dp, gridLine)
                                    .background(if (isToday) todayHeaderFill else headerFill),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Row {
                        Column(modifier = Modifier.width(sectionLabelWidth)) {
                            repeat(state.totalSections) { rowIndex ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(cellHeight)
                                        .border(0.5.dp, gridLine)
                                        .background(headerFill),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = (rowIndex + 1).toString(),
                                        style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(gridWidth)
                                .height(cellHeight * state.totalSections)
                        ) {
                            backgroundImage?.let { bitmap ->
                                ScheduleBackground(bitmap = bitmap, modifier = Modifier.fillMaxSize())
                            }
                            currentDayIndex?.let { todayColumn ->
                                Box(
                                    modifier = Modifier
                                        .offset(x = dayColumnWidth * todayColumn)
                                        .width(dayColumnWidth)
                                        .fillMaxHeight()
                                        .background(todayColumnFill)
                                )
                            }
                            Column(modifier = Modifier.fillMaxSize()) {
                                repeat(state.totalSections) {
                                    Row(modifier = Modifier.width(gridWidth)) {
                                        repeat(dayLabels.size) {
                                            Box(modifier = Modifier.width(dayColumnWidth).height(cellHeight).border(0.5.dp, gridLine))
                                        }
                                    }
                                }
                            }
                            gridLayout.placed.forEach { placement ->
                                val tone = courseTone(placement.course, tones)
                                Row(
                                    modifier = Modifier
                                        .offset(x = dayColumnWidth * placement.column, y = cellHeight * placement.row)
                                        .width(dayColumnWidth)
                                        .height(cellHeight * placement.length)
                                        .padding(2.dp)
                                        .clip(AppShapes.small)
                                        .background(tone.container)
                                        .testTag("schedule.gridCourse").clickable { onCourseClick(placement.course) }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = placement.course.scheduleName ?: stringResource(R.string.schedule_course_unnamed),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = tone.content,
                                            maxLines = if (placement.length >= 2) 4 else 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val location = placement.course.scheduleLocation
                                        if (placement.length >= 2 && !location.isNullOrBlank()) {
                                            Text(
                                                text = location,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tone.content,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (state.scheduleList.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = stringResource(emptyScheduleTextRes(state.showsAllWeeks)),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
        StackedCourseList(gridLayout.stacked, dayLabels, onCourseClick)
    }
}

@Composable
internal fun ScheduleListCard(
    state: ScheduleUiState,
    dayLabels: List<Int>,
    onCourseClick: (Schedule) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.schedule_list_title))
        if (state.scheduleList.isEmpty()) {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(emptyScheduleTextRes(state.showsAllWeeks)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                dayLabels.forEachIndexed { dayIndex, labelRes ->
                    val courses = state.coursesForDay(dayIndex)
                    if (courses.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            courses.forEach { course ->
                                val subtitle = listOfNotNull(
                                    course.sectionDisplayText(),
                                    course.scheduleLocation ?: stringResource(R.string.schedule_location_pending),
                                    course.scheduleTeacher ?: stringResource(R.string.schedule_teacher_pending),
                                    courseWeeksText(course)
                                ).joinToString(" · ")
                                HairlineListRow(
                                    title = course.scheduleName ?: stringResource(R.string.schedule_course_unnamed),
                                    subtitle = subtitle,
                                    onClick = { onCourseClick(course) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Schedule.sectionDisplayText(): String? {
    val start = row?.plus(1)
    val end = row?.plus(scheduleLength ?: 1)
    return when {
        !scheduleLesson.isNullOrBlank() -> scheduleLesson
        start != null && end != null -> stringResource(R.string.schedule_section_text, start, end)
        else -> null
    }
}

/** The saved timetable image plus the same surface scrim used by the wide grid. */
@Composable
private fun ScheduleBackground(bitmap: ImageBitmap, modifier: Modifier = Modifier) {
    Image(
        bitmap = bitmap,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.alpha(0.28f)
    )
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.28f))
    )
}

@Composable
private fun rememberScheduleBackgroundImage(uriString: String?): ImageBitmap? {
    val context = LocalContext.current
    val uri = remember(uriString) { uriString?.let(Uri::parse) }
    val image by produceState<ImageBitmap?>(initialValue = null, uri, context) {
        value = if (uri == null) null
        else withContext(Dispatchers.IO) {
            decodeSampledBitmap(context.contentResolver, uri, 1080, 1920)?.asImageBitmap()
        }
    }
    return image
}

private fun decodeSampledBitmap(resolver: ContentResolver, uri: Uri, reqW: Int, reqH: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
    val opts = BitmapFactory.Options().apply {
        inSampleSize = calcSampleSize(bounds, reqW, reqH)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}

private fun calcSampleSize(options: BitmapFactory.Options, reqW: Int, reqH: Int): Int {
    val (h, w) = options.outHeight to options.outWidth
    var s = 1
    if (h > reqH || w > reqW) {
        var hh = h / 2; var ww = w / 2
        while (hh / s >= reqH && ww / s >= reqW) s *= 2
    }
    return s.coerceAtLeast(1)
}
