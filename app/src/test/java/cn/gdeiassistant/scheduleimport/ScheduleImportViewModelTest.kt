package cn.gdeiassistant.scheduleimport

import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.ui.awaitViewModelIdle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleImportViewModelTest {
    @get:Rule val temp = TemporaryFolder()
    private val dispatcher = StandardTestDispatcher()
    private val tracked = TrackedViewModels()
    private val clock = Clock.fixed(Instant.ofEpochMilli(1234), ZoneOffset.UTC)
    private val table = localFixture()
    private val file get() = temp.root.resolve("table")
    private val store by lazy { LocalTimetableStore(file) }
    private val adapter = ScheduleAdapter("PORTAL", "Portal", "Courses", "http://example.edu.cn/",
        listOf("example.edu.cn"), "portal.js", "", "")
    private val summary = School("A", "Example Academy", "E", emptyList())
    private val opened = summary.copy(adapters = listOf(adapter), hidden = mapOf("B" to HiddenReason.EMPTY_URL))
    private var onOpen: () -> Unit = {}
    private val catalog = object : ImportCatalog {
        override val offline = false
        override val schools = listOf(summary, School("C", "College", "C", emptyList()))
        override fun openSchool(id: String): School {
            assertEquals("A", id)
            onOpen()
            return opened
        }
        override fun script(adapter: ScheduleAdapter): String = error("No script needed")
    }
    private val loader = ImportCatalogLoader { CatalogSnapshot(catalog, fixtureCommit) }

    private class Controller : ImportController {
        lateinit var events: ImportEvents
        var allowed = true
        var closed = 0
        override fun runAdapter() = allowed
        override fun close() { closed++ }
    }

    @Before
    fun setup() { Dispatchers.setMain(dispatcher) }

    @After
    fun cleanup() {
        tracked.cancelAll()
        Dispatchers.resetMain()
    }

    private fun create(
        source: ImportCatalogLoader = loader,
        io: CoroutineDispatcher = dispatcher,
    ) = tracked.track(ScheduleImportViewModel(source, LocalModeRepository(store, io) { false }, io, clock))

    private fun start(vm: ScheduleImportViewModel): Controller {
        val controller = Controller()
        vm.start("PORTAL") { actual, selected, events ->
            assertSame(catalog, actual)
            assertEquals(adapter, selected)
            controller.events = events
            controller
        }
        return controller
    }

    private fun school(): ScheduleImportViewModel {
        val vm = create()
        dispatcher.scheduler.advanceUntilIdle()
        vm.openSchool("A")
        dispatcher.scheduler.advanceUntilIdle()
        return vm
    }

    @Test
    fun loadsIndexPreservesEarlyQueryAndOpensOnlySelectedSchool() = runTest(dispatcher) {
        val vm = create()
        assertEquals(ImportPhase.INDEX, vm.state.value.phase)
        vm.search("academy")
        advanceUntilIdle()
        assertEquals(ImportPhase.SEARCH, vm.state.value.phase)
        assertEquals(listOf(summary), vm.state.value.results)
        vm.search("college")
        assertEquals(listOf("C"), vm.state.value.results.map { it.id })
        vm.search("academy")
        vm.openSchool("A")
        assertEquals(ImportPhase.OPENING, vm.state.value.phase)
        advanceUntilIdle()
        assertEquals(opened, vm.state.value.school)
        assertEquals(ImportPhase.SCHOOL, vm.state.value.phase)
        vm.start("B") { _, _, _ -> error("Hidden adapter") }
        assertEquals(ImportPhase.SCHOOL, vm.state.value.phase)
        val controller = start(vm)
        assertTrue(vm.state.value.isUnencrypted)
        controller.events.pageChanged(false)
        assertFalse(vm.state.value.isUnencrypted)
        controller.allowed = false
        vm.runAdapter()
        assertEquals(ImportProblem.PAGE_REFUSED, vm.state.value.error)
        assertEquals(ImportPhase.PAGE, vm.state.value.phase)
        controller.events.pageChanged(true)
        controller.allowed = true
        vm.runAdapter()
        assertNull(vm.state.value.error)
        assertEquals(ImportPhase.RUNNING, vm.state.value.phase)
        vm.detachPage()
        assertEquals(1, controller.closed)
    }

    @Test
    fun promptsAreSingleUseAndToastDoesNotDisplaceDialog() = runTest(dispatcher) {
        val vm = school()
        val events = start(vm).events
        vm.runAdapter()
        val replies = mutableListOf<Any?>()
        events.alert("Title", "Text", "OK", "Back") { replies.add(it) }
        val alert = vm.state.value.dialog as ImportDialog.Alert
        assertEquals("Back", alert.cancelText)
        events.toast("One")
        val old = vm.state.value.toast!!
        events.toast("Two")
        old.dismiss()
        assertEquals("Two", vm.state.value.toast!!.message)
        vm.state.value.toast!!.dismiss()
        assertNull(vm.state.value.toast)
        assertSame(alert, vm.state.value.dialog)
        alert.reply(true)
        alert.reply(false)
        assertNull(vm.state.value.dialog)
        events.prompt("Input", "Hint", "Value", "check") { replies.add(it) }
        val prompt = vm.state.value.dialog as ImportDialog.Prompt
        assertEquals("check", prompt.validator)
        prompt.reply("Answer")
        events.select("Pick", listOf("A", "B"), 1) { replies.add(it) }
        val selection = vm.state.value.dialog as ImportDialog.Selection
        assertEquals(1, selection.selected)
        selection.reply(null)
        assertEquals(listOf(true, "Answer", null), replies)
        events.alert("Title", "Text", null, null) { replies.add(it) }
        val stale = vm.state.value.dialog as ImportDialog.Alert
        events.pageChanged(false)
        vm.runAdapter()
        stale.reply(true)
        assertEquals(3, replies.size)
        vm.cancel()
        events.completed(table.session)
        assertEquals(ImportProblem.CANCELLED, vm.state.value.error)
        assertNull(vm.state.value.dialog)
        assertNull(store.read())
    }

    @Test
    fun reviewAndSaveOnceDespiteLateDuplicateCompletionAndActions() = runTest(dispatcher) {
        val vm = school()
        val controller = start(vm)
        vm.runAdapter()
        controller.events.completed(table.session)
        vm.detachPage()
        assertEquals(1, controller.closed)
        assertEquals(ImportPhase.REVIEW, vm.state.value.phase)
        val expected = ImportReview(2, 2, 1, 1..5,
            setOf(ImportWarning.UNENCRYPTED, ImportWarning.CUSTOM_TIMES, ImportWarning.COMBO))
        assertEquals(expected, vm.state.value.review)
        assertNull(store.read())
        controller.events.completed(ImportSession(completed = true))
        controller.events.failed(ImportProblem.NO_NETWORK)
        assertEquals(expected, vm.state.value.review)
        vm.save()
        vm.save()
        vm.cancel()
        assertEquals(ImportPhase.SAVING, vm.state.value.phase)
        advanceUntilIdle()
        assertEquals(ImportPhase.SAVED, vm.state.value.phase)
        assertEquals(table, store.read())
    }

    @Test
    fun discardKeepsPreviousImportAndStorageFailureAllowsReview() = runTest(dispatcher) {
        val previous = table.copy(adapterId = "old")
        store.replace(previous)
        val vm = school()
        val first = start(vm)
        vm.runAdapter()
        first.events.completed(table.session)
        vm.discard()
        vm.save()
        advanceUntilIdle()
        assertEquals(ImportPhase.SCHOOL, vm.state.value.phase)
        assertNull(vm.state.value.review)
        assertEquals(previous, store.read())
        store.delete()
        assertTrue(file.mkdir())
        val second = start(vm)
        vm.runAdapter()
        second.events.completed(table.session)
        vm.save()
        advanceUntilIdle()
        assertEquals(ImportProblem.STORAGE, vm.state.value.error)
        assertEquals(ImportPhase.REVIEW, vm.state.value.phase)
        assertTrue(file.delete())
        vm.save()
        advanceUntilIdle()
        assertEquals(table, store.read())
    }

    @Test
    fun bridgeValidationAndEmptyOrUnfinishedCompletionCannotReplaceExistingData() = runTest(dispatcher) {
        val vm = school()
        val previous = table.copy(adapterId = "old")
        store.replace(previous)
        for (session in listOf(null, ImportSession(completed = true), table.session.copy(completed = false))) {
            val controller = start(vm)
            vm.runAdapter()
            val events = controller.events
            if (session == null) {
                val bridge = ImportJavascriptInterface(ImportBridge(events, events::completed), events) {}
                bridge.postMessage("1\nsaveImportedCourses\n[\"[{}]\"]")
            } else {
                events.completed(session)
            }
            assertEquals(ImportPhase.FAILED, vm.state.value.phase)
            assertEquals(ImportProblem.VALIDATION, vm.state.value.error)
            assertEquals(1, controller.closed)
            vm.save()
            advanceUntilIdle()
            assertEquals(previous, store.read())
        }
    }

    @Test
    fun networkAndIntegrityErrorsRemainDistinctAcrossRetries() = runTest(dispatcher) {
        var offline = true
        val vm = create(ImportCatalogLoader {
            if (offline) throw IOException()
            loader.load()
        })
        advanceUntilIdle()
        assertEquals(ImportProblem.NO_NETWORK, vm.state.value.error)
        offline = false
        vm.loadIndex()
        advanceUntilIdle()
        val pin = WarehousePin.parse(fixturePin(mapOf(WAREHOUSE_INDEX to byteArrayOf(1))))
        val source = VerifiedDirectorySource(pin, temp.root) { url, _ ->
            if (url.startsWith(pin.mirrors.last())) throw IOException()
            byteArrayOf(2)
        }
        onOpen = { source.open(WAREHOUSE_INDEX).close() }
        vm.openSchool("A")
        advanceUntilIdle()
        assertEquals(ImportPhase.FAILED, vm.state.value.phase)
        assertEquals(ImportProblem.VERIFICATION, vm.state.value.error)
        onOpen = {}
        vm.openSchool("A")
        advanceUntilIdle()
        assertEquals(opened, vm.state.value.school)
        val controller = start(vm)
        controller.events.failed(ImportProblem.NO_NETWORK)
        assertEquals(ImportProblem.NO_NETWORK, vm.state.value.error)
        assertEquals(1, controller.closed)
    }

    @Test
    fun cancelInterruptsInFlightIndexAndLateSuccessCannotUndoCancellation() = runTest(dispatcher) {
        val entered = CountDownLatch(1)
        val interrupted = CountDownLatch(1)
        val vm = create(ImportCatalogLoader {
            entered.countDown()
            try {
                CountDownLatch(1).await(5, TimeUnit.SECONDS)
            } catch (_: InterruptedException) {
                interrupted.countDown()
            }
            loader.load()
        }, Dispatchers.IO)
        runCurrent()
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        vm.cancel()
        assertEquals(ImportProblem.CANCELLED, vm.state.value.error)
        assertTrue(interrupted.await(5, TimeUnit.SECONDS))
        vm.awaitViewModelIdle()
        assertEquals(ImportPhase.FAILED, vm.state.value.phase)
        assertEquals(ImportProblem.CANCELLED, vm.state.value.error)
        assertTrue(vm.state.value.results.isEmpty())
    }
}
