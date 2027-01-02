package cn.gdeiassistant.ui.datacenter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.gdeiassistant.data.DataCenterRepository
import cn.gdeiassistant.model.YellowPageCategory
import cn.gdeiassistant.model.YellowPageEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class YellowPageUiState(
    val categories: List<YellowPageCategory> = emptyList(),
    val selectedCategoryId: String? = null,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val error: String? = null
)

/**
 * Resolves the visible campus directory entries:
 * - When [query] is blank, returns entries of the selected category (falling back to the first).
 * - When [query] is non-blank, matches across all categories by department, campus, phone, address, or email.
 */
fun filterYellowPageEntries(
    categories: List<YellowPageCategory>,
    selectedCategoryId: String?,
    query: String
): List<YellowPageEntry> {
    val term = query.trim().lowercase(Locale.ROOT)
    if (term.isEmpty()) {
        val selected = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
        return selected?.items.orEmpty()
    }
    val seen = LinkedHashSet<String>()
    return categories.asSequence()
        .flatMap { it.items.asSequence() }
        .filter { entry ->
            val searchable = listOf(
                entry.section,
                entry.campus,
                entry.majorPhone,
                entry.minorPhone,
                entry.address,
                entry.email
            ).joinToString(" ").lowercase(Locale.ROOT)
            searchable.contains(term) && seen.add(entry.id)
        }
        .toList()
}

@HiltViewModel
class YellowPageViewModel @Inject constructor(
    private val dataCenterRepository: DataCenterRepository
) : ViewModel() {

    private val _state = MutableStateFlow(YellowPageUiState(isLoading = true))
    val state: StateFlow<YellowPageUiState> = _state.asStateFlow()

    private var loadGeneration = 0L

    init {
        refresh()
    }

    fun selectCategory(categoryId: String) {
        _state.update { it.copy(selectedCategoryId = categoryId, searchQuery = "") }
    }

    fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun refresh() {
        val generation = ++loadGeneration
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            dataCenterRepository.getYellowPages()
                .onSuccess { categories ->
                    if (generation != loadGeneration) return@onSuccess
                    _state.update { state ->
                        state.copy(
                            categories = categories,
                            selectedCategoryId = state.selectedCategoryId
                                ?.takeIf { selected -> categories.any { it.id == selected } }
                                ?: categories.firstOrNull()?.id,
                            isLoading = false,
                            error = null
                        )
                    }
                }
                .onFailure { error ->
                    if (generation != loadGeneration) return@onFailure
                    _state.update { it.copy(categories = emptyList(), isLoading = false, error = error.message) }
                }
        }
    }
}
