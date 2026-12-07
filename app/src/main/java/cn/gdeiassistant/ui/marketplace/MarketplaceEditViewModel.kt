package cn.gdeiassistant.ui.marketplace

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.MarketplaceRepository
import cn.gdeiassistant.model.MarketplaceEditableItem
import cn.gdeiassistant.model.MarketplaceTypeOption
import cn.gdeiassistant.model.MarketplaceUpdateDraft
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

data class MarketplaceEditUiState(
    val item: MarketplaceEditableItem? = null,
    val typeOptions: List<MarketplaceTypeOption> = emptyList(),
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false,
    val submitError: String? = null
) {
    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()
}

sealed interface MarketplaceEditEvent {
    data class ShowMessage(val message: String) : MarketplaceEditEvent
    data object Submitted : MarketplaceEditEvent
}

@HiltViewModel
class MarketplaceEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val marketplaceRepository: MarketplaceRepository
) : ViewModel() {

    private val itemId: String = savedStateHandle.get<String>(Routes.MARKETPLACE_EDIT_ITEM_ID).orEmpty()

    private val _state = MutableStateFlow(
        MarketplaceEditUiState(
            typeOptions = marketplaceRepository.currentTypeOptions()
        )
    )
    val state: StateFlow<MarketplaceEditUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<MarketplaceEditEvent>()
    val events: SharedFlow<MarketplaceEditEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null
    private var loadGeneration = 0L

    init {
        refresh()
    }

    fun refresh() {
        if (itemId.isBlank()) {
            _state.update {
                it.copy(
                    isLoading = false,
                    error = context.getString(R.string.marketplace_edit_missing),
                    hasError = true
                )
            }
            return
        }
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, hasError = false, submitError = null) }
            val typeOptions = marketplaceRepository.getTypeOptions()
                .getOrDefault(_state.value.typeOptions.ifEmpty { marketplaceRepository.currentTypeOptions() })
            if (generation != loadGeneration) return@launch
            marketplaceRepository.getEditableItem(itemId)
                .onSuccess { item ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update {
                        it.copy(
                            item = item,
                            typeOptions = typeOptions,
                            isLoading = false,
                            error = null,
                            hasError = false,
                            submitError = null
                        )
                    }
                }
                .onFailure { error ->
                    if (generation != loadGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            item = null,
                            typeOptions = typeOptions,
                            isLoading = false,
                            error = error.message,
                            hasError = true,
                            submitError = null
                        )
                    }
                }
        }
    }

    fun submit(
        title: String,
        priceText: String,
        description: String,
        location: String,
        typeId: Int,
        qq: String,
        phone: String
    ) {
        val form = MarketplaceFormValidator.normalize(title, priceText, description, location, qq, phone)
        val normalizedTitle = form.title
        val normalizedDescription = form.description
        val normalizedLocation = form.location
        val normalizedQq = form.qq
        val normalizedPhone = form.phone
        val errorRes = MarketplaceFormValidator.errorRes(form)

        when {
            errorRes != null -> {
                val message = context.getString(errorRes)
                _state.update { it.copy(submitError = message) }
                emitMessage(message)
            }
            else -> {
                viewModelScope.launch {
                    _state.update { it.copy(isSubmitting = true, error = null, hasError = false, submitError = null) }
                    marketplaceRepository.updateItem(
                        id = itemId,
                        draft = MarketplaceUpdateDraft(
                            title = normalizedTitle,
                            price = MarketplaceFormValidator.price(form),
                            description = normalizedDescription,
                            location = normalizedLocation,
                            typeId = typeId,
                            qq = normalizedQq,
                            phone = normalizedPhone.ifBlank { null }
                        )
                    ).onSuccess {
                        _state.update { it.copy(isSubmitting = false, error = null, hasError = false, submitError = null) }
                        _events.emit(MarketplaceEditEvent.ShowMessage(context.getString(R.string.marketplace_edit_success)))
                        _events.emit(MarketplaceEditEvent.Submitted)
                    }.onFailure { error ->
                        val message = error.message?.takeIf { it.isNotBlank() }
                            ?: context.getString(R.string.marketplace_edit_failed)
                        _state.update { it.copy(isSubmitting = false, submitError = message) }
                        emitMessage(message)
                    }
                }
            }
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(MarketplaceEditEvent.ShowMessage(message))
        }
    }
}
