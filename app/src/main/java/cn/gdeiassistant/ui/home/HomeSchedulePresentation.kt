package cn.gdeiassistant.ui.home

import cn.gdeiassistant.data.CampusZone
import cn.gdeiassistant.model.Schedule
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Pure presentation rules shared by the home page and the timetable.
 *
 * The design only ever talks about teaching weeks and section numbers. Nothing here derives a
 * clock time from a course: the API carries rows/lengths, not wall-clock periods.
 */

/** The design's ruler always has twenty ticks, independent of the server's maximum week. */
const val HomeWeekRulerSlots: Int = 20

/** A room plate splits a location such as "教学楼 D202" into its building label and room code. */
data class RoomPlate(
    val label: String,
    val code: String
)

/**
 * Splits [location] at its last space. "教学楼 D202" becomes ("教学楼", "D202") and
 * "海珠校区 教学楼 A101" becomes ("海珠校区 教学楼", "A101"). A location without a space is all
 * room code and uses [roomFallback] as the small label. Blank locations have no plate at all.
 */
fun splitRoomPlate(location: String?, roomFallback: String): RoomPlate? {
    val trimmed = location?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val lastSpace = trimmed.lastIndexOf(' ')
    if (lastSpace <= 0) return RoomPlate(label = roomFallback, code = trimmed)
    val label = trimmed.substring(0, lastSpace).trim()
    val code = trimmed.substring(lastSpace + 1).trim()
    return if (label.isEmpty() || code.isEmpty()) {
        RoomPlate(label = roomFallback, code = trimmed)
    } else {
        RoomPlate(label = label, code = code)
    }
}

/**
 * The 1-based section range for a course that starts at [row] and lasts [length] rows.
 * Returns null when either value is missing or invalid; the UI must not invent a section.
 */
fun sectionRange(row: Int?, length: Int?): IntRange? {
    if (row == null || row < 0 || length == null || length < 1) return null
    return (row + 1)..(row + length)
}

/**
 * "1–2" for a course spanning rows 0..1. A single-row course is just "1". The unit is applied by
 * [sectionLabel]; the English timetable grid intentionally shows only this number range.
 */
fun sectionNumberLabel(row: Int?, length: Int?): String? {
    val range = sectionRange(row, length) ?: return null
    return if (range.first == range.last) {
        range.first.toString()
    } else {
        "${range.first}\u2013${range.last}"
    }
}

/** Section range followed by the localized unit, e.g. "1–2节" or "1–2 sec.". */
fun sectionLabel(row: Int?, length: Int?, unit: String): String? {
    val numbers = sectionNumberLabel(row, length) ?: return null
    return if (unit.isBlank()) numbers else "$numbers$unit"
}

/**
 * A section column entry: [numbers] is rendered in the section-number style and [unit] in the
 * secondary style. A fallback lesson label that contains no section range is shown as-is and
 * carries no unit, so we never append "节" to an arbitrary label.
 */
data class SectionDisplay(val numbers: String, val unit: String?)

private val LessonRange = Regex("""^第?\s*(\d+)\s*[-–—~～至]\s*(\d+)\s*[节節]?$""")
private val LessonSingle = Regex("""^第?\s*(\d+)\s*[节節]?$""")

/**
 * Extracts a section number range from a server-provided lesson label such as "第 3-4 节" or
 * "1–2". Returns null when the label is not a section label; callers must then show it verbatim.
 */
fun lessonSectionNumbers(label: String?): String? {
    val trimmed = label?.trim()?.takeIf(String::isNotEmpty) ?: return null
    LessonRange.matchEntire(trimmed)?.let { match ->
        return "${match.groupValues[1]}\u2013${match.groupValues[2]}"
    }
    LessonSingle.matchEntire(trimmed)?.let { match ->
        return match.groupValues[1]
    }
    return null
}

/**
 * Row/length metadata wins whenever both values are valid. Otherwise fall back to the supplied
 * lesson label (the same `actualLessonLabel` the old home row used): extract "3–4" from
 * "第 3-4 节" when possible, else show the label as-is. No section is invented when neither exists.
 */
fun sectionDisplay(
    row: Int?,
    length: Int?,
    lessonLabel: String?,
    unit: String
): SectionDisplay? {
    val sectionUnit = unit.takeIf(String::isNotBlank)
    sectionNumberLabel(row, length)?.let { numbers ->
        return SectionDisplay(numbers = numbers, unit = sectionUnit)
    }
    val label = lessonLabel?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val numbers = lessonSectionNumbers(label)
    return if (numbers == null) {
        SectionDisplay(numbers = label, unit = null)
    } else {
        SectionDisplay(numbers = numbers, unit = sectionUnit)
    }
}

/** Which empty-state sentence a selected timetable day should use. */
enum class EmptyDayKind { TODAY, SELECTED_DAY, WEEK }

fun emptyDayKind(isToday: Boolean, isCurrentWeek: Boolean): EmptyDayKind = when {
    isToday -> EmptyDayKind.TODAY
    isCurrentWeek -> EmptyDayKind.SELECTED_DAY
    else -> EmptyDayKind.WEEK
}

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

/** Today in Beijing time, regardless of the device time zone. */
fun campusToday(clock: Clock = Clock.system(CampusZone)): LocalDate =
    LocalDate.now(clock.withZone(CampusZone))

/** Monday = 0 … Sunday = 6 for the campus day, in Beijing time. */
fun campusDayIndex(clock: Clock = Clock.system(CampusZone)): Int =
    campusToday(clock).dayOfWeek.value - 1

/** The Beijing Monday of the week containing [today], i.e. the week the server data belongs to. */
fun campusWeekMonday(today: LocalDate = campusToday()): LocalDate =
    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** True only while [date] is still inside the Beijing week that starts on [weekMonday]. */
fun isDateInWeek(date: LocalDate, weekMonday: LocalDate?): Boolean =
    weekMonday != null &&
        !date.isBefore(weekMonday) &&
        date.isBefore(weekMonday.plusWeeks(1))

/**
 * Dates for the seven columns of [selectedWeek]. [currentWeekMonday] is the Beijing Monday that
 * was recorded when the current week was fetched. If the timetable stays open across a
 * Sunday→Monday boundary, today is no longer in that cached week; return null so the UI hides the
 * dates (and the today highlight) instead of shifting the old week's dates by seven days.
 *
 * When [currentWeekMonday] is absent (older data), fall back to today's Monday. Callers that can
 * detect staleness must pass the recorded Monday.
 */
fun weekDates(
    currentWeek: Int?,
    selectedWeek: Int,
    today: LocalDate,
    currentWeekMonday: LocalDate? = null
): List<LocalDate>? {
    if (currentWeek == null || currentWeek < 1) return null
    val monday = currentWeekMonday ?: campusWeekMonday(today)
    if (!isDateInWeek(today, monday)) return null
    val weekOffset = (selectedWeek - currentWeek).toLong()
    return (0..6).map { day -> monday.plusWeeks(weekOffset).plusDays(day.toLong()) }
}

/** One tick of the twenty-slot teaching-week ruler. */
enum class WeekTick { PAST, CURRENT, FUTURE }

fun weekTick(week: Int, currentWeek: Int?): WeekTick = when {
    currentWeek == null || week > currentWeek -> WeekTick.FUTURE
    week == currentWeek -> WeekTick.CURRENT
    else -> WeekTick.PAST
}
