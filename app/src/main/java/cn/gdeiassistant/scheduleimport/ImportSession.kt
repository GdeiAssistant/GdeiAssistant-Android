package cn.gdeiassistant.scheduleimport

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class ImportedCourse(
    val name: String,
    val teacher: String,
    val position: String,
    val day: Int,
    val weeks: List<Int>,
    val startSection: Int?,
    val endSection: Int?,
    val isCustomTime: Boolean,
    val customStartTime: String?,
    val customEndTime: String?,
    val credit: Float?,
)

data class TimeSlot(val number: Int, val startTime: String, val endTime: String)

data class CourseConfig(
    val semesterStartDate: LocalDate?,
    val dateSpecified: Boolean,
    val semesterTotalWeeks: Int,
    val defaultClassDuration: Int,
    val defaultBreakDuration: Int,
    val firstDayOfWeek: Int,
)

data class PublicSchedule(
    val name: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val defaultClassDuration: Int,
    val defaultBreakDuration: Int,
    val timeSlots: List<TimeSlot>,
)

data class ComboSchedule(val name: String?, val publicSchedules: List<PublicSchedule>)

data class ImportSession(
    val courses: List<ImportedCourse> = emptyList(),
    val timeSlots: List<TimeSlot> = emptyList(),
    val config: CourseConfig? = null,
    val comboSchedule: ComboSchedule? = null,
    val completed: Boolean = false,
)

private val clock = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")
private val isoDate = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

private fun validateTime(start: String, end: String) {
    validate(clock.matches(start) && clock.matches(end) && start < end, ImportError.INVALID_TIME)
}

private fun String.date(): LocalDate {
    validate(isoDate.matches(this), ImportError.INVALID_CONFIG)
    return try {
        LocalDate.parse(this)
    } catch (_: DateTimeParseException) {
        fail(ImportError.INVALID_CONFIG)
    }
}

internal fun parseCourses(json: String): List<ImportedCourse> = parseCourses(parseJson(json))

internal fun parseCourses(data: JsonElement): List<ImportedCourse> = data.array(2048).map {
    val course = it.obj()
    val name = course["name"].text()
    val day = course["day"].integer()
    val weeks = course["weeks"].array(128).map { week -> week.integer() }
    validate(name.isNotBlank() && day in 1..7 && weeks.isNotEmpty() && weeks.all { week -> week > 0 },
        ImportError.INVALID_COURSE)
    val custom = course["isCustomTime"]?.let { flag ->
        validate(flag is JsonPrimitive && flag.isBoolean, ImportError.INVALID_COURSE)
        flag.asBoolean
    } ?: false
    val start = if (custom) null else course["startSection"].integer()
    val end = if (custom) null else course["endSection"].integer()
    val from = if (custom) course["customStartTime"].text() else null
    val to = if (custom) course["customEndTime"].text() else null
    if (from != null && to != null) {
        validateTime(from, to)
    } else {
        validate(start != null && end != null && start > 0 && end >= start, ImportError.INVALID_COURSE)
    }
    val credit = course["credit"]?.takeUnless { value -> value.isJsonNull }?.let { value ->
        validate(value is JsonPrimitive && value.isNumber && value.asFloat.isFinite(), ImportError.INVALID_COURSE)
        value.asFloat
    }
    ImportedCourse(name, course["teacher"].text(), course["position"].text(), day, weeks,
        start, end, custom, from, to, credit)
}

private fun slots(data: JsonElement?, base: List<TimeSlot> = emptyList()): List<TimeSlot> {
    val overrides = mutableMapOf<Int, TimeSlot>()
    for (item in data.array(64)) {
        val entry = item.obj()
        val n = entry["number"].integer()
        validate(n > 0 && n !in overrides, ImportError.INVALID_SLOTS)
        val slot = TimeSlot(n, entry["startTime"].text(), entry["endTime"].text())
        validateTime(slot.startTime, slot.endTime)
        overrides[n] = slot
    }
    val merged = if (base.isEmpty()) overrides.values.sortedBy { it.number }
        else base.map { overrides[it.number] ?: it }
    validate(merged.isNotEmpty(), ImportError.INVALID_SLOTS)
    merged.forEachIndexed { index, slot ->
        validate(slot.number == index + 1, ImportError.INVALID_SLOTS)
        if (index > 0) validate(merged[index - 1].endTime <= slot.startTime, ImportError.INVALID_SLOTS)
    }
    return merged
}

internal fun parseSlots(json: String) = slots(parseJson(json))

private fun JsonObject.classDuration(): Int = (get("defaultClassDuration")?.integer() ?: 45).also {
    validate(it > 0, ImportError.INVALID_CONFIG)
}

private fun JsonObject.breakDuration(): Int = (get("defaultBreakDuration")?.integer() ?: 10).also {
    validate(it >= 0, ImportError.INVALID_CONFIG)
}

internal fun parseConfig(json: String, previous: CourseConfig? = null): CourseConfig {
    val obj = parseJson(json).obj()
    val specified = obj.has("semesterStartDate")
    val date = if (specified) obj["semesterStartDate"].optionalText()?.date() else previous?.semesterStartDate
    val weeks = obj["semesterTotalWeeks"]?.integer() ?: 20
    val day = obj["firstDayOfWeek"]?.integer() ?: 1
    validate(weeks > 0 && day in 1..7, ImportError.INVALID_CONFIG)
    return CourseConfig(date, specified || previous?.dateSpecified == true, weeks,
        obj.classDuration(), obj.breakDuration(), day)
}

internal fun parseCombo(json: String, base: List<TimeSlot>): ComboSchedule {
    validate(base.isNotEmpty(), ImportError.MISSING_BASE)
    return parseCombo(parseJson(json).obj(), base)
}

internal fun parseCombo(obj: JsonObject, base: List<TimeSlot>): ComboSchedule {
    validate(base.isNotEmpty(), ImportError.MISSING_BASE)
    val schedules = obj["publicSchedules"].array(32).map {
        val template = it.obj()
        val name = template["name"].text()
        val start = template["startDate"].text().date()
        val end = template["endDate"].text().date()
        validate(name.isNotBlank() && start <= end, ImportError.INVALID_COMBO)
        PublicSchedule(name, start, end, template.classDuration(), template.breakDuration(),
            slots(template["timeSlots"], base))
    }
    validate(schedules.isNotEmpty(), ImportError.INVALID_COMBO)
    return ComboSchedule(obj["name"].optionalText()?.ifBlank { null }, schedules)
}
