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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Image as ImageIcon
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.AppLocaleSupport
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.ui.components.BadgePill
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.SectionCard
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.TodayCourseRow
import cn.gdeiassistant.ui.components.hairline
import cn.gdeiassistant.ui.schedule.presentation.EmptyDayKind
import cn.gdeiassistant.ui.schedule.presentation.campusToday
import cn.gdeiassistant.ui.schedule.presentation.emptyDayKind
import cn.gdeiassistant.ui.schedule.presentation.weekDates
import cn.gdeiassistant.ui.theme.AppShapes
import cn.gdeiassistant.ui.theme.AppSpacing
import cn.gdeiassistant.ui.theme.HomeScheduleType
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.core.graphics.toColorInt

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
    onSelectBackground: () -> Unit,
    onClearBackground: () -> Unit
) {
    var selectedCourse by remember { mutableStateOf<Schedule?>(null) }
    var showWeekPicker by remember { mutableStateOf(false) }
    var showBackgroundDialog by remember { mutableStateOf(false) }
    val dayLabels = remember {
        listOf(
            R.string.schedule_weekday_monday, R.string.schedule_weekday_tuesday,
            R.string.schedule_weekday_wednesday, R.string.schedule_weekday_thursday,
            R.string.schedule_weekday_friday, R.string.schedule_weekday_saturday,
            R.string.schedule_weekday_sunday
        )
    }
    val today = campusToday()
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
    val currentDayIndex = if (isLiveCurrentWeek) {
        todayIndex
    } else {
        null
    }
    val backgroundImage = rememberScheduleBackgroundImage(state.backgroundImageUri)
    val datePattern = stringResource(R.string.schedule_day_date_format)
    val dateFormatter = remember(datePattern) {
        DateTimeFormatter.ofPattern(datePattern)
    }
    val focusCourses = state.coursesForDay(selectedDay)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // LazyScreen insets its LazyColumn content by 16dp on each side, so measure the same
        // content width here once instead of nesting a BoxWithConstraints in every list item.
        val isWideLayout = maxWidth - AppSpacing.lg * 2 >= 760.dp
        LazyScreen(
            title = stringResource(R.string.schedule_title),
            titleStyle = HomeScheduleType.sectionTitle,
            onBack = onBack,
            actions = {
                IconButton(onClick = { showBackgroundDialog = true }) {
                    Icon(Icons.Rounded.ImageIcon, contentDescription = stringResource(R.string.schedule_background_action))
                }
            },
            showLoadingPlaceholder = state.isLoading && state.scheduleList.isEmpty()
        ) {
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
                if (!isWideLayout) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.card)
                    ) {
                        backgroundImage?.let { bitmap ->
                            ScheduleBackground(bitmap = bitmap, modifier = Modifier.matchParentSize())
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ScheduleDayStrip(
                                dayLabels = dayLabels,
                                dates = dates,
                                selectedDay = selectedDay,
                                hasClasses = { day -> state.coursesForDay(day).isNotEmpty() },
                                translucent = backgroundImage != null,
                                onSelectDay = { selectedDay = it }
                            )
                            SelectedDayCard(
                                dayLabel = stringResource(dayLabels[selectedDay]),
                                dateLabel = dates?.getOrNull(selectedDay)?.format(dateFormatter),
                                courses = focusCourses,
                                isCurrentWeek = isLiveCurrentWeek,
                                isToday = currentDayIndex == selectedDay,
                                translucent = backgroundImage != null,
                                onCourseClick = { selectedCourse = it }
                            )
                        }
                    }
                }
            }
            item {
                if (isWideLayout) {
                    ScheduleGridCard(
                        state = state,
                        dayLabels = dayLabels,
                        currentDayIndex = currentDayIndex,
                        backgroundImage = backgroundImage,
                        onCourseClick = { selectedCourse = it }
                    )
                }
            }
            item {
                if (isWideLayout) {
                    ScheduleListCard(
                        state = state,
                        dayLabels = dayLabels,
                        onCourseClick = { selectedCourse = it }
                    )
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
    SectionCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface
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
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.schedule_week_nth, selectedWeek),
                    style = HomeScheduleType.sectionTitle.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                BadgePill(
                    text = stringResource(
                        if (isCurrentWeek) R.string.schedule_current_week_badge else R.string.schedule_viewing_week_badge
                    ),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            WeekStepButton(
                icon = Icons.Rounded.ChevronRight,
                enabled = selectedWeek < maxWeeks,
                contentDescription = stringResource(R.string.schedule_next_week),
                onClick = onNext
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.schedule_week_selector_hint),
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clickable(onClick = onOpenPicker),
            style = HomeScheduleType.caption,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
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
        shape = AppShapes.card,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(44.dp),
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
 * Seven day buttons, at least 58dp high. Selected day uses the primary fill and on-primary text.
 * The 5dp class dot always reserves its space; dates are only rendered once the server week is
 * known, and the strip never shows clock times.
 */
@Composable
private fun ScheduleDayStrip(
    dayLabels: List<Int>,
    dates: List<java.time.LocalDate>?,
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
            val unselectedContainer = MaterialTheme.colorScheme.surface.copy(
                alpha = if (translucent) 0.72f else 1f
            )
            Surface(
                onClick = { onSelectDay(index) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 58.dp),
                shape = AppShapes.medium,
                color = if (selected) selectedContainer else unselectedContainer,
                border = if (selected) null else hairline()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = HomeScheduleType.sectionLabel,
                        color = if (selected) selectedContent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    dates?.getOrNull(index)?.let { date ->
                        Text(
                            text = date.dayOfMonth.toString(),
                            style = HomeScheduleType.roomCode,
                            color = if (selected) selectedContent else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(5.dp)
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
private fun SelectedDayCard(
    dayLabel: String,
    dateLabel: String?,
    courses: List<Schedule>,
    isCurrentWeek: Boolean,
    isToday: Boolean,
    translucent: Boolean,
    onCourseClick: (Schedule) -> Unit
) {
    val unit = stringResource(R.string.home_section_unit)
    val roomFallback = stringResource(R.string.home_room_fallback)
    val firstLabel = stringResource(R.string.home_today_first_class)
    SectionCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (translucent) 0.72f else 1f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = dayLabel,
                style = HomeScheduleType.sectionTitle,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (dateLabel != null) {
                Text(
                    text = dateLabel,
                    style = HomeScheduleType.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        if (courses.isEmpty()) {
            val emptyText = when (emptyDayKind(isToday = isToday, isCurrentWeek = isCurrentWeek)) {
                EmptyDayKind.TODAY -> R.string.schedule_focus_empty_current
                EmptyDayKind.SELECTED_DAY -> R.string.schedule_focus_empty_day
                EmptyDayKind.WEEK -> R.string.schedule_focus_empty_other
            }
            Text(
                text = stringResource(emptyText),
                style = HomeScheduleType.body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 18.dp)
            )
        } else {
            courses.forEachIndexed { index, course ->
                if (index > 0) {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
                TodayCourseRow(
                    course = course,
                    sectionUnit = unit,
                    roomFallback = roomFallback,
                    firstClassLabel = firstLabel,
                    isFirst = isToday && index == 0,
                    compact = true,
                    onClick = { onCourseClick(course) }
                )
            }
        }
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
    val headerFill = MaterialTheme.colorScheme.surfaceContainerLow
    val rowAltFill = MaterialTheme.colorScheme.surfaceContainerLowest
    val todayHeaderFill = MaterialTheme.colorScheme.primaryContainer
    val todayColumnFill = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val courseFallback = MaterialTheme.colorScheme.primary
    val courseBase = MaterialTheme.colorScheme.surface
    val courseFillAlpha = if (MaterialTheme.extendedColors.isDark) 0.24f else 0.14f

    SectionCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.schedule_grid_title),
                style = HomeScheduleType.sectionTitle,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.schedule_grid_subtitle),
                style = HomeScheduleType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = AppShapes.card,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val dayColumnWidth = (maxWidth - sectionLabelWidth) / dayLabels.size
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
                                        .border(1.dp, accent, AppShapes.small)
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
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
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
    SectionCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.schedule_list_title),
            style = HomeScheduleType.sectionTitle,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (state.scheduleList.isEmpty()) {
            Text(
                text = stringResource(R.string.schedule_empty_grid),
                style = HomeScheduleType.body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                dayLabels.forEachIndexed { dayIndex, labelRes ->
                    val courses = state.coursesForDay(dayIndex)
                    if (courses.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(labelRes),
                                style = HomeScheduleType.sectionLabel,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            courses.forEach { course ->
                                ScheduleListRow(course = course, onClick = { onCourseClick(course) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleListRow(course: Schedule, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = AppShapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = hairline()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = course.scheduleName ?: stringResource(R.string.schedule_course_unnamed),
                style = HomeScheduleType.courseName,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = listOfNotNull(
                    course.sectionDisplayText(),
                    course.scheduleLocation ?: stringResource(R.string.schedule_location_pending)
                ).joinToString(" · "),
                style = HomeScheduleType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = course.scheduleTeacher ?: stringResource(R.string.schedule_teacher_pending),
                style = HomeScheduleType.secondary,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = course.scheduleWeek
                    ?: stringResource(
                        R.string.schedule_week_range,
                        course.minScheduleWeek ?: 1,
                        course.maxScheduleWeek ?: 1
                    ),
                style = HomeScheduleType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                DetailRow(stringResource(R.string.schedule_detail_type), course.scheduleType ?: "—")
                DetailRow(stringResource(R.string.schedule_detail_lesson), course.scheduleLesson ?: "—")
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
