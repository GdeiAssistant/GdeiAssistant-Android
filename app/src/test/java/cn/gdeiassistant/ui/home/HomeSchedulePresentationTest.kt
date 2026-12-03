package cn.gdeiassistant.ui.home

import cn.gdeiassistant.model.Schedule
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeSchedulePresentationTest {

    private val copy = TodayHeadlineCopy(
        none = "No classes today",
        one = "%1\$d class today",
        many = "%1\$d classes today",
        oneWithRoom = "%1\$d class today, the first in %2\$s",
        manyWithRoom = "%1\$d classes today, the first in %2\$s"
    )

    private fun course(location: String? = null, row: Int? = 0, length: Int? = 2) = Schedule(
        row = row,
        scheduleLength = length,
        scheduleName = "Software Testing",
        scheduleTeacher = "Chen",
        scheduleLocation = location
    )

    @Test
    fun headlineUsesSingularAndPluralForOneAndTwoClasses() {
        assertEquals("No classes today", todayHeadlineText(emptyList(), copy))
        assertEquals("1 class today", todayHeadlineText(listOf(course()), copy))
        assertEquals("2 classes today", todayHeadlineText(listOf(course(), course()), copy))
    }

    @Test
    fun headlineNamesTheFirstRoomOnlyWhenItExists() {
        assertEquals(
            "1 class today, the first in Teaching Building D202",
            todayHeadlineText(listOf(course("Teaching Building D202")), copy)
        )
        assertEquals(
            "2 classes today, the first in Teaching Building D202",
            todayHeadlineText(
                listOf(course("Teaching Building D202"), course("Library A101")),
                copy
            )
        )
        assertEquals(
            "2 classes today",
            todayHeadlineText(listOf(course(" "), course("Library A101")), copy)
        )
    }

    @Test
    fun roomPlateSplitsAtTheLastSpace() {
        assertEquals(RoomPlate("教学楼", "D202"), splitRoomPlate("教学楼 D202", "教室"))
        assertEquals(
            RoomPlate("海珠校区 教学楼", "A101"),
            splitRoomPlate("海珠校区 教学楼 A101", "教室")
        )
        assertEquals(RoomPlate("教室", "D202"), splitRoomPlate("D202", "教室"))
        assertNull(splitRoomPlate(null, "教室"))
        assertNull(splitRoomPlate("   ", "教室"))
    }

    @Test
    fun sectionLabelComesFromStartRowAndLength() {
        assertEquals("1–2", sectionNumberLabel(row = 0, length = 2))
        assertEquals("1–2节", sectionLabel(row = 0, length = 2, unit = "节"))
        assertEquals("7", sectionNumberLabel(row = 6, length = 1))
        assertEquals("7–9", sectionNumberLabel(row = 6, length = 3))
        assertNull(sectionNumberLabel(row = null, length = 2))
        assertNull(sectionNumberLabel(row = 0, length = null))
        assertNull(sectionNumberLabel(row = -1, length = 2))
    }

    @Test
    fun campusTodayUsesBeijingAtTheUtcDayBoundary() {
        val instant = Clock.fixed(Instant.parse("2026-10-12T16:30:00Z"), ZoneOffset.UTC)
        assertEquals(LocalDate.of(2026, 10, 13), campusToday(instant))
        assertEquals(1, campusDayIndex(instant))
    }

    @Test
    fun dayDatesAreAbsentUntilTheServerWeekIsKnown() {
        val today = LocalDate.of(2026, 10, 13)
        assertNull(weekDates(currentWeek = null, selectedWeek = 1, today = today))
        assertNull(weekDates(currentWeek = 0, selectedWeek = 1, today = today))

        val dates = weekDates(currentWeek = 5, selectedWeek = 5, today = today)!!
        assertEquals(LocalDate.of(2026, 10, 12), dates.first())
        assertEquals(LocalDate.of(2026, 10, 18), dates.last())

        val nextWeek = weekDates(currentWeek = 5, selectedWeek = 6, today = today)!!
        assertEquals(LocalDate.of(2026, 10, 19), nextWeek.first())
    }

    @Test
    fun rulerMarksPastCurrentAndFutureWeeks() {
        assertEquals(WeekTick.PAST, weekTick(4, currentWeek = 5))
        assertEquals(WeekTick.CURRENT, weekTick(5, currentWeek = 5))
        assertEquals(WeekTick.FUTURE, weekTick(6, currentWeek = 5))
        assertEquals(WeekTick.FUTURE, weekTick(1, currentWeek = null))
    }
}
