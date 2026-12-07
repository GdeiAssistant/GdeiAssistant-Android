package cn.gdeiassistant.ui.marketplace

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.MarketplaceRepository
import cn.gdeiassistant.data.mapper.MarketplaceDisplayMapper
import cn.gdeiassistant.model.MarketplaceDraft
import cn.gdeiassistant.model.MarketplaceItem
import cn.gdeiassistant.model.MarketplaceTypeOption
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

data class MarketplaceUiState(
    val query: String = "",
    val typeOptions: List<MarketplaceTypeOption> = emptyList(),
    val selectedTypeId: Int? = null,
    val items: List<MarketplaceItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false
) {
    val hasActiveFilter: Boolean
        get() = query.isNotBlank() || selectedTypeId != null

    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()

    val isNoResultsState: Boolean
        get() = !isLoading && !isErrorState && items.isEmpty() && hasActiveFilter

    val isEmptyState: Boolean
        get() = !isLoading && !isErrorState && items.isEmpty() && !hasActiveFilter
}

data class MarketplacePublishUiState(
    val typeOptions: List<MarketplaceTypeOption> = emptyList(),
    val isSubmitting: Boolean = false,
    val error: String? = null
)

sealed interface MarketplacePublishEvent {
    data class ShowMessage(val message: String) : MarketplacePublishEvent
    data object Submitted : MarketplacePublishEvent
}

@HiltViewModel
class MarketplaceViewModel @Inject constructor(
    private val marketplaceRepository: MarketplaceRepository,
    private val displayMapper: MarketplaceDisplayMapper
) : ViewModel() {

    private val _state = MutableStateFlow(
        MarketplaceUiState(
            typeOptions = marketplaceRepository.currentTypeOptions(),
            isLoading = true
        )
    )
    val state: StateFlow<MarketplaceUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0L

    init {
        refresh()
    }

    fun updateQuery(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun clearQuery() {
        _state.update { it.copy(query = "") }
        refresh()
    }

    fun clearFilters() {
        _state.update { it.copy(query = "", selectedTypeId = null) }
        refresh()
    }

    fun selectType(typeId: Int?) {
        if (_state.value.selectedTypeId == typeId && _state.value.query.isBlank()) return
        _state.update { it.copy(selectedTypeId = typeId, query = "") }
        refresh()
    }

    /**
     * Entry point invoked by the search button and keyboard IME search action.
     * Always runs even while an earlier request is loading so the latest query supersedes it.
     */
    fun submitSearch() {
        refresh()
    }

    /** Latest request wins: fast category switching, searching, or refresh never lets stale responses overwrite newer results. */
    fun refresh() {
        val generation = ++loadGeneration
        val keyword = _state.value.query.trim().takeIf { it.isNotBlank() }
        val typeId = if (keyword != null) null else _state.value.selectedTypeId
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, hasError = false) }
            val typeOptions = marketplaceRepository.getTypeOptions()
                .getOrDefault(_state.value.typeOptions.ifEmpty { marketplaceRepository.currentTypeOptions() })
            if (generation != loadGeneration) return@launch
            marketplaceRepository.getItems(typeId = typeId, keyword = keyword)
                .map { displayMapper.applyItemDefaults(it) }
                .onSuccess { items ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update {
                        it.copy(
                            typeOptions = typeOptions,
                            items = items,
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
                            typeOptions = typeOptions,
                            items = emptyList(),
                            isLoading = false,
                            error = error.message,
                            hasError = true
                        )
                    }
                }
        }
    }
}

@HiltViewModel
class MarketplacePublishViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val marketplaceRepository: MarketplaceRepository
) : ViewModel() {

    private val _state = MutableStateFlow(
        MarketplacePublishUiState(typeOptions = marketplaceRepository.currentTypeOptions())
    )
    val state: StateFlow<MarketplacePublishUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<MarketplacePublishEvent>()
    val events: SharedFlow<MarketplacePublishEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            val typeOptions = marketplaceRepository.getTypeOptions()
                .getOrDefault(_state.value.typeOptions.ifEmpty { marketplaceRepository.currentTypeOptions() })
            _state.update { it.copy(typeOptions = typeOptions) }
        }
    }

    fun submit(
        title: String,
        priceText: String,
        description: String,
        location: String,
        typeId: Int,
        qq: String,
        phone: String,
        images: List<Uri>
    ) {
        val form = MarketplaceFormValidator.normalize(title, priceText, description, location, qq, phone)
        val normalizedTitle = form.title
        val normalizedDescription = form.description
        val normalizedLocation = form.location
        val normalizedQq = form.qq
        val normalizedPhone = form.phone
        val errorRes = MarketplaceFormValidator.errorRes(form)

        when {
            errorRes != null -> emitMessage(context.getString(errorRes))
            images.isEmpty() -> emitMessage(context.getString(R.string.marketplace_publish_images_required))
            else -> {
                viewModelScope.launch {
                    _state.update { it.copy(isSubmitting = true, error = null) }
                    marketplaceRepository.publish(
                        draft = MarketplaceDraft(
                            title = normalizedTitle,
                            price = MarketplaceFormValidator.price(form),
                            description = normalizedDescription,
                            location = normalizedLocation,
                            typeId = typeId,
                            qq = normalizedQq,
                            phone = normalizedPhone.ifBlank { null }
                        ),
                        images = images
                    ).onSuccess {
                        _state.update { it.copy(isSubmitting = false, error = null) }
                        _events.emit(MarketplacePublishEvent.ShowMessage(context.getString(R.string.marketplace_publish_success)))
                        _events.emit(MarketplacePublishEvent.Submitted)
                    }.onFailure { error ->
                        _state.update { it.copy(isSubmitting = false, error = error.message) }
                        emitMessage(error.message ?: context.getString(R.string.marketplace_publish_failed))
                    }
                }
            }
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(MarketplacePublishEvent.ShowMessage(message))
        }
    }
}
