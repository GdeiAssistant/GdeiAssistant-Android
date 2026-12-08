package cn.gdeiassistant.ui.news

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.NewsRepository
import cn.gdeiassistant.model.SchoolNews
import cn.gdeiassistant.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NewsDetailUiState(
    val isLoading: Boolean = false,
    val detail: SchoolNews? = null,
    val error: String? = null
)

@HiltViewModel
class NewsDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val newsRepository: NewsRepository,
    private val application: Application
) : ViewModel() {

    private val newsId: String = savedStateHandle.get<String>(Routes.NEWS_DETAIL_ID).orEmpty()

    private val _state = MutableStateFlow(NewsDetailUiState(isLoading = true))
    val state: StateFlow<NewsDetailUiState> = _state.asStateFlow()

    private var requestGeneration = 0L

    init {
        refresh()
    }

    fun refresh() {
        if (newsId.isBlank()) {
            _state.value = NewsDetailUiState(
                isLoading = false,
                detail = null,
                error = application.getString(R.string.news_error_missing_id)
            )
            return
        }

        val generation = ++requestGeneration
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            newsRepository.getNewsDetail(newsId)
                .onSuccess { detail ->
                    if (generation != requestGeneration) return@onSuccess
                    _state.value = NewsDetailUiState(
                        isLoading = false,
                        detail = detail,
                        error = null
                    )
                }
                .onFailure { error ->
                    if (generation != requestGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = error.message?.takeIf(String::isNotBlank)
                                ?: application.getString(R.string.load_failed)
                        )
                    }
                }
        }
    }
}
