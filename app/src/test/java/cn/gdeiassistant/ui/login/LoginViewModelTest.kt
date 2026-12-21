package cn.gdeiassistant.ui.login

import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.ui.TrackedViewModels
import android.content.Context
import cn.gdeiassistant.R
import cn.gdeiassistant.data.AuthRepository
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.data.SocialSessionCoordinator
import cn.gdeiassistant.model.CampusCredentialConsentMetadata
import cn.gdeiassistant.model.LoginSchool
import cn.gdeiassistant.model.SessionSchool
import cn.gdeiassistant.network.AppException
import cn.gdeiassistant.ui.util.UiText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import java.lang.reflect.Field
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.times
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val viewModels = TrackedViewModels()

    private val testDispatcher = StandardTestDispatcher()
    @get:Rule val mainDispatcher = MainDispatcherRule(testDispatcher)
    private lateinit var authRepository: AuthRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var socialSessionCoordinator: SocialSessionCoordinator
    private lateinit var context: Context
    private lateinit var mockModeFlow: MutableStateFlow<Boolean>

    @Before
    fun setUp() {
        authRepository = mock()
        runBlocking { whenever(authRepository.schools()).thenReturn(emptyList()) }
        settingsRepository = mock()
        socialSessionCoordinator = mock()
        context = mock()
        mockModeFlow = MutableStateFlow(false)
        setSyncMockModeEnabled(false)

        whenever(settingsRepository.isMockModeEnabled).thenReturn(mockModeFlow)
        whenever(context.getString(R.string.login_campus_credential_consent_required)).thenReturn("请先完成校园凭证授权")
        whenever(context.getString(R.string.login_error_empty)).thenReturn("请输入账号和密码")
        whenever(context.getString(R.string.service_unavailable)).thenReturn("服务暂不可用")
    }

    @After
    fun tearDown() {
        try {
            viewModels.cancelAll()
        } finally {
            setSyncMockModeEnabled(false)
        }
    }

    @Test
    fun loginBlocksSubmitWhenConsentIsRequiredButUnchecked() = runTest(testDispatcher) {
        val viewModel = viewModels.track(LoginViewModel(authRepository, settingsRepository, socialSessionCoordinator, context))
        viewModel.updateUsername("student")
        viewModel.updatePassword("password123")

        viewModel.login()
        advanceUntilIdle()

        verify(authRepository).schools()
        verifyNoMoreInteractions(authRepository)
        assertEquals(
            UiText.StringResource(R.string.login_campus_credential_consent_required),
            viewModel.uiState.value.errorMessage
        )
    }

    @Test
    fun loginSendsConsentMetadataWhenChecked() = runTest(testDispatcher) {
        whenever(authRepository.login(anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(Result.success(Unit))
        val viewModel = viewModels.track(LoginViewModel(authRepository, settingsRepository, socialSessionCoordinator, context))
        val eventDeferred = async { viewModel.events.first() }

        viewModel.updateUsername("student")
        viewModel.updatePassword("password123")
        viewModel.setCampusCredentialConsentChecked(true)
        viewModel.login()
        advanceUntilIdle()

        verify(authRepository).login(
            eq("student"),
            eq("password123"),
            eq(
                CampusCredentialConsentMetadata(
                    scene = "LOGIN",
                    policyDate = "2026-04-25",
                    effectiveDate = "2026-05-11"
                )
            ),
            eq(SessionSchool())
        )
        assertEquals(LoginEvent.NavigateToHome, eventDeferred.await())
    }

    @Test
    fun mockModeBypassesCampusCredentialConsentGate() = runTest(testDispatcher) {
        setSyncMockModeEnabled(true)
        mockModeFlow.value = true
        whenever(authRepository.login(anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(Result.success(Unit))
        val viewModel = viewModels.track(LoginViewModel(authRepository, settingsRepository, socialSessionCoordinator, context))

        viewModel.updateUsername("student")
        viewModel.updatePassword("password123")
        viewModel.login()
        advanceUntilIdle()

        verify(authRepository).login(eq("student"), eq("password123"), isNull(), eq(SessionSchool()))
    }

    @Test
    fun mockModeSwitchBlocksLoginUntilPersisted() = runTest(testDispatcher) {
        setSyncMockModeEnabled(true)
        mockModeFlow.value = true
        val viewModel = viewModels.track(LoginViewModel(authRepository, settingsRepository, socialSessionCoordinator, context))
        advanceUntilIdle()

        viewModel.updateUsername("student")
        viewModel.updatePassword("password123")
        viewModel.setMockModeEnabled(false)
        viewModel.login()

        verify(authRepository).schools()
        verifyNoMoreInteractions(authRepository)
        assertEquals(false, viewModel.uiState.value.canSubmit)
    }

    private val default = LoginSchool(SessionSchool(), "Default", false)
    private val other = LoginSchool(SessionSchool("other", setOf("academic")), "Other", true)

    @Test
    fun unavailableSchoolReloadsOnceAndRequiresAnotherChoice() = runTest(testDispatcher) {
        whenever(authRepository.schools()).thenReturn(listOf(other, default), listOf(default, other))
        whenever(authRepository.login("student", "pw", CampusCredentialConsentMetadata(), other.school))
            .thenReturn(Result.failure(AppException("unavailable", 400, "SCHOOL_NOT_AVAILABLE")))
        val vm = viewModels.track(LoginViewModel(authRepository, settingsRepository, socialSessionCoordinator, context))
        advanceUntilIdle()
        assertEquals(default, vm.uiState.value.selectedSchool)
        vm.selectSchool(other.school.id)
        vm.updateUsername("student")
        vm.updatePassword("pw")
        vm.setCampusCredentialConsentChecked(true)
        vm.login()
        advanceUntilIdle()
        verify(authRepository, times(2)).schools()
        assertEquals(true, vm.uiState.value.schoolRejected)
        assertEquals(false, vm.uiState.value.showImportHint)
        assertEquals(null, vm.uiState.value.selectedSchool)
        vm.updatePassword("pw")
        assertEquals(false, vm.uiState.value.canSubmit)
        vm.selectSchool(default.school.id)
        assertEquals(true, vm.uiState.value.canSubmit)
        assertEquals(false, vm.uiState.value.schoolRejected)
    }

    @Test
    fun importHintDependsOnSelectedSchoolAndFailureAndClearsOnChange() = runTest(testDispatcher) {
        whenever(authRepository.schools()).thenReturn(listOf(default, other))
        whenever(authRepository.login(anyOrNull(), anyOrNull(), anyOrNull(), anyOrNull())).thenReturn(
            Result.failure(AppException("busy", 503)),
            Result.failure(AppException("wrong password", 401)),
            Result.failure(AppException("throttled", 429)),
            Result.failure(AppException("busy", 503))
        )
        val vm = viewModels.track(LoginViewModel(authRepository, settingsRepository, socialSessionCoordinator, context))
        advanceUntilIdle()
        vm.setCampusCredentialConsentChecked(true)
        vm.updateUsername("student")
        vm.updatePassword("pw")
        vm.login()
        advanceUntilIdle()
        assertEquals(false, vm.uiState.value.showImportHint)
        vm.selectSchool(other.school.id)
        for (expected in listOf(false, false, true)) {
            vm.login()
            advanceUntilIdle()
            assertEquals(expected, vm.uiState.value.showImportHint)
        }
        vm.selectSchool(default.school.id)
        assertEquals(false, vm.uiState.value.showImportHint)
    }

    private fun setSyncMockModeEnabled(value: Boolean) {
        val field: Field = SettingsRepository::class.java.getDeclaredField("mockModeEnabledCache")
        field.isAccessible = true
        field.setBoolean(null, value)
    }

}
