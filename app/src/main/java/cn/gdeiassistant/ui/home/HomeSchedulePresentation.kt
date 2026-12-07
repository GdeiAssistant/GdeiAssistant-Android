package cn.gdeiassistant.ui.home

import cn.gdeiassistant.data.CampusZone
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.SectionTimesResult
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.schedule.presentation.courseSectionRange
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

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

/** Parsed wall-clock start and end times (Beijing time) for one class period. */
data class PeriodClock(
    val start: LocalTime,
    val end: LocalTime
)

/** Result of time-aware next-class selection for the home course card. */
sealed interface NextTodayClassSelection {
    data object NoCourses : NextTodayClassSelection
    data object AllEnded : NextTodayClassSelection
    data class NextClass(
        val course: Schedule,
        val startTime: LocalTime,
        val endTime: LocalTime,
        val remainingCourses: List<Schedule>,
        val nextReevaluationTime: LocalTime = endTime
    ) : NextTodayClassSelection
    data class FallbackFirstClass(
        val firstClass: Schedule,
        val remainingCourses: List<Schedule>
    ) : NextTodayClassSelection
}

private val SectionTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val StrictClockPattern = Regex("""^\d{2}:\d{2}$""")

private fun parseSectionClock(raw: String?): LocalTime? {
    val trimmed = raw?.trim().orEmpty()
    if (!StrictClockPattern.matches(trimmed)) return null
    return runCatching { LocalTime.parse(trimmed, SectionTimeFormatter) }.getOrNull()
}

/** Formats a [LocalTime] as `HH:mm` for section labels and the home next-class kicker. */
fun formatSectionClockTime(time: LocalTime): String = time.format(SectionTimeFormatter)

/** Extracts valid period clocks for the response's `defaultCampus`, or null if unavailable. */
fun defaultCampusPeriodClocks(sectionTimes: SectionTimesResult?): Map<Int, PeriodClock>? {
    val campusId = sectionTimes?.defaultCampus?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val campus = sectionTimes.campuses?.firstOrNull { it.id == campusId } ?: return null
    val periods = buildMap {
        campus.periods.orEmpty().forEach { period ->
            if (period.number >= 1) {
                val start = parseSectionClock(period.start)
                val end = parseSectionClock(period.end)
                if (start != null && end != null && start.isBefore(end)) {
                    put(period.number, PeriodClock(start = start, end = end))
                }
            }
        }
    }
    return periods.takeIf { it.isNotEmpty() }
}

/** Start time (`HH:mm`) of [course]'s first period on the default campus, or null when unknown. */
fun courseStartClockText(course: Schedule, sectionTimes: SectionTimesResult?): String? {
    val periods = defaultCampusPeriodClocks(sectionTimes) ?: return null
    val range = courseSectionRange(course) ?: return null
    val start = periods[range.first]?.start ?: return null
    return formatSectionClockTime(start)
}

private fun orderTodayCourses(courses: List<Schedule>): List<Schedule> =
    courses.withIndex()
        .sortedWith(
            compareBy<IndexedValue<Schedule>> { courseSectionRange(it.value)?.first ?: Int.MAX_VALUE }
                .thenBy { it.value.position ?: Int.MAX_VALUE }
                .thenBy { it.index }
        )
        .map { it.value }

/**
 * Orders today's courses by section start (falling back to timetable position, then input order)
 * and returns today's first course alongside the remaining courses. No clock-based filtering is applied.
 */
fun selectTodayClasses(courses: List<Schedule>): TodayClassSelection {
    val ordered = orderTodayCourses(courses)
    return TodayClassSelection(
        firstClass = ordered.firstOrNull(),
        remainingCourses = ordered.drop(1)
    )
}

/**
 * Selects "下一节课": the first of today's courses whose last period ends after [now] (Beijing time).
 *
 * - Empty course list -> [NextTodayClassSelection.NoCourses].
 * - Missing/failed [sectionTimes], missing default campus, or any course with any period in its
 *   span (`row + 1 .. row + length`) missing a configured time -> falls back to
 *   [NextTodayClassSelection.FallbackFirstClass] ("今日第一节") for the whole card.
 * - All of today's courses have ended (`endTime <= now`) -> [NextTodayClassSelection.AllEnded].
 */
fun selectNextTodayClass(
    courses: List<Schedule>,
    sectionTimes: SectionTimesResult?,
    now: LocalTime
): NextTodayClassSelection {
    val ordered = orderTodayCourses(courses)
    if (ordered.isEmpty()) return NextTodayClassSelection.NoCourses

    val periods = defaultCampusPeriodClocks(sectionTimes)
        ?: return NextTodayClassSelection.FallbackFirstClass(
            firstClass = ordered.first(),
            remainingCourses = ordered.drop(1)
        )

    val timedCourses = ArrayList<Triple<Schedule, LocalTime, LocalTime>>(ordered.size)
    for (course in ordered) {
        val range = courseSectionRange(course)
        if (range == null || range.any { period -> periods[period] == null }) {
            return NextTodayClassSelection.FallbackFirstClass(
                firstClass = ordered.first(),
                remainingCourses = ordered.drop(1)
            )
        }
        val start = periods.getValue(range.first).start
        val end = periods.getValue(range.last).end
        if (!start.isBefore(end)) {
            return NextTodayClassSelection.FallbackFirstClass(
                firstClass = ordered.first(),
                remainingCourses = ordered.drop(1)
            )
        }
        timedCourses.add(Triple(course, start, end))
    }

    val nextIndex = timedCourses.indexOfFirst { (_, _, end) -> end.isAfter(now) }
    if (nextIndex < 0) return NextTodayClassSelection.AllEnded

    val (course, start, end) = timedCourses[nextIndex]
    val nextReevaluationTime = timedCourses
        .asSequence()
        .map { (_, _, courseEnd) -> courseEnd }
        .filter { it.isAfter(now) }
        .minOrNull()
        ?: end
    val remainingCourses = timedCourses
        .drop(nextIndex + 1)
        .filter { (_, _, courseEnd) -> courseEnd.isAfter(now) }
        .map { (remainingCourse, _, _) -> remainingCourse }
    return NextTodayClassSelection.NextClass(
        course = course,
        startTime = start,
        endTime = end,
        remainingCourses = remainingCourses,
        nextReevaluationTime = nextReevaluationTime
    )
}

/** Milliseconds from [now] until [courseEndTime] on [courseDate] in [now]'s zone (clamped to >= 0). */
fun delayMillisUntilCourseEnd(
    now: ZonedDateTime,
    courseDate: LocalDate,
    courseEndTime: LocalTime
): Long {
    val target = courseDate.atTime(courseEndTime).atZone(now.zone)
    return Duration.between(now, target).toMillis().coerceAtLeast(0L)
}

/**
 * Suspends until [courseEndTime] on [courseDate] has passed or the campus date has changed,
 * then returns the campus time at which it woke. Shared by every screen that re-evaluates at
 * the next course end; cancel the calling coroutine to stop waiting.
 */
suspend fun awaitCourseEnd(
    courseDate: LocalDate,
    courseEndTime: LocalTime,
    now: () -> ZonedDateTime = { campusNow() }
): ZonedDateTime {
    while (true) {
        val currentNow = now()
        if (currentNow.toLocalDate() != courseDate || !courseEndTime.isAfter(currentNow.toLocalTime())) {
            return currentNow
        }
        val delayMs = delayMillisUntilCourseEnd(
            now = currentNow,
            courseDate = courseDate,
            courseEndTime = courseEndTime
        )
        delay(delayMs.coerceAtLeast(1L) + 50L)
    }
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
