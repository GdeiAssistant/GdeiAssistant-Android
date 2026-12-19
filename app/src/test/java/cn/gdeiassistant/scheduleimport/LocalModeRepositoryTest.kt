package cn.gdeiassistant.scheduleimport

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class LocalModeRepositoryTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun localRoutingTracksAccountAndUserChoiceIndependentlyOfPersistence() = runTest {
        val io = StandardTestDispatcher(testScheduler)
        val store = LocalTimetableStore(temp.root.resolve("table"))
        var account = false
        val mode = LocalModeRepository(store, io) { account }
        val observed = mutableListOf<Boolean>()
        backgroundScope.launch { mode.isLocalMode.toList(observed) }
        runCurrent()
        mode.enter()
        runCurrent()
        assertEquals(listOf(false), observed)
        mode.save(localFixture())
        runCurrent()
        assertTrue(observed.last())
        mode.leave()
        runCurrent()
        assertFalse(observed.last())
        assertEquals(localFixture(), mode.timetable.first())
        account = true
        mode.enter()
        runCurrent()
        assertFalse(observed.last())
        account = false
        advanceTimeBy(1001)
        runCurrent()
        assertTrue(observed.last())
        account = true
        advanceTimeBy(1001)
        runCurrent()
        assertFalse(observed.last())
        assertEquals(localFixture(), store.read())
        account = false
        advanceTimeBy(1001)
        runCurrent()
        mode.delete()
        runCurrent()
        assertNull(mode.timetable.first())
        assertEquals(listOf(false, true, false, true, false, true, false), observed)
    }

    @Test
    fun reopeningAndReimportNeverOverrideAnActiveAccount() = runTest {
        val io = StandardTestDispatcher(testScheduler)
        val store = LocalTimetableStore(temp.root.resolve("table"))
        val mode = LocalModeRepository(store, io) { true }
        mode.save(localFixture())
        assertFalse(mode.isLocalMode.first())
        val other = localFixture().copy(adapterId = "B")
        mode.save(other)
        assertFalse(mode.isLocalMode.first())
        val reopened = LocalModeRepository(store, io) { false }
        assertTrue(reopened.isLocalMode.first())
        assertEquals(other, reopened.timetable.first())
    }
}
