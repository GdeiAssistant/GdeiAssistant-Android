package cn.gdeiassistant.ui.schedule

import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.data.ScheduleRepository
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.model.ScheduleQueryResult
import cn.gdeiassistant.model.SectionPeriodTime
import cn.gdeiassistant.model.SectionTimesCampus
import cn.gdeiassistant.model.SectionTimesResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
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

    private val viewModels = TrackedViewModels()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: ScheduleRepository
    private lateinit var settings: SettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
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
        Dispatchers.resetMain()
    }

    @Test
    fun opensTheWeekReturnedByTheServerAndKeepsItAsCurrent() = runTest(testDispatcher) {
        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(emptyList(), 12)))
        whenever(repository.loadSchedule(3)).thenReturn(Result.success(ScheduleQueryResult(emptyList(), 3)))

        val viewModel = viewModels.track(ScheduleViewModel(repository, settings, mock()))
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
        val viewModel = viewModels.track(ScheduleViewModel(repository, settings, mock()))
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

    @Test
    fun loadsSectionTimesAlongsideScheduleWhenAvailable() = runTest(testDispatcher) {
        val seedTimes = SectionTimesResult(
            version = "2026.12.07",
            defaultCampus = "haizhu",
            campuses = listOf(
                SectionTimesCampus(
                    id = "haizhu",
                    name = "海珠校区",
                    periods = listOf(SectionPeriodTime(1, "08:30", "09:10"))
                )
            )
        )
        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(emptyList(), 4)))
        whenever(repository.loadSectionTimes()).thenReturn(Result.success(seedTimes))

        val viewModel = viewModels.track(ScheduleViewModel(repository, settings, mock()))
        advanceUntilIdle()
        assertEquals(seedTimes, viewModel.state.value.sectionTimes)
        assertEquals(4, viewModel.state.value.selectedWeek)
    }

    @Test
    fun ensureSectionTimesLoadedRetriesAfterInitialFailureAndSkipsOnceLoaded() = runTest(testDispatcher) {
        val seedTimes = SectionTimesResult(
            version = "2026.12.07",
            defaultCampus = "haizhu",
            campuses = listOf(
                SectionTimesCampus(
                    id = "haizhu",
                    name = "海珠校区",
                    periods = listOf(SectionPeriodTime(1, "08:30", "09:10"))
                )
            )
        )
        whenever(repository.loadSchedule(null)).thenReturn(Result.success(ScheduleQueryResult(emptyList(), 4)))
        whenever(repository.loadSectionTimes()).thenReturn(Result.failure(IllegalStateException("offline")))

        val viewModel = viewModels.track(ScheduleViewModel(repository, settings, mock()))
        advanceUntilIdle()
        assertNull(viewModel.state.value.sectionTimes)

        whenever(repository.loadSectionTimes()).thenReturn(Result.success(seedTimes))
        viewModel.ensureSectionTimesLoaded()
        advanceUntilIdle()
        assertEquals(seedTimes, viewModel.state.value.sectionTimes)

        viewModel.ensureSectionTimesLoaded()
        advanceUntilIdle()
        verify(repository, times(2)).loadSectionTimes()
    }
}
