package cn.gdeiassistant.ui.home

import cn.gdeiassistant.data.CampusZone
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.schedule.presentation.courseSectionRange
import java.time.Clock
import java.time.ZonedDateTime
import java.util.Locale

/**
 * Home-only presentation copy and pure formatting helpers.
 *
 * The teaching-week, section and room rules shared with the timetable live in
 * `cn.gdeiassistant.ui.schedule.presentation`.
 */

/** The design's ruler always has twenty ticks, independent of the server's maximum week. */
const val HomeWeekRulerSlots: Int = 20

/** The six quick-access service tiles shown in the v4 "常用服务" grid. */
val CommonServiceRoutes: List<String> = listOf(
    Routes.SCHEDULE,
    Routes.GRADE,
    Routes.LIBRARY,
    Routes.CARD,
    Routes.SPARE,
    Routes.CET
)

/** Time-of-day bucket for the home one-line greeting (in Beijing campus time). */
enum class GreetingPeriod { MORNING, NOON, AFTERNOON, EVENING, NIGHT }

fun greetingPeriodForHour(hour: Int): GreetingPeriod = when (hour) {
    in 5..10 -> GreetingPeriod.MORNING
    in 11..13 -> GreetingPeriod.NOON
    in 14..17 -> GreetingPeriod.AFTERNOON
    in 18..22 -> GreetingPeriod.EVENING
    else -> GreetingPeriod.NIGHT
}

fun campusNow(clock: Clock = Clock.system(CampusZone)): ZonedDateTime =
    ZonedDateTime.now(clock.withZone(CampusZone))

fun campusCurrentHour(clock: Clock = Clock.system(CampusZone)): Int =
    campusNow(clock).hour

/** Selection for the home course card: today's first course and the remaining courses in section order. */
data class TodayClassSelection(
    val firstClass: Schedule?,
    val remainingCourses: List<Schedule>
)

/**
 * Orders today's courses by section start (falling back to timetable position, then input order)
 * and returns today's first course alongside the remaining courses. No clock-based filtering is applied.
 */
fun selectTodayClasses(courses: List<Schedule>): TodayClassSelection {
    val ordered = courses.withIndex()
        .sortedWith(
            compareBy<IndexedValue<Schedule>> { courseSectionRange(it.value)?.first ?: Int.MAX_VALUE }
                .thenBy { it.value.position ?: Int.MAX_VALUE }
                .thenBy { it.index }
        )
        .map { it.value }
    return TodayClassSelection(
        firstClass = ordered.firstOrNull(),
        remainingCourses = ordered.drop(1)
    )
}

/** Localized templates for the v4 one-line greeting ("早上好，林知远。今日有 2 节课。"). */
data class HomeGreetingCopy(
    val clauseWithName: String,
    val clauseWithoutName: String,
    val coursesNone: String,
    val coursesOne: String,
    val coursesMany: String,
    val combinedSentence: String
)

/** Builds the one-line greeting; omits the course count when [courseCount] is null (schedule unavailable). */
fun homeGreetingText(
    greeting: String,
    displayName: String?,
    courseCount: Int?,
    copy: HomeGreetingCopy,
    locale: Locale = Locale.getDefault()
): String {
    val cleanName = displayName?.trim()?.takeIf(String::isNotEmpty)
    val greetingClause = if (cleanName != null) {
        String.format(locale, copy.clauseWithName, greeting, cleanName)
    } else {
        String.format(locale, copy.clauseWithoutName, greeting)
    }
    if (courseCount == null) return greetingClause
    val courseClause = when {
        courseCount <= 0 -> copy.coursesNone
        courseCount == 1 -> String.format(locale, copy.coursesOne, courseCount)
        else -> String.format(locale, copy.coursesMany, courseCount)
    }
    return String.format(locale, copy.combinedSentence, greetingClause, courseClause)
}

/** Joins available course location, teacher and section metadata with middle dots. */
fun homeCourseMeta(course: Schedule, sectionText: String?): String =
    listOfNotNull(
        course.scheduleLocation?.trim()?.takeIf(String::isNotEmpty),
        course.scheduleTeacher?.trim()?.takeIf(String::isNotEmpty),
        sectionText?.trim()?.takeIf(String::isNotEmpty)
    ).joinToString(" \u00B7 ")

/** Localized headline templates. Passed in so this file has no Android resource dependency. */
data class TodayHeadlineCopy(
    val none: String,
    val one: String,
    val many: String,
    val oneWithRoom: String,
    val manyWithRoom: String
)

/** "今天 2 节课，第一节在教学楼 D202", "2 classes today, the first in Teaching Building D202". */
fun todayHeadlineText(courses: List<Schedule>, copy: TodayHeadlineCopy): String {
    val count = courses.size
    if (count == 0) return copy.none
    val room = firstRoomLocation(courses)
    return when {
        room == null -> String.format(
            Locale.getDefault(),
            if (count == 1) copy.one else copy.many,
            count
        )
        count == 1 -> String.format(Locale.getDefault(), copy.oneWithRoom, count, room)
        else -> String.format(Locale.getDefault(), copy.manyWithRoom, count, room)
    }
}

/** The first class's full location is the only room the headline mentions. */
fun firstRoomLocation(courses: List<Schedule>): String? =
    courses.firstOrNull()
        ?.scheduleLocation
        ?.trim()
        ?.takeIf(String::isNotBlank)
