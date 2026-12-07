package cn.gdeiassistant.ui.library

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.CollectionBorrowItem
import cn.gdeiassistant.model.CollectionSearchItem
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanBookSpine
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import cn.gdeiassistant.ui.util.resolve
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LibraryScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: LibraryViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var renewTarget by remember { mutableStateOf<CollectionBorrowItem?>(null) }
    var renewPassword by rememberSaveable { mutableStateOf("") }
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val refreshState = savedStateHandle?.getStateFlow(Routes.LIBRARY_REFRESH_FLAG, false)
    val needsRefresh by (refreshState?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is LibraryEvent.ShowMessage -> {
                    Toast.makeText(context, event.message.resolve(context), Toast.LENGTH_LONG).show()
                }
                LibraryEvent.RenewSucceeded -> {
                    renewTarget = null
                    renewPassword = ""
                }
            }
        }
    }

    renewTarget?.let { item ->
        LibraryRenewPasswordDialog(
            password = renewPassword,
            isSubmitting = state.renewingId == item.id,
            errorMessage = if (state.renewingId == item.id) null else state.renewError,
            onPasswordChange = { renewPassword = it },
            onDismiss = {
                renewTarget = null
                renewPassword = ""
                viewModel.clearRenewError()
            },
            onConfirm = {
                viewModel.renewBook(item, renewPassword)
            }
        )
    }

    LaunchedEffect(needsRefresh) {
        if (needsRefresh && state.borrowPassword.isNotBlank()) {
            viewModel.loadBorrowedBooks()
            savedStateHandle?.set(Routes.LIBRARY_REFRESH_FLAG, false)
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isRefreshing) {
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
                subtitle = "${stringResource(R.string.library_collection_search_title)} · ${stringResource(R.string.library_borrow_title)}",
                title = stringResource(R.string.library_title)
            )
        }
        item {
            SearchSection(
                keyword = state.searchKeyword,
                borrowedCount = state.borrowedCount,
                searchCount = state.searchResults.size,
                currentPage = state.currentPage,
                totalPages = state.totalPages,
                isSearching = state.isSearching,
                onKeywordChange = viewModel::updateSearchKeyword,
                onSearch = viewModel::search,
                onClear = viewModel::clearSearch,
                onPreviousPage = viewModel::goToPreviousPage,
                onNextPage = viewModel::goToNextPage
            )
        }
        if (!state.searchError.isNullOrBlank()) {
            item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.searchError.orEmpty(),
                    icon = Icons.Rounded.Search
                )
            }
        }
        item {
            AnimatedContent(
                targetState = Triple(state.searchKeyword.isNotBlank(), state.searchResults.isNotEmpty(), state.isSearching),
                label = "library-search-results"
            ) { (hasKeyword, hasResults, isSearching) ->
                when {
                    isSearching -> EmptySection(
                        icon = Icons.Rounded.Search,
                        message = stringResource(R.string.library_collection_loading)
                    )
                    hasResults -> Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LingnanSectionTitle(
                            title = stringResource(R.string.library_collection_result_title),
                            meta = stringResource(R.string.library_collection_result_subtitle, state.searchResults.size)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        state.searchResults.forEach { item ->
                            SearchResultRow(
                                item = item,
                                onClick = { navController.navigate(Routes.libraryCollectionDetail(item.detailUrl)) }
                            )
                        }
                    }
                    hasKeyword -> EmptySection(
                        icon = Icons.Rounded.Search,
                        message = stringResource(R.string.library_collection_search_empty),
                        category = EmptyCategory.NoResults
                    )
                    else -> Spacer(modifier = Modifier.height(0.dp))
                }
            }
        }
        item {
            BorrowSection(
                password = state.borrowPassword,
                hasLoadedBorrowedBooks = state.hasLoadedBorrowedBooks,
                isLoading = state.isBorrowLoading,
                error = state.borrowError,
                items = state.borrowedItems,
                renewingId = state.renewingId,
                onPasswordChange = viewModel::updateBorrowPassword,
                onRefresh = viewModel::loadBorrowedBooks,
                onRenew = { item ->
                    viewModel.clearRenewError()
                    renewTarget = item
                    renewPassword = state.borrowPassword
                },
                onOpenDetail = { item ->
                    navController.currentBackStackEntry?.savedStateHandle?.set(Routes.LIBRARY_DETAIL_BOOK, item)
                    navController.navigate(Routes.LIBRARY_DETAIL)
                }
            )
        }
    }
}

@Composable
private fun SearchSection(
    keyword: String,
    borrowedCount: Int,
    searchCount: Int,
    currentPage: Int,
    totalPages: Int,
    isSearching: Boolean,
    onKeywordChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit
) {
    val fieldColors = lingnanTextFieldColors()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = keyword,
            onValueChange = onKeywordChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(text = stringResource(R.string.library_collection_search_label)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (keyword.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.library_collection_clear_action),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            singleLine = true,
            shape = LingnanFieldShape,
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (!isSearching) onSearch() })
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TintButton(
                text = stringResource(R.string.library_collection_search_action),
                onClick = onSearch,
                enabled = !isSearching,
                icon = Icons.Rounded.Search,
                modifier = Modifier.weight(1f)
            )
            GhostButton(
                text = stringResource(R.string.library_collection_clear_action),
                onClick = onClear,
                enabled = keyword.isNotBlank(),
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            text = "${stringResource(R.string.library_collection_metric_borrowed)} $borrowedCount · ${stringResource(R.string.library_collection_metric_search)} $searchCount",
            style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (totalPages > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.library_collection_result_pages, totalPages),
                    style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onPreviousPage,
                        enabled = currentPage > 1 && !isSearching
                    ) {
                        Text(text = stringResource(R.string.library_page_previous))
                    }
                    Text(
                        text = stringResource(R.string.library_page_indicator, currentPage, totalPages),
                        style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    TextButton(
                        onClick = onNextPage,
                        enabled = currentPage < totalPages && !isSearching
                    ) {
                        Text(text = stringResource(R.string.library_page_next))
                    }
                }
            }
        }
    }
}

