package cn.gdeiassistant.ui.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.BuildConfig
import cn.gdeiassistant.R
import cn.gdeiassistant.data.CampusCredentialRepository
import cn.gdeiassistant.data.SessionManager
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.data.SocialSessionCoordinator
import cn.gdeiassistant.model.CampusCredentialStatus
import cn.gdeiassistant.network.NetworkEnvironment
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileSettingsUiState(
    val isMockModeEnabled: Boolean = false,
    val canUseDemoMode: Boolean = SettingsRepository.canUseDemoMode(),
    val networkEnvironment: NetworkEnvironment = NetworkEnvironment.default(),
    val environmentBaseUrl: String = NetworkEnvironment.default().baseUrl,
    val canChangeNetworkEnvironment: Boolean = SettingsRepository.canChangeNetworkEnvironment(),
    val appVersion: String = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
    val campusCredentialStatus: CampusCredentialStatus = CampusCredentialStatus(),
    val isCampusCredentialLoading: Boolean = true,
    val isCampusCredentialActionRunning: Boolean = false,
    val isBackendTargetChanging: Boolean = false,
    val campusCredentialError: String? = null
)

sealed interface ProfileSettingsEvent {
    data class ShowMessage(val message: String) : ProfileSettingsEvent
    data object NavigateToLogin : ProfileSettingsEvent
}

