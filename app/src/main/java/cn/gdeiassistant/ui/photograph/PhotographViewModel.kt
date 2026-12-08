package cn.gdeiassistant.ui.photograph

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.PhotographRepository
import cn.gdeiassistant.model.PhotographCategory
import cn.gdeiassistant.model.PhotographCommentItem
import cn.gdeiassistant.model.PhotographPost
import cn.gdeiassistant.model.PhotographPostDetail
import cn.gdeiassistant.model.PhotographStats
import cn.gdeiassistant.model.SelectedLocalImage
import cn.gdeiassistant.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val PHOTOGRAPH_CONTENT_MAX_LENGTH = 50

data class PhotographUiState(
    val selectedCategory: PhotographCategory = PhotographCategory.CAMPUS,
    val loadedCategory: PhotographCategory = PhotographCategory.CAMPUS,
    val stats: PhotographStats = PhotographStats(0, 0, 0),
    val posts: List<PhotographPost> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val nextStart: Int = 0,
    val hasMore: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false,
    val loadMoreError: String? = null,
    val hasLoadMoreError: Boolean = false,
    val statsError: String? = null,
    val hasStatsError: Boolean = false
) {
    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()

    val isLoadMoreErrorState: Boolean
        get() = hasLoadMoreError || !loadMoreError.isNullOrBlank()

    val isStatsErrorState: Boolean
        get() = hasStatsError || !statsError.isNullOrBlank()
}

data class PhotographDetailUiState(
    val detail: PhotographPostDetail? = null,
    val comments: List<PhotographCommentItem> = emptyList(),
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false
) {
    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()
}

data class PhotographProfileUiState(
    val items: List<PhotographPost> = emptyList(),
    val selectedCategory: PhotographCategory? = null,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val nextStart: Int = 0,
    val hasMore: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false,
    val loadMoreError: String? = null,
    val hasLoadMoreError: Boolean = false
) {
    val visibleItems: List<PhotographPost>
        get() = selectedCategory?.let { category -> items.filter { it.category == category } } ?: items

    val hasActiveFilter: Boolean
        get() = selectedCategory != null

    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()

    val isLoadMoreErrorState: Boolean
        get() = hasLoadMoreError || !loadMoreError.isNullOrBlank()

    val isNoResultsState: Boolean
        get() = !isLoading && !isErrorState && visibleItems.isEmpty() && hasActiveFilter && !hasMore

    val isEmptyState: Boolean
        get() = !isLoading && !isErrorState && visibleItems.isEmpty() && !hasActiveFilter
}

data class PhotographPublishUiState(
    val images: List<SelectedLocalImage> = emptyList(),
    val isSubmitting: Boolean = false
)

sealed interface PhotographEvent {
    data class ShowMessage(val message: String) : PhotographEvent
    data object Published : PhotographEvent
}

