package cn.gdeiassistant.ui.dating

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.DatingRepository
import cn.gdeiassistant.data.mapper.DatingDisplayMapper
import cn.gdeiassistant.model.DatingMyPost
import cn.gdeiassistant.model.DatingPickStatus
import cn.gdeiassistant.model.DatingReceivedPick
import cn.gdeiassistant.model.DatingSentPick
import cn.gdeiassistant.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DatingCenterTab {
    RECEIVED, SENT, POSTS
}

data class DatingUiState(
    val selectedTab: DatingCenterTab = DatingCenterTab.RECEIVED,
    val receivedItems: List<DatingReceivedPick> = emptyList(),
    val sentItems: List<DatingSentPick> = emptyList(),
    val myPosts: List<DatingMyPost> = emptyList(),
    val hasLoadedOnce: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val hasError: Boolean = false
) {
    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()

    val hasAnyContent: Boolean
        get() = hasLoadedOnce || receivedItems.isNotEmpty() || sentItems.isNotEmpty() || myPosts.isNotEmpty()
}

sealed interface DatingEvent {
    data class ShowMessage(val message: String) : DatingEvent
}

@HiltViewModel
class DatingViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val datingRepository: DatingRepository,
    private val datingDisplayMapper: DatingDisplayMapper,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _state = MutableStateFlow(
        DatingUiState(selectedTab = datingTabFrom(savedStateHandle.get<String>(Routes.DATING_CENTER_TAB)))
    )
    val state: StateFlow<DatingUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<DatingEvent>()
    val events: SharedFlow<DatingEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0L

    init {
        refresh()
    }

    fun selectTab(tab: DatingCenterTab) {
        _state.update { it.copy(selectedTab = tab) }
    }

    fun refresh() {
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, hasError = false) }
            datingRepository.getCenterData()
                .onSuccess { (received, sent, posts) ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update {
                        it.copy(
                            receivedItems = datingDisplayMapper.applyReceivedPickDefaults(received),
                            sentItems = datingDisplayMapper.applySentPickDefaults(sent),
                            myPosts = datingDisplayMapper.applyMyPostDefaults(posts),
                            hasLoadedOnce = true,
                            isLoading = false,
                            error = null,
                            hasError = false
                        )
                    }
                }
                .onFailure { error ->
                    if (generation != loadGeneration) return@onFailure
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

    fun updatePickState(id: String, state: DatingPickStatus) {
        viewModelScope.launch {
            datingRepository.updatePickState(id, state)
                .onSuccess {
                    _events.emit(
                        DatingEvent.ShowMessage(
                            if (state == DatingPickStatus.ACCEPTED) {
                                context.getString(R.string.dating_toast_accepted)
                            } else {
                                context.getString(R.string.dating_toast_rejected)
                            }
                        )
                    )
                    refresh()
                }
                .onFailure { _ ->
                    _events.emit(
                        DatingEvent.ShowMessage(context.getString(R.string.dating_toast_failed))
                    )
                }
        }
    }

    fun hideProfile(id: String) {
        viewModelScope.launch {
            datingRepository.hideProfile(id)
                .onSuccess {
                    _events.emit(DatingEvent.ShowMessage(context.getString(R.string.dating_toast_hidden)))
                    refresh()
                }
                .onFailure { _ ->
                    _events.emit(
                        DatingEvent.ShowMessage(context.getString(R.string.dating_toast_hide_failed))
                    )
                }
        }
    }

    private fun datingTabFrom(rawValue: String?): DatingCenterTab {
        return when (rawValue?.trim()?.lowercase()) {
            "sent" -> DatingCenterTab.SENT
            "posts", "published" -> DatingCenterTab.POSTS
            else -> DatingCenterTab.RECEIVED
        }
    }
}
