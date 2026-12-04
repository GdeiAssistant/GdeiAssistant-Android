package cn.gdeiassistant.ui.home

import cn.gdeiassistant.model.Schedule
import org.junit.Assert.assertEquals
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
}
