package cn.gdeiassistant.ui.lostfound

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LockPerson
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.LostFoundDetail
import cn.gdeiassistant.model.LostFoundItem
import cn.gdeiassistant.model.LostFoundItemState
import cn.gdeiassistant.model.LostFoundType
import cn.gdeiassistant.model.lostFoundItemTypeTitle
import cn.gdeiassistant.ui.components.AppTopBar
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanInfoRow
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanPillChip
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.LingnanUnderlineTabs
import cn.gdeiassistant.ui.components.RemoteAvatar
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeDetailBottomBar
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.components.TradeHeroImageGallery
import cn.gdeiassistant.ui.components.TradeImagePreviewDialog
import cn.gdeiassistant.ui.components.TradeLoadingPane
import cn.gdeiassistant.ui.components.TradeNoResultsState
import cn.gdeiassistant.ui.components.TradeThumbnailBox
import cn.gdeiassistant.ui.components.ValuePlaceholder
import cn.gdeiassistant.ui.components.copyTradeContact
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.withTabularNumbers
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LostFoundScreen(navController: NavHostController) {
    val viewModel: LostFoundViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val filterEntries = LostFoundFilter.entries
    val filterLabels = listOf(
        stringResource(R.string.lost_found_filter_all),
        stringResource(R.string.lost_found_filter_lost),
        stringResource(R.string.lost_found_filter_found)
    )

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.LOST_FOUND_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.LOST_FOUND_REFRESH_FLAG] = false
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = "",
                onBackClick = navController::popBackStack,
                actions = {
                    TextButton(onClick = { navController.navigate(Routes.LOST_FOUND_PROFILE) }) {
                        Text(
                            text = stringResource(R.string.lost_found_my_items_title),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.lost_found_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate(Routes.LOST_FOUND_PUBLISH) },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 4.dp,
                    pressedElevation = 6.dp
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null
                    )
                    Text(
                        text = stringResource(R.string.lost_found_publish_title),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isLoading && state.items.isNotEmpty(),
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    LingnanPageHeader(
                        subtitle = stringResource(R.string.lost_found_v4_eyebrow),
                        title = stringResource(R.string.lost_found_title)
                    )
                }
                item {
                    LingnanUnderlineTabs(
                        labels = filterLabels,
                        selectedIndex = filterEntries.indexOf(state.selectedFilter).coerceAtLeast(0),
                        onSelect = { index -> viewModel.selectFilter(filterEntries[index]) }
                    )
                }
                item {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::updateQuery,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.lost_found_search_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (state.query.isNotBlank()) {
                                IconButton(onClick = viewModel::clearQuery) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.lost_found_search_clear),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = LingnanFieldShape,
                        colors = lingnanTextFieldColors(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                    )
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LingnanPillChip(
                            text = stringResource(R.string.lost_found_item_type_all),
                            selected = state.selectedItemTypeId == null,
                            onClick = { viewModel.selectItemType(null) },
                            surfaceUnselected = true
                        )
                        state.itemTypeOptions.forEach { option ->
                            LingnanPillChip(
                                text = option.displayTitle(),
                                selected = state.selectedItemTypeId == option.id,
                                onClick = { viewModel.selectItemType(option.id) },
                                surfaceUnselected = true
                            )
                        }
                    }
                }
                when {
                    state.isLoading && state.items.isEmpty() -> {
                        item { TradeLoadingPane() }
                    }
                    state.isErrorState && state.items.isEmpty() -> {
                        item {
                            TradeErrorState(
                                message = state.error,
                                retryLabel = stringResource(R.string.lost_found_retry),
                                onRetry = viewModel::refresh,
                                icon = Icons.Rounded.LockPerson
                            )
                        }
                    }
                    state.isNoResultsState -> {
                        item {
                            TradeNoResultsState(
                                message = stringResource(R.string.lost_found_no_results),
                                clearLabel = stringResource(R.string.lost_found_clear_filters),
                                onClear = viewModel::clearFilters,
                                icon = Icons.Rounded.LockPerson
                            )
                        }
                    }
                    state.isEmptyState -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp)
                            ) {
                                EmptyState(
                                    icon = Icons.Rounded.LockPerson,
                                    category = EmptyCategory.Life,
                                    message = stringResource(R.string.lost_found_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    state.hasUnloadedMatchesCandidate -> {
                        item(key = "lost_found_unloaded_matches") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                ) {
                                    EmptyState(
                                        icon = Icons.Rounded.LockPerson,
                                        category = EmptyCategory.Life,
                                        message = stringResource(R.string.lost_found_no_matches_loaded_yet),
                                        supporting = if (state.isLoadMoreErrorState) {
                                            state.loadMoreError?.takeIf { it.isNotBlank() }
                                                ?: stringResource(R.string.load_failed)
                                        } else {
                                            null
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TintButton(
                                        text = if (state.isLoadingMore) {
                                            stringResource(R.string.lost_found_loading_more)
                                        } else {
                                            stringResource(R.string.lost_found_load_more)
                                        },
                                        onClick = viewModel::loadMore,
                                        enabled = !state.isLoadingMore
                                    )
                                    if (state.hasActiveFilter) {
                                        GhostButton(
                                            text = stringResource(R.string.lost_found_clear_filters),
                                            onClick = viewModel::clearFilters,
                                            borderColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item {
                                StatusBanner(
                                    title = stringResource(R.string.load_failed),
                                    body = state.error.orEmpty(),
                                    icon = Icons.Rounded.LockPerson
                                )
                            }
                        }
                        items(state.visibleItems, key = { it.id }) { item ->
                            val itemTypeLabel = state.itemTypeOptions
                                .firstOrNull { it.id == item.itemTypeId }
                                ?.displayTitle()
                                ?: lostFoundItemTypeTitle(item.itemTypeId)
                            LostFoundItemRow(
                                item = item,
                                itemTypeLabel = itemTypeLabel,
                                onClick = { navController.navigate(Routes.lostFoundDetail(item.id)) }
                            )
                        }
                        if (state.hasMore) {
                            item(key = "lost_found_load_more") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (state.isLoadMoreErrorState) {
                                        Text(
                                            text = state.loadMoreError?.takeIf { it.isNotBlank() }
                                                ?: stringResource(R.string.load_failed),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    GhostButton(
                                        text = if (state.isLoadingMore) {
                                            stringResource(R.string.lost_found_loading_more)
                                        } else {
                                            stringResource(R.string.lost_found_load_more)
                                        },
                                        onClick = viewModel::loadMore,
                                        enabled = !state.isLoadingMore,
                                        borderColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LostFoundDetailScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: LostFoundDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    val rawContact = listOfNotNull(
        detail?.contactQQ?.trim()?.takeIf(String::isNotBlank)?.let { stringResource(R.string.lost_found_contact_qq, it) },
        detail?.contactWechat?.trim()?.takeIf(String::isNotBlank)?.let { stringResource(R.string.lost_found_contact_wechat, it) },
        detail?.contactPhone?.trim()?.takeIf(String::isNotBlank)?.let { stringResource(R.string.lost_found_contact_phone, it) }
    ).joinToString(" / ")
    val hasContact = rawContact.isNotBlank()
    val contactHint = rawContact.ifBlank { stringResource(R.string.lost_found_contact_private) }
    val copyLabel = stringResource(R.string.lost_found_contact_title)
    val copiedToast = stringResource(R.string.lost_found_contact_copied)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = "",
                onBackClick = navController::popBackStack,
                actions = {
                    IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.lost_found_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            if (detail != null && !state.isLoading && !state.isErrorState) {
                TradeDetailBottomBar(
                    copyLabel = stringResource(R.string.lost_found_copy_contact),
                    primaryLabel = stringResource(R.string.lost_found_contact_owner),
                    copyEnabled = hasContact,
                    onCopy = {
                        copyTradeContact(
                            context = context,
                            label = copyLabel,
                            value = rawContact,
                            copiedMessage = copiedToast
                        )
                    },
                    onPrimary = {
                        if (hasContact) {
                            copyTradeContact(
                                context = context,
                                label = copyLabel,
                                value = rawContact,
                                copiedMessage = contactHint
                            )
                        } else {
                            Toast.makeText(context, contactHint, Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when {
                state.isLoading -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            TradeLoadingPane()
                        }
                    }
                }
                state.isErrorState -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            TradeErrorState(
                                message = state.error,
                                retryLabel = stringResource(R.string.lost_found_retry),
                                onRetry = viewModel::refresh,
                                icon = Icons.Rounded.LockPerson
                            )
                        }
                    }
                }
                detail == null -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .padding(horizontal = 20.dp)
                        ) {
                            EmptyState(
                                icon = Icons.Rounded.LockPerson,
                                category = EmptyCategory.LoadError,
                                message = stringResource(R.string.lost_found_detail_missing),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                else -> {
                    item {
                        TradeHeroImageGallery(
                            imageUrls = detail.imageUrls,
                            contentDescription = detail.item.title,
                            onImageClick = { url -> previewImageUrl = url }
                        )
                    }
                    item {
                        LostFoundDetailBody(
                            detail = detail,
                            contactHint = contactHint,
                            onOpenOwner = detail.ownerAuthorId?.takeIf { it.isNotBlank() }?.let { authorId ->
                                { navController.navigate(Routes.socialUser(authorId)) }
                            }
                        )
                    }
                }
            }
        }
    }

    TradeImagePreviewDialog(
        imageUrl = previewImageUrl,
        contentDescription = detail?.item?.title.orEmpty(),
        onDismiss = { previewImageUrl = null }
    )
}

@Composable
private fun LostFoundDetailBody(
    detail: LostFoundDetail,
    contactHint: String,
    onOpenOwner: (() -> Unit)?
) {
    val ownerLabel = detail.ownerNickname ?: detail.ownerUsername ?: ValuePlaceholder
    val itemTypeLabel = lostFoundItemTypeTitle(detail.item.itemTypeId)
    val stateLabel = lostFoundStateLabel(detail.item.state)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LingnanStatusTag(
                    text = lostFoundTypeLabel(detail.item.type),
                    tone = if (detail.item.type == LostFoundType.LOST) LingnanTagTone.KAPOK else LingnanTagTone.PRIMARY
                )
                LingnanStatusTag(
                    text = itemTypeLabel,
                    tone = LingnanTagTone.NEUTRAL
                )
            }
            LingnanStatusTag(
                text = stateLabel,
                tone = lostFoundStateTone(detail.item.state)
            )
        }
        Text(
            text = detail.item.title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                lineHeight = 28.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "${detail.item.createdAt} · ${detail.item.location}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp).withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = detail.description,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 25.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onOpenOwner != null) {
                        Modifier.clickable(role = Role.Button, onClick = onOpenOwner)
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteAvatar(
                imageModel = detail.ownerAvatarUrl,
                fallbackLabel = ownerLabel,
                size = 42.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = ownerLabel,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detail.ownerUsername ?: stateLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onOpenOwner != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Column(modifier = Modifier.fillMaxWidth()) {
            LingnanSectionTitle(title = stringResource(R.string.lost_found_owner_title))
            Spacer(modifier = Modifier.height(4.dp))
            LingnanInfoRow(
                label = stringResource(R.string.lost_found_owner_name_label),
                value = ownerLabel
            )
            LingnanInfoRow(
                label = stringResource(R.string.lost_found_item_type_label),
                value = itemTypeLabel
            )
            LingnanInfoRow(
                label = stringResource(R.string.lost_found_location_label),
                value = detail.item.location
            )
            LingnanInfoRow(
                label = stringResource(R.string.lost_found_status_label),
                value = stateLabel
            )
            LingnanInfoRow(
                label = stringResource(R.string.lost_found_contact_title),
                value = contactHint,
                showBottomDivider = false
            )
        }
    }
}

@Composable
fun LostFoundProfileScreen(navController: NavHostController) {
    val viewModel: LostFoundProfileViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var actionMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingMarkItemId by remember { mutableStateOf<String?>(null) }
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LostFoundProfileEvent.ShowMessage -> {
                    actionMessage = event.message
                }
            }
        }
    }

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.LOST_FOUND_PROFILE_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.LOST_FOUND_PROFILE_REFRESH_FLAG] = false
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.lost_found_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.lost_found_title),
                title = stringResource(R.string.lost_found_profile_title)
            )
        }
        when {
            state.isLoading && state.summary == null -> item { TradeLoadingPane() }
            state.isErrorState && state.summary == null -> item {
                TradeErrorState(
                    message = state.error,
                    retryLabel = stringResource(R.string.lost_found_retry),
                    onRetry = viewModel::refresh,
                    icon = Icons.Rounded.Person
                )
            }
            state.summary == null -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Person,
                        category = EmptyCategory.Life,
                        message = stringResource(R.string.lost_found_profile_empty),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                val summary = requireNotNull(state.summary)
                if (state.isErrorState) {
                    item {
                        TradeRetryBanner(
                            message = state.error,
                            retryLabel = stringResource(R.string.lost_found_retry),
                            onRetry = viewModel::refresh
                        )
                    }
                }
                item {
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RemoteAvatar(
                                imageModel = summary.avatarUrl,
                                fallbackLabel = summary.nickname,
                                size = 56.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = summary.nickname,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 22.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (summary.introduction.isNotBlank()) {
                                    Text(
                                        text = summary.introduction,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            LostFoundStatColumn(
                                value = summary.lost.size.toString(),
                                label = stringResource(R.string.lost_found_profile_tab_lost)
                            )
                            LostFoundStatColumn(
                                value = summary.found.size.toString(),
                                label = stringResource(R.string.lost_found_profile_tab_found)
                            )
                            LostFoundStatColumn(
                                value = summary.didFound.size.toString(),
                                label = stringResource(R.string.lost_found_profile_tab_did_found)
                            )
                        }
                    }
                }
                actionMessage?.let { message ->
                    item {
                        SurfaceCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                item {
                    LingnanUnderlineTabs(
                        labels = listOf(
                            stringResource(R.string.lost_found_profile_tab_lost),
                            stringResource(R.string.lost_found_profile_tab_found),
                            stringResource(R.string.lost_found_profile_tab_did_found)
                        ),
                        selectedIndex = state.selectedTab.ordinal,
                        onSelect = { index -> viewModel.selectTab(LostFoundProfileTab.entries[index]) }
                    )
                }
                item {
                    AnimatedContent(
                        targetState = state.selectedTab to state.visibleItems,
                        label = "lost_found_profile_tab"
                    ) { contentState ->
                        val selectedTab = contentState.first
                        val visibleItems = contentState.second
                        if (visibleItems.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                            ) {
                                EmptyState(
                                    icon = Icons.Rounded.LockPerson,
                                    category = EmptyCategory.Life,
                                    message = stringResource(R.string.lost_found_profile_tab_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                visibleItems.forEach { item ->
                                    LostFoundProfileRow(
                                        item = item,
                                        tab = selectedTab,
                                        onOpen = { navController.navigate(Routes.lostFoundDetail(item.id)) },
                                        onEdit = { navController.navigate(Routes.lostFoundEdit(item.id)) },
                                        onRequestMarkDidFound = { pendingMarkItemId = item.id }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingMarkItemId?.let { itemId ->
        AlertDialog(
            onDismissRequest = { pendingMarkItemId = null },
            title = { Text(text = stringResource(R.string.lost_found_action_mark_found)) },
            text = { Text(text = stringResource(R.string.lost_found_mark_found_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingMarkItemId = null
                        viewModel.markDidFound(itemId)
                    }
                ) {
                    Text(text = stringResource(R.string.lost_found_action_mark_found))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingMarkItemId = null }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun LostFoundStatColumn(value: String, label: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Serif,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            ).withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LostFoundItemRow(
    item: LostFoundItem,
    itemTypeLabel: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TradeThumbnailBox(
                imageModel = item.previewImageUrl,
                contentDescription = item.title
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$itemTypeLabel · ${item.location}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.summary.isNotBlank()) {
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = item.createdAt,
                    style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            LingnanStatusTag(
                text = lostFoundTypeLabel(item.type),
                tone = if (item.type == LostFoundType.LOST) LingnanTagTone.KAPOK else LingnanTagTone.PRIMARY
            )
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun LostFoundProfileRow(
    item: LostFoundItem,
    tab: LostFoundProfileTab,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onRequestMarkDidFound: () -> Unit
) {
    val itemTypeLabel = lostFoundItemTypeTitle(item.itemTypeId)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TradeThumbnailBox(
                imageModel = item.previewImageUrl,
                contentDescription = item.title
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$itemTypeLabel · ${item.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.createdAt,
                    style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LingnanStatusTag(
                    text = lostFoundTypeLabel(item.type),
                    tone = if (item.type == LostFoundType.LOST) LingnanTagTone.KAPOK else LingnanTagTone.PRIMARY
                )
                if (tab == LostFoundProfileTab.DID_FOUND || item.state == LostFoundItemState.RESOLVED) {
                    LingnanStatusTag(
                        text = stringResource(R.string.lost_found_status_resolved),
                        tone = LingnanTagTone.NEUTRAL
                    )
                }
            }
        }
        if (tab != LostFoundProfileTab.DID_FOUND) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GhostButton(
                    text = stringResource(R.string.lost_found_action_edit),
                    onClick = onEdit
                )
                TintButton(
                    text = stringResource(R.string.lost_found_action_mark_found),
                    onClick = onRequestMarkDidFound
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun lostFoundTypeLabel(type: LostFoundType): String {
    return when (type) {
        LostFoundType.LOST -> stringResource(R.string.lost_found_filter_lost)
        LostFoundType.FOUND -> stringResource(R.string.lost_found_filter_found)
    }
}

private fun lostFoundStateTone(state: LostFoundItemState): LingnanTagTone {
    return when (state) {
        LostFoundItemState.ACTIVE -> LingnanTagTone.PRIMARY
        LostFoundItemState.RESOLVED -> LingnanTagTone.NEUTRAL
        LostFoundItemState.SYSTEM_DELETED -> LingnanTagTone.KAPOK
        LostFoundItemState.UNKNOWN -> LingnanTagTone.NEUTRAL
    }
}

@Composable
private fun lostFoundStateLabel(state: LostFoundItemState): String = when (state) {
    LostFoundItemState.ACTIVE -> stringResource(R.string.lost_found_status_active)
    LostFoundItemState.RESOLVED -> stringResource(R.string.lost_found_status_resolved)
    LostFoundItemState.UNKNOWN -> ValuePlaceholder
    LostFoundItemState.SYSTEM_DELETED -> stringResource(R.string.lost_found_status_deleted)
}
