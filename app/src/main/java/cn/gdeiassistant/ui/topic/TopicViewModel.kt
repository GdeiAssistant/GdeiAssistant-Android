package cn.gdeiassistant.ui.topic

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.TopicRepository
import cn.gdeiassistant.data.mapper.TopicDisplayMapper
import cn.gdeiassistant.model.TopicDraft
import cn.gdeiassistant.model.TopicPost
import cn.gdeiassistant.model.TopicPostDetail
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

data class TopicUiState(
    val query: String = "",
    val activeQuery: String = "",
    val posts: List<TopicPost> = emptyList(),
    val myPosts: List<TopicPost> = emptyList(),
    val imageCount: Int = 0,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val nextStart: Int = 0,
    val hasMore: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false,
    val loadMoreError: String? = null,
    val hasLoadMoreError: Boolean = false
) {
    val hasActiveFilter: Boolean
        get() = activeQuery.isNotBlank()

    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()

    val isLoadMoreErrorState: Boolean
        get() = hasLoadMoreError || !loadMoreError.isNullOrBlank()

    val isNoResultsState: Boolean
        get() = !isLoading && !isErrorState && posts.isEmpty() && hasActiveFilter

    val isEmptyState: Boolean
        get() = !isLoading && !isErrorState && posts.isEmpty() && !hasActiveFilter
}

data class TopicDetailUiState(
    val detail: TopicPostDetail? = null,
    val isLoading: Boolean = true,
    val isSubmittingLike: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false
) {
    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()
}

