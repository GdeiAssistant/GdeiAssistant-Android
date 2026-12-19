package cn.gdeiassistant.ui.schedule.presentation

import cn.gdeiassistant.R
import cn.gdeiassistant.model.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleWeeksTest {

    private fun course(id: String, row: Int?, column: Int?, length: Int? = 2) =
        Schedule(id = id, row = row, column = column, scheduleLength = length)

    @Test
    fun onlyWeekZeroIsTheAllWeeksSelection() {
        assertTrue(isAllWeeks(ALL_WEEKS))
        assertFalse(isAllWeeks(1))
        assertFalse(isAllWeeks(null))
    }

    @Test
    fun pickerListsAllWeeksFirstOnlyWhileTheCurrentWeekIsUnknown() {
        assertEquals((1..20).toList(), weekPickerOptions(20, includeAllWeeks = false))
        assertEquals(listOf(ALL_WEEKS) + (1..20).toList(), weekPickerOptions(20, includeAllWeeks = true))
    }

    @Test
    fun previousButtonReachesAllWeeksOnlyWhenTheWeekIsUnknown() {
        assertEquals(1, firstSelectableWeek(weekUnknown = false))
        assertEquals(ALL_WEEKS, firstSelectableWeek(weekUnknown = true))
    }

    @Test
    fun selectionKeepsAllWeeksOnlyWhenUnknownAndClampsRealWeeks() {
        assertEquals(ALL_WEEKS, resolveWeekSelection(ALL_WEEKS, 20, weekUnknown = true))
        assertEquals(1, resolveWeekSelection(ALL_WEEKS, 20, weekUnknown = false))
        assertEquals(1, resolveWeekSelection(-3, 20, weekUnknown = true))
        assertEquals(7, resolveWeekSelection(7, 20, weekUnknown = true))
        assertEquals(20, resolveWeekSelection(25, 20, weekUnknown = false))
    }

    @Test
    fun allWeeksRequestsWithoutAWeekAndRealWeeksRequestThatWeek() {
        assertNull(scheduleRequestWeek(ALL_WEEKS))
        assertEquals(1, scheduleRequestWeek(1))
        assertEquals(12, scheduleRequestWeek(12))
    }

    @Test
    fun badgeAndEmptyTextNeverClaimAWeekWhileShowingAllWeeks() {
        assertEquals(R.string.schedule_week_unknown_badge, weekBadgeRes(showsAllWeeks = true, isCurrentWeek = false))
        assertEquals(R.string.schedule_current_week_badge, weekBadgeRes(showsAllWeeks = false, isCurrentWeek = true))
        assertEquals(R.string.schedule_viewing_week_badge, weekBadgeRes(showsAllWeeks = false, isCurrentWeek = false))
        assertEquals(R.string.schedule_empty_all_weeks, emptyScheduleTextRes(showsAllWeeks = true))
        assertEquals(R.string.schedule_empty_grid, emptyScheduleTextRes(showsAllWeeks = false))
    }

    @Test
    fun emptyDayInAllWeeksUsesTheWeekdayWording() {
        assertEquals(EmptyDayKind.SELECTED_DAY, emptyDayKind(isToday = false, isCurrentWeek = false, showsAllWeeks = true))
        assertEquals(EmptyDayKind.WEEK, emptyDayKind(isToday = false, isCurrentWeek = false))
    }

    @Test
    fun gridPlacesEveryCourseWhenNothingOverlaps() {
        val courses = listOf(course("a", 0, 0), course("b", 2, 0), course("c", 0, 1, 3))
        val layout = scheduleGridLayout(courses, totalSections = 10, dayCount = 7)
        assertEquals(listOf("a", "b", "c"), layout.placed.map { it.course.id })
        assertTrue(layout.stacked.isEmpty())
    }

    @Test
    fun overlappingCoursesInTheSameSlotAreListedInsteadOfHidden() {
        val first = course("first", 2, 2)
        val second = course("second", 2, 2)
        val partly = course("partly", 3, 2, 2)
        val otherDay = course("otherDay", 2, 3)
        val layout = scheduleGridLayout(listOf(first, second, partly, otherDay), totalSections = 10, dayCount = 7)
        assertEquals(listOf("first", "otherDay"), layout.placed.map { it.course.id })
        assertEquals(listOf("second", "partly"), layout.stacked.map { it.id })
    }

    @Test
    fun gridDropsUnplaceableCoursesAndClampsLength() {
        val layout = scheduleGridLayout(
            listOf(course("noRow", null, 0), course("noDay", 0, null), course("late", 12, 0), course("long", 8, 1, 5)),
            totalSections = 10,
            dayCount = 7
        )
        assertEquals(listOf("long"), layout.placed.map { it.course.id })
        assertEquals(2, layout.placed.single().length)
        assertTrue(layout.stacked.isEmpty())
    }
}
