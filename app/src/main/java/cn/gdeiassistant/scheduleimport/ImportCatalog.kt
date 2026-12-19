package cn.gdeiassistant.scheduleimport

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.io.InputStream

data class School(val id: String, val name: String, val initial: String, val adapters: List<ScheduleAdapter>)

private val dnsLabel = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")

private fun validHost(host: String): Boolean =
    host.length <= 253 && host.split('.').all { dnsLabel.matches(it) }

private fun httpsPage(url: String): HttpUrl? {
    if (!url.startsWith("https://", ignoreCase = true) || '\\' in url || url.any { it <= ' ' }) return null
    val authority = url.substring(8).substringBefore('/').substringBefore('?').substringBefore('#')
    if (authority.isEmpty() || '@' in authority || '%' in authority) return null
    if (':' in authority && !authority.substringAfter(':').matches(Regex("[0-9]+"))) return null
    val page = url.toHttpUrlOrNull() ?: return null
    val host = page.host.removeSuffix(".")
    return page.takeIf { it.isHttps && validHost(host) && host != "edu.cn" }
}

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
    /** Recompute the widest permitted boundary independently of the supplied catalogue. */
    fun allowedOrigin(pageUrl: String): String? {
        val source = httpsPage(importUrl) ?: return null
        val page = httpsPage(pageUrl) ?: return null
        if (page.port != source.port) return null
        val host = source.host.removeSuffix(".")
        val academic = host.endsWith(".edu.cn")
        val domain = if (academic) host.split('.').takeLast(3).joinToString(".") else host
        fun inSchool(name: String) = name == domain || (academic && name.endsWith(".$domain"))
        if (domain !in allowedHosts || allowedHosts.any { !validHost(it) || !inSchool(it) }) return null
        if (!inSchool(page.host.removeSuffix("."))) return null
        // Keep a terminal DNS dot in the actual target origin, just as location.origin does.
        return "https://" + page.host + if (page.port == 443) "" else ":" + page.port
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
    fun search(query: String): List<School>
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

    override fun search(query: String): List<School> {
        val term = query.trim()
        return schools.filter { school ->
            school.name.contains(term, ignoreCase = true) || school.initial.equals(term, ignoreCase = true) ||
                school.adapters.any { it.name.contains(term, ignoreCase = true) }
        }
    }

    override fun script(adapter: ScheduleAdapter): String {
        require(schools.any { adapter in it.adapters })
        return read(adapter.script)
    }
}
