package cn.gdeiassistant.scheduleimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ImportCatalogTest {
    private val assets = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
    private val catalog = BundledImportCatalog { File(assets, it).readText() }

    @Test
    fun everyBundledAdapterLoadsAndMatchesPinnedCounts() {
        val source = parseJson(File(assets, "schedule-import/SOURCE.json").readText()).obj()
        val schools = catalog.schools
        val adapters = schools.flatMap { it.adapters }
        assertTrue(schools.isNotEmpty())
        assertEquals(source["schools"].integer(), schools.size)
        assertEquals(source["adapters"].integer(), adapters.size)
        assertEquals(source["scripts"].integer(), adapters.map { it.script }.distinct().size)
        assertEquals(schools.size, schools.map { it.id }.distinct().size)
        assertEquals(adapters.size, adapters.map { it.id }.distinct().size)
        assertTrue(schools.all { it.adapters.isNotEmpty() && it.name.isNotBlank() && it.initial.length == 1 })
        assertEquals("GENERAL_TOOL_01", adapters.single { it.offlineDemo }.id)
        for (adapter in adapters) {
            assertNotNull(adapter.allowedOrigin(adapter.importUrl))
            assertTrue(catalog.script(adapter).isNotBlank())
        }
        assertThrows(IllegalArgumentException::class.java) {
            catalog.script(adapters.first().copy(script = "../other.js"))
        }
    }

    @Test
    fun searchByNameAdapterOrInitial() {
        val sample = catalog.schools.first()
        assertEquals(catalog.schools, catalog.search(" "))
        assertTrue(sample in catalog.search(" " + sample.name + " "))
        assertTrue(sample in catalog.search(sample.initial.lowercase()))
        assertTrue(sample in catalog.search(sample.adapters.first().name))
        assertTrue(catalog.search("no-such-adapter-12345").isEmpty())
    }

    @Test
    fun onlyExactHttpsOriginsAndExplicitAcademicParentAreAllowed() {
        val adapter = ScheduleAdapter("demo", "Demo", "local", "https://portal.example.edu.cn/login",
            "example.edu.cn", "scripts/sample/demo.js", "Example", "")
        assertFalse(adapter.offlineDemo)
        assertEquals("https://portal.example.edu.cn", adapter.allowedOrigin("https://PORTAL.example.edu.cn:443/home"))
        assertEquals("https://example.edu.cn", adapter.allowedOrigin("https://example.edu.cn/"))
        for (url in listOf(
            "http://portal.example.edu.cn", "https://portal.example.edu.cn:444", "https://other.example.edu.cn",
            "https://portal.example.edu.cn.invalid", "https://example.edu.cn@other.invalid",
            "https://other.invalid@portal.example.edu.cn", "https://edu.cn", "file:///schedule", "about:blank",
        )) assertNull(adapter.allowedOrigin(url))
        assertNull(adapter.copy(parentHost = null).allowedOrigin("https://example.edu.cn"))
        assertNull(adapter.copy(parentHost = "other.edu.cn").allowedOrigin("https://other.edu.cn"))
        assertNull(adapter.copy(parentHost = "edu.cn").allowedOrigin("https://edu.cn"))
        val custom = adapter.copy(importUrl = "https://portal.example.edu.cn:8443")
        assertEquals("https://portal.example.edu.cn:8443", custom.allowedOrigin(custom.importUrl))
        assertNull(custom.allowedOrigin(adapter.importUrl))
    }
}
