package cn.gdeiassistant.ui.profile

import android.content.Context
import cn.gdeiassistant.MainDispatcherRule
import cn.gdeiassistant.R
import cn.gdeiassistant.data.CampusCredentialRepository
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.data.SocialSessionCoordinator
import cn.gdeiassistant.model.CampusCredentialStatus
import cn.gdeiassistant.model.DataJsonResult
import cn.gdeiassistant.network.NetworkEnvironment
import cn.gdeiassistant.network.api.CampusCredentialApi
import cn.gdeiassistant.network.api.CampusCredentialConsentRequest
import cn.gdeiassistant.network.api.CampusCredentialQuickAuthRequest
import cn.gdeiassistant.network.api.CampusCredentialStatusDto
import cn.gdeiassistant.ui.TrackedViewModels
import cn.gdeiassistant.ui.awaitViewModelJobsExcept
import cn.gdeiassistant.ui.cancelViewModelScope
import cn.gdeiassistant.ui.snapshotViewModelJobs
import java.lang.reflect.Field
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    @get:Rule val mainDispatcher = MainDispatcherRule(testDispatcher)
    private val viewModels = TrackedViewModels()
    private lateinit var context: Context
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var campusCredentialRepository: CampusCredentialRepository
    private val socialSessionCoordinator: SocialSessionCoordinator = mock()
    private val sessionManager: SessionManager = mock()
    private lateinit var mockModeFlow: MutableStateFlow<Boolean>
    private lateinit var networkEnvironmentFlow: MutableStateFlow<NetworkEnvironment>

    private val defaultStatus = CampusCredentialStatus(
        hasActiveConsent = true,
        hasSavedCredential = true,
        quickAuthEnabled = true,
        consentedAt = "2026-04-26 10:32:15",
        maskedCampusAccount = "20****46"
    )

    @Before
    fun setUp() {
        context = mock()
        settingsRepository = mock()
        campusCredentialRepository = mock()
        mockModeFlow = MutableStateFlow(false)
        networkEnvironmentFlow = MutableStateFlow(NetworkEnvironment.STAGING)
        setSyncMockModeEnabled(false)
        setSyncNetworkEnvironment(NetworkEnvironment.STAGING)

        whenever(settingsRepository.isMockModeEnabled).thenReturn(mockModeFlow)
        whenever(settingsRepository.networkEnvironment).thenReturn(networkEnvironmentFlow)
        runBlocking {
            whenever(campusCredentialRepository.getCampusCredentialStatus()).thenReturn(Result.success(defaultStatus))
            whenever(campusCredentialRepository.revokeCampusCredentialConsent()).thenReturn(
                Result.success(defaultStatus.copy(hasActiveConsent = false, hasSavedCredential = false, quickAuthEnabled = false))
            )
            whenever(campusCredentialRepository.deleteCampusCredential()).thenReturn(
                Result.success(defaultStatus.copy(hasActiveConsent = false, hasSavedCredential = false, quickAuthEnabled = false))
            )
            whenever(campusCredentialRepository.setQuickAuthEnabled(true)).thenReturn(
                Result.failure(IllegalStateException("Missing active consent"))
            )
            whenever(campusCredentialRepository.setQuickAuthEnabled(false)).thenReturn(
                Result.success(defaultStatus.copy(quickAuthEnabled = false))
            )
        }
        whenever(context.getString(R.string.profile_settings_toggle_failed)).thenReturn("切换失败")
        whenever(context.getString(R.string.profile_settings_campus_credentials_revoke_success)).thenReturn("授权已撤回")
        whenever(context.getString(R.string.profile_settings_campus_credentials_delete_success)).thenReturn("凭证已删除")
        whenever(context.getString(R.string.profile_settings_campus_credentials_quick_auth_enabled_success)).thenReturn("快速认证已开启")
        whenever(context.getString(R.string.profile_settings_campus_credentials_quick_auth_disabled_success)).thenReturn("快速认证已关闭")
        whenever(context.getString(R.string.profile_settings_campus_credentials_action_failed)).thenReturn("操作失败")
        whenever(context.getString(R.string.profile_settings_campus_credentials_quick_auth_disabled_subtitle)).thenReturn("请先完成授权")
        whenever(context.getString(R.string.load_failed)).thenReturn("加载失败")
    }

    private fun trackViewModel(viewModel: ProfileSettingsViewModel): ProfileSettingsViewModel {
        return viewModels.track(viewModel)
    }

    @After
    fun tearDown() {
        // The view model collects long-lived flows; stop them before Main goes away.
        try {
            viewModels.cancelAll()
        } finally {
            setSyncMockModeEnabled(false)
            setSyncNetworkEnvironment(NetworkEnvironment.default())
        }
    }

    @Test
    fun logoutClearsTheSessionAndOpensLogin() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        val event = async { viewModel.events.first() }
        advanceUntilIdle()
        viewModel.logout()
        advanceUntilIdle()
        assertEquals(ProfileSettingsEvent.NavigateToLogin, event.await())
        verify(socialSessionCoordinator).onLogout()
        verify(sessionManager).clearTokens()
    }

    @Test
    fun stateTracksFlowsAndLoadsCampusCredentialStatus() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        advanceUntilIdle()

        assertEquals(false, viewModel.state.value.isMockModeEnabled)
        assertEquals(NetworkEnvironment.STAGING, viewModel.state.value.networkEnvironment)
        assertEquals(NetworkEnvironment.STAGING.baseUrl, viewModel.state.value.environmentBaseUrl)
        assertEquals(defaultStatus, viewModel.state.value.campusCredentialStatus)
        assertEquals(false, viewModel.state.value.isCampusCredentialLoading)

        mockModeFlow.value = true
        networkEnvironmentFlow.value = NetworkEnvironment.DEV
        advanceUntilIdle()

        assertEquals(true, viewModel.state.value.isMockModeEnabled)
        assertEquals(NetworkEnvironment.DEV, viewModel.state.value.networkEnvironment)
        assertEquals(NetworkEnvironment.DEV.baseUrl, viewModel.state.value.environmentBaseUrl)
    }

    @Test
    fun refreshesCampusCredentialStatusWhenBackendTargetFlowsChange() = runTest(testDispatcher) {
        trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        advanceUntilIdle()

        mockModeFlow.value = true
        advanceUntilIdle()
        networkEnvironmentFlow.value = NetworkEnvironment.DEV
        advanceUntilIdle()

        verify(campusCredentialRepository, times(3)).getCampusCredentialStatus()
    }

    @Test
    fun setNetworkEnvironmentDelegatesToRepository() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))

        viewModel.setNetworkEnvironment(NetworkEnvironment.PROD)
        advanceUntilIdle()

        verify(settingsRepository).setNetworkEnvironment(NetworkEnvironment.PROD)
    }

    @Test
    fun backendTargetChangeBlocksCampusCredentialActionsUntilPersisted() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        advanceUntilIdle()

        viewModel.setMockModeEnabled(true)
        viewModel.revokeCampusCredentialConsent()
        advanceUntilIdle()

        verify(campusCredentialRepository, never()).revokeCampusCredentialConsent()
    }

    @Test
    fun campusCredentialActionBlocksBackendTargetChangesUntilFinished() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        advanceUntilIdle()

        viewModel.revokeCampusCredentialConsent()
        viewModel.setMockModeEnabled(true)
        viewModel.setNetworkEnvironment(NetworkEnvironment.PROD)
        advanceUntilIdle()

        verify(settingsRepository, never()).setMockModeEnabled(true)
        verify(settingsRepository, never()).setNetworkEnvironment(NetworkEnvironment.PROD)
    }

    @Test
    fun setNetworkEnvironmentEmitsReadableFailureMessage() = runTest(testDispatcher) {
        doThrow(IllegalStateException("保存失败")).whenever(settingsRepository).setNetworkEnvironment(NetworkEnvironment.DEV)
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        val eventDeferred = async { viewModel.events.first() }

        viewModel.setNetworkEnvironment(NetworkEnvironment.DEV)
        advanceUntilIdle()

        assertEquals(ProfileSettingsEvent.ShowMessage("保存失败"), eventDeferred.await())
    }

    @Test
    fun revokeConsentUpdatesStatusAndShowsMessage() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        advanceUntilIdle()
        val eventDeferred = async { viewModel.events.first() }

        viewModel.revokeCampusCredentialConsent()
        advanceUntilIdle()

        assertEquals(false, viewModel.state.value.campusCredentialStatus.hasActiveConsent)
        assertEquals(false, viewModel.state.value.campusCredentialStatus.quickAuthEnabled)
        assertEquals(ProfileSettingsEvent.ShowMessage("授权已撤回"), eventDeferred.await())
    }

    @Test
    fun deleteCredentialUpdatesStatusAndShowsMessage() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        advanceUntilIdle()
        val eventDeferred = async { viewModel.events.first() }

        viewModel.deleteCampusCredential()
        advanceUntilIdle()

        assertEquals(false, viewModel.state.value.campusCredentialStatus.hasSavedCredential)
        assertEquals(ProfileSettingsEvent.ShowMessage("凭证已删除"), eventDeferred.await())
    }


    @Test
    fun quickAuthDisableSuccessUpdatesStatusAndShowsMessage() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        advanceUntilIdle()
        val eventDeferred = async { viewModel.events.first() }

        viewModel.setQuickAuthEnabled(false)
        advanceUntilIdle()

        assertEquals(false, viewModel.state.value.campusCredentialStatus.quickAuthEnabled)
        assertEquals(ProfileSettingsEvent.ShowMessage("快速认证已关闭"), eventDeferred.await())
    }

    @Test
    fun quickAuthOffKeepsConsentAndCredentialButEnablingStillNeedsActiveConsent() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        val baseline = viewModel.snapshotViewModelJobs()
        advanceUntilIdle()
        val before = viewModel.state.value.campusCredentialStatus

        // Turning quick auth off is a preference change, not a revoke: consent and the saved
        // credential the server reports stay visible.
        viewModel.setQuickAuthEnabled(false)
        advanceUntilIdle()
        val afterOff = viewModel.state.value.campusCredentialStatus
        assertFalse(afterOff.quickAuthEnabled)
        assertEquals(before.hasActiveConsent, afterOff.hasActiveConsent)
        assertEquals(before.maskedCampusAccount, afterOff.maskedCampusAccount)
        // A saved credential left cleared here would make re-enabling impossible.
        assertTrue(afterOff.hasSavedCredential)

        // With active consent and a saved credential, enabling again sends the request.
        whenever(campusCredentialRepository.setQuickAuthEnabled(true)).thenReturn(Result.success(defaultStatus))
        viewModel.setQuickAuthEnabled(true)
        advanceUntilIdle()
        verify(campusCredentialRepository, times(1)).setQuickAuthEnabled(true)
        assertTrue(viewModel.state.value.campusCredentialStatus.quickAuthEnabled)

        // Once the server reports no active consent, enabling is refused without a request.
        whenever(campusCredentialRepository.getCampusCredentialStatus()).thenReturn(
            Result.success(defaultStatus.copy(hasActiveConsent = false, quickAuthEnabled = false))
        )
        viewModel.refreshCampusCredentialStatus()
        advanceUntilIdle()
        val eventDeferred = async { viewModel.events.first() }
        viewModel.setQuickAuthEnabled(true)
        advanceUntilIdle()
        assertEquals(ProfileSettingsEvent.ShowMessage("请先完成授权"), eventDeferred.await())
        // Still only the one request from the allowed re-enable above.
        verify(campusCredentialRepository, times(1)).setQuickAuthEnabled(true)
        viewModel.awaitViewModelJobsExcept(baseline)
        viewModel.cancelViewModelScope()
    }

    @Test
    fun quickAuthFailureUsesBackendMessage() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        advanceUntilIdle()
        val eventDeferred = async { viewModel.events.first() }

        viewModel.setQuickAuthEnabled(true)
        advanceUntilIdle()

        assertEquals(ProfileSettingsEvent.ShowMessage("Missing active consent"), eventDeferred.await())
        assertTrue(!viewModel.state.value.isCampusCredentialActionRunning)
    }

    @Test
    fun revokeAndDeleteClearMaskedAccountAndConsentedAtAndBlockQuickAuthReEnable() = runTest(testDispatcher) {
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, campusCredentialRepository, socialSessionCoordinator, sessionManager))
        advanceUntilIdle()

        viewModel.revokeCampusCredentialConsent()
        advanceUntilIdle()

        val revoked = viewModel.state.value.campusCredentialStatus
        assertFalse(revoked.hasActiveConsent)
        assertFalse(revoked.hasSavedCredential)
        assertFalse(revoked.quickAuthEnabled)
        assertNull(revoked.maskedCampusAccount)
        assertNull(revoked.consentedAt)

        // Failed refresh after revoke must NEVER restore authorized state.
        whenever(campusCredentialRepository.getCampusCredentialStatus()).thenReturn(
            Result.failure(IllegalStateException("refresh failed"))
        )
        viewModel.refreshCampusCredentialStatus()
        advanceUntilIdle()
        assertFalse(viewModel.state.value.campusCredentialStatus.hasActiveConsent)
        assertNull(viewModel.state.value.campusCredentialStatus.maskedCampusAccount)
        assertEquals("refresh failed", viewModel.state.value.campusCredentialError)

        // Re-enabling quick auth without consent is blocked locally without calling repository.
        val eventDeferred = async { viewModel.events.first() }
        viewModel.setQuickAuthEnabled(true)
        advanceUntilIdle()
        assertEquals(ProfileSettingsEvent.ShowMessage("请先完成授权"), eventDeferred.await())
        verify(campusCredentialRepository, never()).setQuickAuthEnabled(true)
    }

    @Test
    fun inFlightRefreshCannotRestoreAuthorizedStateAfterRevoke() = runTest {
        val statusCalls = AtomicInteger(0)
        val staleRefreshStarted = CompletableDeferred<Unit>()
        val staleRefreshGate = CompletableDeferred<Unit>()
        val authorizedDto = CampusCredentialStatusDto(
            hasActiveConsent = true,
            hasSavedCredential = true,
            quickAuthEnabled = true,
            consentedAt = "2026-04-26 10:32:15",
            maskedCampusAccount = "20****46"
        )
        val fakeApi = object : CampusCredentialApi {
            override suspend fun getStatus(): DataJsonResult<CampusCredentialStatusDto> =
                when (statusCalls.incrementAndGet()) {
                    1 -> DataJsonResult(success = true, code = 200, data = authorizedDto)
                    else -> {
                        staleRefreshStarted.complete(Unit)
                        staleRefreshGate.await()
                        DataJsonResult(success = true, code = 200, data = authorizedDto)
                    }
                }

            override suspend fun recordConsent(body: CampusCredentialConsentRequest): DataJsonResult<CampusCredentialStatusDto> =
                DataJsonResult(success = true, code = 200, data = authorizedDto)

            override suspend fun revokeConsent(): DataJsonResult<CampusCredentialStatusDto> =
                DataJsonResult(
                    success = true,
                    code = 200,
                    data = CampusCredentialStatusDto(
                        hasActiveConsent = false,
                        hasSavedCredential = false,
                        quickAuthEnabled = false,
                        consentedAt = "2026-04-26 10:32:15",
                        maskedCampusAccount = "20****46"
                    )
                )

            override suspend fun deleteCredential(): DataJsonResult<CampusCredentialStatusDto> = revokeConsent()

            override suspend fun updateQuickAuth(body: CampusCredentialQuickAuthRequest): DataJsonResult<CampusCredentialStatusDto> =
                DataJsonResult(success = true, code = 200, data = authorizedDto.copy(quickAuthEnabled = body.enabled))
        }
        val viewModel = trackViewModel(ProfileSettingsViewModel(context, settingsRepository, CampusCredentialRepository(fakeApi), socialSessionCoordinator, sessionManager))
        try {
            viewModel.state.first { !it.isCampusCredentialLoading && it.campusCredentialStatus.hasActiveConsent }
            val persistentJobs = viewModel.snapshotViewModelJobs()

            // Start an in-flight refresh that will resolve with stale authorized status.
            viewModel.refreshCampusCredentialStatus()
            staleRefreshStarted.await()

            // Revoke consent while that refresh is in flight.
            viewModel.revokeCampusCredentialConsent()
            viewModel.state.first { !it.isCampusCredentialActionRunning && !it.campusCredentialStatus.hasActiveConsent }

            // Release the stale refresh: it must NOT restore authorized state!
            staleRefreshGate.complete(Unit)
            viewModel.awaitViewModelJobsExcept(persistentJobs)
            assertFalse(viewModel.state.value.campusCredentialStatus.hasActiveConsent)
            assertFalse(viewModel.state.value.campusCredentialStatus.hasSavedCredential)
            assertFalse(viewModel.state.value.campusCredentialStatus.quickAuthEnabled)
            assertNull(viewModel.state.value.campusCredentialStatus.maskedCampusAccount)
            assertNull(viewModel.state.value.campusCredentialStatus.consentedAt)
            assertNotNull(viewModel.state.value.campusCredentialStatus)
        } finally {
            viewModel.cancelViewModelScope()
        }
    }

    private fun setSyncMockModeEnabled(value: Boolean) {
        val field: Field = SettingsRepository::class.java.getDeclaredField("mockModeEnabledCache")
        field.isAccessible = true
        field.setBoolean(null, value)
    }

    private fun setSyncNetworkEnvironment(environment: NetworkEnvironment) {
        val field: Field = SettingsRepository::class.java.getDeclaredField("networkEnvironmentCache")
        field.isAccessible = true
        field.set(null, environment)
    }
}
