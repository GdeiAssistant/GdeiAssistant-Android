package cn.gdeiassistant.ui.notice

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.AnnouncementRepository
import cn.gdeiassistant.model.AnnouncementItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NoticeDetailUiState(
    val isLoading: Boolean = false,
    val detail: AnnouncementItem? = null,
    val error: String? = null
)

@HiltViewModel
class NoticeDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val announcementRepository: AnnouncementRepository,
    private val application: Application
) : ViewModel() {

    private val noticeId = savedStateHandle.get<String>("noticeId").orEmpty()

    private val _state = MutableStateFlow(NoticeDetailUiState(isLoading = true))
    val state: StateFlow<NoticeDetailUiState> = _state.asStateFlow()

    private var requestGeneration = 0L

    init {
        refresh()
    }

    fun refresh() {
        if (noticeId.isBlank()) {
            _state.update {
                it.copy(isLoading = false, error = application.getString(R.string.notice_detail_not_found))
            }
            return
        }
        val generation = ++requestGeneration
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            announcementRepository.getAnnouncementDetail(noticeId).fold(
                onSuccess = { detail ->
                    if (generation != requestGeneration) return@fold
                    _state.update {
                        it.copy(isLoading = false, detail = detail, error = null)
                    }
                    // A failed receipt only leaves the unread count as it was.
                    announcementRepository.markAnnouncementRead(noticeId)
                },
                onFailure = { error ->
                    if (generation != requestGeneration) return@fold
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message?.takeIf(String::isNotBlank)
                                ?: application.getString(R.string.load_failed)
                        )
                    }
                }
            )
        }
    }
}
