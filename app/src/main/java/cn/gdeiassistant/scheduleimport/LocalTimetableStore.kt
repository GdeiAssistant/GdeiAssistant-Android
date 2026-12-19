package cn.gdeiassistant.scheduleimport

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.SYNC
import java.util.zip.CRC32

data class LocalTimetable(
    val schoolId: String,
    val schoolName: String,
    val adapterId: String,
    val catalogCommit: String,
    val importedAtMillis: Long,
    val isUnencrypted: Boolean,
    val session: ImportSession,
)

// Several independently bounded bridge submissions, including expanded combo slots.
private const val MAX_BYTES = 6 * 1024 * 1024

private fun List<TimeSlot>.json() = JsonArray().also { array ->
    for (slot in this) array.add(JsonObject().apply {
        addProperty("number", slot.number)
        addProperty("startTime", slot.startTime)
        addProperty("endTime", slot.endTime)
    })
}

private fun ImportedCourse.json() = JsonObject().apply {
    addProperty("name", name)
    addProperty("teacher", teacher)
    addProperty("position", position)
    addProperty("day", day)
    add("weeks", JsonArray().also { array -> weeks.forEach { array.add(it) } })
    addProperty("credit", credit)
    addProperty("isCustomTime", isCustomTime)
    if (isCustomTime) {
        addProperty("customStartTime", customStartTime)
        addProperty("customEndTime", customEndTime)
    } else {
        addProperty("startSection", startSection)
        addProperty("endSection", endSection)
    }
}

private fun CourseConfig.json() = JsonObject().apply {
    if (dateSpecified) addProperty("semesterStartDate", semesterStartDate?.toString())
    addProperty("semesterTotalWeeks", semesterTotalWeeks)
    addProperty("firstDayOfWeek", firstDayOfWeek)
    addProperty("defaultClassDuration", defaultClassDuration)
    addProperty("defaultBreakDuration", defaultBreakDuration)
}

private fun ComboSchedule.json() = JsonObject().apply {
    addProperty("name", name)
    val array = JsonArray()
    for (schedule in publicSchedules) array.add(JsonObject().apply {
        addProperty("name", schedule.name)
        addProperty("startDate", schedule.startDate.toString())
        addProperty("endDate", schedule.endDate.toString())
        addProperty("defaultClassDuration", schedule.defaultClassDuration)
        addProperty("defaultBreakDuration", schedule.defaultBreakDuration)
        add("timeSlots", schedule.timeSlots.json())
    })
    add("publicSchedules", array)
}

// Use explicit field names independent of release obfuscation. Completion is implicit in v1.
private fun LocalTimetable.encode(): String {
    val body = JsonObject().apply {
        addProperty("version", 1)
        addProperty("schoolId", schoolId)
        addProperty("schoolName", schoolName)
        addProperty("adapterId", adapterId)
        addProperty("catalogCommit", catalogCommit)
        addProperty("importedAtMillis", importedAtMillis)
        addProperty("isUnencrypted", isUnencrypted)
        add("courses", JsonArray().also { array -> session.courses.forEach { array.add(it.json()) } })
        add("timeSlots", session.timeSlots.json())
        session.config?.let { add("config", it.json()) }
        session.comboSchedule?.let { add("comboSchedule", it.json()) }
    }
    val checksum = CRC32().apply { update(body.toString().toByteArray()) }
    body.addProperty("crc32", checksum.value)
    return body.toString()
}

private fun decode(text: String): LocalTimetable {
    val body = parseBoundedJson(text, MAX_BYTES, 100_000).obj()
    require(body["version"].integer() == 1)
    fun label(key: String) = body[key].text().also { require(it.isNotBlank()) }
    val time = body["importedAtMillis"] as JsonPrimitive
    val http = body["isUnencrypted"] as JsonPrimitive
    require(time.isNumber && http.isBoolean)
    val slots = body["timeSlots"].array(64).let { if (it.size() == 0) emptyList() else parseSlots(it.toString()) }
    val session = ImportSession(
        parseCourses(requireNotNull(body["courses"])), slots,
        body["config"]?.let { parseConfig(it.toString()) },
        body["comboSchedule"]?.let { parseCombo(it.obj(), slots) },
        completed = true,
    )
    val result = LocalTimetable(
        label("schoolId"), label("schoolName"), label("adapterId"),
        label("catalogCommit").also { require(it.matches(Regex("[0-9a-f]{40}"))) },
        time.asString.toLong().also { require(it >= 0) }, http.asBoolean, session,
    )
    // Reject extra fields, implicit defaults, noncanonical representations and checksum mismatches.
    require(result.encode() == text)
    return result
}

/** Single writer in the app process. Call from IO. A failed write never removes the previous file. */
class LocalTimetableStore(private val file: File) {
    private val target = file.absoluteFile.toPath()
    private val staging = target.resolveSibling(file.name + ".tmp")

    @Synchronized
    fun read(): LocalTimetable? = try {
        val size = file.length()
        if (size !in 1L..MAX_BYTES.toLong()) null else {
            val bytes = file.inputStream().use { it.readExact(size.toInt()) }
            decode(bytes.decodeToString(throwOnInvalidSequence = true))
        }
    } catch (_: Exception) {
        null
    }

    @Synchronized
    fun replace(value: LocalTimetable) {
        val text = value.encode()
        val bytes = text.encodeToByteArray(throwOnInvalidSequence = true)
        require(bytes.size <= MAX_BYTES && decode(text) == value)
        // Reuse one sibling so an interrupted process cannot accumulate abandoned imports.
        Files.deleteIfExists(staging)
        try {
            Files.write(staging, bytes, CREATE_NEW, SYNC)
            Files.move(staging, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(staging)
        }
    }

    @Synchronized
    fun delete() {
        Files.deleteIfExists(staging)
        Files.deleteIfExists(target)
    }
}
