package cn.gdeiassistant.ui.home

import cn.gdeiassistant.model.Schedule
import java.util.Locale

/**
 * Home-only presentation copy.
 *
 * The teaching-week, section and room rules shared with the timetable live in
 * `cn.gdeiassistant.ui.schedule.presentation`; only the headline helpers used by the home
 * masthead remain here.
 */

/** The design's ruler always has twenty ticks, independent of the server's maximum week. */
const val HomeWeekRulerSlots: Int = 20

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
