package cn.gdeiassistant.ui.schedule

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.schedule.presentation.isAllWeeks
import cn.gdeiassistant.ui.schedule.presentation.sectionRange
import cn.gdeiassistant.ui.schedule.presentation.weekPickerOptions

/** "Week 5", or "All weeks" for the term-wide selection used while the current week is unknown. */
@Composable
internal fun weekTitle(week: Int): String =
    if (isAllWeeks(week)) stringResource(R.string.schedule_all_weeks) else stringResource(R.string.schedule_week_nth, week)

/** The course's own week text, else its min/max range (missing bounds read as week 1, as before). */
@Composable
internal fun courseWeeksText(course: Schedule): String =
    course.scheduleWeek ?: stringResource(R.string.schedule_week_range, course.minScheduleWeek ?: 1, course.maxScheduleWeek ?: 1)

/** Week text only when the course actually carries week information. */
@Composable
internal fun knownCourseWeeksText(course: Schedule): String? =
    if (course.scheduleWeek == null && (course.minScheduleWeek == null || course.maxScheduleWeek == null)) null
    else courseWeeksText(course)

/** Courses that share a day and period with a card already on the grid, listed so none is hidden. */
@Composable
internal fun StackedCourseList(courses: List<Schedule>, dayLabels: List<Int>, onCourseClick: (Schedule) -> Unit) {
    if (courses.isEmpty()) return
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("schedule.stackedCourses"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        LingnanSectionTitle(title = stringResource(R.string.schedule_stacked_title))
        courses.forEach { course ->
            val day = course.column?.let { dayLabels.getOrNull(it) }?.let { stringResource(it) }
            val section = sectionRange(course.row, course.scheduleLength)
                ?.let { stringResource(R.string.schedule_section_text, it.first, it.last) }
            HairlineListRow(
                title = course.scheduleName ?: stringResource(R.string.schedule_course_unnamed),
                subtitle = listOfNotNull(day, section, knownCourseWeeksText(course)).joinToString(" · "),
                onClick = { onCourseClick(course) }
            )
        }
    }
}

@Composable
internal fun WeekPickerDialog(
    selectedWeek: Int,
    maxWeeks: Int,
    onDismiss: () -> Unit,
    onWeekSelected: (Int) -> Unit,
    includeAllWeeks: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.schedule_select_week_title)) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                items(weekPickerOptions(maxWeeks, includeAllWeeks)) { week ->
                    Text(
                        text = weekTitle(week),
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
internal fun BackgroundDialog(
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
internal fun CourseDetailDialog(course: Schedule, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(course.scheduleName ?: stringResource(R.string.schedule_course_unnamed)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow(stringResource(R.string.schedule_detail_type), course.scheduleType ?: "—")
                DetailRow(stringResource(R.string.schedule_detail_lesson), course.scheduleLesson ?: "—")
                DetailRow(stringResource(R.string.schedule_detail_teacher), course.scheduleTeacher ?: stringResource(R.string.schedule_teacher_pending))
                DetailRow(stringResource(R.string.schedule_detail_location), course.scheduleLocation ?: stringResource(R.string.schedule_location_pending))
                DetailRow(stringResource(R.string.schedule_detail_weeks), courseWeeksText(course))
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
