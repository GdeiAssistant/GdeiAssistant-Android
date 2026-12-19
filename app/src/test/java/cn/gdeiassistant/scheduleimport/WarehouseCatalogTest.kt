package cn.gdeiassistant.scheduleimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WarehouseCatalogTest {
    @get:Rule val temp = TemporaryFolder()
    private val calls = mutableListOf<String>()
    private val sample = "resources/SAMPLE/adapters.yaml"
    private val script = "resources/SAMPLE/portal.js"

    private fun catalog(): ImportCatalog {
        val files = listOf(
            WAREHOUSE_INDEX, sample, script, "resources/OTHER/adapters.yaml",
            "resources/OTHER/other.js", "resources/GLOBAL_TOOLS/adapters.yaml",
        ).associateWith { path ->
            val fixture = when (path) {
                WAREHOUSE_INDEX -> "index/root-index.yaml"
                "resources/GLOBAL_TOOLS/adapters.yaml" -> "resources/global-tools/adapters.yaml"
                else -> path
            }
            requireNotNull(javaClass.getResourceAsStream("/warehouse/$fixture")).use { it.readBytes() }
        }
        val pin = WarehousePin.parse(fixturePin(files))
        return WarehouseCatalog(VerifiedDirectorySource(pin, temp.root) { url, _ ->
            val path = url.substringAfter("$fixtureCommit/")
            calls.add(path)
            files.getValue(path)
        })
    }

    @Test
    fun searchOnlyFetchesIndexThenOpeningOneSchoolPreparesOnlyEligibleScripts() {
        val catalog = catalog()
        assertTrue(calls.isEmpty())
        assertFalse(catalog.offline)
        assertEquals(3, catalog.schools.size)
        val summary = catalog.search("academy").single()
        assertEquals("A", summary.id)
        assertEquals(listOf("A", "B", "T"), catalog.search("e").map { it.id }.sorted())
        assertEquals(listOf(WAREHOUSE_INDEX), calls)
        val school = catalog.openSchool(summary.id)
        assertEquals(mapOf("PRIVATE" to HiddenReason.HTTP_OUTSIDE_EDU), school.hidden)
        val adapter = school.adapters.single()
        assertEquals("PORTAL", adapter.id)
        assertEquals("Course portal", adapter.name)
        assertEquals("Local fixture\nSecond line\n", adapter.description)
        assertEquals(listOf("example.edu.cn"), adapter.allowedHosts)
        assertTrue(adapter.isUnencrypted)
        assertEquals("http://courses.example.edu.cn", adapter.allowedOrigin("http://courses.example.edu.cn/"))
        assertTrue(catalog.script(adapter).contains("showToast"))
        assertThrows(IllegalArgumentException::class.java) { catalog.script(adapter.copy(importUrl = "https://example.edu.cn")) }
        assertEquals(school, catalog.openSchool(summary.id))
        assertEquals(listOf(WAREHOUSE_INDEX, sample, script), calls)
        val exact = catalog.openSchool("B").adapters.single()
        assertFalse(exact.isUnencrypted)
        assertEquals(listOf("portal.example.invalid"), exact.allowedHosts)
        assertNull(exact.allowedOrigin("https://other.example.invalid"))
    }

    @Test
    fun toolsAreClassifiedEvenWhenTheirScriptsAreAbsent() {
        val school = catalog().openSchool("T")
        assertTrue(school.adapters.isEmpty())
        assertEquals(mapOf(
            "GENERAL_TOOL_01" to HiddenReason.TEST_TOOL,
            "GENERAL_TOOL_02" to HiddenReason.TEST_TOOL,
        ), school.hidden)
        assertEquals(listOf(WAREHOUSE_INDEX, "resources/GLOBAL_TOOLS/adapters.yaml"), calls)
    }

    @Test
    fun eligibilityReasonsCoverAmbiguousUrlsAndIpSpellings() {
        val address = listOf(192, 0, 2, 1).joinToString(".")
        val cases = mapOf(
            HiddenReason.EMPTY_URL to listOf("", "  "),
            HiddenReason.SCHEME to listOf("ftp://example.edu.cn", "javascript:void(0)", "file:///home"),
            HiddenReason.CREDENTIALS to listOf("https://@example.edu.cn", "http://user@example.edu.cn/"),
            HiddenReason.IP_LITERAL to listOf("https://$address", "http://[::1]", "https://0x7f000001", "https://127.1"),
            HiddenReason.MALFORMED_URL to listOf(
                "url", "https:///path", "https://example.edu.cn:", "https://example.edu.cn:0",
                "https://bad..example.edu.cn", "https://edu.cn", "http://example.edu.cn:65536",
                "https://example.edu.cn/%xz", "https://example.edu.cn/{value}", "https://example.edu.cn/ ",
                "https://example.edu.cn\\@example.invalid", "https://%65xample.edu.cn",
            ),
            HiddenReason.HTTP_OUTSIDE_EDU to listOf("http://example.invalid", "http://example.edu.cn.evil.invalid"),
        )
        for ((reason, urls) in cases) for (url in urls) assertEquals(url, reason, urlRejection(url))
        for (url in listOf("HTTPS://example.invalid", "http://example.edu.cn:8080/", "https://例子.edu.cn")) {
            assertNull(url, urlRejection(url))
        }
    }
}
