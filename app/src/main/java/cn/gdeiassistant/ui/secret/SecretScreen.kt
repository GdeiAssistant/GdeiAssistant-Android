package cn.gdeiassistant.ui.secret

import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.data.ReportModule
import cn.gdeiassistant.ui.components.ReloadForTranslation
import cn.gdeiassistant.ui.report.CommunityDetailActions
import cn.gdeiassistant.model.SecretDetail
import cn.gdeiassistant.model.SecretPost
import cn.gdeiassistant.ui.components.AppTopBar
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.NativeAudioPlayerCard
import cn.gdeiassistant.ui.components.SocialActionMetric
import cn.gdeiassistant.ui.components.SocialCommentRow
import cn.gdeiassistant.ui.components.SocialLoadMoreFooter
import cn.gdeiassistant.ui.components.SocialPublishFab
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeLoadingPane
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.components.TwoPaneScreen
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.components.scenery.LingnanPageHeader
import cn.gdeiassistant.ui.components.showEmptyState
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import cn.gdeiassistant.ui.util.GdeiWindowWidthClass
import cn.gdeiassistant.ui.util.rememberGdeiWindowWidthClass
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecretScreen(navController: NavHostController) {
    val viewModel: SecretViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.SECRET_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.SECRET_REFRESH_FLAG] = false
            }
        }
    }

    val widthClass = rememberGdeiWindowWidthClass()
    var selectedPostId by rememberSaveable { mutableStateOf<String?>(null) }
    val isTwoPane = widthClass == GdeiWindowWidthClass.Expanded

    if (!isTwoPane) {
        ReloadForTranslation(viewModel::refresh)
        val pendingPostId = selectedPostId
        if (pendingPostId != null) {
            // Window shrank below the expanded bucket: fall back to route navigation.
            LaunchedEffect(pendingPostId) {
                selectedPostId = null
                navController.navigate(Routes.secretDetail(pendingPostId))
            }
        }
        val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                AppTopBar(
                    title = "",
                    onBackClick = navController::popBackStack,
                    actions = {
                        TextButton(onClick = { navController.navigate(Routes.SECRET_PROFILE) }) {
                            Text(
                                text = stringResource(R.string.secret_my_posts_title),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.secret_refresh),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior
                )
            },
            floatingActionButton = {
                SocialPublishFab(
                    icon = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.secret_publish_title),
                    onClick = { navController.navigate(Routes.SECRET_PUBLISH) }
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
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    secretListItems(
                        state = state,
                        onRetry = viewModel::refresh,
                        onLoadMore = viewModel::loadMore,
                        onOpenPost = { postId -> navController.navigate(Routes.secretDetail(postId)) }
                    )
                }
            }
        }
    } else {
        val detailViewModel: SecretDetailViewModel = hiltViewModel()
        ReloadForTranslation {
            viewModel.refresh()
            if (detailViewModel.state.value.detail != null) detailViewModel.refresh()
        }
        TwoPaneScreen(
            title = "",
            onBack = navController::popBackStack,
            actions = {
                TextButton(onClick = { navController.navigate(Routes.SECRET_PROFILE) }) {
                    Text(
                        text = stringResource(R.string.secret_my_posts_title),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = { navController.navigate(Routes.SECRET_PUBLISH) }) {
                    Text(
                        text = stringResource(R.string.secret_publish_title),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.secret_refresh),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            },
            listPane = {
                PullToRefreshBox(
                    isRefreshing = state.isLoading && state.posts.isNotEmpty(),
                    onRefresh = viewModel::refresh,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        secretListItems(
                            state = state,
                            onRetry = viewModel::refresh,
                            onLoadMore = viewModel::loadMore,
                            onOpenPost = { postId -> selectedPostId = postId }
                        )
                    }
                }
            },
            detailPane = {
                val postId = selectedPostId
                if (postId == null) {
                    EmptyState(
                        message = stringResource(R.string.two_pane_empty_hint),
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    SecretDetailPane(viewModel = detailViewModel, postId = postId)
                }
            }
        )
    }
}

private fun LazyListScope.secretListItems(
    state: SecretUiState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenPost: (String) -> Unit
) {
    item {
        LingnanPageHeader(
            title = stringResource(R.string.secret_title),
            subtitle = stringResource(R.string.feature_secret_subtitle)
        )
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
                    onRetry = onRetry
                )
            }
        }
        showEmptyState(state.posts, state.hasMore, state.isLoading, state.isErrorState) -> {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    EmptyState(
                        message = stringResource(R.string.secret_empty),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        else -> {
            if (state.isErrorState) {
                item(key = "secret_retry_banner") {
                    TradeRetryBanner(
                        message = state.error,
                        retryLabel = stringResource(R.string.social_v4_retry),
                        onRetry = onRetry
                    )
                }
            }
            items(state.posts, key = { it.id }) { post ->
                SecretNoteCard(
                    post = post,
                    onClick = { onOpenPost(post.id) }
                )
            }
            if (state.hasMore || state.isLoadMoreErrorState) {
                item(key = "secret_load_more") {
                    SocialLoadMoreFooter(
                        hasMore = state.hasMore,
                        isLoadingMore = state.isLoadingMore,
                        hasError = state.isLoadMoreErrorState,
                        errorMessage = state.loadMoreError,
                        loadMoreLabel = stringResource(R.string.social_v4_load_more),
                        loadingMoreLabel = stringResource(R.string.social_v4_loading_more),
                        retryLabel = stringResource(R.string.social_v4_retry),
                        onLoadMore = onLoadMore
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecretDetailScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: SecretDetailViewModel = hiltViewModel()
    ReloadForTranslation(viewModel::refresh)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var commentText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is SecretDetailEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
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
                    CommunityDetailActions(
                        ReportModule.SECRET, state.detail?.post?.id, R.string.secret_refresh,
                        canRefresh = !state.isLoading, onRefresh = viewModel::refresh
                    )
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                LingnanPageHeader(title = stringResource(R.string.secret_detail_title))
            }
            secretDetailItems(
                state = state,
                viewModel = viewModel,
                commentText = commentText,
                onCommentChange = { commentText = it }
            )
        }
    }
}

/** Detail pane hosted inside the two-pane secret layout; binds the shared detail ViewModel to [postId]. */
@Composable
private fun SecretDetailPane(
    viewModel: SecretDetailViewModel,
    postId: String
) {
    val context = LocalContext.current
    LaunchedEffect(postId) {
        viewModel.bindPost(postId)
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is SecretDetailEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var commentText by rememberSaveable(postId) { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        secretDetailItems(
            state = state,
            viewModel = viewModel,
            commentText = commentText,
            onCommentChange = { commentText = it }
        )
    }
}

private fun LazyListScope.secretDetailItems(
    state: SecretDetailUiState,
    viewModel: SecretDetailViewModel,
    commentText: String,
    onCommentChange: (String) -> Unit
) {
    val detail = state.detail
    when {
        state.isLoading && detail == null -> {
            item { TradeLoadingPane() }
        }
        state.isErrorState && detail == null -> {
            item {
                TradeErrorState(
                    message = state.error,
                    retryLabel = stringResource(R.string.social_v4_retry),
                    onRetry = viewModel::refresh
                )
            }
        }
        detail == null -> {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    EmptyState(
                        message = stringResource(R.string.secret_detail_missing),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        else -> {
            if (state.isErrorState) {
                item(key = "secret_detail_retry_banner") {
                    TradeRetryBanner(
                        message = state.error,
                        retryLabel = stringResource(R.string.social_v4_retry),
                        onRetry = viewModel::refresh
                    )
                }
            }
            item { SecretDetailHeader(detail = detail) }
            if (!detail.post.voiceUrl.isNullOrBlank()) {
                item {
                    NativeAudioPlayerCard(
                        title = stringResource(R.string.secret_voice_section_title),
                        url = detail.post.voiceUrl.orEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = detail.content,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 16.sp,
                            lineHeight = 28.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            item {
                if (detail.post.isLiked) {
                    GhostButton(
                        text = "${stringResource(R.string.secret_unlike_action)} · ${stringResource(R.string.secret_like_count_value, detail.post.likeCount)}",
                        icon = Icons.Rounded.Favorite,
                        onClick = viewModel::toggleLike,
                        enabled = !state.isSubmittingLike,
                        borderColor = MaterialTheme.extendedColors.warmAccent,
                        contentColor = MaterialTheme.extendedColors.warmAccent,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    TintButton(
                        text = "${stringResource(R.string.secret_like_action)} · ${stringResource(R.string.secret_like_count_value, detail.post.likeCount)}",
                        icon = Icons.Rounded.FavoriteBorder,
                        onClick = viewModel::toggleLike,
                        enabled = !state.isSubmittingLike,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    LingnanSectionTitle(title = stringResource(R.string.secret_comment_title))
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = onCommentChange,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        shape = LingnanFieldShape,
                        colors = lingnanTextFieldColors(),
                        placeholder = {
                            Text(text = stringResource(R.string.secret_comment_placeholder))
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    TintButton(
                        text = stringResource(R.string.secret_comment_send),
                        onClick = {
                            viewModel.submitComment(commentText)
                            onCommentChange("")
                        },
                        enabled = !state.isSubmittingComment && commentText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LingnanSectionTitle(
                        title = stringResource(R.string.secret_comment_list_title),
                        meta = state.commentsCount.toString()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (detail.comments.isEmpty() && !state.showCommentsEmptyHint) {
                        // Comments failed to load or are reloading: no empty hint.
                    } else if (detail.comments.isEmpty()) {
                        Text(
                            text = stringResource(R.string.secret_comment_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        detail.comments.forEachIndexed { index, comment ->
                            SocialCommentRow(
                                author = comment.authorName,
                                content = comment.content,
                                timestamp = comment.createdAt,
                                showBottomDivider = index < detail.comments.lastIndex
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecretProfileScreen(navController: NavHostController) {
    val viewModel: SecretProfileViewModel = hiltViewModel()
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
                            contentDescription = stringResource(R.string.secret_refresh),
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
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LingnanPageHeader(
                        title = stringResource(R.string.secret_profile_title)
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
                                onRetry = viewModel::refresh
                            )
                        }
                    }
                    showEmptyState(state.items, state.hasMore, state.isLoading, state.isErrorState) -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp)
                            ) {
                                EmptyState(
                                    message = stringResource(R.string.secret_profile_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item(key = "secret_profile_retry_banner") {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                        items(state.items, key = { it.id }) { post ->
                            SecretNoteCard(
                                post = post,
                                onClick = { navController.navigate(Routes.secretDetail(post.id)) }
                            )
                        }
                        if (state.hasMore || state.isLoadMoreErrorState) {
                            item(key = "secret_profile_load_more") {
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
private fun SecretDetailHeader(detail: SecretDetail) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (detail.post.isVoice) LingnanStatusTag(text = stringResource(R.string.secret_voice_badge))
                secretTimerText(detail.post)?.let { timer ->
                    LingnanStatusTag(
                        text = timer,
                        tone = LingnanTagTone.KAPOK
                    )
                }
            }
            Text(
                text = detail.post.createdAt,
                style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SecretNoteCard(
    post: SecretPost,
    onClick: () -> Unit
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        val timer = secretTimerText(post)
        if (post.isVoice || timer != null) {
            Row(
                modifier = Modifier.padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (post.isVoice) LingnanStatusTag(text = stringResource(R.string.secret_voice_badge))
                timer?.let { LingnanStatusTag(text = it, tone = LingnanTagTone.KAPOK) }
            }
        }
        Text(
            text = post.summary,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 16.sp,
                lineHeight = 27.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = post.createdAt,
                style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SocialActionMetric(
                    icon = if (post.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    text = post.likeCount.toString(),
                    tint = if (post.isLiked) MaterialTheme.extendedColors.warmAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
                SocialActionMetric(
                    icon = Icons.Rounded.ChatBubbleOutline,
                    text = post.commentCount.toString()
                )
            }
        }
    }
}

@Composable
private fun secretTimerText(post: SecretPost): String? {
    return if (post.timer == 1) {
        stringResource(R.string.secret_timer_hint)
    } else {
        null
    }
}
