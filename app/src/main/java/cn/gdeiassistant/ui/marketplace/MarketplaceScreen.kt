package cn.gdeiassistant.ui.marketplace

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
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
import cn.gdeiassistant.model.MarketplaceDetail
import cn.gdeiassistant.model.MarketplaceItem
import cn.gdeiassistant.model.MarketplaceItemState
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
import cn.gdeiassistant.ui.components.LingnanTagShape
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
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import kotlinx.coroutines.flow.collectLatest
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketplaceScreen(navController: NavHostController) {
    val viewModel: MarketplaceViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.MARKETPLACE_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.MARKETPLACE_REFRESH_FLAG] = false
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
                    TextButton(onClick = { navController.navigate(Routes.MARKETPLACE_PROFILE) }) {
                        Text(
                            text = stringResource(R.string.marketplace_my_items_title),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.marketplace_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { navController.navigate(Routes.MARKETPLACE_PUBLISH) },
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
                        text = stringResource(R.string.marketplace_publish_title),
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
                        subtitle = stringResource(R.string.marketplace_v4_eyebrow),
                        title = stringResource(R.string.marketplace_title)
                    )
                }
                item {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::updateQuery,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.marketplace_search_label),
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (state.query.isNotBlank()) {
                                    IconButton(onClick = viewModel::clearQuery) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.marketplace_search_clear_action),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = viewModel::submitSearch) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = stringResource(R.string.marketplace_search_action),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        },
                        singleLine = true,
                        shape = LingnanFieldShape,
                        colors = lingnanTextFieldColors(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.submitSearch() })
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
                            text = stringResource(R.string.marketplace_filter_all),
                            selected = state.selectedTypeId == null,
                            onClick = { viewModel.selectType(null) },
                            surfaceUnselected = true
                        )
                        state.typeOptions.forEach { option ->
                            LingnanPillChip(
                                text = option.displayTitle(),
                                selected = state.selectedTypeId == option.id,
                                onClick = { viewModel.selectType(option.id) },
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
                                retryLabel = stringResource(R.string.marketplace_retry),
                                onRetry = viewModel::refresh,
                                icon = Icons.Rounded.AccountBalanceWallet
                            )
                        }
                    }
                    state.isNoResultsState -> {
                        item {
                            TradeNoResultsState(
                                message = stringResource(R.string.marketplace_no_results),
                                clearLabel = stringResource(R.string.marketplace_clear_filters),
                                onClear = viewModel::clearFilters,
                                icon = Icons.Rounded.AccountBalanceWallet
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
                                    icon = Icons.Rounded.AccountBalanceWallet,
                                    category = EmptyCategory.Life,
                                    message = stringResource(R.string.marketplace_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item {
                                StatusBanner(
                                    title = stringResource(R.string.load_failed),
                                    body = state.error.orEmpty(),
                                    icon = Icons.Rounded.AccountBalanceWallet
                                )
                            }
                        }
                        val rows = state.items.chunked(2)
                        items(rows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                MarketplaceGridCard(
                                    item = pair[0],
                                    onClick = { navController.navigate(Routes.marketplaceDetail(pair[0].id)) },
                                    modifier = Modifier.weight(1f)
                                )
                                if (pair.size > 1) {
                                    MarketplaceGridCard(
                                        item = pair[1],
                                        onClick = { navController.navigate(Routes.marketplaceDetail(pair[1].id)) },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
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
fun MarketplaceDetailScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: MarketplaceDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    val rawContact = listOfNotNull(
        detail?.contactQQ?.trim()?.takeIf(String::isNotBlank)?.let { stringResource(R.string.marketplace_contact_qq, it) },
        detail?.contactPhone?.trim()?.takeIf(String::isNotBlank)?.let { stringResource(R.string.marketplace_contact_phone, it) }
    ).joinToString(" / ")
    val hasContact = rawContact.isNotBlank()
    val contactHint = rawContact.ifBlank { stringResource(R.string.marketplace_contact_private) }
    val copyLabel = stringResource(R.string.marketplace_contact_title)
    val copiedToast = stringResource(R.string.marketplace_contact_copied)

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
                            contentDescription = stringResource(R.string.marketplace_refresh),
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
                    copyLabel = stringResource(R.string.marketplace_copy_contact),
                    primaryLabel = stringResource(R.string.marketplace_contact_seller),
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
                                retryLabel = stringResource(R.string.marketplace_retry),
                                onRetry = viewModel::refresh,
                                icon = Icons.Rounded.AccountBalanceWallet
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
                                icon = Icons.Rounded.AccountBalanceWallet,
                                category = EmptyCategory.LoadError,
                                message = stringResource(R.string.marketplace_detail_missing),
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
                        MarketplaceDetailBody(
                            detail = detail,
                            contactHint = contactHint,
                            onOpenSeller = detail.sellerAuthorId?.takeIf { it.isNotBlank() }?.let { authorId ->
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
private fun MarketplaceDetailBody(
    detail: MarketplaceDetail,
    contactHint: String,
    onOpenSeller: (() -> Unit)?
) {
    val sellerLabel = detail.sellerNickname ?: detail.item.sellerName
    val collegeLabel = detail.displaySellerCollege()
    val majorLabel = detail.displaySellerMajor()
    val gradeLabel = detail.sellerEnrollment?.let {
        stringResource(R.string.marketplace_seller_grade_suffix, it)
    } ?: detail.sellerGrade
    val sellerSubtitle = listOfNotNull(collegeLabel, majorLabel, gradeLabel)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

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
            Text(
                text = String.format(Locale.ROOT, "¥%.2f", detail.item.price),
                style = LingnanTypography.pageTitle.withTabularNumbers(),
                color = MaterialTheme.extendedColors.warmAccent
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LingnanStatusTag(
                    text = detail.displayCondition(),
                    tone = LingnanTagTone.PRIMARY
                )
                if (detail.item.state != MarketplaceItemState.SELLING) {
                    LingnanStatusTag(
                        text = marketplaceStateLabel(detail.item.state),
                        tone = LingnanTagTone.NEUTRAL
                    )
                }
            }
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
            text = "${detail.item.postedAt} · ${detail.item.location}",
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
                    if (onOpenSeller != null) {
                        Modifier.clickable(role = Role.Button, onClick = onOpenSeller)
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteAvatar(
                imageModel = null,
                fallbackLabel = sellerLabel,
                size = 42.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = sellerLabel,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (sellerSubtitle.isNotBlank()) {
                    Text(
                        text = sellerSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onOpenSeller != null) {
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
            LingnanSectionTitle(title = stringResource(R.string.marketplace_seller_title))
            Spacer(modifier = Modifier.height(4.dp))
            LingnanInfoRow(
                label = stringResource(R.string.marketplace_seller_name_label),
                value = sellerLabel
            )
            LingnanInfoRow(
                label = stringResource(R.string.marketplace_seller_college_label),
                value = collegeLabel ?: ValuePlaceholder
            )
            LingnanInfoRow(
                label = stringResource(R.string.marketplace_seller_major_label),
                value = majorLabel ?: ValuePlaceholder
            )
            LingnanInfoRow(
                label = stringResource(R.string.marketplace_seller_grade_label),
                value = gradeLabel ?: ValuePlaceholder
            )
            LingnanInfoRow(
                label = stringResource(R.string.marketplace_location_label),
                value = detail.item.location
            )
            LingnanInfoRow(
                label = stringResource(R.string.marketplace_contact_title),
                value = contactHint,
                showBottomDivider = false
            )
        }
    }
}

@Composable
fun MarketplaceProfileScreen(navController: NavHostController) {
    val viewModel: MarketplaceProfileViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var actionMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingStateChange by remember { mutableStateOf<MarketplaceStateChangeRequest?>(null) }
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MarketplaceProfileEvent.ShowMessage -> {
                    actionMessage = event.message
                }
            }
        }
    }

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.MARKETPLACE_PROFILE_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.MARKETPLACE_PROFILE_REFRESH_FLAG] = false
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
                    contentDescription = stringResource(R.string.marketplace_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.marketplace_title),
                title = stringResource(R.string.marketplace_profile_title)
            )
        }
        when {
            state.isLoading && state.summary == null -> item { TradeLoadingPane() }
            state.isErrorState && state.summary == null -> item {
                TradeErrorState(
                    message = state.error,
                    retryLabel = stringResource(R.string.marketplace_retry),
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
                        message = stringResource(R.string.marketplace_profile_empty),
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
                            retryLabel = stringResource(R.string.marketplace_retry),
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
                            ProfileStatColumn(
                                value = summary.doing.size.toString(),
                                label = stringResource(R.string.marketplace_profile_tab_doing)
                            )
                            ProfileStatColumn(
                                value = summary.sold.size.toString(),
                                label = stringResource(R.string.marketplace_profile_tab_sold)
                            )
                            ProfileStatColumn(
                                value = summary.off.size.toString(),
                                label = stringResource(R.string.marketplace_profile_tab_off)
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
                            stringResource(R.string.marketplace_profile_tab_doing),
                            stringResource(R.string.marketplace_profile_tab_sold),
                            stringResource(R.string.marketplace_profile_tab_off)
                        ),
                        selectedIndex = state.selectedTab.ordinal,
                        onSelect = { index -> viewModel.selectTab(MarketplaceProfileTab.entries[index]) }
                    )
                }
                item {
                    AnimatedContent(
                        targetState = state.selectedTab to state.visibleItems,
                        label = "marketplace_profile_tab"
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
                                    icon = Icons.Rounded.AccountBalanceWallet,
                                    category = EmptyCategory.Life,
                                    message = stringResource(R.string.marketplace_profile_tab_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                visibleItems.forEach { item ->
                                    MarketplaceProfileRow(
                                        item = item,
                                        tab = selectedTab,
                                        onOpen = { navController.navigate(Routes.marketplaceDetail(item.id)) },
                                        onEdit = { navController.navigate(Routes.marketplaceEdit(item.id)) },
                                        onRequestStateChange = { request ->
                                            pendingStateChange = request
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingStateChange?.let { request ->
        AlertDialog(
            onDismissRequest = { pendingStateChange = null },
            title = { Text(text = request.actionText) },
            text = { Text(text = stringResource(R.string.marketplace_state_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingStateChange = null
                        viewModel.updateItemState(request.itemId, request.targetState)
                    }
                ) {
                    Text(text = request.actionText)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingStateChange = null }) {
                    Text(text = stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ProfileStatColumn(value: String, label: String) {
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
private fun MarketplaceGridCard(
    item: MarketplaceItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(LingnanTagShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            if (item.previewImageUrl == null) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = item.title,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(26.dp)
                )
            } else {
                SubcomposeAsyncImage(
                    model = item.previewImageUrl,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    loading = {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(26.dp)
                        )
                    },
                    error = {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(26.dp)
                        )
                    },
                    success = { SubcomposeAsyncImageContent() }
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = String.format(Locale.ROOT, "¥%.2f", item.price),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Serif,
                fontSize = 18.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.SemiBold
            ).withTabularNumbers(),
            color = MaterialTheme.extendedColors.warmAccent,
            maxLines = 1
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
        val tag = item.tags.firstOrNull() ?: stringResource(R.string.marketplace_filter_all)
        Text(
            text = "$tag · ${item.location}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${item.sellerName} · ${item.postedAt}",
            style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MarketplaceProfileRow(
    item: MarketplaceItem,
    tab: MarketplaceProfileTab,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onRequestStateChange: (MarketplaceStateChangeRequest) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            TradeThumbnailBox(
                imageModel = item.previewImageUrl,
                contentDescription = item.title
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = String.format(Locale.ROOT, "¥%.2f", item.price),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ).withTabularNumbers(),
                        color = MaterialTheme.extendedColors.warmAccent
                    )
                }
                Text(
                    text = "${item.tags.firstOrNull() ?: stringResource(R.string.marketplace_filter_all)} · ${item.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.postedAt,
                    style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (tab) {
                MarketplaceProfileTab.DOING -> {
                    val soldActionText = stringResource(R.string.marketplace_action_sold)
                    val offShelfActionText = stringResource(R.string.marketplace_action_off_shelf)
                    GhostButton(
                        text = stringResource(R.string.marketplace_action_edit),
                        onClick = onEdit
                    )
                    TintButton(
                        text = soldActionText,
                        onClick = {
                            onRequestStateChange(
                                MarketplaceStateChangeRequest(
                                    itemId = item.id,
                                    targetState = MarketplaceItemState.SOLD,
                                    actionText = soldActionText
                                )
                            )
                        }
                    )
                    GhostButton(
                        text = offShelfActionText,
                        onClick = {
                            onRequestStateChange(
                                MarketplaceStateChangeRequest(
                                    itemId = item.id,
                                    targetState = MarketplaceItemState.OFF_SHELF,
                                    actionText = offShelfActionText
                                )
                            )
                        },
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                        contentColor = MaterialTheme.colorScheme.error
                    )
                }
                MarketplaceProfileTab.SOLD -> {
                    Text(
                        text = stringResource(R.string.marketplace_sold_readonly_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MarketplaceProfileTab.OFF -> {
                    val putBackActionText = stringResource(R.string.marketplace_action_put_back)
                    GhostButton(
                        text = stringResource(R.string.marketplace_action_edit),
                        onClick = onEdit
                    )
                    TintButton(
                        text = putBackActionText,
                        onClick = {
                            onRequestStateChange(
                                MarketplaceStateChangeRequest(
                                    itemId = item.id,
                                    targetState = MarketplaceItemState.SELLING,
                                    actionText = putBackActionText
                                )
                            )
                        }
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun marketplaceStateLabel(state: MarketplaceItemState): String {
    return when (state) {
        MarketplaceItemState.SELLING -> stringResource(R.string.marketplace_profile_tab_doing)
        MarketplaceItemState.SOLD -> stringResource(R.string.marketplace_profile_tab_sold)
        MarketplaceItemState.OFF_SHELF -> stringResource(R.string.marketplace_profile_tab_off)
        MarketplaceItemState.UNKNOWN -> ValuePlaceholder
    }
}

private data class MarketplaceStateChangeRequest(
    val itemId: String,
    val targetState: MarketplaceItemState,
    val actionText: String
)
