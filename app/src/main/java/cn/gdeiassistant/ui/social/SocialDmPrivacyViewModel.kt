package cn.gdeiassistant.ui.social

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.SocialRepository
import cn.gdeiassistant.model.DmPolicy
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

data class SocialDmPrivacyUiState(
    val dmPolicy: DmPolicy = DmPolicy.MUTUAL,
    /** 取得真实设置之前不能保存，避免用默认值覆盖 */
    val isLoaded: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class SocialDmPrivacyViewModel @Inject constructor(
    private val socialRepository: SocialRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(SocialDmPrivacyUiState())
    val state: StateFlow<SocialDmPrivacyUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<SocialUiEvent>()
    val events: SharedFlow<SocialUiEvent> = _events.asSharedFlow()

    private var requestGeneration = 0L

    init {
        refresh()
    }

    fun refresh() {
        // While a save is in flight a query could read the old value; the save result decides.
        if (_state.value.isSaving) return
        val generation = ++requestGeneration
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            socialRepository.getPrivacy()
                .onSuccess { privacy ->
                    if (generation != requestGeneration) return@onSuccess
                    _state.update { it.copy(isLoaded = true, isLoading = false, dmPolicy = privacy.dmPolicy, error = null) }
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

    fun select(policy: DmPolicy) {
        if (!_state.value.isLoaded) return
        _state.update { it.copy(dmPolicy = policy) }
    }

    fun save() {
        if (_state.value.isSaving || !_state.value.isLoaded) return
        val saveGeneration = ++requestGeneration
        val policyToSave = _state.value.dmPolicy
        _state.update { it.copy(isLoading = false, isSaving = true, error = null) }
        viewModelScope.launch {
            socialRepository.updatePrivacy(policyToSave)
                .onSuccess { privacy ->
                    if (saveGeneration != requestGeneration) {
                        _state.update { it.copy(isSaving = false) }
                        return@onSuccess
                    }
                    requestGeneration += 1
                    _state.update { it.copy(isLoaded = true, isLoading = false, isSaving = false, dmPolicy = privacy.dmPolicy, error = null) }
                    _events.emit(SocialUiEvent.ShowMessage(context.getString(R.string.social_dm_privacy_saved)))
                }
                .onFailure { error ->
                    if (saveGeneration != requestGeneration) {
                        _state.update { it.copy(isSaving = false) }
                        return@onFailure
                    }
                    _state.update { it.copy(isSaving = false) }
                    _events.emit(
                        SocialUiEvent.ShowMessage(
                            error.message ?: context.getString(R.string.profile_privacy_save_failed)
                        )
                    )
                }
        }
    }
}
