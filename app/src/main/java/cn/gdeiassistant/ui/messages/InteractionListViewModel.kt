package cn.gdeiassistant.ui.messages

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.MessagesRepository
import cn.gdeiassistant.model.InteractionMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class InteractionListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val items: List<InteractionMessage> = emptyList(),
    val error: String? = null,
    val unreadCount: Int = 0
)

sealed interface InteractionListEvent {
    data class ShowMessage(val message: String) : InteractionListEvent
}

@HiltViewModel
class InteractionListViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val messagesRepository: MessagesRepository
) : ViewModel() {

    private val _state = MutableStateFlow(
        InteractionListUiState(isLoading = true, unreadCount = messagesRepository.unreadState.value.count)
    )
    val state: StateFlow<InteractionListUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<InteractionListEvent>()
    val events: SharedFlow<InteractionListEvent> = _events.asSharedFlow()

    private var requestGeneration = 0L

    // Read version of the repository that the items already reflect.
    private var itemsReadVersion = messagesRepository.unreadState.value.readVersion

    init {
        // The repository is the single source of the unread count and read markers.
        viewModelScope.launch {
            messagesRepository.unreadState.collect { syncSharedUnreadState() }
        }
        load()
    }

    private fun syncSharedUnreadState() {
        val shared = messagesRepository.unreadState.value
        val (items, version) = messagesRepository.applyReadMarkers(_state.value.items, itemsReadVersion)
        itemsReadVersion = version
        _state.update { it.copy(unreadCount = shared.count, items = items) }
    }

    private fun load() {
        val generation = ++requestGeneration
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            fetchData(generation)
        }
    }

    fun refresh() {
        val generation = ++requestGeneration
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true, error = null) }
            fetchData(generation)
        }
    }

    private suspend fun fetchData(generation: Long) {
        val readVersionAtStart = messagesRepository.unreadState.value.readVersion
        val (itemsResult, unreadResult) = coroutineScope {
            val items = async { messagesRepository.getInteractionMessages(size = 50) }
            val unread = async { messagesRepository.getUnreadCount() }
            items.await() to unread.await()
        }
        if (generation != requestGeneration) return

        val fallbackError = context.getString(R.string.load_failed)
        // Items fetched before a read event must not bring older unread markers back.
        val fetched = itemsResult.getOrNull()?.let { messagesRepository.applyReadMarkers(it, readVersionAtStart) }
        if (fetched != null) itemsReadVersion = fetched.second
        val shared = messagesRepository.unreadState.value
        _state.update { current ->
            // A failed count request keeps the last known shared count and is surfaced for retry.
            val failure = itemsResult.exceptionOrNull() ?: unreadResult.exceptionOrNull()
            current.copy(
                isLoading = false,
                isRefreshing = false,
                items = fetched?.first ?: current.items,
                error = failure?.let { it.message?.takeIf(String::isNotBlank) ?: fallbackError },
                unreadCount = shared.count
            )
        }
    }

    fun markMessageRead(id: String) {
        val target = _state.value.items.firstOrNull { it.id == id } ?: return
        if (target.isRead) return
        viewModelScope.launch {
            messagesRepository.markMessageRead(id)
                .onSuccess {
                    syncSharedUnreadState()
                }
                .onFailure { error ->
                    _events.emit(
                        InteractionListEvent.ShowMessage(
                            error.message ?: context.getString(R.string.messages_mark_read_failed)
                        )
                    )
                }
        }
    }

    fun markAllRead() {
        val hasUnread = _state.value.unreadCount > 0 || _state.value.items.any { !it.isRead }
        if (!hasUnread) return
        viewModelScope.launch {
            messagesRepository.markAllRead()
                .onSuccess {
                    syncSharedUnreadState()
                }
                .onFailure { error ->
                    _events.emit(
                        InteractionListEvent.ShowMessage(
                            error.message ?: context.getString(R.string.messages_action_failed)
                        )
                    )
                }
        }
    }
}
