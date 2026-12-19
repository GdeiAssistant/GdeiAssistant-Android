package cn.gdeiassistant.ui.scheduleimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.gdeiassistant.R
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.scheduleimport.LocalTimetable
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.theme.extendedColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Where and when the timetable came from, that it lives only on this phone, and any HTTP origin. */
@Composable
fun LocalSourceCard(table: LocalTimetable) {
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(table.importedAtMillis, locale) {
        Instant.ofEpochMilli(table.importedAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    }
    SurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.local_mode_source, table.schoolName, date),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.local_mode_device_only),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (table.isUnencrypted) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = MaterialTheme.extendedColors.warning,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.local_mode_http_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun LocalNote(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Courses with their own clock times cannot be placed on the section grid, so they are listed here. */
@Composable
fun CustomTimeList(courses: List<Schedule>, dayLabels: List<Int>, onCourseClick: (Schedule) -> Unit) {
    if (courses.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LingnanSectionTitle(title = stringResource(R.string.local_mode_custom_title))
        courses.forEach { course ->
            val day = course.column?.let { dayLabels.getOrNull(it) }?.let { stringResource(it) }
            HairlineListRow(
                title = course.scheduleName ?: stringResource(R.string.schedule_course_unnamed),
                subtitle = listOfNotNull(day, course.scheduleLesson, course.scheduleLocation?.takeIf { it.isNotBlank() })
                    .joinToString(" · "),
                onClick = { onCourseClick(course) }
            )
        }
    }
}
