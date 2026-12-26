package cn.gdeiassistant.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.data.actualLessonLabel
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.ui.components.ShimmerBox
import cn.gdeiassistant.ui.schedule.presentation.sectionDisplay
import cn.gdeiassistant.ui.schedule.presentation.splitRoomPlate
import cn.gdeiassistant.ui.theme.AppShapes
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers

/** The next class of today, or the reason why there is none. */
@Composable
internal fun HomeTodayCard(
    state: HomeUiState,
    classSelection: NextTodayClassSelection,
    isLoading: Boolean,
    onRetry: () -> Unit,
    onOpenSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    val notice = state.todayNotice()
    when {
        state.scheduleUnavailable -> NotchedCard(modifier) {
            StateLine(text = stringResource(R.string.school_feature_unavailable))
        }
        isLoading -> NotchedCard(modifier.testTag("home.todayCourseLoadingCard")) {
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.32f), height = 14.dp)
            Spacer(modifier = Modifier.height(10.dp))
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.6f), height = 26.dp)
            Spacer(modifier = Modifier.height(8.dp))
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.78f), height = 14.dp)
        }
        notice is HomeTodayNotice.Failed -> NotchedCard(
            modifier = modifier.testTag("home.scheduleErrorCard"),
            onClick = notice.actionHandler(onRetry, onOpenSchedule)
        ) {
            StateLine(
                text = notice.message.ifBlank { stringResource(R.string.load_failed) },
                action = stringResource(R.string.grade_retry)
            )
        }
        notice is HomeTodayNotice.WeekUnknown -> NotchedCard(
            modifier = modifier.testTag("home.scheduleWeekUnknownCard"),
            onClick = notice.actionHandler(onRetry, onOpenSchedule)
        ) {
            StateLine(
                text = stringResource(R.string.home_today_schedule_week_unknown_body),
                action = stringResource(R.string.home_view_schedule)
            )
        }
        classSelection is NextTodayClassSelection.NextClass -> CourseCard(
            eyebrow = stringResource(
                R.string.home_next_class_kicker_with_time,
                formatSectionClockTime(classSelection.startTime)
            ),
            course = classSelection.course,
            remaining = classSelection.remainingCourses,
            onOpenSchedule = onOpenSchedule,
            modifier = modifier
        )
        classSelection is NextTodayClassSelection.FallbackFirstClass -> CourseCard(
            eyebrow = stringResource(R.string.home_first_class_kicker),
            course = classSelection.firstClass,
            remaining = classSelection.remainingCourses,
            onOpenSchedule = onOpenSchedule,
            modifier = modifier
        )
        else -> NotchedCard(modifier.testTag("home.todayCourseCard"), onOpenSchedule) {
            StateLine(
                text = stringResource(
                    if (classSelection is NextTodayClassSelection.AllEnded) R.string.home_today_classes_ended_title
                    else R.string.home_today_schedule_empty_title
                ),
                action = stringResource(R.string.home_view_schedule)
            )
        }
    }
}

/** Concave corners follow the begonia-shaped panes of Lingnan windows. */
@Composable
private fun NotchedCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val body: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp), content = content)
    }
    // The shape is painted, not clipped: nothing inside reaches the corners.
    val card = modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface, AppShapes.notched)
    if (onClick == null) {
        Surface(modifier = card, color = Color.Transparent, content = body)
    } else {
        Surface(
            onClick = onClick,
            modifier = card.semantics { role = Role.Button },
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            content = body
        )
    }
}

@Composable
private fun StateLine(text: String, action: String? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        action?.let { LinkLabel(it) }
    }
}

/** Looks like a link; the whole card is the button. */
@Composable
private fun LinkLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CourseCard(
    eyebrow: String,
    course: Schedule,
    remaining: List<Schedule>,
    onOpenSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    val room = splitRoomPlate(course.scheduleLocation, stringResource(R.string.home_room_fallback), homeSeal = true)
    val meta = listOfNotNull(
        sectionText(course),
        course.scheduleTeacher?.trim()?.takeIf(String::isNotEmpty)
    ).joinToString(" · ")

    NotchedCard(modifier.testTag("home.todayCourseCard"), onOpenSchedule) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = eyebrow,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurface
            )
            LinkLabel(stringResource(R.string.home_view_schedule))
        }
        // A long course name takes the whole line and the room moves below it.
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = courseName(course),
                modifier = Modifier.padding(end = 12.dp),
                style = LingnanTypography.cardTitle,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (room != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = room.label,
                        modifier = Modifier.alignByBaseline(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = room.code,
                        modifier = Modifier.alignByBaseline(),
                        style = LingnanTypography.cardTitle,
                        color = MaterialTheme.extendedColors.warmAccent
                    )
                }
            }
        }
        if (meta.isNotEmpty()) {
            Text(
                text = meta,
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodyMedium.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        remaining.forEach { LaterCourseRow(it) }
    }
}

@Composable
private fun LaterCourseRow(course: Schedule) {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 10.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = listOfNotNull(sectionText(course), courseName(course)).joinToString(" "),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium).withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        course.scheduleLocation?.trim()?.takeIf(String::isNotEmpty)?.let { location ->
            Text(
                text = location,
                style = MaterialTheme.typography.bodyMedium.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun courseName(course: Schedule): String =
    course.scheduleName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.schedule_course_unnamed)

@Composable
private fun sectionText(course: Schedule): String? {
    val section = sectionDisplay(
        row = course.row,
        length = course.scheduleLength,
        lessonLabel = actualLessonLabel(course),
        unit = stringResource(R.string.home_section_unit)
    ) ?: return null
    return if (section.unit != null) stringResource(R.string.home_section_numbered, section.numbers)
    else section.numbers
}
