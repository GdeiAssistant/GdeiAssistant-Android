package cn.gdeiassistant.ui.messages

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.R
import cn.gdeiassistant.data.AnnouncementRepository
import cn.gdeiassistant.data.MessagesRepository
import cn.gdeiassistant.data.NewsRepository
import cn.gdeiassistant.data.SocialSessionCoordinator
import cn.gdeiassistant.model.AnnouncementItem
import cn.gdeiassistant.model.Festival
import cn.gdeiassistant.model.InteractionMessage
import cn.gdeiassistant.model.SchoolNews
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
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

enum class MessagesFilterTab(@StringRes val labelRes: Int) {
    PRIVATE_CHATS(R.string.messages_tab_private),
    INTERACTIONS(R.string.messages_tab_interactions),
    NOTICES(R.string.messages_tab_notices)
}

data class MessagesUiState(
    val isLoading: Boolean = false,
    val selectedTab: MessagesFilterTab = MessagesFilterTab.PRIVATE_CHATS,
    val newsItems: List<SchoolNews> = emptyList(),
    val newsError: String? = null,
    val announcementItems: List<AnnouncementItem> = emptyList(),
    val announcementError: String? = null,
    val interactionItems: List<InteractionMessage> = emptyList(),
    val interactionError: String? = null,
    val unreadCount: Int = 0,
    val dmUnreadCount: Int = 0,
    val festival: Festival? = null
)

sealed interface MessagesEvent {
    data class ShowMessage(val message: String) : MessagesEvent
}

