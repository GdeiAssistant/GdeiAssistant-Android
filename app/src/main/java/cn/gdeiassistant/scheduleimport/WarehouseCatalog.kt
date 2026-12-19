package cn.gdeiassistant.scheduleimport

import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.ConcurrentHashMap

/** The index is searchable without opening a school. Do both operations on an IO dispatcher. */
internal class WarehouseCatalog(private val source: VerifiedDirectorySource) : ImportCatalog {
    override val offline = false
    private val prepared = ConcurrentHashMap<ScheduleAdapter, String>()

    private fun read(path: String): String =
        source.open(path).use { it.readBytes().decodeToString(throwOnInvalidSequence = true) }

    private data class IndexEntry(val school: School, val folder: String)

    private val index by lazy {
        val entries = WarehouseYaml(read(WAREHOUSE_INDEX)).rows("schools")
        validate(entries.map { it.getValue("id") }.distinct().size == entries.size)
        entries.associate { row ->
            val school = School(row.getValue("id"), row.getValue("name"), row.getValue("initial"), emptyList())
            val folder = row.getValue("resource_folder")
            validate(folder.matches(Regex(COMPONENT)))
            school.id to IndexEntry(school, folder)
        }
    }

    override val schools by lazy { index.values.map { it.school } }

    override fun openSchool(id: String): School {
        val (summary, folder) = index.getValue(id)
        val base = "resources/$folder"
        val rows = WarehouseYaml(read("$base/adapters.yaml")).rows("adapters")
        validate(rows.map { it.getValue("adapter_id") }.distinct().size == rows.size)
        val hidden = mutableMapOf<String, HiddenReason>()
        val adapters = rows.mapNotNull { row ->
            val key = row.getValue("adapter_id")
            val url = row["import_url"].orEmpty()
            val reason = if (folder == "GLOBAL_TOOLS" && key in setOf("GENERAL_TOOL_01", "GENERAL_TOOL_02")) {
                HiddenReason.TEST_TOOL
            } else {
                urlRejection(url)
            }
            if (reason != null) {
                hidden[key] = reason
                return@mapNotNull null
            }
            val filename = row.getValue("asset_js_path")
            validate(filename.matches(Regex("$COMPONENT\\.js")))
            // All same-school literals are already covered by this boundary.
            val domain = schoolDomain(url.toHttpUrl().host.removeSuffix("."))
            ScheduleAdapter(
                key, row.getValue("adapter_name"), row.getValue("category"), url,
                listOf(domain), "$base/$filename", row.getValue("maintainer"), row.getValue("description"),
            )
        }
        val scripts = adapters.map { it.script }.distinct().associateWith { read(it) }
        for (adapter in adapters) prepared[adapter] = scripts.getValue(adapter.script)
        return summary.copy(adapters = adapters, hidden = hidden)
    }

    // ImportWebView runs on the main thread. Never download while constructing it.
    override fun script(adapter: ScheduleAdapter): String =
        requireNotNull(prepared[adapter]) { "Open the school before running an adapter" }
}
