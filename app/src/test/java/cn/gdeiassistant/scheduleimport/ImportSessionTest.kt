package cn.gdeiassistant.scheduleimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

internal const val COURSE = """{"name":"Math","teacher":"","position":"","day":7,"weeks":[1,2],"startSection":1,"endSection":2}"""
internal const val SLOT = """{"number":1,"startTime":"08:00","endTime":"08:45"}"""
internal const val SECOND = """{"number":2,"startTime":"08:45","endTime":"09:30"}"""
internal const val TEMPLATE = """{"name":"Winter","startDate":"2024-12-01","endDate":"2025-02-28","timeSlots":[]}"""
internal const val COMBO = """{"publicSchedules":[$TEMPLATE]}"""

class ImportSessionTest {
    private fun invalid(block: () -> Unit): ImportError =
        assertThrows(ImportFailure::class.java) { block() }.reason

    @Test
    fun rejectsMalformedAmbiguousOversizedAndDeepJson() {
        for (bad in listOf("", "null true", "{a:1}", "[1,]", "{", """{"x":1,"x":2}""", "NaN", "/*x*/[]")) {
            assertEquals(ImportError.MALFORMED_JSON, invalid { parseJson(bad) })
        }
        invalid { parseJson("[".repeat(20) + "]".repeat(20)) }
        assertEquals(ImportError.TOO_LARGE, invalid { parseJson(" ".repeat(MAX_JSON + 1)) })
        assertEquals(ImportError.TOO_LARGE, invalid { parseJson("[" + "0,".repeat(65535) + "0]") })
        assertEquals(ImportError.TOO_LARGE, invalid { parseCourses("[" + "0,".repeat(2048) + "0]") })
        assertEquals(ImportError.TOO_LARGE, invalid { parseSlots("[" + "0,".repeat(64) + "0]") })
        invalid { parseCourses("[$COURSE]".replace("Math", "x".repeat(4097))) }
        invalid { parseCourses("[$COURSE]".replace("[1,2]", "[" + "1,".repeat(128) + "1]")) }
        invalid { parseCombo("""{"publicSchedules":[""" + "0,".repeat(32) + "0]}", parseSlots("[$SLOT]")) }
    }

    @Test
    fun parsesSectionsAndCreditAndDiscardsInternalFields() {
        val extra = COURSE.dropLast(1) + ""","credit":2.5,"color":9,"remark":"ignored"}"""
        val result = parseCourses("[$extra]").single()
        assertEquals(ImportedCourse("Math", "", "", 7, listOf(1, 2), 1, 2, false, null, null, 2.5f), result)
        assertEquals(parseCourses("[$COURSE]"), parseCourses("[$extra]".replace("2.5", "null")))
    }

    @Test
    fun requiredCourseFieldsAndNumericTypes() {
        for (key in listOf("name", "teacher", "position", "day", "weeks", "startSection", "endSection")) {
            invalid { parseCourses("[$COURSE]".replace(key, "missing")) }
        }
        for ((from, to) in listOf(
            "Math" to " ", ":7" to ":0", ":7" to ":8", ":7" to ":1.5", ":7" to ":2147483648",
            ":7" to ":\"1\"", "[1,2]" to "[]", "[1,2]" to "[0]", "[1,2]" to "[1.1]",
            "Section\":1" to "Section\":0", "Section\":1" to "Section\":3",
        )) invalid { parseCourses("[$COURSE]".replace(from, to)) }
        for (field in listOf("\"isCustomTime\":1", "\"credit\":\"2.5\"", "\"credit\":1e100")) {
            invalid { parseCourses("[" + COURSE.dropLast(1) + "," + field + "}]") }
        }
    }

    @Test
    fun customTimeNeedsBothValidTimesAndNoSections() {
        val custom = COURSE.substringBefore(",\"startSection\"") +
            ""","isCustomTime":true,"customStartTime":"00:00","customEndTime":"23:59"}"""
        val result = parseCourses("[$custom]").single()
        assertTrue(result.isCustomTime)
        assertNull(result.startSection)
        assertNull(result.endSection)
        assertEquals("00:00", result.customStartTime)
        assertEquals("23:59", result.customEndTime)
        for (key in listOf("customStartTime", "customEndTime")) {
            invalid { parseCourses("[$custom]".replace(key, "missing")) }
        }
        for (bad in listOf("", " ", "8:00", "24:00", "12:60", "23:59", "12:12:00", "xx:xx")) {
            invalid { parseCourses("[$custom]".replace("00:00", bad)) }
        }
        invalid { parseCourses("[$custom]".replace("00:00", "12:00").replace("23:59", "11:59")) }
    }

