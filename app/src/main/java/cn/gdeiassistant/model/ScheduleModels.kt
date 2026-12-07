package cn.gdeiassistant.model

import androidx.compose.runtime.Immutable
import java.io.Serializable

@Immutable
data class Schedule(
    val id: String? = null,
    val scheduleLength: Int? = null,
    val scheduleName: String? = null,
    val scheduleType: String? = null,
    val scheduleLesson: String? = null,
    val scheduleTeacher: String? = null,
    val scheduleLocation: String? = null,
    val colorCode: String? = null,
    val position: Int? = null,
    val row: Int? = null,
    val column: Int? = null,
    val minScheduleWeek: Int? = null,
    val maxScheduleWeek: Int? = null,
    val scheduleWeek: String? = null
) : Serializable

@Immutable
data class ScheduleQueryResult(
    val scheduleList: List<Schedule>? = null,
    val week: Int? = null
) : Serializable

@Immutable
data class SectionPeriodTime(
    val number: Int = 0,
    val start: String? = null,
    val end: String? = null
) : Serializable

@Immutable
data class SectionTimesCampus(
    val id: String? = null,
    val name: String? = null,
    val periods: List<SectionPeriodTime>? = null
) : Serializable

@Immutable
data class SectionTimesResult(
    val version: String? = null,
    val effectiveFrom: String? = null,
    val reference: Boolean = true,
    val timeZone: String? = null,
    val defaultCampus: String? = null,
    val campuses: List<SectionTimesCampus>? = null
) : Serializable
