package cn.gdeiassistant.scheduleimport

import cn.gdeiassistant.ui.home.courseStartClockText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalScheduleTest {
    private val table = localFixture()
    private val session = table.session

    @Test
    fun mapsOneBasedDaysAndSectionsToZeroBasedCellsWithBaseClocks() {
        val grid = table.forWeek(2).grid
        assertEquals(20, grid.maxWeeks)
        assertEquals(2, grid.totalSections)
        assertEquals(2, grid.selectedWeek)
        val course = grid.scheduleList.single()
        assertEquals(6, course.column)
        assertEquals(0, course.row)
        assertEquals(2, course.scheduleLength)
        assertEquals("1–2", course.scheduleLesson)
        assertEquals("T", course.scheduleTeacher)
        assertEquals("R", course.scheduleLocation)
        assertEquals("08:00", courseStartClockText(course, grid.sectionTimes))
        assertEquals("09:30", grid.sectionTimes!!.campuses!!.single().periods!!.last().end)
        assertEquals(course, grid.courseAt(1, 6))
        assertNull(grid.currentWeek)
    }

    @Test
    fun oddEvenAndGapsUseExactMembershipWithStableDistinctConflictIds() {
        val odd = session.courses.first().copy(weeks = listOf(1, 3, 7), startSection = 2)
        val even = odd.copy(name = "Even", weeks = listOf(2, 4, 6))
        val value = table.copy(session = session.copy(courses = listOf(odd, even, odd)))
        for ((week, indices) in mapOf(1 to listOf("0", "2"), 2 to listOf("1"), 3 to listOf("0", "2"),
            4 to listOf("1"), 5 to emptyList(), 6 to listOf("1"), 7 to listOf("0", "2"))) {
            assertEquals(indices, value.forWeek(week).grid.scheduleList.map { it.id })
        }
        val clash = value.forWeek(3).grid.coursesForDay(6)
        assertNotEquals(clash.first(), clash.last())
        assertEquals(1, clash.first().row)
        assertEquals(1, clash.first().scheduleLength)
        assertEquals("1, 3, 7", clash.first().scheduleWeek)
        assertEquals(1, clash.first().minScheduleWeek)
        assertEquals(7, clash.first().maxScheduleWeek)
    }

    @Test
    fun customTimesKeepExactBoundsAndNeverInventSectionsOrComboChoice() {
        val mapped = table.forWeek(3)
        assertEquals(listOf(session.courses.last()), mapped.customTimes)
        assertEquals(session.comboSchedule, mapped.comboSchedule)
        val lab = mapped.grid.coursesForDay(0).single()
        assertEquals("08:05–09:10", lab.scheduleLesson)
        assertNull(lab.row)
        assertNull(lab.scheduleLength)
        assertNull(courseStartClockText(lab, mapped.grid.sectionTimes))
        assertEquals(emptyList<ImportedCourse>(), table.forWeek(2).customTimes)
    }

    @Test
    fun sparseOutliersRemainAddressableWithoutGrowingTheWeekPicker() {
        val far = session.courses.first().copy(weeks = listOf(1, Int.MAX_VALUE))
        val value = table.copy(session = session.copy(courses = listOf(far)))
        val mapped = value.forWeek(1)
        assertEquals(128, mapped.grid.maxWeeks)
        assertEquals(listOf(Int.MAX_VALUE), mapped.extraWeeks)
        assertEquals("Math", value.forWeek(Int.MAX_VALUE).grid.scheduleList.single().scheduleName)
    }

    @Test
    fun absentSlotsExtremeSectionsAndWeeksOutsideConfiguredTerm() {
        val late = session.courses.first().copy(weeks = listOf(25), endSection = Int.MAX_VALUE)
        val data = ImportSession(listOf(late), config = session.config, completed = true)
        val grid = table.copy(session = data).forWeek(1).grid
        assertNull(grid.sectionTimes)
        assertEquals(25, grid.maxWeeks)
        assertEquals(64, grid.totalSections)
        assertThrows(IllegalArgumentException::class.java) { table.forWeek(0) }
    }
}
