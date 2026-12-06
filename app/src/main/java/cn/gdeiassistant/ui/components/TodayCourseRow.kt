package cn.gdeiassistant.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.data.actualLessonLabel
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.ui.schedule.presentation.RoomPlate
import cn.gdeiassistant.ui.schedule.presentation.SectionDisplay
import cn.gdeiassistant.ui.schedule.presentation.sectionDisplay
import cn.gdeiassistant.ui.schedule.presentation.splitRoomPlate
import cn.gdeiassistant.ui.theme.AppShapes
import cn.gdeiassistant.ui.theme.HomeScheduleType

/**
 * One row of the home "today" list, also reused for a selected day in the timetable.
 *
 * Phones use `72dp (minimum) | 1fr` with the room plate below the course name; wider layouts
 * use `88dp (minimum) | 1fr | auto`. The section column grows with its label at large font
 * scales so the label is never squeezed into a one-character last line. The first class of the
 * day gets the primary-soft row and a primary plate; [seasonalAccent] adds the faint kapok sprig
 * in its top-right corner (home only, 1 Feb to 31 Mar). There is deliberately no clock time: the
 * section is the only time reference.
 */
@Composable
fun TodayCourseRow(
    course: Schedule,
    sectionUnit: String,
    roomFallback: String,
    firstClassLabel: String,
    isFirst: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    seasonalAccent: Boolean = false
) {
    val plate = splitRoomPlate(course.scheduleLocation, roomFallback)
    val section = sectionDisplay(
        row = course.row,
        length = course.scheduleLength,
        lessonLabel = actualLessonLabel(course),
        unit = sectionUnit
    )
    val container = if (isFirst) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val rowModifier = modifier.fillMaxWidth()

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = rowModifier,
            shape = AppShapes.medium,
            color = container,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box {
                if (seasonalAccent) SeasonalKapok(Modifier.matchParentSize())
                RowContent(
                    course = course,
                    plate = plate,
                    section = section,
                    firstClassLabel = firstClassLabel,
                    isFirst = isFirst,
                    compact = compact
                )
            }
        }
    } else {
        Surface(
            modifier = rowModifier,
            shape = AppShapes.medium,
            color = container,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box {
                if (seasonalAccent) SeasonalKapok(Modifier.matchParentSize())
                RowContent(
                    course = course,
                    plate = plate,
                    section = section,
                    firstClassLabel = firstClassLabel,
                    isFirst = isFirst,
                    compact = compact
                )
            }
        }
    }
}

@Composable
private fun RowContent(
    course: Schedule,
    plate: RoomPlate?,
    section: SectionDisplay?,
    firstClassLabel: String,
    isFirst: Boolean,
    compact: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp, horizontal = if (isFirst) 12.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The minimum keeps the section column aligned with the design; the column then grows
        // with its content so "今天第一节" stays on one line at large font scales instead of
        // leaving a single character behind. The weighted course column takes the rest.
        Column(modifier = Modifier.widthIn(min = if (compact) 72.dp else 88.dp)) {
            if (section != null) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = section.numbers,
                        style = HomeScheduleType.sectionNumber,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (section.unit != null) {
                        Text(
                            text = section.unit,
                            style = HomeScheduleType.secondary,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 2.dp, bottom = 2.dp)
                        )
                    }
                }
            }
            if (isFirst) {
                Text(
                    text = firstClassLabel,
                    style = HomeScheduleType.sectionLabel,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .testTag("home.today.firstClass")
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = course.scheduleName?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.schedule_course_unnamed),
                style = HomeScheduleType.courseName,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!course.scheduleTeacher.isNullOrBlank()) {
                Text(
                    text = course.scheduleTeacher,
                    style = HomeScheduleType.secondary,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (compact && plate != null) {
                RoomPlateView(plate = plate, isFirst = isFirst, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (!compact && plate != null) {
            RoomPlateView(plate = plate, isFirst = isFirst)
        }
    }
}

/** 1dp secondary outline, 6dp radius, 3dp × 10dp padding, 13sp label over an 18sp room code. */
@Composable
fun RoomPlateView(
    plate: RoomPlate,
    isFirst: Boolean,
    modifier: Modifier = Modifier
) {
    val border = if (isFirst) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val fill = if (isFirst) MaterialTheme.colorScheme.surface else Color.Transparent
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = fill,
        border = BorderStroke(1.dp, border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Text(
                text = plate.label,
                style = HomeScheduleType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = plate.code,
                style = HomeScheduleType.roomCode,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
