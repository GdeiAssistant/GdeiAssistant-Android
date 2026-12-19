package cn.gdeiassistant.scheduleimport

data class CatalogSnapshot(val catalog: ImportCatalog, val commit: String)
fun interface ImportCatalogLoader { fun load(): CatalogSnapshot }

interface ImportController : AutoCloseable {
    fun runAdapter(): Boolean
}

fun interface ImportControllerFactory {
    fun open(catalog: ImportCatalog, adapter: ScheduleAdapter, events: ImportEvents): ImportController
}

interface ImportEvents : ImportUi {
    fun pageChanged(isUnencrypted: Boolean)
    fun failed(error: ImportProblem)
    fun completed(session: ImportSession)
}

enum class ImportPhase { INDEX, SEARCH, OPENING, SCHOOL, PAGE, RUNNING, REVIEW, SAVING, SAVED, FAILED }
enum class ImportProblem { NO_NETWORK, VERIFICATION, PAGE_REFUSED, VALIDATION, CANCELLED, STORAGE }
enum class ImportWarning { UNENCRYPTED, CUSTOM_TIMES, COMBO, NO_SLOTS, OUTSIDE_GRID, BEYOND_TERM }

data class ImportReview(
    val courses: Int, val slots: Int, val templates: Int,
    val weeks: IntRange, val warnings: Set<ImportWarning>,
)

internal fun LocalTimetable.review(): ImportReview {
    val courses = session.courses
    val first = courses.minOf { it.weeks.min() }
    val last = courses.maxOf { it.weeks.max() }
    val templates = session.comboSchedule?.publicSchedules.orEmpty()
    val warnings = buildSet {
        if (isUnencrypted) add(ImportWarning.UNENCRYPTED)
        if (courses.any { it.isCustomTime }) add(ImportWarning.CUSTOM_TIMES)
        if (templates.isNotEmpty()) add(ImportWarning.COMBO)
        if (session.timeSlots.isEmpty()) add(ImportWarning.NO_SLOTS)
        if (last > PICKER_WEEKS || (session.config?.semesterTotalWeeks ?: 0) > PICKER_WEEKS ||
            courses.any { (it.endSection ?: 0) > GRID_SECTIONS }) add(ImportWarning.OUTSIDE_GRID)
        if (last > (session.config?.semesterTotalWeeks ?: last)) add(ImportWarning.BEYOND_TERM)
    }
    return ImportReview(courses.size, session.timeSlots.size, templates.size, first..last, warnings)
}

sealed interface ImportDialog {
    val title: String
    class Alert(
        override val title: String, val content: String, val confirmText: String?, val cancelText: String?,
        val reply: (Boolean) -> Unit,
    ) : ImportDialog
    class Prompt(
        override val title: String, val tip: String, val defaultText: String, val validator: String?,
        val reply: (String?) -> Unit,
    ) : ImportDialog
    class Selection(
        override val title: String, val items: List<String>, val selected: Int, val reply: (Int?) -> Unit,
    ) : ImportDialog
}

class ImportToast(val message: String, val dismiss: () -> Unit)

data class ImportState(
    val phase: ImportPhase = ImportPhase.INDEX,
    val query: String = "",
    val results: List<School> = emptyList(),
    val school: School? = null,
    val adapter: ScheduleAdapter? = null,
    val isUnencrypted: Boolean = false,
    val dialog: ImportDialog? = null,
    val toast: ImportToast? = null,
    val review: ImportReview? = null,
    val error: ImportProblem? = null,
)
