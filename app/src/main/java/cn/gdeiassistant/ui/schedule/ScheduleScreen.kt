package cn.gdeiassistant.ui.schedule

import android.content.ContentResolver
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Image as ImageIcon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.data.actualLessonLabel
import cn.gdeiassistant.model.AppLocaleSupport
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.SectionTimesResult
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.home.NextTodayClassSelection
import cn.gdeiassistant.ui.home.campusNow
import cn.gdeiassistant.ui.home.courseStartClockText
import cn.gdeiassistant.ui.home.delayMillisUntilCourseEnd
import cn.gdeiassistant.ui.home.selectNextTodayClass
import cn.gdeiassistant.ui.schedule.presentation.EmptyDayKind
import cn.gdeiassistant.ui.schedule.presentation.emptyDayKind
import cn.gdeiassistant.ui.schedule.presentation.sectionDisplay
import cn.gdeiassistant.ui.schedule.presentation.weekDates
import cn.gdeiassistant.ui.theme.AppShapes
import cn.gdeiassistant.ui.theme.AppSpacing
import cn.gdeiassistant.ui.theme.HomeScheduleType
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val DayChipShape = RoundedCornerShape(12.dp)
private val CourseBlockShape = RoundedCornerShape(10.dp)

@Composable
fun ScheduleScreen(navController: NavHostController) {
    val viewModel: ScheduleViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val backgroundPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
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
    val datePattern = stringResource(R.string.schedule_day_date_format)
    val dateFormatter = remember(datePattern) {
        DateTimeFormatter.ofPattern(datePattern)
    }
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
                is NextTodayClassSelection.FallbackFirstClass -> todaySelection.firstClass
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
        while (true) {
            val currentNow = campusNow()
            if (currentNow.toLocalDate() != today || !targetEndTime.isAfter(currentNow.toLocalTime())) {
                now = currentNow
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
    val weekSubtitle = stringResource(
        R.string.schedule_week_header_subtitle,
        stringResource(R.string.schedule_week_nth, state.selectedWeek),
        stringResource(
            if (isLiveCurrentWeek) R.string.schedule_current_week_badge else R.string.schedule_viewing_week_badge
        )
    )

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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                LingnanPageHeader(
                    subtitle = weekSubtitle,
                    title = stringResource(R.string.schedule_title)
                )
            }
            item {
                WeekHeaderCard(
                    selectedWeek = state.selectedWeek,
                    maxWeeks = state.maxWeeks,
                    isCurrentWeek = isLiveCurrentWeek,
                    onPrevious = { onWeekChange((state.selectedWeek - 1).coerceAtLeast(1)) },
                    onNext = { onWeekChange((state.selectedWeek + 1).coerceAtMost(state.maxWeeks)) },
                    onOpenPicker = { showWeekPicker = true }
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
                                .clip(RoundedCornerShape(16.dp))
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
                                    dayLabel = stringResource(dayLabels[selectedDay]),
                                    dateLabel = dates?.getOrNull(selectedDay)?.format(dateFormatter),
                                    courses = focusCourses,
                                    highlightedCourse = highlightedTodayCourse,
                                    sectionTimes = state.sectionTimes,
                                    isCurrentWeek = isLiveCurrentWeek,
                                    isToday = currentDayIndex == selectedDay,
                                    onCourseClick = { selectedCourse = it }
                                )
                                if (selectedDay < dayLabels.lastIndex) {
                                    val nextDayIndex = selectedDay + 1
                                    val nextDayCourses = state.coursesForDay(nextDayIndex)
                                    NextDayPreviewStrip(
                                        nextDayLabel = stringResource(dayLabels[nextDayIndex]),
                                        courses = nextDayCourses,
                                        sectionTimes = state.sectionTimes,
                                        onClick = {
                                            now = campusNow()
                                            selectedDay = nextDayIndex
                                        }
                                    )
                                }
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
            onWeekSelected = { showWeekPicker = false; onWeekChange(it) }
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

@Composable
private fun WeekHeaderCard(
    selectedWeek: Int,
    maxWeeks: Int,
    isCurrentWeek: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenPicker: () -> Unit
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WeekStepButton(
                icon = Icons.Rounded.ChevronLeft,
                enabled = selectedWeek > 1,
                contentDescription = stringResource(R.string.schedule_previous_week),
                onClick = onPrevious
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Button, onClick = onOpenPicker)
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.schedule_week_nth, selectedWeek),
                        style = LingnanTypography.sectionTitle.withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LingnanStatusTag(
                        text = stringResource(
                            if (isCurrentWeek) R.string.schedule_current_week_badge else R.string.schedule_viewing_week_badge
                        ),
                        tone = if (isCurrentWeek) LingnanTagTone.PRIMARY else LingnanTagTone.NEUTRAL
                    )
                }
                Text(
                    text = stringResource(R.string.schedule_week_selector_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            WeekStepButton(
                icon = Icons.Rounded.ChevronRight,
                enabled = selectedWeek < maxWeeks,
                contentDescription = stringResource(R.string.schedule_next_week),
                onClick = onNext
            )
        }
    }
}

@Composable
private fun WeekStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
            )
        }
    }
}

