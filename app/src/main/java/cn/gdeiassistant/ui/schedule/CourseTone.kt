package cn.gdeiassistant.ui.schedule

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.ui.theme.GeneratedDesignTokens
import cn.gdeiassistant.ui.theme.extendedColors

/** Fill and text colour of one course in the timetable. */
data class CourseTone(val container: Color, val content: Color)

private val LightTones = with(GeneratedDesignTokens.Light) {
    listOf(
        CourseTone(course1Bg, course1Ink), CourseTone(course2Bg, course2Ink),
        CourseTone(course3Bg, course3Ink), CourseTone(course4Bg, course4Ink),
        CourseTone(course5Bg, course5Ink), CourseTone(course6Bg, course6Ink),
        CourseTone(course7Bg, course7Ink), CourseTone(course8Bg, course8Ink)
    )
}
private val DarkTones = with(GeneratedDesignTokens.Dark) {
    listOf(
        CourseTone(course1Bg, course1Ink), CourseTone(course2Bg, course2Ink),
        CourseTone(course3Bg, course3Ink), CourseTone(course4Bg, course4Ink),
        CourseTone(course5Bg, course5Ink), CourseTone(course6Bg, course6Ink),
        CourseTone(course7Bg, course7Ink), CourseTone(course8Bg, course8Ink)
    )
}

/** One colour per course name, in timetable order, so a course looks the same on every day. */
internal fun courseToneIndexes(courses: List<Schedule>): Map<String, Int> =
    courses.sortedWith(compareBy({ it.column ?: Int.MAX_VALUE }, { it.row ?: Int.MAX_VALUE }))
        .map { it.scheduleName.orEmpty() }
        .distinct()
        .withIndex()
        .associate { (index, name) -> name to index % LightTones.size }

@Composable
@ReadOnlyComposable
internal fun courseTone(course: Schedule, indexes: Map<String, Int>): CourseTone =
    (if (MaterialTheme.extendedColors.isDark) DarkTones else LightTones)[indexes[course.scheduleName.orEmpty()] ?: 0]
