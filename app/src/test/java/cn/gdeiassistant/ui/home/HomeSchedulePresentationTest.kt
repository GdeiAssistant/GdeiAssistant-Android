package cn.gdeiassistant.ui.home

import cn.gdeiassistant.data.CampusZone
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.SectionPeriodTime
import cn.gdeiassistant.model.SectionTimesCampus
import cn.gdeiassistant.model.SectionTimesResult
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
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

    private fun seedSectionTimes(): SectionTimesResult = SectionTimesResult(
        version = "2026.12.07",
        effectiveFrom = "2026-09-01",
        reference = true,
        timeZone = "Asia/Shanghai",
        defaultCampus = "haizhu",
        campuses = listOf(
            SectionTimesCampus(
                id = "haizhu",
                name = "海珠校区",
                periods = listOf(
                    SectionPeriodTime(1, "08:30", "09:10"),
                    SectionPeriodTime(2, "09:20", "10:00"),
                    SectionPeriodTime(3, "10:20", "11:00"),
                    SectionPeriodTime(4, "11:10", "11:50"),
                    SectionPeriodTime(5, "14:30", "15:10"),
                    SectionPeriodTime(6, "15:20", "16:00"),
                    SectionPeriodTime(7, "16:10", "16:50"),
                    SectionPeriodTime(8, "17:00", "17:40"),
                    SectionPeriodTime(9, "19:00", "19:40"),
                    SectionPeriodTime(10, "19:50", "20:30")
                )
            ),
            SectionTimesCampus(
                id = "huadu",
                name = "花都校区",
                periods = listOf(
                    SectionPeriodTime(1, "08:30", "09:10"),
                    SectionPeriodTime(2, "09:20", "10:00"),
                    SectionPeriodTime(5, "14:00", "14:40"),
                    SectionPeriodTime(6, "14:50", "15:30")
                )
            )
        )
    )

    @Test
    fun selectNextTodayClassBeforeFirstCoursePicksFirstWithDefaultCampusTimes() {
        val first = Schedule(id = "c1", row = 0, scheduleLength = 2, scheduleName = "高等数学 A2")
        val second = Schedule(id = "c2", row = 4, scheduleLength = 2, scheduleName = "软件工程")

        val selection = selectNextTodayClass(
            courses = listOf(second, first),
            sectionTimes = seedSectionTimes(),
            now = LocalTime.of(8, 0)
        )

        assertEquals(
            NextTodayClassSelection.NextClass(
                course = first,
                startTime = LocalTime.of(8, 30),
                endTime = LocalTime.of(10, 0),
                remainingCourses = listOf(second)
            ),
            selection
        )
    }

    @Test
    fun selectNextTodayClassDuringFirstCourseKeepsFirstUntilLastPeriodEnds() {
        val first = Schedule(id = "c1", row = 0, scheduleLength = 2, scheduleName = "高等数学 A2")
        val second = Schedule(id = "c2", row = 2, scheduleLength = 2, scheduleName = "大学英语 III")

        val selection = selectNextTodayClass(
            courses = listOf(first, second),
            sectionTimes = seedSectionTimes(),
            now = LocalTime.of(9, 59)
        )

        assertEquals(
            NextTodayClassSelection.NextClass(
                course = first,
                startTime = LocalTime.of(8, 30),
                endTime = LocalTime.of(10, 0),
                remainingCourses = listOf(second)
            ),
            selection
        )
    }

    @Test
    fun selectNextTodayClassBetweenCoursesAdvancesToUpcomingCourse() {
        val first = Schedule(id = "c1", row = 0, scheduleLength = 2, scheduleName = "高等数学 A2")
        val second = Schedule(id = "c2", row = 4, scheduleLength = 2, scheduleName = "软件工程")
        val third = Schedule(id = "c3", row = 8, scheduleLength = 2, scheduleName = "选修课")

        // At 10:00 (exact end of period 2) and 10:15 (between courses), course 1 has ended.
        // Default campus is haizhu, so period 5-6 is 14:30-16:00 (not huadu's 14:00-15:30).
        listOf(LocalTime.of(10, 0), LocalTime.of(10, 15)).forEach { now ->
            assertEquals(
                NextTodayClassSelection.NextClass(
                    course = second,
                    startTime = LocalTime.of(14, 30),
                    endTime = LocalTime.of(16, 0),
                    remainingCourses = listOf(third)
                ),
                selectNextTodayClass(
                    courses = listOf(third, first, second),
                    sectionTimes = seedSectionTimes(),
                    now = now
                )
            )
        }
    }

    @Test
    fun selectNextTodayClassAfterLastCourseReturnsAllEnded() {
        val first = Schedule(id = "c1", row = 0, scheduleLength = 2, scheduleName = "高等数学 A2")
        val last = Schedule(id = "c2", row = 4, scheduleLength = 2, scheduleName = "软件工程")

        assertEquals(
            NextTodayClassSelection.AllEnded,
            selectNextTodayClass(
                courses = listOf(first, last),
                sectionTimes = seedSectionTimes(),
                now = LocalTime.of(16, 0)
            )
        )
        assertEquals(
            NextTodayClassSelection.AllEnded,
            selectNextTodayClass(
                courses = listOf(first, last),
                sectionTimes = seedSectionTimes(),
                now = LocalTime.of(21, 0)
            )
        )
    }

    @Test
    fun selectNextTodayClassFallsBackWhenPeriodHasNoTime() {
        val known = Schedule(id = "c1", row = 0, scheduleLength = 2, scheduleName = "高等数学 A2")
        val unknownPeriod = Schedule(id = "c2", row = 10, scheduleLength = 2, scheduleName = "晚间实验")
        val unscheduled = Schedule(id = "c3", scheduleLesson = "待定", scheduleName = "讲座")

        assertEquals(
            NextTodayClassSelection.FallbackFirstClass(
                firstClass = known,
                remainingCourses = listOf(unknownPeriod)
            ),
            selectNextTodayClass(
                courses = listOf(unknownPeriod, known),
                sectionTimes = seedSectionTimes(),
                now = LocalTime.of(12, 0)
            )
        )
        assertEquals(
            NextTodayClassSelection.FallbackFirstClass(
                firstClass = known,
                remainingCourses = listOf(unscheduled)
            ),
            selectNextTodayClass(
                courses = listOf(known, unscheduled),
                sectionTimes = seedSectionTimes(),
                now = LocalTime.of(12, 0)
            )
        )
    }

    @Test
    fun selectNextTodayClassFallsBackWhenSectionTimesEndpointFailsOrCampusMissing() {
        val first = Schedule(id = "c1", row = 0, scheduleLength = 2, scheduleName = "高等数学 A2")
        val second = Schedule(id = "c2", row = 2, scheduleLength = 2, scheduleName = "大学英语 III")

        assertEquals(
            NextTodayClassSelection.FallbackFirstClass(
                firstClass = first,
                remainingCourses = listOf(second)
            ),
            selectNextTodayClass(
                courses = listOf(second, first),
                sectionTimes = null,
                now = LocalTime.of(18, 0)
            )
        )

        val missingCampus = seedSectionTimes().copy(defaultCampus = "unknown")
        assertEquals(
            NextTodayClassSelection.FallbackFirstClass(
                firstClass = first,
                remainingCourses = listOf(second)
            ),
            selectNextTodayClass(
                courses = listOf(first, second),
                sectionTimes = missingCampus,
                now = LocalTime.of(18, 0)
            )
        )
    }

    @Test
    fun selectNextTodayClassFallsBackWhenMiddlePeriodOfMultiPeriodCourseHasNoTime() {
        val english = Schedule(id = "s4", row = 6, scheduleLength = 3, scheduleName = "大学英语")
        val seed = seedSectionTimes()
        val missingPeriod8 = seed.copy(
            campuses = seed.campuses?.map { campus ->
                if (campus.id == "haizhu") {
                    campus.copy(periods = campus.periods?.filterNot { it.number == 8 })
                } else {
                    campus
                }
            }
        )

        listOf(LocalTime.of(16, 30), LocalTime.of(20, 0)).forEach { now ->
            assertEquals(
                NextTodayClassSelection.FallbackFirstClass(
                    firstClass = english,
                    remainingCourses = emptyList()
                ),
                selectNextTodayClass(
                    courses = listOf(english),
                    sectionTimes = missingPeriod8,
                    now = now
                )
            )
        }
    }

    @Test
    fun selectNextTodayClassUsesEarliestUpcomingEndTimeAcrossOverlappingCourses() {
        val longMorning = Schedule(id = "c1", row = 0, scheduleLength = 4, scheduleName = "综合实验")
        val nestedShort = Schedule(id = "c2", row = 1, scheduleLength = 2, scheduleName = "选修研讨")
        val afternoon = Schedule(id = "c3", row = 4, scheduleLength = 2, scheduleName = "软件工程")
        val courses = listOf(longMorning, nestedShort, afternoon)

        // At 09:00 both overlapping courses are active; nestedShort ends first at 11:00.
        assertEquals(
            NextTodayClassSelection.NextClass(
                course = longMorning,
                startTime = LocalTime.of(8, 30),
                endTime = LocalTime.of(11, 50),
                remainingCourses = listOf(nestedShort, afternoon),
                nextReevaluationTime = LocalTime.of(11, 0)
            ),
            selectNextTodayClass(courses, seedSectionTimes(), LocalTime.of(9, 0))
        )

        // At 11:00 nestedShort has ended while longMorning continues until 11:50.
        assertEquals(
            NextTodayClassSelection.NextClass(
                course = longMorning,
                startTime = LocalTime.of(8, 30),
                endTime = LocalTime.of(11, 50),
                remainingCourses = listOf(afternoon),
                nextReevaluationTime = LocalTime.of(11, 50)
            ),
            selectNextTodayClass(courses, seedSectionTimes(), LocalTime.of(11, 0))
        )

        // At 11:50 longMorning has ended and afternoon becomes the next course.
        assertEquals(
            NextTodayClassSelection.NextClass(
                course = afternoon,
                startTime = LocalTime.of(14, 30),
                endTime = LocalTime.of(16, 0),
                remainingCourses = emptyList(),
                nextReevaluationTime = LocalTime.of(16, 0)
            ),
            selectNextTodayClass(courses, seedSectionTimes(), LocalTime.of(11, 50))
        )
    }

    @Test
    fun selectNextTodayClassReturnsNoCoursesWhenEmpty() {
        assertEquals(
            NextTodayClassSelection.NoCourses,
            selectNextTodayClass(emptyList(), seedSectionTimes(), LocalTime.of(9, 0))
        )
    }

    @Test
    fun delayMillisUntilCourseEndAndCourseStartClockText() {
        val date = LocalDate.of(2026, 12, 7)
        val now = ZonedDateTime.of(date, LocalTime.of(9, 55, 0), CampusZone)
        assertEquals(5 * 60 * 1000L, delayMillisUntilCourseEnd(now, date, LocalTime.of(10, 0)))
        assertEquals(0L, delayMillisUntilCourseEnd(now, date, LocalTime.of(9, 50)))

        val periodFive = Schedule(id = "c5", row = 4, scheduleLength = 2)
        val periodEleven = Schedule(id = "c11", row = 10, scheduleLength = 1)
        assertEquals("14:30", courseStartClockText(periodFive, seedSectionTimes()))
        assertNull(courseStartClockText(periodEleven, seedSectionTimes()))
        assertNull(courseStartClockText(periodFive, null))
    }

    @Test
    fun awaitCourseEndWakesAfterTheCourseEndsOrTheDateChanges() = runTest {
        val start = ZonedDateTime.of(2026, 12, 7, 9, 30, 0, 0, CampusZone)
        val clock = { start.plusNanos(currentTime * 1_000_000) }

        val woke = awaitCourseEnd(start.toLocalDate(), LocalTime.of(10, 0), now = clock)
        assertEquals(true, !woke.toLocalTime().isBefore(LocalTime.of(10, 0)))
        assertEquals(start.toLocalDate(), woke.toLocalDate())

        val nextDay = { start.plusDays(1) }
        assertEquals(start.plusDays(1), awaitCourseEnd(start.toLocalDate(), LocalTime.of(23, 0), now = nextDay))
    }
}
