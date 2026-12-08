package cn.gdeiassistant.ui.topic

import android.widget.Toast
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.TopicPost
import cn.gdeiassistant.model.TopicPostDetail
import cn.gdeiassistant.ui.components.AppTopBar
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.SocialActionMetric
import cn.gdeiassistant.ui.components.SocialAuthorAvatar
import cn.gdeiassistant.ui.components.SocialInlineSearchBar
import cn.gdeiassistant.ui.components.SocialLoadMoreFooter
import cn.gdeiassistant.ui.components.SocialPublishFab
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeHeroImageGallery
import cn.gdeiassistant.ui.components.TradeImagePreviewDialog
import cn.gdeiassistant.ui.components.TradeLoadingPane
import cn.gdeiassistant.ui.components.TradeNoResultsState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopicScreen(navController: NavHostController) {
    val viewModel: TopicViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.TOPIC_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.TOPIC_REFRESH_FLAG] = false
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
                    TextButton(onClick = { navController.navigate(Routes.TOPIC_PROFILE) }) {
                        Text(
                            text = stringResource(R.string.topic_my_posts_title),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.topic_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            SocialPublishFab(
                icon = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.topic_publish_title),
                onClick = { navController.navigate(Routes.TOPIC_PUBLISH) }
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LingnanPageHeader(
                        subtitle = stringResource(R.string.topic_v4_eyebrow),
                        title = stringResource(R.string.topic_title)
                    )
                }
                item {
                    SocialInlineSearchBar(
                        query = state.query,
                        placeholder = stringResource(R.string.topic_search_label),
                        searchActionLabel = stringResource(R.string.topic_search_action),
                        clearActionLabel = stringResource(R.string.topic_search_clear_action),
                        onQueryChange = viewModel::updateQuery,
                        onSearch = viewModel::submitSearch,
                        onClear = viewModel::clearQuery
                    )
                }
                item {
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.topic_guide_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.topic_guide_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                icon = Icons.Rounded.Tag
                            )
                        }
                    }
                    state.isNoResultsState -> {
                        item {
                            TradeNoResultsState(
                                message = stringResource(R.string.topic_no_results),
                                clearLabel = stringResource(R.string.topic_search_clear_action),
                                onClear = viewModel::clearQuery,
                                icon = Icons.Rounded.Tag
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
                                    icon = Icons.Rounded.Tag,
                                    category = EmptyCategory.Community,
                                    message = stringResource(R.string.topic_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item(key = "topic_retry_banner") {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                        items(state.posts, key = { it.id }) { post ->
                            TopicPostRow(
                                post = post,
                                onClick = { navController.navigate(Routes.topicDetail(post.id)) },
                                onAuthorClick = post.authorId?.let { authorId ->
                                    { navController.navigate(Routes.socialUser(authorId)) }
                                }
                            )
                        }
                        if (state.hasMore || state.isLoadMoreErrorState) {
                            item(key = "topic_load_more") {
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
fun TopicDetailScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: TopicDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is TopicDetailEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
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
                            contentDescription = stringResource(R.string.topic_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            if (detail != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.background,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            TintButton(
                                text = if (detail.post.isLiked) {
                                    stringResource(R.string.topic_liked_action)
                                } else {
                                    stringResource(R.string.topic_like_action)
                                },
                                icon = if (detail.post.isLiked) {
                                    Icons.Rounded.Favorite
                                } else {
                                    Icons.Rounded.FavoriteBorder
                                },
                                onClick = viewModel::like,
                                enabled = !state.isSubmittingLike && !detail.post.isLiked,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 28.dp),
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
                                icon = Icons.Rounded.Tag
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
                                icon = Icons.Rounded.Tag,
                                category = EmptyCategory.LoadError,
                                message = stringResource(R.string.topic_detail_missing),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                else -> {
                    if (state.isErrorState) {
                        item(key = "topic_detail_retry_banner") {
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
                                contentDescription = "#${detail.post.topic}",
                                onImageClick = { url -> previewImageUrl = url }
                            )
                        }
                    }
                    item {
                        TopicDetailBody(
                            detail = detail,
                            onAuthorClick = detail.post.authorId?.let { authorId ->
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
        contentDescription = detail?.post?.topic.orEmpty(),
        onDismiss = { previewImageUrl = null }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopicProfileScreen(navController: NavHostController) {
    val viewModel: TopicProfileViewModel = hiltViewModel()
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
                            contentDescription = stringResource(R.string.topic_refresh),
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LingnanPageHeader(
                        subtitle = stringResource(R.string.topic_title),
                        title = stringResource(R.string.topic_profile_title)
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.topic_profile_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                                icon = Icons.Rounded.Person
                            )
                        }
                    }
                    state.items.isEmpty() -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp)
                            ) {
                                EmptyState(
                                    icon = Icons.Rounded.Person,
                                    category = EmptyCategory.Community,
                                    message = stringResource(R.string.topic_profile_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item(key = "topic_profile_retry_banner") {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                        items(state.items, key = { it.id }) { post ->
                            TopicPostRow(
                                post = post,
                                onClick = { navController.navigate(Routes.topicDetail(post.id)) },
                                onAuthorClick = post.authorId?.let { authorId ->
                                    { navController.navigate(Routes.socialUser(authorId)) }
                                }
                            )
                        }
                        if (state.hasMore || state.isLoadMoreErrorState) {
                            item(key = "topic_profile_load_more") {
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
private fun TopicDetailBody(
    detail: TopicPostDetail,
    onAuthorClick: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LingnanStatusTag(
            text = "#${detail.post.topic}",
            tone = LingnanTagTone.PRIMARY
        )
        Text(
            text = "#${detail.post.topic}",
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
                    text = detail.post.publishedAt,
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
        LingnanSectionTitle(title = stringResource(R.string.topic_content_title))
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
                icon = if (detail.post.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                text = "${stringResource(R.string.topic_stat_like)} ${detail.post.likeCount}",
                tint = if (detail.post.isLiked) MaterialTheme.extendedColors.warmAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
            SocialActionMetric(
                icon = Icons.Rounded.PhotoLibrary,
                text = "${stringResource(R.string.topic_stat_image)} ${detail.imageUrls.size}"
            )
        }
        if (detail.imageUrls.isEmpty()) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            LingnanSectionTitle(title = stringResource(R.string.topic_gallery_title))
            Text(
                text = stringResource(R.string.topic_gallery_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TopicPostRow(
    post: TopicPost,
    onClick: () -> Unit,
    onAuthorClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SocialAuthorAvatar(
                    label = post.authorName,
                    size = 30.dp,
                    onClick = onAuthorClick
                )
                Text(
                    text = post.authorName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (onAuthorClick != null) {
                                Modifier.clickable(role = Role.Button, onClick = onAuthorClick)
                            } else {
                                Modifier
                            }
                        )
                )
                Text(
                    text = post.publishedAt,
                    style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                modifier = Modifier.padding(start = 40.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LingnanStatusTag(
                    text = "#${post.topic}",
                    tone = LingnanTagTone.PRIMARY
                )
                Text(
                    text = post.contentPreview,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.5.sp,
                        lineHeight = 22.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SocialActionMetric(
                        icon = if (post.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        text = post.likeCount.toString(),
                        tint = if (post.isLiked) MaterialTheme.extendedColors.warmAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (post.imageCount > 0) {
                        SocialActionMetric(
                            icon = Icons.Rounded.PhotoLibrary,
                            text = "${stringResource(R.string.topic_stat_image)} ${post.imageCount}"
                        )
                    }
                }
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}
