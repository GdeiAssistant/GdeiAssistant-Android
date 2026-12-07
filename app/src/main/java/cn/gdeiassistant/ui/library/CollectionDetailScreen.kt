package cn.gdeiassistant.ui.library

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.data.LibraryRepository
import cn.gdeiassistant.model.CollectionDetailInfo
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.KeyValueRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanBookSpine
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.LingnanTypography
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CollectionDetailUiState(
    val detail: CollectionDetailInfo? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class CollectionDetailViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle,
    private val repository: LibraryRepository
) : ViewModel() {

    private val detailUrl: String = savedStateHandle.get<String>(Routes.LIBRARY_COLLECTION_DETAIL_URL).orEmpty()

    private val _state = MutableStateFlow(CollectionDetailUiState())
    val state: StateFlow<CollectionDetailUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (detailUrl.isBlank()) {
            _state.update { it.copy(isLoading = false, error = context.getString(R.string.library_collection_detail_missing_url)) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            repository.getCollectionDetail(detailUrl)
                .onSuccess { detail ->
                    _state.update { it.copy(detail = detail, isLoading = false, error = null) }
                }
                .onFailure { error ->
                    _state.update { it.copy(detail = null, isLoading = false, error = error.message) }
                }
        }
    }
}

@Composable
fun CollectionDetailScreen(navController: NavHostController) {
    val viewModel: CollectionDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.library_title),
                title = stringResource(R.string.library_collection_detail_title)
            )
        }
        when {
            state.isLoading -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.AutoStories,
                        message = stringResource(R.string.library_collection_detail_loading),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            !state.error.isNullOrBlank() && state.detail == null -> item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.error.orEmpty(),
                    icon = Icons.Rounded.AutoStories
                )
            }
            state.detail == null -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.AutoStories,
                        category = EmptyCategory.LoadError,
                        message = stringResource(R.string.library_collection_missing),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                val detail = requireNotNull(state.detail)
                item {
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Text(
                            text = detail.title,
                            style = LingnanTypography.cardTitle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (detail.author.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = detail.author,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        DetailHairlineRow(stringResource(R.string.library_collection_detail_principal), detail.principal)
                        DetailHairlineRow(stringResource(R.string.library_collection_detail_publisher), detail.publisher)
                        DetailHairlineRow(stringResource(R.string.library_collection_detail_price), detail.price)
                        DetailHairlineRow(stringResource(R.string.library_collection_detail_physical), detail.physicalDescription)
                        DetailHairlineRow(stringResource(R.string.library_collection_detail_subject), detail.subjectTheme)
                        DetailHairlineRow(stringResource(R.string.library_collection_detail_classification), detail.classification)
                    }
                }
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LingnanSectionTitle(
                            title = stringResource(R.string.library_collection_distribution_title),
                            meta = detail.distributions.size.toString()
                        )
                        if (detail.distributions.isEmpty()) {
                            Text(
                                text = stringResource(R.string.library_collection_distribution_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            detail.distributions.forEach { distribution ->
                                HairlineListRow(
                                    title = distribution.location,
                                    subtitle = "${distribution.callNumber} · ${distribution.state} · ${distribution.barcode}",
                                    leading = { LingnanBookSpine() },
                                    showChevron = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailHairlineRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        KeyValueRow(label = label, value = value)
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}
