package cn.gdeiassistant.ui.express

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.ExpressRepository
import cn.gdeiassistant.data.mapper.ExpressDisplayMapper
import cn.gdeiassistant.model.ExpressCommentItem
import cn.gdeiassistant.model.ExpressDraft
import cn.gdeiassistant.model.ExpressGender
import cn.gdeiassistant.model.ExpressPost
import cn.gdeiassistant.model.ExpressPostDetail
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

data class ExpressUiState(
    val query: String = "",
    val activeQuery: String = "",
    val posts: List<ExpressPost> = emptyList(),
    val myPosts: List<ExpressPost> = emptyList(),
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

data class ExpressDetailUiState(
    val detail: ExpressPostDetail? = null,
    val comments: List<ExpressCommentItem> = emptyList(),
    val isLoading: Boolean = true,
    val isSubmittingComment: Boolean = false,
    val isSubmittingLike: Boolean = false,
    val isSubmittingGuess: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false
) {
    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()
}

data class ExpressProfileUiState(
    val items: List<ExpressPost> = emptyList(),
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

data class ExpressPublishUiState(
    val isSubmitting: Boolean = false,
    val error: String? = null
)

sealed interface ExpressDetailEvent {
    data class ShowMessage(val message: String) : ExpressDetailEvent
}

sealed interface ExpressPublishEvent {
    data class ShowMessage(val message: String) : ExpressPublishEvent
    data object Submitted : ExpressPublishEvent
}

@HiltViewModel
class ExpressViewModel @Inject constructor(
    private val expressRepository: ExpressRepository,
    private val displayMapper: ExpressDisplayMapper
) : ViewModel() {

    private val pageSize = ExpressRepository.PAGE_SIZE
    private val _state = MutableStateFlow(ExpressUiState())
    val state: StateFlow<ExpressUiState> = _state.asStateFlow()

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
                expressRepository.getPosts(keyword = keywordParam, start = 0, size = pageSize)
            }
            val mineDeferred = async { expressRepository.getMyPosts() }
            val postsResult = postsDeferred.await().map { displayMapper.applyPostDefaults(it) }
            val myPostsResult = mineDeferred.await().map { displayMapper.applyPostDefaults(it) }
            val updatedMyPosts = myPostsResult.getOrNull()
            val myPostsError = myPostsResult.exceptionOrNull()
            postsResult
                .onSuccess { posts ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update { current ->
                        current.copy(
                            activeQuery = requestedKeyword,
                            posts = posts.distinctBy { it.id },
                            myPosts = updatedMyPosts ?: current.myPosts,
                            isLoading = false,
                            isLoadingMore = false,
                            nextStart = posts.size,
                            hasMore = posts.size >= pageSize,
                            // Keep the new posts, but do not hide a failed "my posts" request.
                            error = myPostsError?.message,
                            hasError = myPostsError != null,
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
            expressRepository.getPosts(keyword = keywordParam, start = start, size = pageSize)
                .map { displayMapper.applyPostDefaults(it) }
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
class ExpressDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val expressRepository: ExpressRepository,
    private val displayMapper: ExpressDisplayMapper
) : ViewModel() {

    private val postId: String = savedStateHandle.get<String>(Routes.EXPRESS_POST_ID).orEmpty()

    private val _state = MutableStateFlow(ExpressDetailUiState())
    val state: StateFlow<ExpressDetailUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ExpressDetailEvent>()
    val events: SharedFlow<ExpressDetailEvent> = _events.asSharedFlow()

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
                    error = context.getString(R.string.express_missing_id),
                    hasError = true
                )
            }
            return
        }
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, hasError = false) }
            val detailDeferred = async { expressRepository.getDetail(postId) }
            val commentsDeferred = async { expressRepository.getComments(postId) }
            val detailResult = detailDeferred.await().map { displayMapper.applyDetailDefaults(it) }
            val commentsResult = commentsDeferred.await().map { displayMapper.applyCommentDefaults(it) }
            if (generation != loadGeneration) return@launch
            detailResult
                .onSuccess { detail ->
                    if (generation != loadGeneration) return@onSuccess
                    val commentsError = commentsResult.exceptionOrNull()
                    _state.update { current ->
                        current.copy(
                            detail = detail,
                            comments = commentsResult.getOrElse { current.comments },
                            isLoading = false,
                            isSubmittingComment = false,
                            isSubmittingLike = false,
                            isSubmittingGuess = false,
                            error = commentsError?.message,
                            hasError = commentsError != null
                        )
                    }
                }
                .onFailure { error ->
                    if (generation != loadGeneration) return@onFailure
                    _state.update { current ->
                        current.copy(
                            isLoading = false,
                            isSubmittingComment = false,
                            isSubmittingLike = false,
                            isSubmittingGuess = false,
                            error = error.message,
                            hasError = true
                        )
                    }
                }
        }
    }

    fun submitComment(content: String) {
        val trimmed = content.trim()
        if (trimmed.isBlank()) {
            viewModelScope.launch {
                _events.emit(ExpressDetailEvent.ShowMessage(context.getString(R.string.express_toast_comment_required)))
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSubmittingComment = true) }
            expressRepository.submitComment(postId, trimmed)
                .onSuccess {
                    _events.emit(ExpressDetailEvent.ShowMessage(context.getString(R.string.express_toast_comment_sent)))
                    refresh()
                }
                .onFailure { error ->
                    _events.emit(
                        ExpressDetailEvent.ShowMessage(
                            error.message ?: context.getString(R.string.express_toast_comment_failed)
                        )
                    )
                    _state.update { it.copy(isSubmittingComment = false) }
                }
        }
    }

    fun like() {
        viewModelScope.launch {
            _state.update { it.copy(isSubmittingLike = true) }
            expressRepository.like(postId)
                .onSuccess { refresh() }
                .onFailure { error ->
                    _events.emit(
                        ExpressDetailEvent.ShowMessage(
                            error.message ?: context.getString(R.string.express_toast_like_failed)
                        )
                    )
                    _state.update { it.copy(isSubmittingLike = false) }
                }
        }
    }

    fun guess(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            viewModelScope.launch {
                _events.emit(ExpressDetailEvent.ShowMessage(context.getString(R.string.express_toast_guess_required)))
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSubmittingGuess = true) }
            expressRepository.guess(postId, trimmed)
                .onSuccess { matched ->
                    _events.emit(
                        ExpressDetailEvent.ShowMessage(
                            if (matched) {
                                context.getString(R.string.express_toast_guess_success)
                            } else {
                                context.getString(R.string.express_toast_guess_failed)
                            }
                        )
                    )
                    refresh()
                }
                .onFailure { error ->
                    _events.emit(
                        ExpressDetailEvent.ShowMessage(
                            error.message ?: context.getString(R.string.express_toast_guess_request_failed)
                        )
                    )
                    _state.update { it.copy(isSubmittingGuess = false) }
                }
        }
    }
}

