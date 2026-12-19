package cn.gdeiassistant.scheduleimport

import com.google.gson.JsonObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest

internal val fixtureCommit = "a".repeat(40)

internal fun fixturePin(files: Map<String, ByteArray>): String {
    val records = JsonObject()
    for ((name, bytes) in files) {
        val record = JsonObject()
        record.addProperty("sha256", MessageDigest.getInstance("SHA-256").digest(bytes).toHexString())
        record.addProperty("size", bytes.size)
        records.add(name, record)
    }
    return """{"repository":"ShiGuangSchedule/shiguang_warehouse","commit":"$fixtureCommit",
        "license":"MIT","files":$records}"""
}

class WarehouseSourceTest {
    @get:Rule val temp = TemporaryFolder()
    private val raw = "schools:\r\n- name: \"示例\"\r\n".toByteArray()
    private val json = fixturePin(mapOf(WAREHOUSE_INDEX to raw))
    private val pin = WarehousePin.parse(json)
    private val target get() = File(temp.root, "$fixtureCommit/$WAREHOUSE_INDEX")
    private val calls = mutableListOf<String>()

    private fun source(get: () -> ByteArray) = VerifiedDirectorySource(pin, temp.root) { url, size ->
        assertEquals(raw.size, size)
        calls.add(url)
        get()
    }

    @Test
    fun pinRequiresExactRepositoryRevisionAndBoundedFileRecords() {
        assertEquals(fixtureCommit, pin.commit)
        assertTrue(pin.file(WAREHOUSE_INDEX).matches(raw))
        for (bad in listOf(
            json.replace("ShiGuangSchedule", "other"), json.replace("MIT", "unknown"),
            json.replace(fixtureCommit, "main"), json.replace(fixtureCommit, "../other"),
            json.replace("sha256", "digest"), json.replace("\"sha256\":\"", "\"sha256\":\"x"),
            json.replace("\"size\":${raw.size}", "\"size\":-1"),
            json.replace("\"size\":${raw.size}", "\"size\":4194305"),
            json.replace("\"size\":${raw.size}", "\"size\":\"1\""),
            json.replace("\"files\":", "\"files\":{},\"files\":"),
            fixturePin(emptyMap()), json + "{}",
        )) {
            assertThrows(ImportFailure::class.java) { WarehousePin.parse(bad) }
        }
    }

    @Test
    fun unknownAndUnsafePathsCannotReachDiskOrHttp() {
        val source = source { raw }
        for (path in listOf(
            "../outside.js", "/absolute", "resources/../a.js", "resources/A/../a.js",
            "resources/A/%2e.js", "resources/A/a.js?x", "resources/A\\B/a.js", "resources/A/a.txt",
        )) {
            val invalid = fixturePin(mapOf(WAREHOUSE_INDEX to raw, path to raw))
            assertThrows(ImportFailure::class.java) { WarehousePin.parse(invalid) }
            assertThrows(IllegalArgumentException::class.java) { source.open(path) }
        }
        assertThrows(IllegalArgumentException::class.java) { source.open("resources/OTHER/a.js") }
        assertTrue(calls.isEmpty())
        assertTrue(temp.root.listFiles()!!.isEmpty())
    }

    @Test
    fun verifiesBeforePublicationAndRechecksCachedBytes() {
        val source = source {
            assertFalse(target.exists())
            raw
        }
        assertArrayEquals(raw, source.open(WAREHOUSE_INDEX).readBytes())
        assertArrayEquals(raw, target.readBytes())
        assertEquals(listOf(target), target.parentFile!!.listFiles()!!.toList())
        assertArrayEquals(raw, source.open(WAREHOUSE_INDEX).readBytes())
        assertEquals(1, calls.size)
        target.writeBytes(ByteArray(raw.size))
        assertArrayEquals(raw, source.open(WAREHOUSE_INDEX).readBytes())
        assertArrayEquals(raw, target.readBytes())
        assertEquals(2, calls.size)
    }

    @Test
    fun fallbackAfterBadHashUsesExactPinnedUrlsInOrder() {
        val source = source {
            assertFalse(target.exists())
            if (calls.size == 1) ByteArray(raw.size) else raw
        }
        assertArrayEquals(raw, source.open(WAREHOUSE_INDEX).readBytes())
        val repo = "ShiGuangSchedule/shiguang_warehouse"
        assertEquals(listOf(
            "https://cdn.jsdelivr.net/gh/$repo@$fixtureCommit/$WAREHOUSE_INDEX",
            "https://raw.githubusercontent.com/$repo/$fixtureCommit/$WAREHOUSE_INDEX",
        ), calls)
    }

    @Test
    fun networkFailureAlsoTriesSecondMirror() {
        val source = source {
            if (calls.size == 1) throw IOException("unavailable")
            raw
        }
        assertArrayEquals(raw, source.open(WAREHOUSE_INDEX).readBytes())
        assertEquals(2, calls.size)
    }

    @Test
    fun wrongDigestShortOversizedOrInterruptedResponsesLeaveNoFile() {
        for (body in listOf(ByteArray(raw.size), raw.copyOf(raw.size - 1), raw + raw, null)) {
            calls.clear()
            val source = source { body ?: throw IOException("interrupted") }
            assertThrows(IOException::class.java) { source.open(WAREHOUSE_INDEX) }
            assertEquals(2, calls.size)
            assertTrue(temp.root.walk().none { it.isFile })
        }
    }

    @Test
    fun streamingLimitRejectsUnknownLengthOverflowWithoutDrainingBody() {
        val stream = (raw + raw).inputStream()
        assertThrows(IOException::class.java) { stream.readExact(raw.size) }
        assertEquals(raw.size - 1, stream.available())
        assertThrows(IOException::class.java) { raw.inputStream().readExact(raw.size + 1) }
        assertArrayEquals(raw, raw.inputStream().readExact(raw.size))
    }

    @Test
    fun failedAtomicMoveCleansSiblingTempFile() {
        assertTrue(target.mkdirs())
        val source = source { raw }
        assertThrows(IOException::class.java) { source.open(WAREHOUSE_INDEX) }
        assertTrue(target.isDirectory)
        assertTrue(temp.root.walk().none { it.isFile })
    }

    @Test
    fun refusesDirectorySymlinksBeforeDownloading() {
        val outside = temp.newFolder()
        val commit = temp.newFolder(fixtureCommit)
        Files.createSymbolicLink(commit.resolve("index").toPath(), outside.toPath())
        assertThrows(IOException::class.java) { source { raw }.open(WAREHOUSE_INDEX) }
        assertTrue(calls.isEmpty())
        assertTrue(outside.listFiles()!!.isEmpty())
    }
}
