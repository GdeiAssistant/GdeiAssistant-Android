package cn.gdeiassistant.ui.home

import cn.gdeiassistant.model.Schedule
import java.util.Locale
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
    fun greetingPeriodCoversAllHours() {
        assertEquals(GreetingPeriod.NIGHT, greetingPeriodForHour(3))
        assertEquals(GreetingPeriod.MORNING, greetingPeriodForHour(8))
        assertEquals(GreetingPeriod.NOON, greetingPeriodForHour(12))
        assertEquals(GreetingPeriod.AFTERNOON, greetingPeriodForHour(15))
        assertEquals(GreetingPeriod.EVENING, greetingPeriodForHour(20))
        assertEquals(GreetingPeriod.NIGHT, greetingPeriodForHour(23))
    }

    @Test
    fun homeGreetingCombinesNameAndFormalCourseCount() {
        val zhCopy = HomeGreetingCopy(
            clauseWithName = "%1\$s，%2\$s。",
            clauseWithoutName = "%1\$s。",
            coursesNone = "今日无课。",
            coursesOne = "今日有 %1\$d 节课。",
            coursesMany = "今日有 %1\$d 节课。",
            combinedSentence = "%1\$s%2\$s"
        )
        assertEquals(
            "早上好，林知远。今日有 2 节课。",
            homeGreetingText("早上好", "林知远", 2, zhCopy, Locale.SIMPLIFIED_CHINESE)
        )
        assertEquals(
            "早上好。今日无课。",
            homeGreetingText("早上好", "  ", 0, zhCopy, Locale.SIMPLIFIED_CHINESE)
        )
        assertEquals(
            "早上好，林知远。",
            homeGreetingText("早上好", "林知远", null, zhCopy, Locale.SIMPLIFIED_CHINESE)
        )
    }

    @Test
    fun homeCourseMetaSkipsBlankParts() {
        assertEquals(
            "教学楼 A301 · 王老师 · 第 1–2 节",
            homeCourseMeta(
                Schedule(scheduleLocation = "教学楼 A301", scheduleTeacher = "王老师"),
                "第 1–2 节"
            )
        )
        assertEquals(
            "教学楼 A301 · 第 1–2 节",
            homeCourseMeta(
                Schedule(scheduleLocation = "教学楼 A301", scheduleTeacher = " "),
                "第 1–2 节"
            )
        )
    }

    @Test
    fun selectTodayClassesReturnsEmptyWhenNoCourses() {
        val selection = selectTodayClasses(emptyList())
        assertNull(selection.firstClass)
        assertEquals(emptyList<Schedule>(), selection.remainingCourses)
    }

    @Test
    fun selectTodayClassesPicksFirstCourseAndOrdersRemainingBySection() {
        val morning = Schedule(
            id = "morning",
            row = 0,
            scheduleLength = 2,
            scheduleLesson = "1-2",
            scheduleName = "移动应用开发",
            scheduleLocation = "实验楼A301",
            position = 0
        )
        val midday = Schedule(
            id = "midday",
            scheduleLesson = "第 3-4 节",
            scheduleName = "离散数学",
            scheduleLocation = "教学楼B205"
        )
        val afternoon = Schedule(
            id = "afternoon",
            row = 4,
            scheduleLength = 2,
            scheduleLesson = "5-6",
            scheduleName = "软件工程",
            scheduleLocation = "教学楼C102",
            position = 32
        )
        val evening = Schedule(
            id = "evening",
            row = 8,
            scheduleLength = 2,
            scheduleName = "选修课"
        )
        val unscheduled = Schedule(
            id = "unscheduled",
            scheduleLesson = "上午",
            scheduleName = "课程设计"
        )

        val courses = listOf(evening, unscheduled, afternoon, morning, midday)
        val selection = selectTodayClasses(courses)

        assertEquals(
            TodayClassSelection(
                firstClass = morning,
                remainingCourses = listOf(midday, afternoon, evening, unscheduled)
            ),
            selection
        )
        assertEquals(courses.size, 1 + selection.remainingCourses.size)
    }

    @Test
    fun selectTodayClassesFallsBackToPositionThenInputOrderWhenSectionIsUnknown() {
        val latePos = Schedule(id = "late", position = 12, scheduleName = "实践二")
        val earlyPos = Schedule(id = "early", position = 4, scheduleName = "实践一")
        val firstNoPos = Schedule(id = "no-pos-1", scheduleName = "讲座一")
        val secondNoPos = Schedule(id = "no-pos-2", scheduleName = "讲座二")

        assertEquals(
            TodayClassSelection(
                firstClass = earlyPos,
                remainingCourses = listOf(latePos, firstNoPos, secondNoPos)
            ),
            selectTodayClasses(listOf(firstNoPos, latePos, secondNoPos, earlyPos))
        )
    }
}
