package cn.gdeiassistant.ui.lostfound

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.data.LostFoundRepository
import cn.gdeiassistant.data.mapper.LostFoundDisplayMapper
import cn.gdeiassistant.model.LostFoundItem
import cn.gdeiassistant.model.LostFoundItemTypeOption
import cn.gdeiassistant.model.LostFoundType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LostFoundFilter {
    ALL, LOST, FOUND
}

/** Load-more progress and failure for one side (lost or found) so tabs never share it. */
data class LostFoundLoadMoreState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false
)

data class LostFoundUiState(
    val selectedFilter: LostFoundFilter = LostFoundFilter.ALL,
    val itemTypeOptions: List<LostFoundItemTypeOption> = emptyList(),
    val selectedItemTypeId: Int? = null,
    val query: String = "",
    val items: List<LostFoundItem> = emptyList(),
    val isLoading: Boolean = false,
    val lostMore: LostFoundLoadMoreState = LostFoundLoadMoreState(),
    val foundMore: LostFoundLoadMoreState = LostFoundLoadMoreState(),
    val nextLostStart: Int = 0,
    val nextFoundStart: Int = 0,
    val hasMoreLost: Boolean = false,
    val hasMoreFound: Boolean = false,
    val error: String? = null,
    val hasError: Boolean = false
) {
    /** Load-more state of the sides the selected tab shows. */
    private val visibleMore: List<LostFoundLoadMoreState>
        get() = when (selectedFilter) {
            LostFoundFilter.ALL -> listOf(lostMore, foundMore)
            LostFoundFilter.LOST -> listOf(lostMore)
            LostFoundFilter.FOUND -> listOf(foundMore)
        }

    val isLoadingMore: Boolean
        get() = visibleMore.any { it.isLoading }

    val loadMoreError: String?
        get() = visibleMore.firstOrNull { it.hasError }?.error

    val hasLoadMoreError: Boolean
        get() = visibleMore.any { it.hasError }

    val hasActiveFilter: Boolean
        get() = selectedFilter != LostFoundFilter.ALL || selectedItemTypeId != null || query.isNotBlank()

    val hasMore: Boolean
        get() = when (selectedFilter) {
            LostFoundFilter.ALL -> hasMoreLost || hasMoreFound
            LostFoundFilter.LOST -> hasMoreLost
            LostFoundFilter.FOUND -> hasMoreFound
        }

    val isErrorState: Boolean
        get() = hasError || !error.isNullOrBlank()

    val isLoadMoreErrorState: Boolean
        get() = hasLoadMoreError || !loadMoreError.isNullOrBlank()

    val visibleItems: List<LostFoundItem>
        get() {
            val normalizedQuery = query.trim().lowercase()
            return items.filter { item ->
                val matchesMode = when (selectedFilter) {
                    LostFoundFilter.ALL -> true
                    LostFoundFilter.LOST -> item.type == LostFoundType.LOST
                    LostFoundFilter.FOUND -> item.type == LostFoundType.FOUND
                }
                val matchesItemType = selectedItemTypeId == null || item.itemTypeId == selectedItemTypeId
                val matchesQuery = if (normalizedQuery.isEmpty()) {
                    true
                } else {
                    val itemTypeLabel = itemTypeOptions.firstOrNull { it.id == item.itemTypeId }?.displayTitle().orEmpty()
                    item.title.lowercase().contains(normalizedQuery) ||
                        item.summary.lowercase().contains(normalizedQuery) ||
                        item.location.lowercase().contains(normalizedQuery) ||
                        itemTypeLabel.lowercase().contains(normalizedQuery)
                }
                matchesMode && matchesItemType && matchesQuery
            }
        }

    val isNoResultsState: Boolean
        get() = !isLoading && !isLoadingMore && !isErrorState && visibleItems.isEmpty() && hasActiveFilter && !hasMore

    val isEmptyState: Boolean
        get() = !isLoading && !isLoadingMore && !isErrorState && visibleItems.isEmpty() && !hasActiveFilter && !hasMore

    val hasUnloadedMatchesCandidate: Boolean
        get() = !isLoading && !isErrorState && visibleItems.isEmpty() && hasMore
}

