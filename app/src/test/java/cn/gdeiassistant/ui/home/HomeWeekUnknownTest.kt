package cn.gdeiassistant.ui.home

import android.content.Context
import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.R
import cn.gdeiassistant.data.AnnouncementRepository
import cn.gdeiassistant.data.CurrentWeekUnknownException
import cn.gdeiassistant.data.CardRepository
import cn.gdeiassistant.data.DeliveryRepository
import cn.gdeiassistant.data.MessagesRepository
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.data.ScheduleRepository
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.DeliveryMineSummary
import cn.gdeiassistant.model.MessageUnreadCounts
import cn.gdeiassistant.model.Schedule
import cn.gdeiassistant.model.ScheduleQueryResult
import cn.gdeiassistant.model.SectionTimesResult
import cn.gdeiassistant.model.UserProfileSummary
import cn.gdeiassistant.network.api.ScheduleApi
import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.ui.awaitViewModelIdle
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/** The home "today" card when the server cannot tell the current week (`week: 0`). */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeWeekUnknownTest {

    private val viewModels = TrackedViewModels()
    private val testDispatcher = StandardTestDispatcher()
    @get:Rule val mainDispatcher = MainDispatcherRule(testDispatcher)
    private val monday = LocalDate.of(2026, 10, 12)
    private val requestedWeeks = mutableListOf<Int?>()
    private var serverFails = false

    private val mondayCourse = Schedule(
        id = "mon", row = 0, column = 0, scheduleLength = 2, minScheduleWeek = 1, maxScheduleWeek = 16
    )

    @After
    fun tearDown() {
        viewModels.cancelAll()
    }

    /**
     * [serverWeek] answers a request without a week; an explicit week is echoed back.
     * While [serverFails] is set the server reports a genuine error instead.
     */
    private fun repository(serverWeek: Int): ScheduleRepository {
        val api = object : ScheduleApi {
            override suspend fun querySchedule(token: String, week: Int?): DataJsonResult<ScheduleQueryResult> {
                requestedWeeks += week
                if (serverFails) return DataJsonResult(success = false, code = 500, message = "server busy")
                return DataJsonResult(success = true, code = 200, data = ScheduleQueryResult(listOf(mondayCourse), week ?: serverWeek))
            }

            override suspend fun querySectionTimes(token: String): DataJsonResult<SectionTimesResult> =
                DataJsonResult(success = false, code = 500, message = "unused")
        }
        val context: Context = mock()
        whenever(context.getString(R.string.service_unavailable)).thenReturn("service unavailable")
        val sessionManager: SessionManager = mock()
        whenever(sessionManager.currentToken()).thenReturn("token")
        return ScheduleRepository(context, api, sessionManager)
    }

    private suspend fun homeViewModel(serverWeek: Int): HomeViewModel {
        val cardRepository: CardRepository = mock()
        val announcementRepository: AnnouncementRepository = mock()
        val messagesRepository: MessagesRepository = mock()
        val deliveryRepository: DeliveryRepository = mock()
        val profileRepository: ProfileRepository = mock()
        whenever(cardRepository.getCardInfo()).thenReturn(Result.success(null))
        whenever(announcementRepository.getAnnouncements(limit = 5)).thenReturn(Result.success(emptyList()))
        whenever(announcementRepository.getUnreadCount()).thenReturn(Result.success(0))
        whenever(profileRepository.getProfile()).thenReturn(Result.success(UserProfileSummary(username = "alice")))
        whenever(messagesRepository.getCategoryUnreadCounts()).thenReturn(Result.success(MessageUnreadCounts(0, 0)))
        whenever(messagesRepository.getUnreadCount()).thenReturn(Result.success(0))
        whenever(deliveryRepository.getMine()).thenReturn(Result.success(DeliveryMineSummary(emptyList(), emptyList())))

        val viewModel = viewModels.track(
            HomeViewModel(
                repository(serverWeek), cardRepository, announcementRepository, messagesRepository,
                deliveryRepository, profileRepository, mock(), { monday }
            )
        )
        viewModel.awaitViewModelIdle()
        return viewModel
    }

    @Test
    fun unknownWeekIsATypedOutcomeRatherThanAnEmptyDay() = runTest(testDispatcher) {
        val result = repository(serverWeek = 0).loadTodayScheduleSnapshot(monday)

        assertTrue(result.exceptionOrNull() is CurrentWeekUnknownException)
        assertEquals(listOf<Int?>(null), requestedWeeks)
    }

    @Test
    fun genuineFailureIsNotReportedAsUnknownWeek() = runTest(testDispatcher) {
        serverFails = true
        val result = repository(serverWeek = 3).loadTodayScheduleSnapshot(monday)

        assertTrue(result.isFailure)
        assertFalse(result.exceptionOrNull() is CurrentWeekUnknownException)
    }

    @Test
    fun knownWeekStillSelectsTodaysCourses() = runTest(testDispatcher) {
        val snapshot = repository(serverWeek = 3).loadTodayScheduleSnapshot(monday).getOrThrow()

        assertEquals(3, snapshot.week)
        assertEquals(listOf("mon"), snapshot.courses.map { it.id })
        assertEquals(listOf<Int?>(null), requestedWeeks)
    }

    @Test
    fun homeCardShowsTheWeekUnknownNoticeWithoutErrorOrCourseCount() = runTest(testDispatcher) {
        val state = homeViewModel(serverWeek = 0).state.value

        assertFalse(state.isLoading)
        assertTrue(state.scheduleWeekUnknown)
        assertNull(state.scheduleError)
        assertEquals(HomeTodayNotice.WeekUnknown, state.todayNotice())
        assertEquals(emptyList<Schedule>(), state.todayCourses)
        assertNull(state.currentWeek)
        assertFalse(state.isScheduleCurrentFor(monday))
        assertFalse(state.isScheduleLoadingFor(monday))
        assertNull(state.greetingCourseCountFor(monday))
    }

    @Test
    fun weekUnknownActionOpensTheScheduleInsteadOfRetrying() = runTest(testDispatcher) {
        val notice = homeViewModel(serverWeek = 0).state.value.todayNotice()
        val onRetry: () -> Unit = {}
        val onOpenSchedule: () -> Unit = {}

        assertNotNull(notice)
        assertEquals(HomeTodayNoticeAction.OPEN_SCHEDULE, notice!!.action)
        assertSame(onOpenSchedule, notice.actionHandler(onRetry = onRetry, onOpenSchedule = onOpenSchedule))
    }

    @Test
    fun weekUnknownIsNotRefetchedOnSameDayResume() = runTest(testDispatcher) {
        val viewModel = homeViewModel(serverWeek = 0)
        viewModel.onHomeResumed(monday)
        viewModel.onHomeResumed(monday)
        viewModel.awaitViewModelIdle()

        assertEquals(listOf<Int?>(null), requestedWeeks)
        assertTrue(viewModel.state.value.scheduleWeekUnknown)

        viewModel.onHomeResumed(monday.plusDays(1))
        viewModel.awaitViewModelIdle()

        assertEquals(listOf<Int?>(null, null), requestedWeeks)
        assertTrue(viewModel.state.value.scheduleWeekUnknown)
    }

    @Test
    fun genuineFailureKeepsTheErrorStateWithRetry() = runTest(testDispatcher) {
        serverFails = true
        val viewModel = homeViewModel(serverWeek = 3)
        val state = viewModel.state.value
        val notice = state.todayNotice()
        val onRetry: () -> Unit = {}
        val onOpenSchedule: () -> Unit = {}

        assertFalse(state.scheduleWeekUnknown)
        assertNotNull(state.scheduleError)
        assertTrue(notice is HomeTodayNotice.Failed)
        assertEquals(state.scheduleError, (notice as HomeTodayNotice.Failed).message)
        assertEquals(HomeTodayNoticeAction.RETRY, notice.action)
        assertSame(onRetry, notice.actionHandler(onRetry = onRetry, onOpenSchedule = onOpenSchedule))
        assertNull(state.greetingCourseCountFor(monday))

        serverFails = false
        viewModel.refresh()
        viewModel.awaitViewModelIdle()

        val recovered = viewModel.state.value
        assertNull(recovered.todayNotice())
        assertEquals(3, recovered.currentWeek)
        assertEquals(1, recovered.greetingCourseCountFor(monday))
    }

    @Test
    fun knownWeekShowsNoNotice() = runTest(testDispatcher) {
        val state = homeViewModel(serverWeek = 3).state.value

        assertNull(state.todayNotice())
        assertFalse(state.scheduleWeekUnknown)
        assertEquals(listOf("mon"), state.todayCourses.map { it.id })
        assertEquals(1, state.greetingCourseCountFor(monday))
    }
}
