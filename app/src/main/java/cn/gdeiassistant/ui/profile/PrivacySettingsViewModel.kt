package cn.gdeiassistant.ui.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.model.PrivacySettings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PrivacySettingsUiState(
    val settings: PrivacySettings = PrivacySettings(),
    /** 保存会提交全部字段，取得真实设置之前不能编辑或保存 */
    val isLoaded: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null
)

sealed interface PrivacySettingsEvent {
    data class ShowMessage(val message: String) : PrivacySettingsEvent
}

@HiltViewModel
class PrivacySettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _state = MutableStateFlow(PrivacySettingsUiState())
    val state: StateFlow<PrivacySettingsUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<PrivacySettingsEvent>()
    val events: SharedFlow<PrivacySettingsEvent> = _events.asSharedFlow()

    private var requestGeneration = 0L

    init {
        refresh()
    }

    fun refresh() {
        if (_state.value.isSaving) return
        val generation = ++requestGeneration
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            profileRepository.getPrivacySettings()
                .onSuccess { settings ->
                    if (generation != requestGeneration) return@onSuccess
                    _state.update { it.copy(settings = settings, isLoaded = true, isLoading = false, error = null) }
                }
                .onFailure { error ->
                    if (generation != requestGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message?.takeIf(String::isNotBlank) ?: context.getString(R.string.load_failed)
                        )
                    }
                }
        }
    }

    fun updateSettings(transform: (PrivacySettings) -> PrivacySettings) {
        if (!_state.value.isLoaded) return
        _state.update { current -> current.copy(settings = transform(current.settings)) }
    }

    fun save() {
        if (_state.value.isSaving || !_state.value.isLoaded) return
        val saveGeneration = ++requestGeneration
        val toSave = _state.value.settings
        _state.update { it.copy(isLoading = false, isSaving = true, error = null) }
        viewModelScope.launch {
            profileRepository.updatePrivacySettings(toSave)
                .onSuccess { settings ->
                    if (saveGeneration != requestGeneration) {
                        _state.update { it.copy(isSaving = false) }
                        return@onSuccess
                    }
                    requestGeneration += 1
                    _state.update { it.copy(settings = settings, isLoaded = true, isLoading = false, isSaving = false, error = null) }
                    _events.emit(PrivacySettingsEvent.ShowMessage(context.getString(R.string.profile_privacy_saved)))
                }
                .onFailure { error ->
                    if (saveGeneration != requestGeneration) {
                        _state.update { it.copy(isSaving = false) }
                        return@onFailure
                    }
                    _state.update { it.copy(isSaving = false, error = error.message) }
                    _events.emit(
                        PrivacySettingsEvent.ShowMessage(
                            error.message ?: context.getString(R.string.profile_privacy_save_failed)
                        )
                    )
                }
        }
    }
}
