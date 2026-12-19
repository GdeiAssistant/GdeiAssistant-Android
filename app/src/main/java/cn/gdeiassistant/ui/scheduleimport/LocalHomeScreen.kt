package cn.gdeiassistant.ui.scheduleimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.scheduleimport.LocalTimetable
import cn.gdeiassistant.scheduleimport.forWeek
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.schedule.CourseDetailDialog
import cn.gdeiassistant.ui.schedule.ScheduleDayStrip
import cn.gdeiassistant.ui.schedule.ScheduleGridCard
import cn.gdeiassistant.ui.schedule.ScheduleListCard
import cn.gdeiassistant.ui.schedule.SelectedDaySection
import cn.gdeiassistant.ui.schedule.WeekHeaderCard
import cn.gdeiassistant.ui.schedule.WeekPickerDialog
import java.time.LocalDate

private val DayLabels = listOf(
    R.string.schedule_weekday_monday, R.string.schedule_weekday_tuesday,
    R.string.schedule_weekday_wednesday, R.string.schedule_weekday_thursday,
    R.string.schedule_weekday_friday, R.string.schedule_weekday_saturday,
    R.string.schedule_weekday_sunday
)

/** Start destination in local mode: the timetable saved on this phone, with no account features. */
@Composable
fun LocalHomeScreen(navController: NavHostController) {
    val viewModel: LocalHomeViewModel = hiltViewModel()
    val active by viewModel.active.collectAsStateWithLifecycle()
    val table by viewModel.timetable.collectAsStateWithLifecycle()
    val picked by viewModel.selectedWeek.collectAsStateWithLifecycle()

    LaunchedEffect(active) {
        if (active == false) {
            navController.navigate(Routes.LOGIN) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val current = table
    if (current == null || active != true) {
        LazyScreen(title = "", showLoadingPlaceholder = true) {}
        return
    }
    LocalHomeContent(
        table = current,
        pickedWeek = picked,
        onWeekChange = viewModel::selectWeek,
        onReimport = { navController.navigate(Routes.SCHEDULE_IMPORT) { launchSingleTop = true } },
        onSignIn = viewModel::signIn,
        onDelete = viewModel::delete
    )
}

@Composable
private fun LocalHomeContent(
    table: LocalTimetable,
    pickedWeek: Int?,
    onWeekChange: (Int) -> Unit,
    onReimport: () -> Unit,
    onSignIn: () -> Unit,
    onDelete: () -> Unit,
) {
    val today = remember { LocalDate.now() }
    val currentWeek = remember(table, today) { table.currentWeek(today) }
    val initialWeek = remember(table, today) { table.initialWeek(today) }
    val week = pickedWeek ?: initialWeek
    val local = remember(table, week) { table.forWeek(week) }
    val grid = local.grid
    val isCurrentWeek = currentWeek != null && week == currentWeek
    val todayIndex = today.dayOfWeek.value - 1
    val currentDayIndex = if (isCurrentWeek) todayIndex else null
    var selectedDay by rememberSaveable(week) { mutableStateOf(todayIndex) }
    var showWeekGrid by rememberSaveable { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var selectedCourse by remember { mutableStateOf<Schedule?>(null) }
    val customTimes = remember(grid) { grid.scheduleList.filter { it.row == null }.sortedBy { it.column } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = maxWidth < 760.dp
        LazyScreen(
            title = "",
            actions = {
                if (compact) {
                    TextButton(onClick = { showWeekGrid = !showWeekGrid }) {
                        Text(
                            text = stringResource(
                                if (showWeekGrid) R.string.schedule_day_view_action else R.string.schedule_week_view_action
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                LocalHomeMenu(onReimport = onReimport, onSignIn = onSignIn, onDelete = { confirmDelete = true })
            },
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                LingnanPageHeader(
                    subtitle = stringResource(
                        R.string.schedule_week_header_subtitle,
                        stringResource(R.string.schedule_week_nth, week),
                        stringResource(
                            if (isCurrentWeek) R.string.schedule_current_week_badge else R.string.schedule_viewing_week_badge
                        )
                    ),
                    title = stringResource(R.string.local_mode_title)
                )
            }
            item { LocalSourceCard(table) }
            item {
                WeekHeaderCard(
                    selectedWeek = week,
                    maxWeeks = grid.maxWeeks,
                    isCurrentWeek = isCurrentWeek,
                    onPrevious = { onWeekChange((week - 1).coerceAtLeast(1)) },
                    onNext = { onWeekChange((week + 1).coerceAtMost(grid.maxWeeks)) },
                    onOpenPicker = { showPicker = true }
                )
            }
            if (local.comboSchedule?.publicSchedules?.isNotEmpty() == true) {
                item { LocalNote(stringResource(R.string.schedule_import_warning_combo)) }
            }
            item {
                val onCourse: (Schedule) -> Unit = { selectedCourse = it }
                when {
                    !compact -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ScheduleGridCard(grid, DayLabels, currentDayIndex, null, onCourse)
                        ScheduleListCard(grid, DayLabels, onCourse)
                    }
                    showWeekGrid -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ScheduleGridCard(grid, DayLabels, currentDayIndex, null, onCourse)
                        CustomTimeList(customTimes, DayLabels, onCourse)
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ScheduleDayStrip(
                            dayLabels = DayLabels,
                            dates = null,
                            selectedDay = selectedDay,
                            hasClasses = { day -> grid.coursesForDay(day).isNotEmpty() },
                            translucent = false,
                            onSelectDay = { selectedDay = it }
                        )
                        SelectedDaySection(
                            dayLabel = stringResource(DayLabels[selectedDay]),
                            dateLabel = null,
                            courses = grid.coursesForDay(selectedDay),
                            highlightedCourse = null,
                            sectionTimes = grid.sectionTimes,
                            isCurrentWeek = isCurrentWeek,
                            isToday = currentDayIndex == selectedDay,
                            onCourseClick = onCourse
                        )
                    }
                }
            }
        }
    }

    if (showPicker) {
        WeekPickerDialog(
            selectedWeek = week,
            maxWeeks = grid.maxWeeks,
            onDismiss = { showPicker = false },
            onWeekSelected = { showPicker = false; onWeekChange(it) }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.local_mode_delete_title)) },
            text = { Text(stringResource(R.string.local_mode_delete_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text(stringResource(R.string.local_mode_delete_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.schedule_import_cancel)) }
            }
        )
    }
    selectedCourse?.let { CourseDetailDialog(course = it, onDismiss = { selectedCourse = null }) }
}

@Composable
private fun LocalHomeMenu(onReimport: () -> Unit, onSignIn: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.local_mode_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.local_mode_reimport)) },
                onClick = { open = false; onReimport() }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.local_mode_sign_in)) },
                onClick = { open = false; onSignIn() }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.local_mode_delete), color = MaterialTheme.colorScheme.error) },
                onClick = { open = false; onDelete() }
            )
        }
    }
}
