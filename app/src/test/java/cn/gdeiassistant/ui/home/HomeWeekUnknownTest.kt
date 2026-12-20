package cn.gdeiassistant.ui.home

import android.content.Context
import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.R
import cn.gdeiassistant.data.AnnouncementRepository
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
import org.junit.Assert.assertNull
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

    private val mondayCourse = Schedule(
        id = "mon", row = 0, column = 0, scheduleLength = 2, minScheduleWeek = 1, maxScheduleWeek = 16
    )

    @After
    fun tearDown() {
        viewModels.cancelAll()
    }

    /** [serverWeek] answers a request without a week; an explicit week is echoed back. */
    private fun repository(serverWeek: Int): ScheduleRepository {
        val api = object : ScheduleApi {
            override suspend fun querySchedule(token: String, week: Int?): DataJsonResult<ScheduleQueryResult> {
                requestedWeeks += week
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

    @Test
    fun unknownWeekIsUnavailableRatherThanAnEmptyDay() = runTest(testDispatcher) {
        val result = repository(serverWeek = 0).loadTodayScheduleSnapshot(monday)

        assertTrue(result.isFailure)
        assertEquals("service unavailable", result.exceptionOrNull()?.message)
        assertEquals(listOf<Int?>(null), requestedWeeks)
    }

    @Test
    fun knownWeekStillSelectsTodaysCourses() = runTest(testDispatcher) {
        val snapshot = repository(serverWeek = 3).loadTodayScheduleSnapshot(monday).getOrThrow()

        assertEquals(3, snapshot.week)
        assertEquals(listOf("mon"), snapshot.courses.map { it.id })
        assertEquals(listOf<Int?>(null), requestedWeeks)
    }

    @Test
    fun homeCardShowsTheUnavailableStateAndNoCourseCount() = runTest(testDispatcher) {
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
                repository(serverWeek = 0), cardRepository, announcementRepository, messagesRepository,
                deliveryRepository, profileRepository, mock(), { monday }
            )
        )
        viewModel.awaitViewModelIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertEquals("service unavailable", state.scheduleError)
        assertEquals(emptyList<Schedule>(), state.todayCourses)
        assertNull(state.currentWeek)
        assertFalse(state.isScheduleCurrentFor(monday))
        assertNull(state.greetingCourseCountFor(monday))
    }
}