@Composable
private fun BorrowSection(
    password: String,
    hasLoadedBorrowedBooks: Boolean,
    isLoading: Boolean,
    error: String?,
    items: List<CollectionBorrowItem>,
    renewingId: String?,
    onPasswordChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onRenew: (CollectionBorrowItem) -> Unit,
    onOpenDetail: (CollectionBorrowItem) -> Unit
) {
    val fieldColors = lingnanTextFieldColors()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LingnanSectionTitle(
            title = stringResource(R.string.library_borrow_title),
            meta = if (hasLoadedBorrowedBooks) items.size.toString() else null
        )
        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.library_borrow_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = { Text(text = stringResource(R.string.library_borrow_password_label)) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { if (!isLoading) onRefresh() }),
                singleLine = true,
                shape = LingnanFieldShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            TintButton(
                text = if (hasLoadedBorrowedBooks) {
                    stringResource(R.string.library_borrow_refresh_action)
                } else {
                    stringResource(R.string.library_borrow_query_action)
                },
                onClick = onRefresh,
                enabled = !isLoading,
                icon = Icons.Rounded.Sync,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (!error.isNullOrBlank()) {
            StatusBanner(
                title = stringResource(R.string.load_failed),
                body = error,
                icon = Icons.Rounded.LocalLibrary
            )
        }
        AnimatedContent(
            targetState = Triple(hasLoadedBorrowedBooks, isLoading, items.isEmpty()),
            label = "library-borrowed"
        ) { (hasLoaded, loading, empty) ->
            when {
                !hasLoaded && !loading -> EmptySection(
                    icon = Icons.Rounded.LocalLibrary,
                    message = stringResource(R.string.library_borrow_idle)
                )
                loading && empty -> EmptySection(
                    icon = Icons.Rounded.LocalLibrary,
                    message = stringResource(R.string.library_borrow_loading)
                )
                empty -> EmptySection(
                    icon = Icons.Rounded.LocalLibrary,
                    message = stringResource(R.string.library_empty),
                    category = EmptyCategory.Life
                )
                else -> Column(modifier = Modifier.fillMaxWidth()) {
                    items.forEach { item ->
                        BorrowBookRow(
                            item = item,
                            isRenewing = renewingId == item.id,
                            onRenew = { onRenew(item) },
                            onClick = { onOpenDetail(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryRenewPasswordDialog(
    password: String,
    isSubmitting: Boolean,
    errorMessage: String?,
    onPasswordChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.library_renew_dialog_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.library_renew_dialog_message),
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    label = { Text(text = stringResource(R.string.library_borrow_password_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    shape = LingnanFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isSubmitting) {
                Text(text = if (isSubmitting) stringResource(R.string.library_renew_loading) else stringResource(R.string.library_detail_renew_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(text = stringResource(android.R.string.cancel))
            }
        }
    )
}

@Composable
private fun SearchResultRow(
    item: CollectionSearchItem,
    onClick: () -> Unit
) {
    val subtitle = listOf(item.author, item.publisher)
        .map(String::trim)
        .filter(String::isNotEmpty)
        .joinToString(" · ")
    HairlineListRow(
        title = item.title,
        subtitle = subtitle.ifEmpty { null },
        leading = { LingnanBookSpine() },
        showChevron = true,
        showBottomDivider = true,
        onClick = onClick
    )
}

@Composable
private fun BorrowBookRow(
    item: CollectionBorrowItem,
    isRenewing: Boolean,
    onRenew: () -> Unit,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            LingnanBookSpine(modifier = Modifier.padding(top = 2.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.author.isNotBlank()) {
                    Text(
                        text = item.author,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = stringResource(R.string.library_collection_borrow_line, item.borrowDate, item.returnDate, item.renewCount),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp).withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GhostButton(
                        text = stringResource(R.string.library_detail_title),
                        icon = Icons.Rounded.AutoStories,
                        onClick = onClick,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TintButton(
                        text = if (isRenewing) {
                            stringResource(R.string.library_renew_loading)
                        } else {
                            stringResource(R.string.library_renew)
                        },
                        icon = Icons.Rounded.Sync,
                        onClick = onRenew,
                        enabled = !isRenewing,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Text(
                text = item.returnDate,
                style = MaterialTheme.typography.labelMedium.withTabularNumbers(),
                color = MaterialTheme.extendedColors.warmAccent,
                maxLines = 1
            )
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EmptySection(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String,
    category: EmptyCategory? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    ) {
        EmptyState(
            icon = icon,
            category = category,
            message = message,
            modifier = Modifier.fillMaxSize()
        )
    }
}
