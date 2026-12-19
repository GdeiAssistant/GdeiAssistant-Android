package cn.gdeiassistant.network.mock

import cn.gdeiassistant.network.mock.MockUtils.localizedText
import cn.gdeiassistant.network.mock.MockUtils.requestLocale
import okhttp3.Request

/**
 * Synthetic account of a school without a known calendar. Signing in to mock mode with
 * [USERNAME] makes `GET /api/schedule` answer like such a school: `week: 0` and every course of
 * the term when no week is asked for, and only that week's courses for an explicit `week`.
 * Two courses share Wednesday periods 3–4 with different week ranges.
 */
object MockAllWeeksSchedule {

    const val USERNAME = "allweeks"
    private const val TOKEN_PREFIX = "mock_jwt_allweeks_"

    private data class Course(
        val id: String,
        val names: List<String>,
        val row: Int,
        val column: Int,
        val length: Int,
        val minWeek: Int,
        val maxWeek: Int,
        val color: String
    )

    // Names: simplified Chinese, English, traditional Chinese, Japanese, Korean.
    private val courses = listOf(
        Course("w1", listOf("高等数学", "Calculus", "高等數學", "微分積分", "미적분학"), 0, 0, 2, 1, 16, "#22C55E"),
        Course("w2", listOf("数据结构", "Data Structures", "資料結構", "データ構造", "자료구조"), 2, 2, 2, 1, 8, "#3B82F6"),
        Course("w3", listOf("操作系统", "Operating Systems", "作業系統", "オペレーティングシステム", "운영체제"), 2, 2, 2, 9, 16, "#F97316"),
        Course("w4", listOf("体育", "Physical Education", "體育", "体育", "체육"), 4, 3, 2, 3, 12, "#8B5CF6"),
        Course("w5", listOf("创新创业实践", "Innovation Workshop", "創新創業實踐", "イノベーション実習", "창업 실습"), 6, 4, 3, 17, 18, "#EC4899")
    )

    fun tokenFor(username: String?): String? =
        if (username == USERNAME) "$TOKEN_PREFIX${System.currentTimeMillis()}" else null

    fun matches(request: Request): Boolean = request.header("token")?.startsWith(TOKEN_PREFIX) == true

    fun mockSchedule(request: Request, requestedWeek: Int?): String {
        val locale = request.requestLocale()
        val week = requestedWeek?.takeIf { it >= 1 }
        val list = courses
            .filter { week == null || week in it.minWeek..it.maxWeek }
            .map { course ->
                val name = localizedText(locale, course.names[0], course.names[1], course.names[2], course.names[3], course.names[4])
                mapOf(
                    "id" to course.id, "scheduleName" to name, "scheduleLength" to course.length,
                    "scheduleLesson" to "${course.row + 1}-${course.row + course.length}",
                    "colorCode" to course.color, "position" to course.row * 7 + course.column,
                    "row" to course.row, "column" to course.column,
                    "minScheduleWeek" to course.minWeek, "maxScheduleWeek" to course.maxWeek
                )
            }
        return MockUtils.successDataJson(mapOf("week" to (week ?: 0), "scheduleList" to list))
    }
}