@HiltViewModel
class LostFoundViewModel @Inject constructor(
    private val lostFoundRepository: LostFoundRepository,
    private val displayMapper: LostFoundDisplayMapper
) : ViewModel() {

    private val _state = MutableStateFlow(
        LostFoundUiState(
            itemTypeOptions = lostFoundRepository.currentItemTypeOptions(),
            isLoading = true
        )
    )
    val state: StateFlow<LostFoundUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var loadMoreLostJob: Job? = null
    private var loadMoreFoundJob: Job? = null
    private var loadGeneration = 0L

    init {
        refresh()
    }

    fun selectFilter(filter: LostFoundFilter) {
        _state.update { it.copy(selectedFilter = filter) }
    }

    fun selectItemType(itemTypeId: Int?) {
        _state.update { it.copy(selectedItemTypeId = itemTypeId) }
    }

    fun updateQuery(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun clearQuery() {
        _state.update { it.copy(query = "") }
    }

    fun clearFilters() {
        _state.update {
            it.copy(
                selectedFilter = LostFoundFilter.ALL,
                selectedItemTypeId = null,
                query = ""
            )
        }
    }

    /** Latest refresh wins: an earlier request finishing late never overwrites newer results. */
    fun refresh() {
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadMoreLostJob?.cancel()
        loadMoreFoundJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = true,
                    lostMore = LostFoundLoadMoreState(),
                    foundMore = LostFoundLoadMoreState(),
                    error = null,
                    hasError = false
                )
            }
            val itemTypeOptions = lostFoundRepository.getItemTypeOptions()
                .getOrDefault(_state.value.itemTypeOptions.ifEmpty { lostFoundRepository.currentItemTypeOptions() })
            if (generation != loadGeneration) return@launch
            lostFoundRepository.getItemsPage(lostStart = 0, foundStart = 0)
                .map { page -> page.copy(items = displayMapper.applyItemDefaults(page.items)) }
                .onSuccess { page ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update {
                        it.copy(
                            itemTypeOptions = itemTypeOptions,
                            items = page.items,
                            isLoading = false,
                            lostMore = LostFoundLoadMoreState(),
                            foundMore = LostFoundLoadMoreState(),
                            nextLostStart = page.nextLostStart,
                            nextFoundStart = page.nextFoundStart,
                            hasMoreLost = page.hasMoreLost,
                            hasMoreFound = page.hasMoreFound,
                            error = null,
                            hasError = false
                        )
                    }
                }
                .onFailure { error ->
                    if (generation != loadGeneration) return@onFailure
                    _state.update {
                        it.copy(
                            itemTypeOptions = itemTypeOptions,
                            items = emptyList(),
                            isLoading = false,
                            lostMore = LostFoundLoadMoreState(),
                            foundMore = LostFoundLoadMoreState(),
                            nextLostStart = 0,
                            nextFoundStart = 0,
                            hasMoreLost = false,
                            hasMoreFound = false,
                            error = error.message,
                            hasError = true
                        )
                    }
                }
        }
    }

    /** Loads the next page of each side the selected tab shows; paging state and errors are kept per side. */
    fun loadMore() {
        val current = _state.value
        if (current.isLoading) return
        val showsLost = current.selectedFilter != LostFoundFilter.FOUND
        val showsFound = current.selectedFilter != LostFoundFilter.LOST
        if (showsLost && current.hasMoreLost && !current.lostMore.isLoading) {
            loadMoreLostJob?.cancel()
            loadMoreLostJob = loadMoreSide(lost = true, start = current.nextLostStart)
        }
        if (showsFound && current.hasMoreFound && !current.foundMore.isLoading) {
            loadMoreFoundJob?.cancel()
            loadMoreFoundJob = loadMoreSide(lost = false, start = current.nextFoundStart)
        }
    }

    private fun updateMore(lost: Boolean, transform: (LostFoundLoadMoreState) -> LostFoundLoadMoreState) {
        _state.update {
            if (lost) it.copy(lostMore = transform(it.lostMore)) else it.copy(foundMore = transform(it.foundMore))
        }
    }

    private fun loadMoreSide(lost: Boolean, start: Int): Job {
        val generation = loadGeneration
        return viewModelScope.launch {
            updateMore(lost) { LostFoundLoadMoreState(isLoading = true) }
            lostFoundRepository.getItemsPage(
                lostStart = if (lost) start else 0,
                foundStart = if (lost) 0 else start,
                fetchLost = lost,
                fetchFound = !lost
            )
                .map { page -> page.copy(items = displayMapper.applyItemDefaults(page.items)) }
                .onSuccess { page ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update { existing ->
                        val merged = (existing.items + page.items)
                            .distinctBy { item -> item.id }
                            .sortedByDescending { item -> item.createdAt }
                        if (lost) {
                            existing.copy(
                                items = merged,
                                lostMore = LostFoundLoadMoreState(),
                                nextLostStart = page.nextLostStart,
                                hasMoreLost = page.hasMoreLost
                            )
                        } else {
                            existing.copy(
                                items = merged,
                                foundMore = LostFoundLoadMoreState(),
                                nextFoundStart = page.nextFoundStart,
                                hasMoreFound = page.hasMoreFound
                            )
                        }
                    }
                }
                .onFailure { error ->
                    if (generation != loadGeneration) return@onFailure
                    updateMore(lost) {
                        LostFoundLoadMoreState(isLoading = false, error = error.message, hasError = true)
                    }
                }
        }
    }
}
