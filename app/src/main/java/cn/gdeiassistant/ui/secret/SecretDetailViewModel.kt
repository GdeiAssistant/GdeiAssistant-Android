package cn.gdeiassistant.ui.secret

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.SecretRepository
import cn.gdeiassistant.data.mapper.SecretDisplayMapper
import cn.gdeiassistant.model.SecretDetail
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

data class SecretDetailUiState(
    val detail: SecretDetail? = null,
    val isLoading: Boolean = true,
    val isSubmittingComment: Boolean = false,
    val isSubmittingLike: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false
) {
    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()

    /** "No comments yet" is only true once a load finished without error; never while retrying. */
    val showCommentsEmptyHint: Boolean
        get() = detail != null && detail.comments.isEmpty() && !isLoading && !isErrorState

    /** Falls back to the post's own count while the comment list is unknown (loading or failed). */
    val commentsCount: Int
        get() {
            val current = detail ?: return 0
            return if (current.comments.isEmpty() && (isLoading || isErrorState)) {
                current.post.commentCount
            } else {
                current.comments.size
            }
        }
}

sealed interface SecretDetailEvent {
    data class ShowMessage(val message: String) : SecretDetailEvent
}

@HiltViewModel
class SecretDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val secretRepository: SecretRepository,
    private val displayMapper: SecretDisplayMapper
) : ViewModel() {

    private var postId: String = savedStateHandle.get<String>(Routes.SECRET_POST_ID).orEmpty()

    private val _state = MutableStateFlow(SecretDetailUiState())
    val state: StateFlow<SecretDetailUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<SecretDetailEvent>()
    val events: SharedFlow<SecretDetailEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0L

    init {
        refresh()
    }

    /**
     * Binds the ViewModel to a post at runtime; used by the two-pane layout, where the detail
     * ViewModel is hosted by the list entry and has no nav argument. Route-based screens get the
     * id from [SavedStateHandle] instead and never call this.
     */
    fun bindPost(id: String) {
        val trimmed = id.trim()
        if (trimmed.isBlank() || trimmed == postId) return
        postId = trimmed
        _state.update {
            it.copy(
                detail = null,
                isLoading = true,
                error = null,
                hasError = false
            )
        }
        refresh()
    }

    fun refresh() {
        if (postId.isBlank()) {
            _state.update {
                it.copy(
                    isLoading = false,
                    error = context.getString(R.string.secret_missing_id),
                    hasError = true
                )
            }
            return
        }
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, hasError = false) }
            secretRepository.getDetail(postId)
                .onSuccess { result ->
                    if (generation != loadGeneration) return@onSuccess
                    val incoming = displayMapper.applyDetailDefaults(result.detail)
                    val commentsError = result.commentsError
                    _state.update { current ->
                        // A failed comments request must not look like "no comments": keep the
                        // comments already shown for this post (they may be newer than the embedded
                        // fallback), use the fallback only when nothing is shown, and surface the
                        // error for retry.
                        val detail = if (commentsError == null) {
                            incoming
                        } else {
                            val shown = current.detail
                                ?.takeIf { it.post.id == incoming.post.id }
                                ?.comments
                                .orEmpty()
                            if (shown.isNotEmpty()) incoming.copy(comments = shown) else incoming
                        }
                        current.copy(
                            detail = detail,
                            isLoading = false,
                            isSubmittingComment = false,
                            isSubmittingLike = false,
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
                            isSubmittingComment = false,
                            isSubmittingLike = false,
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
                _events.emit(SecretDetailEvent.ShowMessage(context.getString(R.string.secret_toast_comment_required)))
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSubmittingComment = true) }
            secretRepository.submitComment(postId, trimmed)
                .onSuccess {
                    _events.emit(SecretDetailEvent.ShowMessage(context.getString(R.string.secret_toast_comment_sent)))
                    refresh()
                }
                .onFailure { error ->
                    _events.emit(
                        SecretDetailEvent.ShowMessage(
                            error.message ?: context.getString(R.string.secret_toast_comment_failed)
                        )
                    )
                    _state.update { it.copy(isSubmittingComment = false) }
                }
        }
    }

    fun toggleLike() {
        val detail = _state.value.detail ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSubmittingLike = true) }
            secretRepository.setLike(postId, liked = !detail.post.isLiked)
                .onSuccess {
                    refresh()
                }
                .onFailure { error ->
                    _events.emit(
                        SecretDetailEvent.ShowMessage(
                            error.message ?: context.getString(R.string.secret_toast_like_failed)
                        )
                    )
                    _state.update { it.copy(isSubmittingLike = false) }
                }
        }
    }
}