data class TopicProfileUiState(
    val items: List<TopicPost> = emptyList(),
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

data class TopicPublishUiState(
    val isSubmitting: Boolean = false,
    val error: String? = null
)

sealed interface TopicDetailEvent {
    data class ShowMessage(val message: String) : TopicDetailEvent
}

sealed interface TopicPublishEvent {
    data class ShowMessage(val message: String) : TopicPublishEvent
    data object Submitted : TopicPublishEvent
}

@HiltViewModel
class TopicViewModel @Inject constructor(
    private val topicRepository: TopicRepository,
    private val displayMapper: TopicDisplayMapper
) : ViewModel() {

    private val pageSize = TopicRepository.PAGE_SIZE
    private val _state = MutableStateFlow(TopicUiState())
    val state: StateFlow<TopicUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null
    private var loadGeneration = 0L

    init {
        refresh()
    }

    fun updateQuery(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun submitSearch() {
        load(_state.value.query.trim())
    }

    fun clearQuery() {
        _state.update { it.copy(query = "") }
        load("")
    }

    /** Reloads the submitted search (activeQuery), never the text still being typed. */
    fun refresh() {
        load(_state.value.activeQuery)
    }

    // The previous load is not cancelled: its result is dropped by the generation checks below.
    private fun load(requestedKeyword: String) {
        val generation = ++loadGeneration
        loadMoreJob?.cancel()
        val scopeChanged = requestedKeyword != _state.value.activeQuery
        loadJob = viewModelScope.launch {
            _state.update { current ->
                if (scopeChanged) {
                    current.copy(
                        activeQuery = requestedKeyword,
                        posts = emptyList(),
                        imageCount = 0,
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
            val keywordParam = requestedKeyword.takeIf { it.isNotBlank() }
            val postsDeferred = async {
                topicRepository.getPosts(keyword = keywordParam, start = 0, size = pageSize)
            }
            val mineDeferred = async { topicRepository.getMyPosts() }
            val postsResult = postsDeferred.await()
            val myPostsResult = mineDeferred.await()
            val updatedMyPosts = myPostsResult.getOrNull()?.let { displayMapper.applyPostDefaults(it) }
            postsResult
                .map { displayMapper.applyPostDefaults(it) }
                .onSuccess { posts ->
                    if (generation != loadGeneration) return@onSuccess
                    val deduped = posts.distinctBy { it.id }
                    _state.update { current ->
                        current.copy(
                            activeQuery = requestedKeyword,
                            posts = deduped,
                            myPosts = updatedMyPosts ?: current.myPosts,
                            imageCount = deduped.sumOf { item -> item.imageCount },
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
                            myPosts = updatedMyPosts ?: current.myPosts,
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
        val keywordParam = current.activeQuery.takeIf { it.isNotBlank() }
        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoadingMore = true,
                    loadMoreError = null,
                    hasLoadMoreError = false
                )
            }
            topicRepository.getPosts(keyword = keywordParam, start = start, size = pageSize)
                .map { displayMapper.applyPostDefaults(it) }
                .onSuccess { page ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update { existing ->
                        val merged = (existing.posts + page).distinctBy { it.id }
                        // A page that adds no new id means the server ignored `start`; stop paging.
                        val addedNew = merged.size > existing.posts.size
                        existing.copy(
                            posts = merged,
                            imageCount = merged.sumOf { item -> item.imageCount },
                            isLoadingMore = false,
                            nextStart = start + page.size,
                            hasMore = page.size >= pageSize && addedNew,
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
class TopicDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val topicRepository: TopicRepository,
    private val displayMapper: TopicDisplayMapper
) : ViewModel() {

    private val postId: String = savedStateHandle.get<String>(Routes.TOPIC_POST_ID).orEmpty()

    private val _state = MutableStateFlow(TopicDetailUiState())
    val state: StateFlow<TopicDetailUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<TopicDetailEvent>()
    val events: SharedFlow<TopicDetailEvent> = _events.asSharedFlow()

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
                    error = context.getString(R.string.topic_missing_id),
                    hasError = true
                )
            }
            return
        }
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, hasError = false) }
            topicRepository.getDetail(postId)
                .onSuccess { detail ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update {
                        it.copy(
                            detail = displayMapper.applyDetailDefaults(detail),
                            isLoading = false,
                            isSubmittingLike = false,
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
                            isSubmittingLike = false,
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
            _state.update { it.copy(isSubmittingLike = true) }
            topicRepository.like(postId)
                .onSuccess { refresh() }
                .onFailure { error ->
                    _events.emit(
                        TopicDetailEvent.ShowMessage(
                            error.message ?: context.getString(R.string.topic_toast_like_failed)
                        )
                    )
                    _state.update { it.copy(isSubmittingLike = false) }
                }
        }
    }
}

@HiltViewModel
class TopicProfileViewModel @Inject constructor(
    private val topicRepository: TopicRepository,
    private val displayMapper: TopicDisplayMapper
) : ViewModel() {

    private val pageSize = TopicRepository.PAGE_SIZE
    private val _state = MutableStateFlow(TopicProfileUiState())
    val state: StateFlow<TopicProfileUiState> = _state.asStateFlow()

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
            topicRepository.getMyPosts(start = 0, size = pageSize)
                .map { displayMapper.applyPostDefaults(it) }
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
            topicRepository.getMyPosts(start = start, size = pageSize)
                .map { displayMapper.applyPostDefaults(it) }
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
class TopicPublishViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val topicRepository: TopicRepository
) : ViewModel() {

    private val _state = MutableStateFlow(TopicPublishUiState())
    val state: StateFlow<TopicPublishUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<TopicPublishEvent>()
    val events: SharedFlow<TopicPublishEvent> = _events.asSharedFlow()

    fun submit(topic: String, content: String, images: List<Uri>) {
        val normalizedTopic = topic.trim()
        val normalizedContent = content.trim()
        if (normalizedTopic.isBlank()) {
            emitMessage(context.getString(R.string.topic_publish_topic_required))
            return
        }
        if (normalizedContent.isBlank()) {
            emitMessage(context.getString(R.string.topic_publish_content_required))
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true, error = null) }
            topicRepository.publish(
                draft = TopicDraft(
                    topic = normalizedTopic,
                    content = normalizedContent
                ),
                images = images
            ).onSuccess {
                _state.update { it.copy(isSubmitting = false, error = null) }
                _events.emit(TopicPublishEvent.ShowMessage(context.getString(R.string.topic_publish_success)))
                _events.emit(TopicPublishEvent.Submitted)
            }.onFailure { error ->
                _state.update { it.copy(isSubmitting = false, error = error.message) }
                emitMessage(error.message ?: context.getString(R.string.topic_publish_failed))
            }
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(TopicPublishEvent.ShowMessage(message))
        }
    }
}
