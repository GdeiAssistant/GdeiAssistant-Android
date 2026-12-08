package cn.gdeiassistant.ui.secret

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.data.SecretRepository
import cn.gdeiassistant.data.mapper.SecretDisplayMapper
import cn.gdeiassistant.model.SecretPost
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SecretProfileUiState(
    val items: List<SecretPost> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val nextStart: Int = 0,
    val hasMore: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false,
    val loadMoreError: String? = null,
    val hasLoadMoreError: Boolean = false
) {
    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()

    val isLoadMoreErrorState: Boolean
        get() = hasLoadMoreError || !loadMoreError.isNullOrBlank()
}

@HiltViewModel
class SecretProfileViewModel @Inject constructor(
    private val secretRepository: SecretRepository,
    private val displayMapper: SecretDisplayMapper
) : ViewModel() {

    private val pageSize = SecretRepository.PAGE_SIZE
    private val _state = MutableStateFlow(SecretProfileUiState())
    val state: StateFlow<SecretProfileUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null
    private var loadGeneration = 0L

    init {
        refresh()
    }

    fun refresh() {
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadMoreJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = true,
                    isLoadingMore = false,
                    error = null,
                    hasError = false,
                    loadMoreError = null,
                    hasLoadMoreError = false
                )
            }
            secretRepository.getMyPostsPage(start = 0, size = pageSize)
                .map { page -> page.copy(items = displayMapper.applyPostDefaults(page.items)) }
                .onSuccess { page ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update {
                        it.copy(
                            items = page.items.distinctBy { post -> post.id },
                            isLoading = false,
                            isLoadingMore = false,
                            nextStart = page.nextStart,
                            hasMore = page.hasMore,
                            error = null,
                            hasError = false,
                            loadMoreError = null,
                            hasLoadMoreError = false
                        )
                    }
                }
                .onFailure { error ->
                    if (generation != loadGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            error = error.message,
                            hasError = true
                        )
                    }
                }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoading || current.isLoadingMore || !current.hasMore) return
        val generation = loadGeneration
        val start = current.nextStart
        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoadingMore = true,
                    loadMoreError = null,
                    hasLoadMoreError = false
                )
            }
            secretRepository.getMyPostsPage(start = start, size = pageSize)
                .map { page -> page.copy(items = displayMapper.applyPostDefaults(page.items)) }
                .onSuccess { page ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update { existing ->
                        existing.copy(
                            items = (existing.items + page.items).distinctBy { post -> post.id },
                            isLoadingMore = false,
                            nextStart = page.nextStart,
                            hasMore = page.hasMore,
                            loadMoreError = null,
                            hasLoadMoreError = false
                        )
                    }
                }
                .onFailure { error ->
                    if (generation != loadGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            isLoadingMore = false,
                            loadMoreError = error.message,
                            hasLoadMoreError = true
                        )
                    }
                }
        }
    }
}
