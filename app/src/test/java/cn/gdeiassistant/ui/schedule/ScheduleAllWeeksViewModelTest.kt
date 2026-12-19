package cn.gdeiassistant.ui.schedule

import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.data.ScheduleRepository
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.ScheduleQueryResult
import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.ui.schedule.presentation.ALL_WEEKS
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/** The timetable when the server cannot tell the current week (`week: 0`), and that known weeks are unchanged. */
@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleAllWeeksViewModelTest {

    private val viewModels = TrackedViewModels()
    private val testDispatcher = StandardTestDispatcher()
    @get:Rule val mainDispatcher = MainDispatcherRule(testDispatcher)
    private lateinit var repository: ScheduleRepository
    private lateinit var settings: SettingsRepository

    private val term = listOf(
        Schedule(id = "a", row = 0, column = 0, scheduleLength = 2, minScheduleWeek = 1, maxScheduleWeek = 16),
        Schedule(id = "b", row = 2, column = 2, scheduleLength = 2, minScheduleWeek = 1, maxScheduleWeek = 8),
        Schedule(id = "c", row = 2, column = 2, scheduleLength = 2, minScheduleWeek = 9, maxScheduleWeek = 16),
        Schedule(id = "d", row = 6, column = 4, scheduleLength = 3, minScheduleWeek = 17, maxScheduleWeek = 18)
    )
    private val weekThree = term.filter { 3 in it.minScheduleWeek!!..it.maxScheduleWeek!! }

    @Before
    fun setUp() {
        repository = mock()
        settings = mock()
        whenever(settings.scheduleBackgroundUri).thenReturn(flowOf(null))
        runBlocking {
            whenever(repository.loadSectionTimes()).thenReturn(Result.success(null))
        }
    }

    @After
    fun tearDown() {
        viewModels.cancelAll()
    }

    private fun viewModel() = viewModels.track(ScheduleViewModel(repository, settings, mock()))

    @Test
    fun unknownWeekShowsEveryCourseUnderAllWeeksWithoutDates() = runTest(testDispatcher) {
        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(term, 0)))

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(ALL_WEEKS, state.selectedWeek)
        assertTrue(state.showsAllWeeks)
        assertTrue(state.weekUnknown)
        assertNull(state.currentWeek)
        assertNull(state.currentWeekMonday)
        assertEquals(term, state.scheduleList)
        assertNull(state.error)
    }

    @Test
    fun choosingAWeekRequestsItAndAllWeeksReturnsToTheUnfilteredRequest() = runTest(testDispatcher) {
        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(term, 0)))
        whenever(repository.loadSchedule(3)).thenReturn(Result.success(ScheduleQueryResult(weekThree, 3)))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.setWeek(3)
        advanceUntilIdle()
        var state = viewModel.state.value
        assertEquals(3, state.selectedWeek)
        assertFalse(state.showsAllWeeks)
        assertTrue(state.weekUnknown)
        // An explicit week never becomes the "current" week: no dates or today highlight.
        assertNull(state.currentWeek)
        assertNull(state.currentWeekMonday)
        assertEquals(weekThree, state.scheduleList)

        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(3, viewModel.state.value.selectedWeek)

        viewModel.setWeek(ALL_WEEKS)
        advanceUntilIdle()
        state = viewModel.state.value
        assertEquals(ALL_WEEKS, state.selectedWeek)
        assertTrue(state.weekUnknown)
        assertEquals(term, state.scheduleList)

        val order = inOrder(repository)
        order.verify(repository).loadSchedule(null)
        order.verify(repository, times(2)).loadSchedule(3)
        order.verify(repository).loadSchedule(null)
    }

    @Test
    fun refreshInAllWeeksAsksWithoutAWeekAgain() = runTest(testDispatcher) {
        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(term, 0)))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.refresh()
        advanceUntilIdle()
        verify(repository, times(2)).loadSchedule(null)
        verify(repository, never()).loadSchedule(any<Int>())
        assertEquals(ALL_WEEKS, viewModel.state.value.selectedWeek)
    }

    @Test
    fun anExplicitWeekAnsweredWithZeroKeepsTheRequestedWeek() = runTest(testDispatcher) {
        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(term, 0)))
        whenever(repository.loadSchedule(5)).thenReturn(Result.success(ScheduleQueryResult(emptyList(), 0)))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.setWeek(5)
        advanceUntilIdle()
        assertEquals(5, viewModel.state.value.selectedWeek)
        assertTrue(viewModel.state.value.weekUnknown)
    }

    @Test
    fun knownServerWeekKeepsTheOriginalRequestsAndState() = runTest(testDispatcher) {
        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(weekThree, 12)))
        whenever(repository.loadSchedule(1)).thenReturn(Result.success(ScheduleQueryResult(emptyList(), 1)))
        whenever(repository.loadSchedule(20)).thenReturn(Result.success(ScheduleQueryResult(emptyList(), 20)))
        val viewModel = viewModel()
        advanceUntilIdle()

        var state = viewModel.state.value
        assertEquals(12, state.selectedWeek)
        assertEquals(12, state.currentWeek)
        assertNotNull(state.currentWeekMonday)
        assertFalse(state.weekUnknown)
        assertFalse(state.showsAllWeeks)

        // Without an unknown week there is no "All weeks": 0 clamps to week 1 exactly as before.
        viewModel.setWeek(ALL_WEEKS)
        advanceUntilIdle()
        state = viewModel.state.value
        assertEquals(1, state.selectedWeek)
        assertFalse(state.showsAllWeeks)

        viewModel.setWeek(99)
        advanceUntilIdle()
        assertEquals(20, viewModel.state.value.selectedWeek)
        assertEquals(12, viewModel.state.value.currentWeek)

        val order = inOrder(repository)
        order.verify(repository).loadSchedule(null)
        order.verify(repository).loadSchedule(1)
        order.verify(repository).loadSchedule(20)
        verify(repository, times(1)).loadSchedule(null)
    }

    @Test
    fun aLaterKnownWeekClearsTheUnknownState() = runTest(testDispatcher) {
        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(term, 0)))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.weekUnknown)

        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(weekThree, 3)))
        viewModel.refresh()
        advanceUntilIdle()
        val state = viewModel.state.value
        assertFalse(state.weekUnknown)
        assertEquals(3, state.selectedWeek)
        assertEquals(3, state.currentWeek)
        assertNotNull(state.currentWeekMonday)
    }
}
