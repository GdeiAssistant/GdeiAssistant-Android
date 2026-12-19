package cn.gdeiassistant.scheduleimport

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.io.InputStream
import java.net.URI
import java.net.URISyntaxException

enum class HiddenReason { TEST_TOOL, EMPTY_URL, MALFORMED_URL, CREDENTIALS, IP_LITERAL, SCHEME, HTTP_OUTSIDE_EDU }

data class School(
    val id: String,
    val name: String,
    val initial: String,
    val adapters: List<ScheduleAdapter>,
    val hidden: Map<String, HiddenReason> = emptyMap(),
)

private val dnsLabel = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
private val numericHost = Regex("""(?:[0-9]+|0x[0-9a-f]*)(?:\.(?:[0-9]+|0x[0-9a-f]*))*""")

private fun validHost(host: String): Boolean =
    host.length <= 253 && host.split('.').all { dnsLabel.matches(it) }

internal fun schoolDomain(host: String): String =
    if (host.endsWith(".edu.cn")) host.split('.').takeLast(3).joinToString(".") else host

internal fun urlRejection(url: String): HiddenReason? {
    if (url.isBlank()) return HiddenReason.EMPTY_URL
    val uri = try {
        URI(url)
    } catch (_: URISyntaxException) {
        return HiddenReason.MALFORMED_URL
    }
    val scheme = uri.scheme?.lowercase() ?: return HiddenReason.MALFORMED_URL
    if (scheme != "https" && scheme != "http") return HiddenReason.SCHEME
    val authority = uri.rawAuthority ?: return HiddenReason.MALFORMED_URL
    if ('@' in authority) return HiddenReason.CREDENTIALS
    if ('%' in authority || authority.endsWith(':')) return HiddenReason.MALFORMED_URL
    val page = url.toHttpUrlOrNull() ?: return HiddenReason.MALFORMED_URL
    val host = page.host.removeSuffix(".")
    if (':' in host || numericHost.matches(host)) return HiddenReason.IP_LITERAL
    if (':' in authority && !authority.substringAfter(':').matches(Regex("[0-9]+"))) {
        return HiddenReason.MALFORMED_URL
    }
    if (!validHost(host) || host == "edu.cn") return HiddenReason.MALFORMED_URL
    if (!page.isHttps && !host.endsWith(".edu.cn")) return HiddenReason.HTTP_OUTSIDE_EDU
    return null
}

private fun importPage(url: String): HttpUrl? =
    if (urlRejection(url) == null) url.toHttpUrlOrNull() else null

data class ScheduleAdapter(
    val id: String,
    val name: String,
    val category: String,
    val importUrl: String,
    val allowedHosts: List<String>,
    val script: String,
    val maintainer: String,
    val description: String,
) {
    val isUnencrypted: Boolean get() = importUrl.startsWith("http://", ignoreCase = true)

    /** Recompute the widest permitted boundary independently of the supplied catalogue. */
    fun allowedOrigin(pageUrl: String): String? {
        val source = importPage(importUrl) ?: return null
        val page = importPage(pageUrl) ?: return null
        if (page.scheme != source.scheme || page.port != source.port) return null
        val host = source.host.removeSuffix(".")
        val academic = host.endsWith(".edu.cn")
        val domain = schoolDomain(host)
        fun inSchool(name: String) = name == domain || (academic && name.endsWith(".$domain"))
        if (domain !in allowedHosts || allowedHosts.any { !validHost(it) || !inSchool(it) }) return null
        if (!inSchool(page.host.removeSuffix("."))) return null
        // Keep a terminal DNS dot in the actual target origin, just as location.origin does.
        val port = if (page.port == HttpUrl.defaultPort(page.scheme)) "" else ":${page.port}"
        return "${page.scheme}://${page.host}$port"
    }
}

interface ImportCatalogSource {
    val offline: Boolean get() = false
    fun open(path: String): InputStream
}

/** The caller supplies a verified, immutable snapshot directory in app-private storage. */
class DirectoryImportSource(directory: File) : ImportCatalogSource {
    private val root = directory.canonicalFile

    override fun open(path: String): InputStream {
        val file = File(root, path).canonicalFile
        require(file.path.startsWith(root.path + File.separator))
        return file.inputStream()
    }
}

interface ImportCatalog {
    val offline: Boolean
    val schools: List<School>
    fun openSchool(id: String): School = schools.first { it.id == id }

    fun search(query: String): List<School> {
        val term = query.trim()
        return schools.filter { school ->
            school.name.contains(term, ignoreCase = true) || school.initial.equals(term, ignoreCase = true) ||
                school.adapters.any { it.name.contains(term, ignoreCase = true) }
        }
    }

    fun script(adapter: ScheduleAdapter): String
}

class SourceImportCatalog(private val source: ImportCatalogSource) : ImportCatalog {
    override val offline: Boolean = source.offline

    private fun read(path: String) = source.open(path).bufferedReader().use { it.readText() }

    override val schools: List<School> by lazy {
        parseJson(read("catalog.json")).obj()["schools"].array(4096).map { row ->
            val school = row.obj()
            val adapters = school["adapters"].array(128).map {
                val obj = it.obj()
                val adapter = ScheduleAdapter(
                    obj["id"].text(), obj["name"].text(), obj["category"].text(),
                    obj["import_url"].text(), obj["allowed_hosts"].array(128).map { host -> host.text(253) },
                    obj["script"].text(), obj["maintainer"].text(), obj["description"].text(),
                )
                validate(adapter.script.matches(Regex("scripts/[a-zA-Z0-9_-]+/[a-zA-Z0-9_][a-zA-Z0-9_.-]*\\.js")))
                validate(adapter.allowedOrigin(adapter.importUrl) != null)
                adapter
            }
            School(school["id"].text(), school["name"].text(), school["initial"].text(), adapters)
        }
    }

    override fun script(adapter: ScheduleAdapter): String {
        require(schools.any { adapter in it.adapters })
        return read(adapter.script)
    }
}
