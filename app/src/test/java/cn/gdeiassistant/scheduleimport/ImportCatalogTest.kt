package cn.gdeiassistant.scheduleimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.InputStream

class ImportCatalogTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    private val fixture = object : ImportCatalogSource {
        override fun open(path: String): InputStream =
            requireNotNull(javaClass.getResourceAsStream("/schedule-import/$path"))
    }
    private val catalog = SourceImportCatalog(fixture)
    private val academic get() = catalog.schools.first().adapters.single()
    private val exact get() = catalog.schools.last().adapters.single()

    @Test
    fun streamAndDirectoryLoadTheSameSchoolsAndScripts() {
        val root = temporaryFolder.newFolder()
        val source = DirectoryImportSource(root)
        val directory = SourceImportCatalog(source)
        val adapters = catalog.schools.flatMap { it.adapters }
        assertEquals(2, catalog.schools.size)
        assertEquals(listOf("ACADEMIC", "EXACT"), adapters.map { it.id })
        for (path in listOf("catalog.json") + adapters.map { it.script }) {
            val target = File(root, path)
            target.parentFile?.mkdirs()
            fixture.open(path).use { target.writeBytes(it.readBytes()) }
        }
        assertFalse(directory.offline)
        assertEquals(catalog.schools, directory.schools)
        for (adapter in adapters) {
            assertNotNull(adapter.allowedOrigin(adapter.importUrl))
            assertTrue(catalog.script(adapter).isNotBlank())
            assertEquals(catalog.script(adapter), directory.script(adapter))
        }
        assertThrows(IllegalArgumentException::class.java) { source.open("../other.js") }
        assertThrows(IllegalArgumentException::class.java) {
            directory.script(academic.copy(script = "../other.js"))
        }
    }

    @Test
    fun rejectsUnsafeCatalogueBeforeOpeningAnyScript() {
        val json = fixture.open("catalog.json").bufferedReader().use { it.readText() }
        for (bad in listOf(
            json.replace("scripts/SAMPLE/academic.js", "../outside.js"),
            json.replace("courses.example.edu.cn", "other.edu.cn"),
            json.replace("allowed_hosts", "parent_host"),
        )) {
            val source = object : ImportCatalogSource {
                override fun open(path: String): InputStream {
                    assertEquals("catalog.json", path)
                    return bad.byteInputStream()
                }
            }
            assertThrows(ImportFailure::class.java) { SourceImportCatalog(source).schools }
        }
    }

    @Test
    fun searchByNameAdapterOrInitial() {
        assertEquals(catalog.schools, catalog.search(" "))
        assertEquals(catalog.schools.first(), catalog.search(" academy ").single())
        assertEquals(catalog.schools.last(), catalog.search("q").single())
        assertEquals(catalog.schools.first(), catalog.search("portal").single())
        assertTrue(catalog.search("missing").isEmpty())
    }

    @Test
    fun acceptsSchoolRootLoginSiblingAndDeeperSubdomains() {
        val cases = mapOf(
            academic.importUrl to "https://authserver.example.edu.cn",
            "https://example.edu.cn/" to "https://example.edu.cn",
            "HTTPS://COURSES.Example.EDU.CN:443/home" to "https://courses.example.edu.cn",
            "https://new.example.edu.cn" to "https://new.example.edu.cn",
            "https://a.b.example.edu.cn./?q=x" to "https://a.b.example.edu.cn.",
        )
        for ((url, origin) in cases) assertEquals(url, origin, academic.allowedOrigin(url))
        val root = academic.copy(importUrl = "https://example.edu.cn./")
        assertNotNull(root.allowedOrigin(academic.importUrl))
    }

    @Test
    fun rejectsSuffixTricksAmbiguousUrlsAndNonHttpsPages() {
        for (url in listOf(
            "https://evil-example.edu.cn", "https://example.edu.cn.evil.com",
            "https://example.edu.cn.other.edu.cn", "https://edu.cn", "https://other.edu.cn",
            "https://bad..example.edu.cn", "https://example.edu.cn..", "https://.example.edu.cn",
            "https://example.edu.cn@other.invalid", "https://other.invalid@example.edu.cn",
            "https://@example.edu.cn", "https://example.edu.cn\\@other.invalid", "https:///example.edu.cn",
            "http://example.edu.cn", "file:///schedule", "about:blank", "javascript:void(0)",
        )) assertNull(url, academic.allowedOrigin(url))
    }

    @Test
    fun invalidPolicyCannotGrantAccessEvenWithAnAllowedLogin() {
        for (hosts in listOf(
            emptyList(), listOf("edu.cn"), listOf("authserver.example.edu.cn"),
            academic.allowedHosts + "other.edu.cn", academic.allowedHosts + "edu.cn",
            academic.allowedHosts + "*.example.edu.cn",
        )) {
            val adapter = academic.copy(allowedHosts = hosts)
            assertNull(adapter.allowedOrigin(adapter.importUrl))
            assertNull(adapter.allowedOrigin("https://other.edu.cn"))
        }
        val suffix = academic.copy(importUrl = "https://edu.cn", allowedHosts = listOf("edu.cn"))
        assertNull(suffix.allowedOrigin(suffix.importUrl))
        assertNull(academic.copy(importUrl = "http://example.edu.cn").allowedOrigin(academic.importUrl))
    }

    @Test
    fun httpRequiresSchoolBoundarySameSchemeAndSameEffectivePort() {
        val plain = academic.copy(importUrl = "http://authserver.example.edu.cn")
        val cases = mapOf(
            plain.importUrl to "http://authserver.example.edu.cn",
            "HTTP://EXAMPLE.edu.cn:80" to "http://example.edu.cn",
            "http://classes.example.edu.cn./home" to "http://classes.example.edu.cn.",
            "http://x.y.example.edu.cn" to "http://x.y.example.edu.cn",
            "http://other.edu.cn" to null,
            "http://fake-example.edu.cn" to null,
            "http://example.edu.cn.evil.invalid" to null,
            "http://example.edu.cn:8080" to null,
            "https://example.edu.cn:80" to null,
            academic.importUrl to null,
        )
        for ((url, expected) in cases) assertEquals(url, expected, plain.allowedOrigin(url))
        val custom = plain.copy(importUrl = "http://example.edu.cn:8080")
        assertEquals("http://a.example.edu.cn:8080", custom.allowedOrigin("http://a.example.edu.cn:8080/home"))
        assertNull(custom.allowedOrigin(plain.importUrl))
        assertNull(academic.allowedOrigin("http://authserver.example.edu.cn:443"))
        assertNull(academic.allowedOrigin("http://courses.example.edu.cn:443"))
        assertNull(academic.allowedOrigin(plain.importUrl))
        val external = exact.copy(importUrl = "http://portal.example.invalid")
        assertNull(external.allowedOrigin(external.importUrl))
    }

    @Test
    fun otherSuffixesStayExact() {
        assertEquals("https://portal.example.invalid", exact.allowedOrigin("https://PORTAL.example.invalid:443"))
        for (url in listOf("https://example.invalid", "https://other.example.invalid", "https://a.portal.example.invalid")) {
            assertNull(exact.allowedOrigin(url))
            assertNull(exact.copy(allowedHosts = exact.allowedHosts + "other.example.invalid").allowedOrigin(url))
        }
    }

    @Test
    fun comparesCanonicalIdnLabelsWithoutTrustingLookalikes() {
        val adapter = academic.copy(
            importUrl = "https://login.例子.edu.cn",
            allowedHosts = listOf("xn--fsqu00a.edu.cn"),
        )
        val origin = "https://courses.xn--fsqu00a.edu.cn"
        assertEquals(origin, adapter.allowedOrigin("https://courses.例子.edu.cn"))
        assertEquals(origin, adapter.allowedOrigin(origin))
        assertNull(academic.allowedOrigin("https://ex\u0430mple.edu.cn"))
        assertNull(academic.allowedOrigin("https://xn--exmple-4nf.edu.cn"))
    }

    @Test
    fun requiresSameEffectivePortEvenOnAnotherSchoolHost() {
        val custom = academic.copy(importUrl = "https://authserver.example.edu.cn:8443")
        val destination = "https://courses.example.edu.cn:8443"
        assertEquals(destination, custom.allowedOrigin("$destination/home"))
        assertNull(custom.allowedOrigin(academic.importUrl))
        assertNull(academic.allowedOrigin(destination))
        for (port in listOf("", "0", "65536", "+443", "abc")) {
            assertNull(academic.allowedOrigin("https://example.edu.cn:$port"))
        }
    }
}
