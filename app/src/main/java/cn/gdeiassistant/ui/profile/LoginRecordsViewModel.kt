package cn.gdeiassistant.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.data.ProfileRepository
import cn.gdeiassistant.data.mapper.ProfileDisplayMapper
import cn.gdeiassistant.model.LoginRecordItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginRecordsUiState(
    val items: List<LoginRecordItem> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val hasError: Boolean = false
)

@HiltViewModel
class LoginRecordsViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val displayMapper: ProfileDisplayMapper
) : ViewModel() {

    private val _state = MutableStateFlow(LoginRecordsUiState())
    val state: StateFlow<LoginRecordsUiState> = _state.asStateFlow()

    private var requestGeneration = 0L

    init {
        refresh()
    }

    fun refresh() {
        val generation = ++requestGeneration
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, hasError = false) }
            profileRepository.getLoginRecords()
                .onSuccess { records ->
                    if (generation != requestGeneration) return@onSuccess
                    _state.update {
                        it.copy(
                            items = displayMapper.applyLoginRecordDefaults(records),
                            isLoading = false,
                            error = null,
                            hasError = false
                        )
                    }
                }
                .onFailure { error ->
                    if (generation != requestGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message,
                            hasError = true
                        )
                    }
                }
        }
    }
}