@HiltViewModel
class ProfileSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val campusCredentialRepository: CampusCredentialRepository,
    private val socialSessionCoordinator: SocialSessionCoordinator,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val initialNetworkEnvironment = SettingsRepository.currentNetworkEnvironmentSync()
    private val _state = MutableStateFlow(
        ProfileSettingsUiState(
            isMockModeEnabled = SettingsRepository.isMockModeEnabledSync(),
            networkEnvironment = initialNetworkEnvironment,
            environmentBaseUrl = initialNetworkEnvironment.baseUrl
        )
    )
    val state: StateFlow<ProfileSettingsUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ProfileSettingsEvent>()
    val events: SharedFlow<ProfileSettingsEvent> = _events.asSharedFlow()
    private var campusCredentialRefreshJob: Job? = null
    private var campusCredentialRefreshSequence = 0

    // After quick auth is switched off, enabling it again needs a fresh consent, even when the
    // server still reports the old consent as active. Cleared once the server reports quick auth on.

    init {
        viewModelScope.launch {
            settingsRepository.isMockModeEnabled.collectLatest { enabled ->
                val previous = _state.value.isMockModeEnabled
                val shouldRefresh = previous != enabled &&
                    !_state.value.isBackendTargetChanging
                _state.update { it.copy(isMockModeEnabled = enabled) }
                if (shouldRefresh) {
                    refreshCampusCredentialStatus()
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.networkEnvironment.collectLatest { environment ->
                val previous = _state.value.networkEnvironment
                val shouldRefresh = previous != environment &&
                    !_state.value.isBackendTargetChanging
                _state.update {
                    it.copy(
                        networkEnvironment = environment,
                        environmentBaseUrl = environment.baseUrl
                    )
                }
                if (shouldRefresh) {
                    refreshCampusCredentialStatus()
                }
            }
        }
        refreshCampusCredentialStatus()
    }

    fun logout() {
        socialSessionCoordinator.onLogout()
        sessionManager.clearTokens()
        viewModelScope.launch { _events.emit(ProfileSettingsEvent.NavigateToLogin) }
    }

    fun setMockModeEnabled(enabled: Boolean) {
        if (!SettingsRepository.canUseDemoMode() ||
            _state.value.isBackendTargetChanging ||
            _state.value.isCampusCredentialActionRunning
        ) return
        _state.update {
            it.copy(
                isMockModeEnabled = enabled,
                isBackendTargetChanging = true,
                campusCredentialError = null
            )
        }
        viewModelScope.launch {
            runCatching { settingsRepository.setMockModeEnabled(enabled) }
                .onSuccess {
                    refreshCampusCredentialStatus()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            isMockModeEnabled = SettingsRepository.isMockModeEnabledSync(),
                            isBackendTargetChanging = false
                        )
                    }
                    _events.emit(
                        ProfileSettingsEvent.ShowMessage(
                            error.message ?: context.getString(R.string.profile_settings_toggle_failed)
                        )
                    )
                }
        }
    }

    fun setNetworkEnvironment(environment: NetworkEnvironment) {
        if (!SettingsRepository.canChangeNetworkEnvironment() ||
            _state.value.isBackendTargetChanging ||
            _state.value.isCampusCredentialActionRunning
        ) return
        _state.update {
            it.copy(
                networkEnvironment = environment,
                environmentBaseUrl = environment.baseUrl,
                isBackendTargetChanging = true,
                campusCredentialError = null
            )
        }
        viewModelScope.launch {
            runCatching { settingsRepository.setNetworkEnvironment(environment) }
                .onSuccess {
                    refreshCampusCredentialStatus()
                }
                .onFailure { error ->
                    val currentEnvironment = SettingsRepository.currentNetworkEnvironmentSync()
                    _state.update {
                        it.copy(
                            networkEnvironment = currentEnvironment,
                            environmentBaseUrl = currentEnvironment.baseUrl,
                            isBackendTargetChanging = false
                        )
                    }
                    _events.emit(
                        ProfileSettingsEvent.ShowMessage(
                            error.message ?: context.getString(R.string.profile_settings_toggle_failed)
                        )
                    )
                }
        }
    }

    fun refreshCampusCredentialStatus() {
        val refreshSequence = ++campusCredentialRefreshSequence
        campusCredentialRefreshJob?.cancel()
        campusCredentialRefreshJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isCampusCredentialLoading = true,
                    campusCredentialError = null
                )
            }
            campusCredentialRepository.getCampusCredentialStatus()
                .onSuccess { status ->
                    if (refreshSequence != campusCredentialRefreshSequence) return@launch
                    val normalized = normalizeLoadedStatus(status)
                    _state.update {
                        it.copy(
                            campusCredentialStatus = normalized,
                            isCampusCredentialLoading = false,
                            isBackendTargetChanging = false,
                            campusCredentialError = null
                        )
                    }
                }
                .onFailure { error ->
                    if (refreshSequence != campusCredentialRefreshSequence) return@launch
                    _state.update {
                        it.copy(
                            isCampusCredentialLoading = false,
                            isBackendTargetChanging = false,
                            campusCredentialError = error.message?.takeIf(String::isNotBlank)
                                ?: context.getString(R.string.load_failed)
                        )
                    }
                }
        }
    }

    fun revokeCampusCredentialConsent() {
        performCampusCredentialAction(
            action = { campusCredentialRepository.revokeCampusCredentialConsent() },
            normalize = ::normalizeRevokedStatus,
            successMessage = context.getString(R.string.profile_settings_campus_credentials_revoke_success)
        )
    }

    fun deleteCampusCredential() {
        performCampusCredentialAction(
            action = { campusCredentialRepository.deleteCampusCredential() },
            normalize = ::normalizeRevokedStatus,
            successMessage = context.getString(R.string.profile_settings_campus_credentials_delete_success)
        )
    }

    fun setQuickAuthEnabled(enabled: Boolean) {
        val currentStatus = _state.value.campusCredentialStatus
        if (enabled && (!currentStatus.hasActiveConsent || !currentStatus.hasSavedCredential)) {
            viewModelScope.launch {
                _events.emit(
                    ProfileSettingsEvent.ShowMessage(
                        context.getString(R.string.profile_settings_campus_credentials_quick_auth_disabled_subtitle)
                    )
                )
            }
            return
        }
        performCampusCredentialAction(
            action = { campusCredentialRepository.setQuickAuthEnabled(enabled) },
            // Turning quick auth off keeps the consent and saved credential the server reports;
            // only a revoke or delete clears them. Enabling is gated above on both.
            normalize = ::normalizeLoadedStatus,
            successMessage = context.getString(
                if (enabled) {
                    R.string.profile_settings_campus_credentials_quick_auth_enabled_success
                } else {
                    R.string.profile_settings_campus_credentials_quick_auth_disabled_success
                }
            )
        )
    }

    private fun normalizeLoadedStatus(status: CampusCredentialStatus): CampusCredentialStatus {
        return when {
            !status.hasActiveConsent -> normalizeRevokedStatus(status)
            !status.hasSavedCredential -> status.copy(
                quickAuthEnabled = false,
                maskedCampusAccount = null
            )
            else -> status
        }
    }

    private fun normalizeRevokedStatus(status: CampusCredentialStatus): CampusCredentialStatus {
        return status.copy(
            hasActiveConsent = false,
            hasSavedCredential = false,
            quickAuthEnabled = false,
            consentedAt = null,
            maskedCampusAccount = null
        )
    }

    private fun performCampusCredentialAction(
        action: suspend () -> Result<CampusCredentialStatus>,
        normalize: (CampusCredentialStatus) -> CampusCredentialStatus,
        successMessage: String
    ) {
        if (_state.value.isCampusCredentialActionRunning || _state.value.isBackendTargetChanging) return
        ++campusCredentialRefreshSequence
        campusCredentialRefreshJob?.cancel()
        _state.update {
            it.copy(
                isCampusCredentialActionRunning = true,
                campusCredentialError = null
            )
        }
        viewModelScope.launch {
            action()
                .onSuccess { status ->
                    ++campusCredentialRefreshSequence
                    campusCredentialRefreshJob?.cancel()
                    val confirmedStatus = normalize(status)
                    _state.update {
                        it.copy(
                            campusCredentialStatus = confirmedStatus,
                            isCampusCredentialLoading = false,
                            isCampusCredentialActionRunning = false,
                            campusCredentialError = null
                        )
                    }
                    _events.emit(ProfileSettingsEvent.ShowMessage(successMessage))
                }
                .onFailure { error ->
                    _state.update { it.copy(isCampusCredentialActionRunning = false) }
                    _events.emit(
                        ProfileSettingsEvent.ShowMessage(
                            error.message ?: context.getString(R.string.profile_settings_campus_credentials_action_failed)
                        )
                    )
                }
        }
    }
}
