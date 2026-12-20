package cn.gdeiassistant.ui.schedule

import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.SectionTimesResult
import cn.gdeiassistant.ui.schedule.presentation.isAllWeeks
import java.time.LocalDate

/**
 * 课表页 UI 状态：当前周、总周数、7xN 矩阵（按 row/column 放置课程）、加载与错误。
 * 矩阵：行 = 节次（1..N），列 = 周一..周日（0..6）。
 */
data class ScheduleUiState(
    val isLoading: Boolean = false,
    val schoolUnavailable: Boolean = false,
    val error: String? = null,
    /** 自定义课表背景图 URI（来自系统文档选择器） */
    val backgroundImageUri: String? = null,
    /** 当前选中的周数 1..maxWeeks */
    val selectedWeek: Int = 1,
    /** 后端返回的当前教学周；尚未取得时为 null */
    val currentWeek: Int? = null,
    /**
     * A request without a week returned `week = 0`: the school calendar is unknown, so the picker
     * offers "All weeks" and [selectedWeek] may be ALL_WEEKS (0), which shows every course.
     */
    val weekUnknown: Boolean = false,
    /** 取得 currentWeek 时记录的北京周一；跨周后用于隐藏过期日期与“今天”高亮 */
    val currentWeekMonday: LocalDate? = null,
    /** 最大周数（如 20） */
    val maxWeeks: Int = 20,
    /** 当前周的课表列表（后端返回的 scheduleList） */
    val scheduleList: List<Schedule> = emptyList(),
    /** 节次数（行数），如 10 表示 1～10 节 */
    val totalSections: Int = 10,
    /** 后端返回的作息时间（用于显示每节课开始时间；不可用时为 null，不虚构时间） */
    val sectionTimes: SectionTimesResult? = null
) {
    val hasCustomBackground: Boolean
        get() = !backgroundImageUri.isNullOrBlank()

    /** Showing every course of the term, not one week. */
    val showsAllWeeks: Boolean
        get() = isAllWeeks(selectedWeek)

    val totalCourses: Int
        get() = scheduleList.size

    val busiestDayIndex: Int?
        get() = (0..6)
            .maxByOrNull { day -> coursesForDay(day).size }
            ?.takeIf { day -> coursesForDay(day).isNotEmpty() }

    fun coursesForDay(day: Int): List<Schedule> =
        scheduleList
            .filter { it.column == day }
            .sortedWith(
                compareBy<Schedule> { it.row ?: Int.MAX_VALUE }
                    .thenBy { it.position ?: Int.MAX_VALUE }
            )

    /** 该格子 (row, col) 是否被某课程占据（含跨节）；返回占据该格的课程（取 row 最小的即“起始行”的那条） */
    fun courseAt(row: Int, col: Int): Schedule? =
        scheduleList.firstOrNull { s ->
            val r = s.row ?: return@firstOrNull false
            val c = s.column ?: return@firstOrNull false
            val len = (s.scheduleLength ?: 1).coerceAtLeast(1)
            c == col && row in r until (r + len)
        }

    /** 在 (row, col) 起始的课程（用于宫格只在该格绘制卡片） */
    fun courseStartingAt(row: Int, col: Int): Schedule? =
        scheduleList.firstOrNull { it.row == row && it.column == col }
}