@HiltViewModel
class MessagesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val newsRepository: NewsRepository,
    private val announcementRepository: AnnouncementRepository,
    private val messagesRepository: MessagesRepository,
    private val socialSessionCoordinator: SocialSessionCoordinator
) : ViewModel() {

    private val _state = MutableStateFlow(
        MessagesUiState(isLoading = true, unreadCount = messagesRepository.unreadState.value.count)
    )
    val state: StateFlow<MessagesUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<MessagesEvent>()
    val events: SharedFlow<MessagesEvent> = _events.asSharedFlow()

    private var refreshGeneration = 0L
    // Read version of the repository that interactionItems already reflect.
    private var itemsReadVersion = messagesRepository.unreadState.value.readVersion
    private var observedSessionVersion = socialSessionCoordinator.sessionVersion.value

    init {
        viewModelScope.launch {
            socialSessionCoordinator.unreadTotal.collect { total ->
                _state.update { it.copy(dmUnreadCount = total.coerceAtLeast(0)) }
            }
        }
        viewModelScope.launch {
            // The repository is the single source of the interaction unread count and read markers
            // (shared with the interaction list and the bottom bar).
            messagesRepository.unreadState.collect { syncSharedUnreadState() }
        }
        viewModelScope.launch {
            socialSessionCoordinator.sessionVersion.collect { version ->
                if (version != observedSessionVersion) {
                    observedSessionVersion = version
                    refreshGeneration += 1
                    val shared = messagesRepository.unreadState.value
                    itemsReadVersion = shared.readVersion
                    _state.value = MessagesUiState(isLoading = false, unreadCount = shared.count)
                }
            }
        }
        refresh()
    }

    fun selectTab(tab: MessagesFilterTab) {
        _state.update { it.copy(selectedTab = tab) }
    }

    fun refresh() {
        val generation = ++refreshGeneration
        val sessionVersionAtStart = observedSessionVersion
        val readVersionAtStart = messagesRepository.unreadState.value.readVersion
        socialSessionCoordinator.refreshUnread()
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val (newsResult, announcementResult, interactionResult, unreadResult, festivalResult) = coroutineScope {
                val newsDeferred = async { newsRepository.getLatestNews(size = 5) }
                val announcementDeferred = async { announcementRepository.getAnnouncements(limit = 5) }
                val interactionDeferred = async { messagesRepository.getInteractionMessages(size = 10) }
                val unreadDeferred = async { messagesRepository.getUnreadCount() }
                val festivalDeferred = async { announcementRepository.getFestival() }
                RefreshBundle(
                    newsResult = newsDeferred.await(),
                    announcementResult = announcementDeferred.await(),
                    interactionResult = interactionDeferred.await(),
                    unreadResult = unreadDeferred.await(),
                    festivalResult = festivalDeferred.await()
                )
            }

            if (generation != refreshGeneration || sessionVersionAtStart != observedSessionVersion) {
                return@launch
            }

            val fallbackError = context.getString(R.string.load_failed)

            // Items fetched before a read event must not bring older unread markers back.
            val fetchedItems = interactionResult.getOrNull()?.let {
                messagesRepository.applyReadMarkers(it, readVersionAtStart)
            }
            if (fetchedItems != null) itemsReadVersion = fetchedItems.second
            val shared = messagesRepository.unreadState.value

            _state.update { current ->
                val resolvedNewsItems = newsResult.getOrNull() ?: current.newsItems
                val resolvedNewsError = newsResult.exceptionOrNull()?.let { it.message?.takeIf(String::isNotBlank) ?: fallbackError }
                val resolvedAnnouncements = announcementResult.getOrNull() ?: current.announcementItems
                val resolvedAnnouncementError = announcementResult.exceptionOrNull()?.let { it.message?.takeIf(String::isNotBlank) ?: fallbackError }
                // A failed count request keeps the last known shared count and is surfaced for retry.
                val interactionFailure = interactionResult.exceptionOrNull() ?: unreadResult.exceptionOrNull()

                current.copy(
                    isLoading = false,
                    newsItems = resolvedNewsItems,
                    newsError = resolvedNewsError,
                    announcementItems = resolvedAnnouncements,
                    announcementError = resolvedAnnouncementError,
                    interactionItems = fetchedItems?.first ?: current.interactionItems,
                    interactionError = interactionFailure?.let { it.message?.takeIf(String::isNotBlank) ?: fallbackError },
                    unreadCount = shared.count,
                    festival = festivalResult.getOrNull() ?: current.festival
                )
            }
        }
    }

    private fun syncSharedUnreadState() {
        val shared = messagesRepository.unreadState.value
        val (items, version) = messagesRepository.applyReadMarkers(_state.value.interactionItems, itemsReadVersion)
        itemsReadVersion = version
        _state.update { it.copy(unreadCount = shared.count, interactionItems = items) }
    }

    fun markMessageRead(id: String) {
        val target = _state.value.interactionItems.firstOrNull { it.id == id } ?: return
        if (target.isRead) return
        val sessionVersionAtStart = observedSessionVersion
        viewModelScope.launch {
            messagesRepository.markMessageRead(id)
                .onSuccess {
                    if (sessionVersionAtStart != observedSessionVersion) return@onSuccess
                    syncSharedUnreadState()
                }
                .onFailure { error ->
                    if (sessionVersionAtStart != observedSessionVersion) return@onFailure
                    _events.emit(
                        MessagesEvent.ShowMessage(
                            error.message ?: context.getString(R.string.messages_mark_read_failed)
                        )
                    )
                }
        }
    }

    fun markAllRead() {
        val hasUnread = _state.value.unreadCount > 0 || _state.value.interactionItems.any { !it.isRead }
        if (!hasUnread) return
        val sessionVersionAtStart = observedSessionVersion
        viewModelScope.launch {
            messagesRepository.markAllRead()
                .onSuccess {
                    if (sessionVersionAtStart != observedSessionVersion) return@onSuccess
                    syncSharedUnreadState()
                }
                .onFailure { error ->
                    if (sessionVersionAtStart != observedSessionVersion) return@onFailure
                    _events.emit(
                        MessagesEvent.ShowMessage(
                            error.message ?: context.getString(R.string.messages_action_failed)
                        )
                    )
                }
        }
    }

    private data class RefreshBundle(
        val newsResult: Result<List<SchoolNews>>,
        val announcementResult: Result<List<AnnouncementItem>>,
        val interactionResult: Result<List<InteractionMessage>>,
        val unreadResult: Result<Int>,
        val festivalResult: Result<Festival?>
    )
}
