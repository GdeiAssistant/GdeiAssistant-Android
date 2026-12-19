package cn.gdeiassistant.scheduleimport

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class School(val id: String, val name: String, val initial: String, val adapters: List<ScheduleAdapter>)

data class ScheduleAdapter(
    val id: String,
    val name: String,
    val category: String,
    val importUrl: String,
    val parentHost: String?,
    val script: String,
    val maintainer: String,
    val description: String,
) {
    val offlineDemo: Boolean get() = id == "GENERAL_TOOL_01" && importUrl == "https://schedule-import.invalid/"

    /** No suffix matching. An explicitly listed academic parent is a second, distinct origin. */
    fun allowedOrigin(pageUrl: String): String? {
        if (!pageUrl.startsWith("https://", ignoreCase = true) || '\\' in pageUrl) return null
        val source = importUrl.toHttpUrlOrNull() ?: return null
        val page = pageUrl.toHttpUrlOrNull() ?: return null
        if (!source.isHttps || !page.isHttps || page.port != source.port ||
            page.username.isNotEmpty() || page.password.isNotEmpty()) return null
        if (page.host != source.host && (page.host != parentHost ||
                !page.host.matches(Regex("[a-z0-9-]+\\.edu\\.cn")) ||
                !source.host.endsWith("." + page.host))) return null
        return "https://" + page.host + if (page.port == 443) "" else ":" + page.port
    }
}

interface ImportCatalog {
    val schools: List<School>
    fun search(query: String): List<School>
    fun script(adapter: ScheduleAdapter): String
}

/** Paths passed to readAsset are relative to the app's assets directory. */
class BundledImportCatalog(private val readAsset: (String) -> String) : ImportCatalog {
    override val schools: List<School> by lazy {
        parseJson(readAsset("schedule-import/catalog.json")).obj()["schools"].array(4096).map { row ->
            val school = row.obj()
            val adapters = school["adapters"].array(128).map {
                val obj = it.obj()
                val adapter = ScheduleAdapter(
                    obj["id"].text(), obj["name"].text(), obj["category"].text(),
                    obj["import_url"].text(), obj["parent_host"].optionalText(),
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
        return readAsset("schedule-import/" + adapter.script)
    }
}