@HiltViewModel
class ExpressProfileViewModel @Inject constructor(
    private val expressRepository: ExpressRepository,
    private val displayMapper: ExpressDisplayMapper
) : ViewModel() {

    private val pageSize = ExpressRepository.PAGE_SIZE
    private val _state = MutableStateFlow(ExpressProfileUiState())
    val state: StateFlow<ExpressProfileUiState> = _state.asStateFlow()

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
            expressRepository.getMyPosts(start = 0, size = pageSize)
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
            expressRepository.getMyPosts(start = start, size = pageSize)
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
class ExpressPublishViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val expressRepository: ExpressRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ExpressPublishUiState())
    val state: StateFlow<ExpressPublishUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ExpressPublishEvent>()
    val events: SharedFlow<ExpressPublishEvent> = _events.asSharedFlow()

    fun submit(
        nickname: String,
        realName: String,
        selfGender: ExpressGender,
        targetName: String,
        content: String,
        targetGender: ExpressGender
    ) {
        val normalizedNickname = nickname.trim()
        val normalizedRealName = realName.trim()
        val normalizedTarget = targetName.trim()
        val normalizedContent = content.trim()
        if (normalizedNickname.isBlank()) {
            emitMessage(context.getString(R.string.express_publish_nickname_required))
            return
        }
        if (normalizedNickname.length > 10) {
            emitMessage(context.getString(R.string.express_publish_nickname_too_long))
            return
        }
        if (normalizedRealName.length > 10) {
            emitMessage(context.getString(R.string.express_publish_realname_too_long))
            return
        }
        if (normalizedTarget.isBlank()) {
            emitMessage(context.getString(R.string.express_publish_target_required))
            return
        }
        if (normalizedTarget.length > 10) {
            emitMessage(context.getString(R.string.express_publish_target_too_long))
            return
        }
        if (normalizedContent.isBlank()) {
            emitMessage(context.getString(R.string.express_publish_content_required))
            return
        }
        if (normalizedContent.length > 250) {
            emitMessage(context.getString(R.string.express_publish_content_too_long))
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSubmitting = true, error = null) }
            expressRepository.publish(
                ExpressDraft(
                    nickname = normalizedNickname,
                    realName = normalizedRealName.takeIf(String::isNotBlank),
                    selfGender = selfGender,
                    targetName = normalizedTarget,
                    content = normalizedContent,
                    targetGender = targetGender
                )
            ).onSuccess {
                _state.update { it.copy(isSubmitting = false, error = null) }
                _events.emit(ExpressPublishEvent.ShowMessage(context.getString(R.string.express_publish_success)))
                _events.emit(ExpressPublishEvent.Submitted)
            }.onFailure { error ->
                _state.update { it.copy(isSubmitting = false, error = error.message) }
                emitMessage(error.message ?: context.getString(R.string.express_publish_failed))
            }
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(ExpressPublishEvent.ShowMessage(message))
        }
    }
}
