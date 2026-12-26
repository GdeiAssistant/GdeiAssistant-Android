package cn.gdeiassistant.ui.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.data.ReportModule
import cn.gdeiassistant.data.ReportReason
import cn.gdeiassistant.data.ReportRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ReportState {
    data object Idle : ReportState
    data object Sending : ReportState
    data object Sent : ReportState
    data class Failed(val message: String?) : ReportState
}

@HiltViewModel
class ReportViewModel @Inject constructor(private val repository: ReportRepository) : ViewModel() {

    private val _state = MutableStateFlow<ReportState>(ReportState.Idle)
    val state: StateFlow<ReportState> = _state.asStateFlow()

    fun send(module: ReportModule, targetId: String, reason: ReportReason, detail: String) {
        if (_state.value == ReportState.Sending) return
        _state.value = ReportState.Sending
        viewModelScope.launch {
            _state.value = repository.report(module, targetId, reason, detail).fold(
                onSuccess = { ReportState.Sent },
                onFailure = { ReportState.Failed(it.message?.takeIf(String::isNotBlank)) }
            )
        }
    }

    fun reset() {
        _state.value = ReportState.Idle
    }
}
