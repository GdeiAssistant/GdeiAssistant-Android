package cn.gdeiassistant.scheduleimport

import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.SectionPeriodTime
import cn.gdeiassistant.model.SectionTimesCampus
import cn.gdeiassistant.model.SectionTimesResult
import cn.gdeiassistant.ui.schedule.ScheduleUiState
import cn.gdeiassistant.ui.schedule.presentation.sectionNumberLabel

// The existing week picker eagerly materializes 1..maxWeeks. Keep sparse outliers separate.
internal const val PICKER_WEEKS = 128
internal const val GRID_SECTIONS = 64

data class LocalSchedule(
    val grid: ScheduleUiState,
    val customTimes: List<ImportedCourse>,
    val comboSchedule: ComboSchedule?,
    val extraWeeks: List<Int>,
)

fun LocalTimetable.forWeek(week: Int): LocalSchedule {
    require(week > 0)
    val courses = session.courses
    val visible = courses.mapIndexedNotNull { index, course ->
        if (week !in course.weeks) return@mapIndexedNotNull null
        val row = course.startSection?.minus(1)
        val length = row?.let { requireNotNull(course.endSection) - it }
        Schedule(
            id = index.toString(), position = index,
            row = row, column = course.day - 1, scheduleLength = length,
            scheduleName = course.name, scheduleTeacher = course.teacher, scheduleLocation = course.position,
            scheduleLesson = if (course.isCustomTime) "${course.customStartTime}–${course.customEndTime}"
                else sectionNumberLabel(row, length),
            minScheduleWeek = course.weeks.minOrNull(), maxScheduleWeek = course.weeks.maxOrNull(),
            scheduleWeek = course.weeks.joinToString(", "),
        )
    }
    val periods = session.timeSlots.map { SectionPeriodTime(it.number, it.startTime, it.endTime) }
    val times = if (periods.isEmpty()) null else SectionTimesResult(
        defaultCampus = schoolId, campuses = listOf(SectionTimesCampus(schoolId, schoolName, periods)),
    )
    val lastWeek = courses.maxOfOrNull { it.weeks.maxOrNull() ?: 0 } ?: 0
    val lastSection = courses.maxOfOrNull { it.endSection ?: 0 } ?: 0
    val grid = ScheduleUiState(
        selectedWeek = week, scheduleList = visible, sectionTimes = times,
        maxWeeks = maxOf(week, session.config?.semesterTotalWeeks ?: 0, lastWeek).coerceAtMost(PICKER_WEEKS),
        // Never let an arbitrary section number drive an unbounded grid allocation.
        totalSections = maxOf(1, periods.size, lastSection).coerceAtMost(GRID_SECTIONS),
    )
    val extra = courses.flatMap { it.weeks.filter { number -> number > PICKER_WEEKS } }.distinct().sorted()
    return LocalSchedule(grid, courses.filter { it.isCustomTime && week in it.weeks }, session.comboSchedule, extra)
}
