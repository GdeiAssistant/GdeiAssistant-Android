package cn.gdeiassistant.scheduleimport

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.io.RandomAccessFile

internal fun localFixture(): LocalTimetable {
    val slots = parseSlots("[$SLOT,$SECOND]")
    val course = parseCourses("[$COURSE]").single().copy(teacher = "T", position = "R", credit = 1.5f)
    val custom = course.copy(name = "Lab", day = 1, weeks = listOf(1, 3, 5),
        startSection = null, endSection = null, isCustomTime = true,
        customStartTime = "08:05", customEndTime = "09:10")
    val session = ImportSession(
        listOf(course, custom), slots, parseConfig("""{"semesterStartDate":"2024-12-02","firstDayOfWeek":7}"""),
        parseCombo(COMBO.replace("[]", """[${SECOND.replace("09:30", "09:35")}]"""), slots),
        completed = true,
    )
    return LocalTimetable("A", "Example Academy", "PORTAL", fixtureCommit, 1234L, true, session)
}

class LocalTimetableStoreTest {
    @get:Rule val temp = TemporaryFolder()
    private val file get() = temp.root.resolve("local.json")
    private val table = localFixture()

    @Test
    fun completeSessionAndProvenanceSurviveReopeningAndExplicitDelete() {
        val store = LocalTimetableStore(file)
        assertNull(store.read())
        store.replace(table)
        assertEquals(table, LocalTimetableStore(file).read())
        assertEquals("09:35", store.read()!!.session.comboSchedule!!.publicSchedules.single().timeSlots.last().endTime)
        store.delete()
        store.delete()
        assertFalse(file.exists())
        assertNull(store.read())
    }

    @Test
    fun distinguishesOmittedAndExplicitlyClearedDateAndAbsentOptionalPayloads() {
        val store = LocalTimetableStore(file)
        for (config in listOf(null, parseConfig("{}"), parseConfig("""{"semesterStartDate":null}"""))) {
            val session = ImportSession(parseCourses("[$COURSE]"), config = config, completed = true)
            val value = table.copy(session = session, isUnencrypted = false)
            store.replace(value)
            assertEquals(value, store.read())
        }
    }

    @Test
    fun corruptUnknownOrOversizedFilesDoNotSurfaceDataOrCrash() {
        val store = LocalTimetableStore(file)
        store.replace(table)
        val good = file.readText()
        for (bad in listOf(
            "", "null", "{}", good.dropLast(1), good + "{}", "[".repeat(30) + "]".repeat(30),
            good.replace("\"version\":1", "\"version\":2"),
            good.replace("\"version\":1", "\"version\":1,\"version\":1"),
            good.replace("\"version\":1", "\"version\":1,\"extra\":null"),
            good.replace("\"day\":7", "\"day\":8"),
            good.replace("\"day\":7", "\"day\":\"7\""),
            good.replace("Math", "Path"), good.replace(fixtureCommit, "main"),
            good.replace("\"isUnencrypted\":true", "\"isUnencrypted\":1"),
        )) {
            assertTrue(bad != good)
            file.writeText(bad)
            assertNull(store.read())
        }
        file.writeBytes(byteArrayOf(0xc3.toByte(), 0x28))
        assertNull(store.read())
        RandomAccessFile(file, "rw").use { it.setLength(7L * 1024 * 1024) }
        assertNull(store.read())
        store.replace(table)
        assertEquals(table, store.read())
    }

    @Test
    fun invalidReplacementLeavesOriginalBytesAndSuccessfulReplacePublishesOneFile() {
        val store = LocalTimetableStore(file)
        store.replace(table)
        val bytes = file.readBytes()
        for (bad in listOf(
            table.copy(session = table.session.copy(completed = false)),
            table.copy(adapterId = " "), table.copy(importedAtMillis = -1),
            table.copy(session = table.session.copy(timeSlots = emptyList())),
            table.copy(session = table.session.copy(courses = listOf(table.session.courses.first().copy(day = 8)))),
        )) {
            assertThrows(IllegalArgumentException::class.java) { store.replace(bad) }
            assertArrayEquals(bytes, file.readBytes())
        }
        val other = table.copy(schoolName = "学院", importedAtMillis = 3456)
        store.replace(other)
        assertEquals(other, store.read())
        assertEquals(listOf(file), temp.root.listFiles()!!.toList())
    }

    @Test
    fun interruptedStagingNeverReplacesCommittedDataAndIsRemovedOnDelete() {
        val store = LocalTimetableStore(file)
        store.replace(table)
        val staging = temp.root.resolve("local.json.tmp")
        staging.writeText("{")
        assertEquals(table, LocalTimetableStore(file).read())
        store.delete()
        assertFalse(staging.exists())
        assertNull(store.read())
    }

    @Test
    fun failedPublishRemovesOnlyTemporaryFile() {
        assertTrue(file.mkdir())
        assertThrows(IOException::class.java) { LocalTimetableStore(file).replace(table) }
        assertTrue(file.isDirectory)
        assertEquals(listOf(file), temp.root.listFiles()!!.toList())
    }
}
