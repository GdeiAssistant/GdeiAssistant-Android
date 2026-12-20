package cn.gdeiassistant.ui.schedule.presentation

import androidx.annotation.StringRes
import cn.gdeiassistant.R
import cn.gdeiassistant.model.Schedule

/**
 * `week: 0` from `GET /api/schedule` (asked without a week) means the school calendar is unknown
 * and the list holds every course of the term. The timetable reuses the value as its "All weeks"
 * selection; it is never a teaching week, so no dates or "today" highlight come from it.
 */
const val ALL_WEEKS = 0

fun isAllWeeks(week: Int?): Boolean = week == ALL_WEEKS

/** Week picker entries; [ALL_WEEKS] comes first only when the server cannot tell the current week. */
fun weekPickerOptions(maxWeeks: Int, includeAllWeeks: Boolean): List<Int> {
    val weeks = (1..maxWeeks).toList()
    return if (includeAllWeeks) listOf(ALL_WEEKS) + weeks else weeks
}

/** Lowest selection the previous-week button can reach. */
fun firstSelectableWeek(weekUnknown: Boolean): Int = if (weekUnknown) ALL_WEEKS else 1

/**
 * The selection a requested [week] resolves to. "All weeks" only exists while the current week is
 * unknown; any other value is clamped to a real teaching week.
 */
fun resolveWeekSelection(week: Int, maxWeeks: Int, weekUnknown: Boolean): Int =
    if (weekUnknown && isAllWeeks(week)) ALL_WEEKS else week.coerceIn(1, maxWeeks)

/** The `week` query for a selection: none for "All weeks", so the server returns every course. */
fun scheduleRequestWeek(selection: Int): Int? = selection.takeUnless(::isAllWeeks)

@StringRes
fun weekBadgeRes(showsAllWeeks: Boolean, isCurrentWeek: Boolean): Int = when {
    showsAllWeeks -> R.string.schedule_week_unknown_badge
    isCurrentWeek -> R.string.schedule_current_week_badge
    else -> R.string.schedule_viewing_week_badge
}

@StringRes
fun emptyScheduleTextRes(showsAllWeeks: Boolean): Int =
    if (showsAllWeeks) R.string.schedule_empty_all_weeks else R.string.schedule_empty_grid

/** A course drawn on the timetable grid: start row, day column and clamped row count. */
data class SchedulePlacement(val course: Schedule, val row: Int, val column: Int, val length: Int)

/**
 * [placed] are drawn on the grid. [stacked] would sit under an earlier card in the same day and
 * period (common in the all-weeks view, where courses of different week ranges share a slot), so
 * they are listed below the grid instead of being hidden behind it.
 */
data class ScheduleGridLayout(val placed: List<SchedulePlacement>, val stacked: List<Schedule>)

fun scheduleGridLayout(courses: List<Schedule>, totalSections: Int, dayCount: Int): ScheduleGridLayout {
    val placements = courses.mapNotNull { course ->
        val row = course.row ?: return@mapNotNull null
        val column = course.column ?: return@mapNotNull null
        if (row !in 0 until totalSections || column !in 0 until dayCount) return@mapNotNull null
        val length = (course.scheduleLength ?: 1).coerceAtLeast(1).coerceAtMost(totalSections - row)
        if (length <= 0) return@mapNotNull null
        SchedulePlacement(course, row, column, length)
    }
    val placed = mutableListOf<SchedulePlacement>()
    val stacked = mutableListOf<Schedule>()
    placements.sortedWith(compareBy({ it.column }, { it.row })).forEach { candidate ->
        val overlaps = placed.any { other ->
            other.column == candidate.column &&
                candidate.row < other.row + other.length &&
                other.row < candidate.row + candidate.length
        }
        if (overlaps) stacked += candidate.course else placed += candidate
    }
    return ScheduleGridLayout(placed, stacked)
}