/**
 * v4 seven-day strip: rounded 12dp tiles without borders, solid primary fill on the selected day,
 * serif day numbers, and a 4dp dot showing days with courses.
 */
@Composable
private fun ScheduleDayStrip(
    dayLabels: List<Int>,
    dates: List<LocalDate>?,
    selectedDay: Int,
    hasClasses: (Int) -> Boolean,
    translucent: Boolean,
    onSelectDay: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        dayLabels.forEachIndexed { index, labelRes ->
            val selected = index == selectedDay
            val selectedContainer = MaterialTheme.colorScheme.primary
            val selectedContent = MaterialTheme.colorScheme.onPrimary
            val unselectedContainer = if (translucent) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.76f)
            } else {
                Color.Transparent
            }
            Surface(
                onClick = { onSelectDay(index) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 58.dp),
                shape = DayChipShape,
                color = if (selected) selectedContainer else unselectedContainer,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = if (selected) selectedContent.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    dates?.getOrNull(index)?.let { date ->
                        Text(
                            text = date.dayOfMonth.toString(),
                            style = LingnanTypography.roomSeal.withTabularNumbers(),
                            color = if (selected) selectedContent else MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !hasClasses(index) -> Color.Transparent
                                    selected -> selectedContent
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedDaySection(
    dayLabel: String,
    dateLabel: String?,
    courses: List<Schedule>,
    highlightedCourse: Schedule?,
    sectionTimes: SectionTimesResult?,
    isCurrentWeek: Boolean,
    isToday: Boolean,
    onCourseClick: (Schedule) -> Unit
) {
    val heading = if (dateLabel != null) "$dateLabel · $dayLabel" else dayLabel
    val countMeta = if (courses.isNotEmpty()) {
        stringResource(R.string.home_today_schedule_count, courses.size)
    } else {
        null
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LingnanSectionTitle(title = heading, meta = countMeta)
        if (courses.isEmpty()) {
            val emptyText = when (emptyDayKind(isToday = isToday, isCurrentWeek = isCurrentWeek)) {
                EmptyDayKind.TODAY -> R.string.schedule_focus_empty_current
                EmptyDayKind.SELECTED_DAY -> R.string.schedule_focus_empty_day
                EmptyDayKind.WEEK -> R.string.schedule_focus_empty_other
            }
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(emptyText),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                courses.forEachIndexed { index, course ->
                    V4DayCourseRow(
                        course = course,
                        sectionTimes = sectionTimes,
                        isFirstToday = isToday && index == 0,
                        isHighlighted = highlightedCourse != null && course == highlightedCourse,
                        onClick = { onCourseClick(course) }
                    )
                }
            }
        }
    }
}

@Composable
private fun V4DayCourseRow(
    course: Schedule,
    sectionTimes: SectionTimesResult?,
    isFirstToday: Boolean,
    isHighlighted: Boolean,
    onClick: () -> Unit
) {
    val sectionUnit = stringResource(R.string.home_section_unit)
    val section = sectionDisplay(
        row = course.row,
        length = course.scheduleLength,
        lessonLabel = actualLessonLabel(course),
        unit = sectionUnit
    )
    val startClock = courseStartClockText(course, sectionTimes)
    val isDark = MaterialTheme.extendedColors.isDark
    val accent = courseColor(course.colorCode, MaterialTheme.colorScheme.primary)
    val containerFill = accent.copy(alpha = if (isDark) 0.20f else 0.12f)
        .compositeOver(MaterialTheme.colorScheme.background)
    val highlightBorder = if (isHighlighted) {
        BorderStroke(1.5.dp, MaterialTheme.extendedColors.warmAccent)
    } else {
        null
    }
    val meta = listOfNotNull(
        course.scheduleLocation?.trim()?.takeIf(String::isNotEmpty),
        course.scheduleTeacher?.trim()?.takeIf(String::isNotEmpty)
    ).joinToString(" · ")

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Minimum width keeps section numbers aligned; widthIn lets the column grow with
        // "今天第一节" at large font scales so the label stays on one line.
        Column(
            modifier = Modifier
                .widthIn(min = 56.dp)
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (section != null) {
                Text(
                    text = section.numbers,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = FontFamily.Serif,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ).withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
            }
            val subLabel = startClock ?: section?.unit
            if (!subLabel.isNullOrBlank()) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp).withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (isFirstToday) {
                Text(
                    text = stringResource(R.string.home_today_first_class),
                    style = HomeScheduleType.sectionLabel,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .testTag("home.today.firstClass")
                )
            }
        }
        Surface(
            onClick = onClick,
            modifier = Modifier.weight(1f),
            shape = CourseBlockShape,
            color = containerFill,
            border = highlightBorder,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(accent)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = course.scheduleName?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.schedule_course_unnamed),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp).withTabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NextDayPreviewStrip(
    nextDayLabel: String,
    courses: List<Schedule>,
    sectionTimes: SectionTimesResult?,
    onClick: () -> Unit
) {
    val firstCourse = courses.firstOrNull()
    val firstStartClock = firstCourse?.let { courseStartClockText(it, sectionTimes) }
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 11.dp, horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = nextDayLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (courses.isEmpty()) {
                    stringResource(R.string.schedule_focus_empty_day)
                } else {
                    stringResource(R.string.home_today_schedule_count, courses.size)
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).withTabularNumbers(),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (firstStartClock != null) {
                Text(
                    text = stringResource(R.string.schedule_first_section_time, firstStartClock),
                    style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ScheduleGridCard(
    state: ScheduleUiState,
    dayLabels: List<Int>,
    currentDayIndex: Int?,
    backgroundImage: ImageBitmap?,
    onCourseClick: (Schedule) -> Unit
) {
    val sectionLabelWidth = 28.dp
    val cellHeight = 72.dp
    val english = AppLocaleSupport.normalizeLocale(
        LocalConfiguration.current.locales[0].toLanguageTag()
    ) == "en"

    val gridLine = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val headerFill = MaterialTheme.colorScheme.surface
    val rowAltFill = MaterialTheme.colorScheme.background
    val todayHeaderFill = MaterialTheme.colorScheme.primaryContainer
    val todayColumnFill = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val courseFallback = MaterialTheme.colorScheme.primary
    val courseBase = MaterialTheme.colorScheme.surface
    val courseFillAlpha = if (MaterialTheme.extendedColors.isDark) 0.24f else 0.14f

    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        LingnanSectionTitle(title = stringResource(R.string.schedule_grid_title))
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.schedule_grid_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val dayColumnWidth = (maxWidth - sectionLabelWidth - AppSpacing.md * 2) / dayLabels.size
                val gridWidth = dayColumnWidth * dayLabels.size
                Column(modifier = Modifier.padding(AppSpacing.md)) {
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
                                    style = HomeScheduleType.caption,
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
                                        style = HomeScheduleType.caption.withTabularNumbers(),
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
                            if (backgroundImage == null) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    repeat(state.totalSections) { rowIndex ->
                                        val isEven = rowIndex % 2 == 0
                                        Row(modifier = Modifier.width(gridWidth)) {
                                            repeat(dayLabels.size) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(dayColumnWidth)
                                                        .height(cellHeight)
                                                        .background(if (isEven) rowAltFill else Color.Transparent)
                                                )
                                            }
                                        }
                                    }
                                }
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
                            state.scheduleList.mapNotNull { course ->
                                val row = course.row ?: return@mapNotNull null
                                val column = course.column ?: return@mapNotNull null
                                if (row !in 0 until state.totalSections || column !in dayLabels.indices) return@mapNotNull null
                                val length = (course.scheduleLength ?: 1).coerceAtLeast(1).coerceAtMost(state.totalSections - row)
                                if (length <= 0) return@mapNotNull null
                                SchedulePlacement(course, row, column, length)
                            }.forEach { placement ->
                                val accent = courseColor(placement.course.colorCode, courseFallback)
                                Row(
                                    modifier = Modifier
                                        .offset(x = dayColumnWidth * placement.column, y = cellHeight * placement.row)
                                        .width(dayColumnWidth)
                                        .height(cellHeight * placement.length)
                                        .padding(2.dp)
                                        .clip(AppShapes.small)
                                        .background(accent.copy(alpha = courseFillAlpha).compositeOver(courseBase))
                                        .clickable { onCourseClick(placement.course) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .fillMaxHeight()
                                            .background(accent)
                                    )
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = placement.course.scheduleName ?: stringResource(R.string.schedule_course_unnamed),
                                            style = HomeScheduleType.timetableCourseName(english),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = if (placement.length >= 2) 4 else 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val location = placement.course.scheduleLocation
                                        if (placement.length >= 2 && !location.isNullOrBlank()) {
                                            Text(
                                                text = location,
                                                style = HomeScheduleType.caption,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        text = stringResource(R.string.schedule_empty_grid),
                                        style = HomeScheduleType.body,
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
    }
}

private data class SchedulePlacement(val course: Schedule, val row: Int, val column: Int, val length: Int)

@Composable
private fun ScheduleListCard(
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
                    text = stringResource(R.string.schedule_empty_grid),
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
                                    course.scheduleWeek ?: stringResource(
                                        R.string.schedule_week_range,
                                        course.minScheduleWeek ?: 1,
                                        course.maxScheduleWeek ?: 1
                                    )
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
private fun WeekPickerDialog(
    selectedWeek: Int,
    maxWeeks: Int,
    onDismiss: () -> Unit,
    onWeekSelected: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.schedule_select_week_title)) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                items((1..maxWeeks).toList()) { week ->
                    Text(
                        text = stringResource(R.string.schedule_week_nth, week),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onWeekSelected(week) }
                            .padding(vertical = 12.dp),
                        color = if (week == selectedWeek) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (week == selectedWeek) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.back)) } }
    )
}

