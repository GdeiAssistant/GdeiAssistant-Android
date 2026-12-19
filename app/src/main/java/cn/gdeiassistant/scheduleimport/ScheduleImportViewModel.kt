package cn.gdeiassistant.scheduleimport

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.di.ImportIo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import java.nio.charset.CharacterCodingException
import java.time.Clock
import javax.inject.Inject

/** Main-thread actions and controller callbacks. Only catalogue and file IO run on workers. */
@HiltViewModel
class ScheduleImportViewModel @Inject constructor(
    private val loader: ImportCatalogLoader,
    private val local: LocalModeRepository,
    @ImportIo private val io: CoroutineDispatcher,
    private val clock: Clock,
) : ViewModel() {
    private val mutable = MutableStateFlow(ImportState())
    val state = mutable.asStateFlow()
    private var current: ImportState
        get() = mutable.value
        set(value) { mutable.value = value }

    private var snapshot: CatalogSnapshot? = null
    private var download: Job? = null
    private var attempt: Attempt? = null
    private var pending: LocalTimetable? = null

    init { loadIndex() }

    fun loadIndex() {
        if (current.phase == ImportPhase.SAVING) return
        reset()
        snapshot = null
        current = ImportState(query = current.query)
        download = viewModelScope.launch {
            try {
                val loaded = runInterruptible(io) { loader.load().also { it.catalog.schools } }
                ensureActive()
                snapshot = loaded
                current = ImportState(ImportPhase.SEARCH, current.query, loaded.catalog.search(current.query))
            } catch (error: Exception) {
                ensureActive()
                downloadFailed(error)
            }
        }
    }

    fun search(query: String) {
        if (current.phase == ImportPhase.SAVING) return
        val catalog = snapshot?.catalog
        if (catalog == null) {
            current = current.copy(query = query)
            return
        }
        reset()
        current = ImportState(ImportPhase.SEARCH, query, catalog.search(query))
    }

    fun openSchool(id: String) {
        val catalog = snapshot?.catalog ?: return
        if (current.phase == ImportPhase.SAVING || current.results.none { it.id == id }) return
        reset()
        current = ImportState(ImportPhase.OPENING, current.query, current.results)
        download = viewModelScope.launch {
            try {
                val school = runInterruptible(io) { catalog.openSchool(id) }
                ensureActive()
                current = current.copy(phase = ImportPhase.SCHOOL, school = school)
            } catch (error: Exception) {
                ensureActive()
                downloadFailed(error)
            }
        }
    }

    private fun downloadFailed(error: Exception) {
        if (error is CancellationException) throw error
        val reason = when (error) {
            is WarehouseVerificationFailure, is CharacterCodingException -> ImportProblem.VERIFICATION
            is IOException -> ImportProblem.NO_NETWORK
            else -> ImportProblem.VERIFICATION
        }
        current = current.copy(phase = ImportPhase.FAILED, error = reason)
    }

    fun start(adapterId: String, factory: ImportControllerFactory) {
        val source = snapshot ?: return
        val school = current.school ?: return
        val adapter = school.adapters.singleOrNull { it.id == adapterId } ?: return
        if (current.phase !in listOf(ImportPhase.SCHOOL, ImportPhase.FAILED)) return
        val next = Attempt(school, adapter, source.commit)
        attempt = next
        current = current.copy(phase = ImportPhase.PAGE, adapter = adapter, error = null,
            isUnencrypted = adapter.isUnencrypted)
        try {
            val controller = factory.open(source.catalog, adapter, next)
            if (attempt === next) next.controller = controller else controller.close()
        } catch (_: Exception) {
            next.failed(ImportProblem.PAGE_REFUSED)
        }
    }

    /** Call before destroying a dedicated WebView, including on configuration change. */
    fun detachPage() {
        if (attempt != null) cancel()
    }

    fun runAdapter() {
        val active = attempt ?: return
        if (current.phase != ImportPhase.PAGE) return
        current = current.copy(phase = ImportPhase.RUNNING, error = null)
        try {
            if (active.controller?.runAdapter() != true) active.failed(ImportProblem.PAGE_REFUSED)
        } catch (_: Exception) {
            active.failed(ImportProblem.PAGE_REFUSED)
        }
    }

    private inner class Attempt(
        val school: School, val adapter: ScheduleAdapter, val commit: String,
    ) : ImportEvents {
        var controller: ImportController? = null
        private val running get() = attempt === this && current.phase == ImportPhase.RUNNING

        override fun pageChanged(isUnencrypted: Boolean) {
            if (attempt !== this) return
            current = current.copy(phase = ImportPhase.PAGE, dialog = null, toast = null,
                isUnencrypted = isUnencrypted, error = null)
        }

        override fun failed(error: ImportProblem) {
            if (attempt !== this) return
            if (error == ImportProblem.PAGE_REFUSED && controller != null) {
                current = current.copy(phase = ImportPhase.PAGE, error = error)
            } else {
                reset()
                current = current.copy(phase = ImportPhase.FAILED, error = error, dialog = null, toast = null)
            }
        }

        override fun completed(session: ImportSession) {
            if (!running) return
            if (!session.completed || session.courses.isEmpty() || session.courses.any { it.weeks.isEmpty() }) {
                failed(ImportProblem.VALIDATION)
                return
            }
            // The bridge enforces the entry scheme even after cross-site login redirects.
            val table = LocalTimetable(school.id, school.name, adapter.id, commit,
                clock.millis(), adapter.isUnencrypted, session)
            reset()
            pending = table
            current = current.copy(phase = ImportPhase.REVIEW, review = table.review(),
                dialog = null, isUnencrypted = table.isUnencrypted)
        }

        override fun toast(message: String) {
            if (!running) return
            lateinit var request: ImportToast
            request = ImportToast(message) {
                if (current.toast === request) current = current.copy(toast = null)
            }
            current = current.copy(toast = request)
        }

        private fun <T> dialog(answer: (T) -> Unit, build: ((T) -> Unit) -> ImportDialog) {
            if (!running) return
            lateinit var request: ImportDialog
            request = build { value ->
                if (running && current.dialog === request) {
                    current = current.copy(dialog = null)
                    answer(value)
                }
            }
            current = current.copy(dialog = request)
        }

        override fun alert(
            title: String, content: String, confirmText: String?, cancelText: String?, answer: (Boolean) -> Unit,
        ) = dialog(answer) { ImportDialog.Alert(title, content, confirmText, cancelText, it) }

        override fun prompt(
            title: String, tip: String, defaultText: String, validator: String?, answer: (String?) -> Unit,
        ) = dialog(answer) { ImportDialog.Prompt(title, tip, defaultText, validator, it) }

        override fun select(title: String, items: List<String>, selected: Int, answer: (Int?) -> Unit) =
            dialog(answer) { ImportDialog.Selection(title, items, selected, it) }
    }

    fun save() {
        val table = pending ?: return
        if (current.phase != ImportPhase.REVIEW) return
        current = current.copy(phase = ImportPhase.SAVING, error = null)
        viewModelScope.launch {
            try {
                local.save(table)
                pending = null
                current = current.copy(phase = ImportPhase.SAVED, review = null, toast = null)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val reason = if (error is IllegalArgumentException) ImportProblem.VALIDATION else ImportProblem.STORAGE
                current = current.copy(phase = ImportPhase.REVIEW, error = reason)
            }
        }
    }

    fun discard() {
        if (current.phase != ImportPhase.REVIEW) return
        reset()
        current = ImportState(ImportPhase.SCHOOL, current.query, current.results, current.school)
    }

    fun cancel() {
        if (current.phase == ImportPhase.SAVING || current.phase == ImportPhase.SAVED) return
        reset()
        current = ImportState(ImportPhase.FAILED, current.query, current.results, current.school,
            error = ImportProblem.CANCELLED)
    }

    private fun reset() {
        download?.cancel()
        download = null
        pending = null
        val old = attempt
        attempt = null
        old?.controller?.close()
        old?.controller = null
    }

    override fun onCleared() = reset()
}