    @Test
    fun slotsAreSortedContiguousAndNonOverlapping() {
        val data = "[$SECOND,$SLOT]"
        assertEquals(listOf(1, 2), parseSlots(data).map { it.number })
        assertEquals(parseSlots(data), parseSlots(data.replace("08:00\"", "08:00\",\"alias\":\"ignore\"")))
        for (bad in listOf(
            "[]", "[$SECOND]", "[$SLOT,$SLOT]", data.replace(":2,", ":3,"),
            data.replace(":1,", ":0,"), data.replace("08:00", "08:45"), data.replace("08:00", "09:00"),
            data.replace("08:00", "8:00"), data.replace("09:30", "25:30"),
            "[$SLOT," + SECOND.replace("08:45", "08:44") + "]",
            data.replace("number", "missing"), data.replace("startTime", "missing"), data.replace("endTime", "missing"),
        )) invalid { parseSlots(bad) }
    }

    @Test
    fun configDefaultsRetainOrClearDate() {
        val defaults = parseConfig("{}")
        assertEquals(CourseConfig(null, false, 20, 45, 10, 1), defaults)
        val config = parseConfig("""{"semesterStartDate":"2024-02-29","semesterTotalWeeks":18,
            "defaultClassDuration":40,"defaultBreakDuration":0,"firstDayOfWeek":7}""")
        assertEquals(CourseConfig(LocalDate.of(2024, 2, 29), true, 18, 40, 0, 7), config)
        assertEquals(config.semesterStartDate, parseConfig("{}", config).semesterStartDate)
        val cleared = parseConfig("""{"semesterStartDate":null}""", config)
        assertTrue(cleared.dateSpecified)
        assertNull(cleared.semesterStartDate)
        assertFalse(defaults.dateSpecified)
        for (bad in listOf(
            """{"semesterStartDate":"2025-02-29"}""", """{"semesterStartDate":"2024-2-01"}""",
            """{"semesterTotalWeeks":0}""", """{"semesterTotalWeeks":null}""", """{"defaultClassDuration":0}""",
            """{"defaultBreakDuration":-1}""", """{"firstDayOfWeek":0}""", """{"firstDayOfWeek":8}""",
        )) invalid { parseConfig(bad) }
    }

    @Test
    fun comboInheritsMissingSlotsAndDropsExtrasBeforeOverlapCheck() {
        val base = parseSlots("[$SLOT,$SECOND]")
        val delta = SECOND.replace("08:45", "08:55")
        val extra = SECOND.replace(":2,", ":3,")
        val override = TEMPLATE.replace("[]", "[$delta,$extra]")
        val result = parseCombo("""{"name":" ","publicSchedules":[$TEMPLATE,$override]}""", base)
        assertNull(result.name)
        assertEquals(base, result.publicSchedules.first().timeSlots)
        assertEquals("08:55", result.publicSchedules.last().timeSlots.last().startTime)
        assertEquals(2, result.publicSchedules.last().timeSlots.size)
        assertEquals(45, result.publicSchedules.last().defaultClassDuration)
        assertEquals(10, result.publicSchedules.last().defaultBreakDuration)
        assertEquals(ImportError.MISSING_BASE, invalid { parseCombo(COMBO, emptyList()) })
        for (bad in listOf(
            "{}", """{"publicSchedules":[]}""", COMBO.replace("name", "missing"), COMBO.replace("Winter", ""),
            COMBO.replace("startDate", "missing"), COMBO.replace("endDate", "missing"),
            COMBO.replace("timeSlots", "missing"), COMBO.replace("02-28", "02-30"),
            COMBO.replace("2024", "2026"), COMBO.replace("[]", "[$SECOND,$SECOND]"),
            COMBO.replace("[]", "[$SECOND]").replace("08:45", "08:44"),
            COMBO.replace("[]", "[$SECOND]").replace("09:30", "09:70"),
            COMBO.replace("[]", """[],"defaultClassDuration":0"""),
            COMBO.replace("[]", """[],"defaultBreakDuration":-1"""),
        )) invalid { parseCombo(bad, base) }
    }
}