@HiltViewModel
class PhotographViewModel @Inject constructor(
    private val photographRepository: PhotographRepository
) : ViewModel() {

    private val pageSize = PhotographRepository.PAGE_SIZE
    private val _state = MutableStateFlow(PhotographUiState())
    val state: StateFlow<PhotographUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null
    private var loadGeneration = 0L

    init {
        refresh()
    }

    fun selectCategory(category: PhotographCategory) {
        if (_state.value.selectedCategory == category) return
        _state.update { it.copy(selectedCategory = category) }
        refresh()
    }

    /** Stats-banner retry: ignored while a load is already in flight. */
    fun retryStats() {
        if (loadJob?.isActive == true) return
        refresh()
    }

    // The previous load is not cancelled: its result is dropped by the generation checks below.
    fun refresh() {
        val generation = ++loadGeneration
        loadMoreJob?.cancel()
        val category = _state.value.selectedCategory
        val categoryChanged = category != _state.value.loadedCategory
        loadJob = viewModelScope.launch {
            _state.update { current ->
                if (categoryChanged) {
                    current.copy(
                        loadedCategory = category,
                        posts = emptyList(),
                        isLoading = true,
                        isLoadingMore = false,
                        nextStart = 0,
                        hasMore = false,
                        error = null,
                        hasError = false,
                        loadMoreError = null,
                        hasLoadMoreError = false
                    )
                } else {
                    current.copy(
                        isLoading = true,
                        isLoadingMore = false,
                        error = null,
                        hasError = false,
                        loadMoreError = null,
                        hasLoadMoreError = false
                    )
                }
            }
            val statsDeferred = async { photographRepository.getStats() }
            val postsDeferred = async {
                photographRepository.getPosts(category = category, start = 0, size = pageSize)
            }
            val statsResult = statsDeferred.await()
            val postsResult = postsDeferred.await()
            val updatedStats = statsResult.getOrNull()
            val statsFailure = statsResult.exceptionOrNull()
            postsResult
                .onSuccess { posts ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update { current ->
                        current.copy(
                            loadedCategory = category,
                            stats = updatedStats ?: current.stats,
                            statsError = statsFailure?.message,
                            hasStatsError = statsFailure != null,
                            posts = posts.distinctBy { it.id },
                            isLoading = false,
                            isLoadingMore = false,
                            nextStart = posts.size,
                            hasMore = posts.size >= pageSize,
                            error = null,
                            hasError = false,
                            loadMoreError = null,
                            hasLoadMoreError = false
                        )
                    }
                }
                .onFailure { error ->
                    if (generation != loadGeneration) return@onFailure
                    _state.update { current ->
                        current.copy(
                            stats = updatedStats ?: current.stats,
                            statsError = statsFailure?.message,
                            hasStatsError = statsFailure != null,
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
        val category = current.selectedCategory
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
            photographRepository.getPosts(category = category, start = start, size = pageSize)
                .onSuccess { page ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update { existing ->
                        existing.copy(
                            posts = (existing.posts + page).distinctBy { it.id },
                            isLoadingMore = false,
                            nextStart = start + page.size,
                            hasMore = page.size >= pageSize,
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

@HiltViewModel
class PhotographDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val photographRepository: PhotographRepository
) : ViewModel() {

    private val postId: String = savedStateHandle.get<String>(Routes.PHOTOGRAPH_POST_ID).orEmpty()

    private val _state = MutableStateFlow(PhotographDetailUiState())
    val state: StateFlow<PhotographDetailUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<PhotographEvent>()
    val events: SharedFlow<PhotographEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0L

    init {
        refresh()
    }

    fun refresh() {
        if (postId.isBlank()) {
            _state.update {
                it.copy(
                    isLoading = false,
                    error = context.getString(R.string.photograph_missing_id),
                    hasError = true
                )
            }
            return
        }
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, hasError = false) }
            photographRepository.getDetail(postId)
                .onSuccess { detail ->
                    if (generation != loadGeneration) return@onSuccess
                    val commentsResult = if (detail.comments.isNotEmpty()) {
                        Result.success(detail.comments)
                    } else {
                        photographRepository.getComments(postId)
                    }
                    if (generation != loadGeneration) return@onSuccess
                    val commentsError = commentsResult.exceptionOrNull()
                    _state.update { current ->
                        current.copy(
                            detail = detail,
                            comments = commentsResult.getOrElse { current.comments },
                            isLoading = false,
                            isSubmitting = false,
                            error = commentsError?.message,
                            hasError = commentsError != null
                        )
                    }
                }
                .onFailure { error ->
                    if (generation != loadGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isSubmitting = false,
                            error = error.message,
                            hasError = true
                        )
                    }
                }
        }
    }

    fun like() {
        if (postId.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true) }
            photographRepository.like(postId)
                .onSuccess { refresh() }
                .onFailure { error ->
                    _events.emit(
                        PhotographEvent.ShowMessage(
                            error.message ?: context.getString(R.string.photograph_toast_like_failed)
                        )
                    )
                    _state.update { it.copy(isSubmitting = false) }
                }
        }
    }

    fun submitComment(content: String) {
        val trimmed = content.trim()
        if (trimmed.isBlank()) {
            viewModelScope.launch {
                _events.emit(PhotographEvent.ShowMessage(context.getString(R.string.photograph_toast_comment_required)))
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true) }
            photographRepository.submitComment(postId, trimmed)
                .onSuccess {
                    _events.emit(PhotographEvent.ShowMessage(context.getString(R.string.photograph_toast_comment_sent)))
                    refresh()
                }
                .onFailure { error ->
                    _events.emit(
                        PhotographEvent.ShowMessage(
                            error.message ?: context.getString(R.string.photograph_toast_comment_failed)
                        )
                    )
                    _state.update { it.copy(isSubmitting = false) }
                }
        }
    }
}

@HiltViewModel
class PhotographProfileViewModel @Inject constructor(
    private val photographRepository: PhotographRepository
) : ViewModel() {

    private val pageSize = PhotographRepository.PAGE_SIZE
    private val _state = MutableStateFlow(PhotographProfileUiState())
    val state: StateFlow<PhotographProfileUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null
    private var loadGeneration = 0L

    init {
        refresh()
    }

    fun selectCategory(category: PhotographCategory?) {
        _state.update { it.copy(selectedCategory = category) }
    }

    fun clearFilter() {
        _state.update { it.copy(selectedCategory = null) }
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
            photographRepository.getMyPosts(start = 0, size = pageSize)
                .onSuccess { items ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update {
                        it.copy(
                            items = items.distinctBy { post -> post.id },
                            isLoading = false,
                            isLoadingMore = false,
                            nextStart = items.size,
                            hasMore = items.size >= pageSize,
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
            photographRepository.getMyPosts(start = start, size = pageSize)
                .onSuccess { page ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update { existing ->
                        existing.copy(
                            items = (existing.items + page).distinctBy { post -> post.id },
                            isLoadingMore = false,
                            nextStart = start + page.size,
                            hasMore = page.size >= pageSize,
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

@HiltViewModel
class PhotographPublishViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val photographRepository: PhotographRepository
) : ViewModel() {

    private val _state = MutableStateFlow(PhotographPublishUiState())
    val state: StateFlow<PhotographPublishUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<PhotographEvent>()
    val events: SharedFlow<PhotographEvent> = _events.asSharedFlow()

    fun setImages(images: List<SelectedLocalImage>) {
        _state.update { it.copy(images = images.distinctBy { img -> img.uri }.take(4)) }
    }

    fun addImages(added: List<SelectedLocalImage>) {
        if (added.isEmpty()) return
        _state.update { current ->
            val existingUris = current.images.map { it.uri }.toSet()
            val merged = (current.images + added.filterNot { it.uri in existingUris }).take(4)
            current.copy(images = merged)
        }
    }

    fun removeImage(uri: Uri) {
        _state.update { current ->
            current.copy(images = current.images.filterNot { it.uri == uri })
        }
    }

    fun publish(
        title: String,
        content: String,
        category: PhotographCategory
    ) {
        val trimmedTitle = title.trim()
        val trimmedContent = content.trim()
        when {
            trimmedTitle.isBlank() -> emitMessage(context.getString(R.string.photograph_publish_title_required))
            trimmedTitle.length > 25 -> emitMessage(context.getString(R.string.photograph_publish_title_limit))
            trimmedContent.length > PHOTOGRAPH_CONTENT_MAX_LENGTH -> emitMessage(context.getString(R.string.photograph_publish_content_limit))
            _state.value.images.isEmpty() -> emitMessage(context.getString(R.string.photograph_publish_image_required))
            _state.value.images.size > 4 -> emitMessage(context.getString(R.string.photograph_publish_image_limit))
            else -> {
                viewModelScope.launch {
                    _state.update { it.copy(isSubmitting = true) }
                    photographRepository.publish(
                        title = trimmedTitle,
                        content = trimmedContent,
                        category = category,
                        images = _state.value.images.map { it.uri }
                    )
                        .onSuccess {
                            _state.update { it.copy(isSubmitting = false, images = emptyList()) }
                            _events.emit(PhotographEvent.ShowMessage(context.getString(R.string.photograph_publish_success)))
                            _events.emit(PhotographEvent.Published)
                        }
                        .onFailure { error ->
                            _state.update { it.copy(isSubmitting = false) }
                            _events.emit(
                                PhotographEvent.ShowMessage(
                                    error.message ?: context.getString(R.string.photograph_publish_failed)
                                )
                            )
                        }
                }
            }
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(PhotographEvent.ShowMessage(message))
        }
    }
}
