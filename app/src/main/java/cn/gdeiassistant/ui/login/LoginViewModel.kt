package cn.gdeiassistant.ui.login

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.AuthRepository
import cn.gdeiassistant.data.SettingsRepository
import cn.gdeiassistant.data.SocialSessionCoordinator
import cn.gdeiassistant.model.CampusCredentialConsentMetadata
import cn.gdeiassistant.model.SessionSchool
import cn.gdeiassistant.network.AppException
import cn.gdeiassistant.ui.util.UiText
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

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
    private val socialSessionCoordinator: SocialSessionCoordinator,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LoginUiState(
            isMockModeEnabled = SettingsRepository.isMockModeEnabledSync(),
            canUseDemoMode = SettingsRepository.canUseDemoMode()
        )
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<LoginEvent>()
    val events: SharedFlow<LoginEvent> = _events.asSharedFlow()

    private var catalogueJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.isMockModeEnabled.collectLatest { enabled ->
                val state = _uiState.value
                if (state.isMockModeUpdating) return@collectLatest
                if (state.isMockModeEnabled != enabled) {
                    _uiState.update { it.withDataSource(enabled) }
                    loadSchools()
                } else if (catalogueJob == null) {
                    loadSchools()
                }
            }
        }
    }

    private fun loadSchools() {
        catalogueJob?.cancel()
        catalogueJob = viewModelScope.launch {
            val list = authRepository.schools()
            _uiState.update { it.withCatalogue(list) }
        }
    }

    fun selectSchool(id: String) {
        _uiState.update { state ->
            if (state.isLoading || !state.showSchoolPicker || state.schools.none { it.school.id == id }) state
            else state.copy(selectedId = id, schoolRejected = false, errorMessage = null, showImportHint = false)
        }
    }

    fun updateUsername(value: String) {
        _uiState.update { it.copy(username = value, showImportHint = false, errorMessage = null) }
    }

    fun updatePassword(value: String) {
        _uiState.update { it.copy(password = value, showImportHint = false, errorMessage = null) }
    }

    fun setCampusCredentialConsentChecked(checked: Boolean) {
        _uiState.update {
            it.copy(
                isCampusCredentialConsentChecked = checked,
                showImportHint = false,
                errorMessage = null
            )
        }
    }

    fun setMockModeEnabled(enabled: Boolean) {
        if (!SettingsRepository.canUseDemoMode() || _uiState.value.isLoading || _uiState.value.isMockModeUpdating) return
        catalogueJob?.cancel()
        _uiState.update { it.withDataSource(enabled).copy(isMockModeUpdating = true) }
        viewModelScope.launch {
            runCatching { settingsRepository.setMockModeEnabled(enabled) }
                .onSuccess {
                    _uiState.update { it.copy(isMockModeUpdating = false) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isMockModeEnabled = SettingsRepository.isMockModeEnabledSync(),
                            isMockModeUpdating = false,
                            errorMessage = UiText.DynamicString(
                                error.message ?: context.getString(R.string.service_unavailable)
                            )
                        )
                    }
                }
            loadSchools()
        }
    }

    fun login() {
        val state = _uiState.value
        if (state.isLoading) return
        if (state.isMockModeUpdating || (state.showSchoolPicker && state.selectedSchool == null)) return
        if (state.username.isBlank() || state.password.isBlank()) {
            _uiState.update { it.copy(errorMessage = UiText.StringResource(R.string.login_error_empty)) }
            return
        }
        if (state.requiresCampusCredentialConsent && !state.isCampusCredentialConsentChecked) {
            _uiState.update {
                it.copy(errorMessage = UiText.StringResource(R.string.login_campus_credential_consent_required))
            }
            return
        }

        val consentMetadata = if (state.requiresCampusCredentialConsent) {
            CampusCredentialConsentMetadata()
        } else {
            null
        }

        val selected = state.selectedSchool
        _uiState.update { it.copy(isLoading = true, errorMessage = null, showImportHint = false, schoolRejected = false) }
        viewModelScope.launch {
            authRepository.login(
                username = state.username.trim(),
                password = state.password,
                school = selected?.school ?: SessionSchool(),
                consentMetadata = consentMetadata
            ).onSuccess {
                socialSessionCoordinator.onLoginSuccess()
                _uiState.update { it.copy(isLoading = false) }
                _events.emit(LoginEvent.NavigateToHome)
            }.onFailure { error ->
                if ((error as? AppException)?.errorCode == "SCHOOL_NOT_AVAILABLE") {
                    catalogueJob?.cancel()
                    val list = authRepository.schools()
                    _uiState.update {
                        val refreshed = it.copy(schoolRejected = true, selectedId = null).withCatalogue(list)
                        // A single-school fallback has no picker to confirm the switch.
                        refreshed.copy(isLoading = false, password = if (refreshed.showSchoolPicker) it.password else "")
                    }
                    return@onFailure
                }
                val message = error.message
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        showImportHint = selected?.experimental == true && error.isLoginServiceFailure(),
                        errorMessage = if (message.isNullOrBlank()) {
                            UiText.StringResource(R.string.service_unavailable)
                        } else {
                            UiText.DynamicString(message)
                        }
                    )
                }
            }
        }
    }
}
