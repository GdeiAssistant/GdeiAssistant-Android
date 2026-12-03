package cn.gdeiassistant.ui.schedule

import cn.gdeiassistant.data.ScheduleRepository
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.model.ScheduleQueryResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.time.DayOfWeek
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: ScheduleRepository
    private lateinit var settings: SettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mock()
        settings = mock()
        whenever(settings.scheduleBackgroundUri).thenReturn(flowOf(null))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun opensTheWeekReturnedByTheServerAndKeepsItAsCurrent() = runTest(testDispatcher) {
        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(emptyList(), 12)))
        whenever(repository.loadSchedule(3)).thenReturn(Result.success(ScheduleQueryResult(emptyList(), 3)))

        val viewModel = ScheduleViewModel(repository, settings, mock())
        advanceUntilIdle()
        assertEquals(12, viewModel.state.value.selectedWeek)
        assertEquals(12, viewModel.state.value.currentWeek)
        val fetchedMonday = viewModel.state.value.currentWeekMonday
        assertNotNull(fetchedMonday)
        assertEquals(DayOfWeek.MONDAY, fetchedMonday!!.dayOfWeek)

        viewModel.setWeek(3)
        advanceUntilIdle()
        assertEquals(3, viewModel.state.value.selectedWeek)
        assertEquals(12, viewModel.state.value.currentWeek)
        // Browsing another week must not move the recorded Monday of the current week.
        assertEquals(fetchedMonday, viewModel.state.value.currentWeekMonday)
    }

    @Test
    fun refreshAfterAFailureAsksTheServerForTheCurrentWeekAgain() = runTest(testDispatcher) {
        whenever(repository.loadSchedule(null)).thenReturn(Result.failure(IllegalStateException("synthetic outage")))
        val viewModel = ScheduleViewModel(repository, settings, mock())
        advanceUntilIdle()
        assertEquals("synthetic outage", viewModel.state.value.error)
        assertNull(viewModel.state.value.currentWeek)

        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(emptyList(), 7)))
        viewModel.refresh()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
        assertEquals(7, viewModel.state.value.selectedWeek)
        verify(repository, times(2)).loadSchedule(null)
    }
}