@Composable
private fun BackgroundDialog(
    hasBackground: Boolean,
    onDismiss: () -> Unit,
    onSelect: () -> Unit,
    onClear: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.schedule_background_dialog_title)) },
        text = { Text(stringResource(R.string.schedule_background_dialog_message)) },
        confirmButton = {
            TextButton(onClick = onSelect) { Text(stringResource(R.string.schedule_background_choose)) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasBackground) {
                    TextButton(onClick = onClear) { Text(stringResource(R.string.schedule_background_clear)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.back)) }
            }
        }
    )
}

@Composable
private fun CourseDetailDialog(course: Schedule, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(course.scheduleName ?: stringResource(R.string.schedule_course_unnamed)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow(stringResource(R.string.schedule_detail_type), course.scheduleType ?: "\u2014")
                DetailRow(stringResource(R.string.schedule_detail_lesson), course.scheduleLesson ?: "\u2014")
                DetailRow(stringResource(R.string.schedule_detail_teacher), course.scheduleTeacher ?: stringResource(R.string.schedule_teacher_pending))
                DetailRow(stringResource(R.string.schedule_detail_location), course.scheduleLocation ?: stringResource(R.string.schedule_location_pending))
                DetailRow(
                    stringResource(R.string.schedule_detail_weeks),
                    course.scheduleWeek ?: stringResource(R.string.schedule_week_range, course.minScheduleWeek ?: 1, course.maxScheduleWeek ?: 1)
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.schedule_dialog_close)) } }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

private fun courseColor(raw: String?, fallback: Color): Color {
    if (raw.isNullOrBlank()) return fallback
    return runCatching { Color(raw.toColorInt()) }.getOrElse { fallback }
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
