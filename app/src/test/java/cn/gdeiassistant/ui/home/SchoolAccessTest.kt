package cn.gdeiassistant.ui.home

import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.R
import cn.gdeiassistant.data.AnnouncementRepository
import cn.gdeiassistant.data.CardRepository
import cn.gdeiassistant.data.DeliveryRepository
import cn.gdeiassistant.data.GradeRepository
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.data.MessagesRepository
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.data.ScheduleRepository
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.model.GradeQueryResult
import cn.gdeiassistant.model.SessionSchool
import cn.gdeiassistant.network.AppException
import cn.gdeiassistant.network.isSchoolFeatureDisabled
import cn.gdeiassistant.network.safeApiCall
import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.ui.grade.GradeUiState
import cn.gdeiassistant.ui.grade.GradeViewModel
import cn.gdeiassistant.ui.navigation.AppFeatureCatalog
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.navigation.supportsService
import cn.gdeiassistant.ui.schedule.ScheduleViewModel
import cn.gdeiassistant.ui.util.UiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class SchoolAccessTest {
    private val academic = SessionSchool("other", setOf("academic"))
    private val loginOnly = SessionSchool("other")
    private val dispatcher = StandardTestDispatcher()
    @get:Rule val main = MainDispatcherRule(dispatcher)
    private val views = TrackedViewModels()
    private val schedule = mock<ScheduleRepository>()
    private val card = mock<CardRepository>()
    private val today = LocalDate.of(2026, 10, 12)

    @After fun tearDown() = views.cancelAll()

    @Test
    fun filtersBothHomeListsAndDetailRoutes() {
        val routes = AppFeatureCatalog.features.map { it.route }
        val shared = setOf(
            Routes.DELIVERY, Routes.MARKETPLACE, Routes.LOST_FOUND, Routes.TOPIC,
            Routes.EXPRESS, Routes.SECRET, Routes.DATING, Routes.PHOTOGRAPH
        )
        assertTrue(routes.all(SessionSchool()::supportsService))
        assertEquals(shared, routes.filter(loginOnly::supportsService).toSet())
        assertEquals(shared + Routes.GRADE + Routes.SCHEDULE, routes.filter(academic::supportsService).toSet())
        assertEquals(listOf(Routes.SCHEDULE, Routes.GRADE), CommonServiceRoutes.filter(academic::supportsService))
        assertTrue(CommonServiceRoutes.none(loginOnly::supportsService))
        assertTrue(academic.supportsService(Routes.GRADE_DETAIL))
        assertFalse(loginOnly.supportsService(Routes.GRADE_DETAIL))
        listOf(Routes.LIBRARY_DETAIL, Routes.CHARGE, Routes.LOST, Routes.PROFILE_DELETE_ACCOUNT, "unknown")
            .forEach { assertFalse(academic.supportsService(it)) }
    }

    @Test
    fun distinguishesUncodedDisabledEnvelopeFromOtherBusinessFailures() = runTest(dispatcher) {
        val result = safeApiCall { DataJsonResult<Unit>(success = false, message = "This feature is not enabled") }
        assertTrue(result.exceptionOrNull().isSchoolFeatureDisabled())
        assertFalse(AppException("unrelated").isSchoolFeatureDisabled())
        assertFalse(AppException("该功能未启用", 500).isSchoolFeatureDisabled())
        assertFalse(AppException("该功能未启用", errorCode = "AUTH_REQUIRED").isSchoolFeatureDisabled())
    }

    @Test
    fun schoolErrorCodesTakePrecedenceOverLocalizedMessages() = runTest(dispatcher) {
        val response = DataJsonResult<GradeQueryResult>(
            success = false, message = "Feature unavailable", errorCode = "FEATURE_NOT_ENABLED"
        )
        val disabled = gradeFailure(academic, response)
        assertEquals(UiText.StringResource(R.string.school_feature_unavailable), disabled.unavailableMessage)
        assertEquals(null, disabled.error)

        val year = gradeFailure(
            academic, response.copy(message = "该功能未启用", errorCode = "ACADEMIC_YEAR_UNAVAILABLE")
        )
        assertEquals(UiText.DynamicString("该功能未启用"), year.unavailableMessage)
        assertEquals(null, year.error)
    }

    @Test
    fun academicScreensSettleWithoutOfferingRetryForDisabledFeatures() = runTest(dispatcher) {
        val grades = mock<GradeRepository>()
        val settings = mock<SettingsRepository>()
        whenever(settings.scheduleBackgroundUri).thenReturn(flowOf(null))
        val disabled = AppException("該功能未啟用")
        whenever(grades.loadGrades(null)).thenReturn(Result.failure(disabled))
        whenever(schedule.loadSectionTimes()).thenReturn(Result.success(null))
        whenever(schedule.loadSchedule(null)).thenReturn(Result.failure(disabled))
        val gradeVm = views.track(GradeViewModel(grades, mock()))
        val timetableVm = views.track(ScheduleViewModel(schedule, settings, mock()))
        advanceUntilIdle()
        assertEquals(UiText.StringResource(R.string.school_feature_unavailable), gradeVm.state.value.unavailableMessage)
        assertTrue(timetableVm.state.value.schoolUnavailable)
        assertEquals(null, gradeVm.state.value.error)
        assertEquals(null, timetableVm.state.value.error)
    }

    @Test
    fun nonDefaultGradesSettleWithoutRetryForAllCurrentYearMessages() = runTest(dispatcher) {
        listOf(
            "当前学年暂不可查询", "當前學年暫時無法查詢", "暫時查唔到今個學年嘅成績",
            "Grades are not available for the current academic year",
            "現在の学年の成績はまだ照会できません", "현재 학년의 성적은 아직 조회할 수 없습니다"
        ).forEach { message ->
            val state = gradeFailure(academic, DataJsonResult(success = false, message = message))
            assertFalse(state.isLoading)
            assertEquals(UiText.DynamicString(message), state.unavailableMessage)
            assertEquals(null, state.error)
        }
    }

    @Test
    fun defaultSchoolAndOtherGradeFailuresKeepTheNormalError() = runTest(dispatcher) {
        val response = DataJsonResult<GradeQueryResult>(success = false, message = "当前学年暂不可查询")
        listOf(
            SessionSchool() to response,
            SessionSchool() to response.copy(errorCode = "ACADEMIC_YEAR_UNAVAILABLE"),
            academic to response.copy(code = 500),
            academic to response.copy(errorCode = "AUTH_REQUIRED"),
            academic to response.copy(message = "unrelated")
        ).forEach { (school, failure) ->
            val state = gradeFailure(school, failure)
            assertEquals(null, state.unavailableMessage)
            assertEquals(UiText.DynamicString(requireNotNull(failure.message)), state.error)
        }
    }

    private suspend fun TestScope.gradeFailure(
        school: SessionSchool,
        response: DataJsonResult<GradeQueryResult>
    ): GradeUiState {
        val session = mock<SessionManager>()
        val grades = mock<GradeRepository>()
        whenever(session.currentSchool()).thenReturn(school)
        val result = safeApiCall { response }
        whenever(grades.loadGrades(null)).thenReturn(result)
        val vm = views.track(GradeViewModel(grades, session))
        advanceUntilIdle()
        verify(grades).loadGrades(null)
        verifyNoMoreInteractions(grades)
        return vm.state.value
    }

    @Test
    fun academicHomeSkipsCardAndReferenceClockAndSettlesDisabledSchedule() = runTest(dispatcher) {
        whenever(schedule.loadTodayScheduleSnapshot(today)).thenReturn(Result.failure(AppException("该功能未启用")))
        val vm = home(academic)
        advanceUntilIdle()
        vm.onHomeResumed(today)
        vm.onHomeResumed(today)
        advanceUntilIdle()
        verifyNoInteractions(card)
        verify(schedule, never()).loadSectionTimes()
        verify(schedule).loadTodayScheduleSnapshot(today)
        assertTrue(vm.state.value.scheduleUnavailable)
        assertEquals(null, vm.state.value.scheduleError)
        assertFalse(vm.state.value.isScheduleLoadingFor(today))
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun loginOnlyHomeNeverRequestsCampusData() = runTest(dispatcher) {
        val vm = home(loginOnly)
        advanceUntilIdle()
        vm.onHomeResumed(today.plusDays(1))
        advanceUntilIdle()
        verifyNoInteractions(card, schedule)
        assertFalse(vm.state.value.isLoading)
    }

    private suspend fun home(school: SessionSchool): HomeViewModel {
        val session = mock<SessionManager>()
        val announcements = mock<AnnouncementRepository>()
        val messages = mock<MessagesRepository>()
        val delivery = mock<DeliveryRepository>()
        val profile = mock<ProfileRepository>()
        whenever(session.currentSchool()).thenReturn(school)
        whenever(announcements.getAnnouncements(any())).thenReturn(Result.success(emptyList()))
        whenever(announcements.getUnreadCount()).thenReturn(Result.success(0))
        whenever(messages.getCategoryUnreadCounts()).thenReturn(Result.failure(Exception("offline")))
        whenever(messages.getUnreadCount()).thenReturn(Result.success(0))
        whenever(delivery.getMine()).thenReturn(Result.failure(Exception("offline")))
        whenever(profile.getProfile()).thenReturn(Result.failure(Exception("offline")))
        return views.track(HomeViewModel(schedule, card, announcements, messages, delivery, profile, session) { today })
    }
}
