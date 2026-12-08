package cn.gdeiassistant.ui.photograph

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import cn.gdeiassistant.model.PhotographCategory
import cn.gdeiassistant.model.PhotographPost
import cn.gdeiassistant.model.PhotographPostDetail
import cn.gdeiassistant.model.SelectedLocalImage
import cn.gdeiassistant.ui.components.AppTopBar
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanPillChip
import cn.gdeiassistant.ui.components.LingnanPillShape
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.LingnanUnderlineTabs
import cn.gdeiassistant.ui.components.SocialActionMetric
import cn.gdeiassistant.ui.components.SocialAuthorAvatar
import cn.gdeiassistant.ui.components.SocialCommentRow
import cn.gdeiassistant.ui.components.SocialFormFieldLabel
import cn.gdeiassistant.ui.components.SocialLoadMoreFooter
import cn.gdeiassistant.ui.components.SocialPhotoCover
import cn.gdeiassistant.ui.components.SocialPublishFab
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeHeroImageGallery
import cn.gdeiassistant.ui.components.TradeImagePreviewDialog
import cn.gdeiassistant.ui.components.TradeLoadingPane
import cn.gdeiassistant.ui.components.TradeNoResultsState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.components.TradeSelectedPhotoStrip
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotographScreen(navController: NavHostController) {
    val viewModel: PhotographViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.PHOTOGRAPH_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.PHOTOGRAPH_REFRESH_FLAG] = false
            }
        }
    }

    val categories = PhotographCategory.entries
    val categoryLabels = categories.map { photographCategoryLabel(it) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = "",
                onBackClick = navController::popBackStack,
                actions = {
                    TextButton(onClick = { navController.navigate(Routes.PHOTOGRAPH_PROFILE) }) {
                        Text(
                            text = stringResource(R.string.photograph_action_mine_title),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.photograph_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            SocialPublishFab(
                icon = Icons.Rounded.PhotoCamera,
                contentDescription = stringResource(R.string.photograph_action_publish_title),
                onClick = { navController.navigate(Routes.PHOTOGRAPH_PUBLISH) }
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isLoading && state.posts.isNotEmpty(),
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    LingnanPageHeader(
                        subtitle = stringResource(R.string.photograph_v4_eyebrow),
                        title = stringResource(R.string.photograph_title)
                    )
                }
                item {
                    LingnanUnderlineTabs(
                        labels = categoryLabels,
                        selectedIndex = categories.indexOf(state.selectedCategory).coerceAtLeast(0),
                        onSelect = { index -> viewModel.selectCategory(categories[index]) }
                    )
                }
                if (state.stats.photoCount > 0 || state.stats.commentCount > 0 || state.stats.likeCount > 0) {
                    item {
                        Text(
                            text = "${stringResource(R.string.photograph_stat_photo)} ${state.stats.photoCount} · " +
                                "${stringResource(R.string.photograph_stat_like)} ${state.stats.likeCount} · " +
                                "${stringResource(R.string.photograph_stat_comment)} ${state.stats.commentCount}",
                            style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (state.isStatsErrorState && !state.isErrorState) {
                    item(key = "photograph_stats_retry_banner") {
                        TradeRetryBanner(
                            message = state.statsError,
                            retryLabel = stringResource(R.string.social_v4_retry),
                            onRetry = viewModel::retryStats
                        )
                    }
                }
                when {
                    state.isLoading && state.posts.isEmpty() -> {
                        item { TradeLoadingPane() }
                    }
                    state.isErrorState && state.posts.isEmpty() -> {
                        item {
                            TradeErrorState(
                                message = state.error,
                                retryLabel = stringResource(R.string.social_v4_retry),
                                onRetry = viewModel::refresh,
                                icon = Icons.Rounded.PhotoCamera
                            )
                        }
                    }
                    state.posts.isEmpty() -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp)
                            ) {
                                EmptyState(
                                    icon = Icons.Rounded.PhotoCamera,
                                    category = EmptyCategory.Community,
                                    message = stringResource(R.string.photograph_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item(key = "photograph_retry_banner") {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                        items(state.posts, key = { it.id }) { post ->
                            PhotographFeedItem(
                                post = post,
                                onClick = { navController.navigate(Routes.photographDetail(post.id)) },
                                onAuthorClick = post.authorId?.let { authorId ->
                                    { navController.navigate(Routes.socialUser(authorId)) }
                                }
                            )
                        }
                        if (state.hasMore || state.isLoadMoreErrorState) {
                            item(key = "photograph_load_more") {
                                SocialLoadMoreFooter(
                                    hasMore = state.hasMore,
                                    isLoadingMore = state.isLoadingMore,
                                    hasError = state.isLoadMoreErrorState,
                                    errorMessage = state.loadMoreError,
                                    loadMoreLabel = stringResource(R.string.social_v4_load_more),
                                    loadingMoreLabel = stringResource(R.string.social_v4_loading_more),
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onLoadMore = viewModel::loadMore
                                )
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
fun PhotographDetailScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: PhotographDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var commentText by rememberSaveable { mutableStateOf("") }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is PhotographEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
                PhotographEvent.Published -> Unit
            }
        }
    }

    val detail = state.detail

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
                            contentDescription = stringResource(R.string.photograph_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                state.isLoading && detail == null -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            TradeLoadingPane()
                        }
                    }
                }
                state.isErrorState && detail == null -> {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                            TradeErrorState(
                                message = state.error,
                                retryLabel = stringResource(R.string.social_v4_retry),
                                onRetry = viewModel::refresh,
                                icon = Icons.Rounded.PhotoCamera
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
                                icon = Icons.Rounded.PhotoCamera,
                                category = EmptyCategory.LoadError,
                                message = stringResource(R.string.photograph_detail_missing),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                else -> {
                    if (state.isErrorState) {
                        item(key = "photograph_detail_retry_banner") {
                            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                    }
                    if (detail.imageUrls.isNotEmpty()) {
                        item {
                            TradeHeroImageGallery(
                                imageUrls = detail.imageUrls,
                                contentDescription = detail.post.title,
                                onImageClick = { url -> previewImageUrl = url }
                            )
                        }
                    }
                    item {
                        PhotographDetailBody(
                            detail = detail,
                            commentCount = maxOf(state.comments.size, detail.post.commentCount),
                            onAuthorClick = detail.post.authorId?.takeIf { it.isNotBlank() }?.let { authorId ->
                                { navController.navigate(Routes.socialUser(authorId)) }
                            }
                        )
                    }
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            TintButton(
                                text = if (detail.post.isLiked) {
                                    stringResource(R.string.photograph_liked_action)
                                } else {
                                    stringResource(R.string.photograph_like_action)
                                },
                                icon = if (detail.post.isLiked) {
                                    Icons.Rounded.Favorite
                                } else {
                                    Icons.Rounded.FavoriteBorder
                                },
                                onClick = viewModel::like,
                                enabled = !state.isSubmitting && !detail.post.isLiked,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                LingnanSectionTitle(title = stringResource(R.string.photograph_section_comments))
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = commentText,
                                    onValueChange = { commentText = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 2,
                                    shape = LingnanFieldShape,
                                    colors = lingnanTextFieldColors(),
                                    placeholder = { Text(text = stringResource(R.string.photograph_comment_placeholder)) }
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                TintButton(
                                    text = stringResource(R.string.photograph_comment_send),
                                    onClick = {
                                        viewModel.submitComment(commentText)
                                        commentText = ""
                                    },
                                    enabled = !state.isSubmitting && commentText.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            LingnanSectionTitle(
                                title = stringResource(R.string.photograph_section_comments),
                                meta = state.comments.size.toString()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (state.comments.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.photograph_comment_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                state.comments.forEachIndexed { index, comment ->
                                    SocialCommentRow(
                                        author = comment.authorName,
                                        content = comment.content,
                                        timestamp = comment.createdAt,
                                        showBottomDivider = index < state.comments.lastIndex
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    TradeImagePreviewDialog(
        imageUrl = previewImageUrl,
        contentDescription = detail?.post?.title.orEmpty(),
        onDismiss = { previewImageUrl = null }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotographProfileScreen(navController: NavHostController) {
    val viewModel: PhotographProfileViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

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
                            contentDescription = stringResource(R.string.photograph_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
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
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    LingnanPageHeader(
                        subtitle = stringResource(R.string.photograph_title),
                        title = stringResource(R.string.photograph_profile_title)
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.photograph_profile_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            text = stringResource(R.string.delivery_filter_all),
                            selected = state.selectedCategory == null,
                            onClick = { viewModel.selectCategory(null) },
                            surfaceUnselected = true
                        )
                        PhotographCategory.entries.forEach { category ->
                            LingnanPillChip(
                                text = photographCategoryLabel(category),
                                selected = state.selectedCategory == category,
                                onClick = { viewModel.selectCategory(category) },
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
                                retryLabel = stringResource(R.string.social_v4_retry),
                                onRetry = viewModel::refresh,
                                icon = Icons.Rounded.PhotoCamera
                            )
                        }
                    }
                    state.isNoResultsState -> {
                        item {
                            TradeNoResultsState(
                                message = stringResource(R.string.photograph_no_results),
                                clearLabel = stringResource(R.string.photograph_clear_filter),
                                onClear = viewModel::clearFilter,
                                icon = Icons.Rounded.PhotoCamera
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
                                    icon = Icons.Rounded.PhotoCamera,
                                    category = EmptyCategory.Community,
                                    message = stringResource(R.string.photograph_profile_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item(key = "photograph_profile_retry_banner") {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                        items(state.visibleItems, key = { it.id }) { post ->
                            PhotographFeedItem(
                                post = post,
                                onClick = { navController.navigate(Routes.photographDetail(post.id)) },
                                onAuthorClick = post.authorId?.let { authorId ->
                                    { navController.navigate(Routes.socialUser(authorId)) }
                                }
                            )
                        }
                        if (state.hasMore || state.isLoadMoreErrorState) {
                            item(key = "photograph_profile_load_more") {
                                SocialLoadMoreFooter(
                                    hasMore = state.hasMore,
                                    isLoadingMore = state.isLoadingMore,
                                    hasError = state.isLoadMoreErrorState,
                                    errorMessage = state.loadMoreError,
                                    loadMoreLabel = stringResource(R.string.social_v4_load_more),
                                    loadingMoreLabel = stringResource(R.string.social_v4_loading_more),
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onLoadMore = viewModel::loadMore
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
fun PhotographPublishScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: PhotographPublishViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val fieldColors = lingnanTextFieldColors()
    var title by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var categoryRaw by rememberSaveable { mutableIntStateOf(PhotographCategory.LIFE.rawValue) }
    val category = remember(categoryRaw) { PhotographCategory.fromRemote(categoryRaw) }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addImages(
                uris.map { uri ->
                    SelectedLocalImage(
                        id = uri.toString(),
                        uri = uri,
                        displayName = queryDisplayName(context, uri)
                    )
                }
            )
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is PhotographEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
                PhotographEvent.Published -> {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(Routes.PHOTOGRAPH_REFRESH_FLAG, true)
                    navController.popBackStack()
                }
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.photograph_title),
                title = stringResource(R.string.photograph_action_publish_title)
            )
        }
        item {
            Text(
                text = stringResource(R.string.photograph_action_publish_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SocialFormFieldLabel(text = stringResource(R.string.photograph_publish_category_label))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotographCategory.entries.forEach { item ->
                        LingnanPillChip(
                            text = photographCategoryLabel(item),
                            selected = category == item,
                            onClick = { categoryRaw = item.rawValue },
                            surfaceUnselected = true
                        )
                    }
                }
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.photograph_publish_title_text)) },
                    singleLine = true,
                    shape = LingnanFieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    label = { Text(text = stringResource(R.string.photograph_publish_content_text)) },
                    shape = LingnanFieldShape,
                    colors = fieldColors
                )
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SocialFormFieldLabel(text = stringResource(R.string.photograph_publish_photos_label))
                TradeSelectedPhotoStrip(
                    uris = state.images.map { it.uri },
                    maxCount = 4,
                    enabled = !state.isSubmitting,
                    addContentDescription = stringResource(R.string.photograph_publish_pick_images),
                    removeContentDescription = stringResource(R.string.social_v4_remove_image),
                    onAddClick = {
                        pickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemove = { uri -> viewModel.removeImage(uri) }
                )
                Text(
                    text = stringResource(R.string.photograph_publish_selected_count, state.images.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.images.forEach { item ->
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            TintButton(
                text = if (state.isSubmitting) {
                    stringResource(R.string.photograph_publish_submitting)
                } else {
                    stringResource(R.string.photograph_publish_submit)
                },
                onClick = { viewModel.publish(title = title, content = content, category = category) },
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PhotographDetailBody(
    detail: PhotographPostDetail,
    commentCount: Int,
    onAuthorClick: (() -> Unit)?
) {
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
            LingnanStatusTag(
                text = photographCategoryLabel(detail.post.category),
                tone = LingnanTagTone.PRIMARY
            )
            Text(
                text = detail.post.createdAt,
                style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = detail.post.title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                lineHeight = 30.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onAuthorClick != null) {
                        Modifier.clickable(role = Role.Button, onClick = onAuthorClick)
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SocialAuthorAvatar(
                label = detail.post.authorName,
                size = 38.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = detail.post.authorName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${photographCategoryLabel(detail.post.category)} · ${detail.post.createdAt}",
                    style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onAuthorClick != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        LingnanSectionTitle(title = stringResource(R.string.photograph_section_info))
        Text(
            text = detail.content,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, lineHeight = 26.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SocialActionMetric(
                icon = Icons.Rounded.PhotoLibrary,
                text = "${stringResource(R.string.photograph_stat_photo)} ${detail.imageUrls.size}"
            )
            SocialActionMetric(
                icon = if (detail.post.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                text = "${stringResource(R.string.photograph_stat_like)} ${detail.post.likeCount}",
                tint = if (detail.post.isLiked) MaterialTheme.extendedColors.warmAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
            SocialActionMetric(
                icon = Icons.Rounded.ChatBubbleOutline,
                text = "${stringResource(R.string.photograph_stat_comment)} $commentCount"
            )
        }
        if (detail.imageUrls.isEmpty()) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            LingnanSectionTitle(title = stringResource(R.string.photograph_section_gallery))
            Text(
                text = stringResource(R.string.photograph_gallery_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PhotographFeedItem(
    post: PhotographPost,
    onClick: () -> Unit,
    onAuthorClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            SocialPhotoCover(
                imageUrl = post.firstImageUrl,
                contentDescription = post.title,
                height = 216.dp
            )
            if (post.photoCount > 1) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    shape = LingnanPillShape,
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(
                        text = "${stringResource(R.string.photograph_stat_photo)} ${post.photoCount}",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = post.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.size(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = post.authorName,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = if (onAuthorClick != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (onAuthorClick != null) {
                        Modifier.clickable(role = Role.Button, onClick = onAuthorClick)
                    } else {
                        Modifier
                    }
                )
                Text(
                    text = "· ${stringResource(R.string.photograph_like_count_short, post.likeCount)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp).withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        if (post.contentPreview.isNotBlank()) {
            Text(
                text = post.contentPreview,
                modifier = Modifier.padding(horizontal = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${photographCategoryLabel(post.category)} · ${post.createdAt}",
                style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SocialActionMetric(
                icon = Icons.Rounded.ChatBubbleOutline,
                text = post.commentCount.toString()
            )
        }
    }
}

@Composable
private fun photographCategoryLabel(category: PhotographCategory): String {
    return when (category) {
        PhotographCategory.CAMPUS -> stringResource(R.string.photograph_category_campus)
        PhotographCategory.LIFE -> stringResource(R.string.photograph_category_life)
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
    cursor?.use {
        val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && it.moveToFirst()) {
            return it.getString(index).orEmpty()
        }
    }
    return uri.lastPathSegment.orEmpty()
}
