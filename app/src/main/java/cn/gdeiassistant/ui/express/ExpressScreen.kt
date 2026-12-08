package cn.gdeiassistant.ui.express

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QuestionMark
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.ExpressGender
import cn.gdeiassistant.model.ExpressPost
import cn.gdeiassistant.model.ExpressPostDetail
import cn.gdeiassistant.ui.components.AppTopBar
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LingnanFieldShape
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.SocialActionMetric
import cn.gdeiassistant.ui.components.SocialCommentRow
import cn.gdeiassistant.ui.components.SocialInlineSearchBar
import cn.gdeiassistant.ui.components.SocialLoadMoreFooter
import cn.gdeiassistant.ui.components.SocialPublishFab
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeLoadingPane
import cn.gdeiassistant.ui.components.TradeNoResultsState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.components.lingnanTextFieldColors
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressScreen(navController: NavHostController) {
    val viewModel: ExpressViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.EXPRESS_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.EXPRESS_REFRESH_FLAG] = false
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
                    TextButton(onClick = { navController.navigate(Routes.EXPRESS_PROFILE) }) {
                        Text(
                            text = stringResource(R.string.express_my_posts_title),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.express_refresh),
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
                contentDescription = stringResource(R.string.express_publish_title),
                onClick = { navController.navigate(Routes.EXPRESS_PUBLISH) }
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
                        subtitle = stringResource(R.string.express_v4_eyebrow),
                        title = stringResource(R.string.express_title)
                    )
                }
                item {
                    SocialInlineSearchBar(
                        query = state.query,
                        placeholder = stringResource(R.string.express_search_label),
                        searchActionLabel = stringResource(R.string.express_search_action),
                        clearActionLabel = stringResource(R.string.express_search_clear_action),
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
                                text = stringResource(R.string.express_guide_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.express_guide_body),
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
                                icon = Icons.Rounded.Favorite
                            )
                        }
                    }
                    state.isNoResultsState -> {
                        item {
                            TradeNoResultsState(
                                message = stringResource(R.string.express_no_results),
                                clearLabel = stringResource(R.string.express_search_clear_action),
                                onClear = viewModel::clearQuery,
                                icon = Icons.Rounded.Favorite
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
                                    icon = Icons.Rounded.Favorite,
                                    category = EmptyCategory.Community,
                                    message = stringResource(R.string.express_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item(key = "express_retry_banner") {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                        items(state.posts, key = { it.id }) { post ->
                            ExpressNoteCard(
                                post = post,
                                onClick = { navController.navigate(Routes.expressDetail(post.id)) }
                            )
                        }
                        if (state.hasMore || state.isLoadMoreErrorState) {
                            item(key = "express_load_more") {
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
fun ExpressDetailScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: ExpressDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val fieldColors = lingnanTextFieldColors()
    var commentText by rememberSaveable { mutableStateOf("") }
    var guessText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is ExpressDetailEvent.ShowMessage -> {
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
                            contentDescription = stringResource(R.string.express_refresh),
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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                state.isLoading && detail == null -> {
                    item { TradeLoadingPane() }
                }
                state.isErrorState && detail == null -> {
                    item {
                        TradeErrorState(
                            message = state.error,
                            retryLabel = stringResource(R.string.social_v4_retry),
                            onRetry = viewModel::refresh,
                            icon = Icons.Rounded.Favorite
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
                                icon = Icons.Rounded.Favorite,
                                category = EmptyCategory.LoadError,
                                message = stringResource(R.string.express_detail_missing),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                else -> {
                    if (state.isErrorState) {
                        item(key = "express_detail_retry_banner") {
                            TradeRetryBanner(
                                message = state.error,
                                retryLabel = stringResource(R.string.social_v4_retry),
                                onRetry = viewModel::refresh
                            )
                        }
                    }
                    item {
                        ExpressDetailHeader(detail = detail)
                    }
                    item {
                        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            LingnanSectionTitle(title = stringResource(R.string.express_content_title))
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = detail.content,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 16.sp,
                                    lineHeight = 28.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (!detail.realName.isNullOrBlank()) {
                        item {
                            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                LingnanSectionTitle(title = stringResource(R.string.express_real_name_title))
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = detail.realName.orEmpty(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    item {
                        if (detail.post.isLiked) {
                            GhostButton(
                                text = "${stringResource(R.string.express_liked_action)} · ${stringResource(R.string.secret_like_count_value, detail.post.likeCount)}",
                                icon = Icons.Rounded.Favorite,
                                onClick = viewModel::like,
                                enabled = !state.isSubmittingLike,
                                borderColor = MaterialTheme.extendedColors.warmAccent,
                                contentColor = MaterialTheme.extendedColors.warmAccent,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            TintButton(
                                text = "${stringResource(R.string.express_like_action)} · ${stringResource(R.string.secret_like_count_value, detail.post.likeCount)}",
                                icon = Icons.Rounded.FavoriteBorder,
                                onClick = viewModel::like,
                                enabled = !state.isSubmittingLike,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (detail.post.canGuess) {
                        item {
                            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                LingnanSectionTitle(
                                    title = stringResource(R.string.express_guess_title),
                                    meta = "${detail.post.correctGuessCount}/${detail.post.guessCount}"
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = guessText,
                                    onValueChange = { guessText = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    shape = LingnanFieldShape,
                                    colors = fieldColors,
                                    placeholder = {
                                        Text(text = stringResource(R.string.express_guess_placeholder))
                                    }
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                TintButton(
                                    text = stringResource(R.string.express_guess_action),
                                    onClick = {
                                        viewModel.guess(guessText)
                                        guessText = ""
                                    },
                                    enabled = !state.isSubmittingGuess && guessText.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    item {
                        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            LingnanSectionTitle(title = stringResource(R.string.express_comment_title))
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = commentText,
                                onValueChange = { commentText = it },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4,
                                shape = LingnanFieldShape,
                                colors = fieldColors,
                                placeholder = {
                                    Text(text = stringResource(R.string.express_comment_placeholder))
                                }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            TintButton(
                                text = stringResource(R.string.express_comment_send),
                                onClick = {
                                    viewModel.submitComment(commentText)
                                    commentText = ""
                                },
                                enabled = !state.isSubmittingComment && commentText.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            LingnanSectionTitle(
                                title = stringResource(R.string.express_comment_list_title),
                                meta = state.comments.size.toString()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (state.comments.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.express_comment_empty),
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
                                        timestamp = comment.publishTime,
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressProfileScreen(navController: NavHostController) {
    val viewModel: ExpressProfileViewModel = hiltViewModel()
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
                            contentDescription = stringResource(R.string.express_refresh),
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
                        subtitle = stringResource(R.string.express_title),
                        title = stringResource(R.string.express_profile_title)
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.express_profile_subtitle),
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
                                    message = stringResource(R.string.express_profile_empty),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item(key = "express_profile_retry_banner") {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                        items(state.items, key = { it.id }) { post ->
                            ExpressNoteCard(
                                post = post,
                                onClick = { navController.navigate(Routes.expressDetail(post.id)) }
                            )
                        }
                        if (state.hasMore || state.isLoadMoreErrorState) {
                            item(key = "express_profile_load_more") {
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
private fun ExpressDetailHeader(detail: ExpressPostDetail) {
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
                LingnanStatusTag(
                    text = if (detail.post.canGuess) {
                        stringResource(R.string.express_can_guess)
                    } else {
                        stringResource(R.string.express_cannot_guess)
                    },
                    tone = if (detail.post.canGuess) LingnanTagTone.PRIMARY else LingnanTagTone.NEUTRAL
                )
                LingnanStatusTag(
                    text = expressGenderLabel(detail.post.selfGender),
                    tone = LingnanTagTone.NEUTRAL
                )
                LingnanStatusTag(
                    text = expressGenderLabel(detail.post.targetGender),
                    tone = LingnanTagTone.NEUTRAL
                )
            }
            Text(
                text = detail.post.publishTime,
                style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "${detail.post.nickname}  \u2192  ${detail.post.targetName}",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 23.sp,
                lineHeight = 31.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SocialActionMetric(
                icon = if (detail.post.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                text = "${stringResource(R.string.express_stat_like)} ${detail.post.likeCount}",
                tint = if (detail.post.isLiked) MaterialTheme.extendedColors.warmAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
            SocialActionMetric(
                icon = Icons.Rounded.ChatBubbleOutline,
                text = "${stringResource(R.string.express_stat_comment)} ${detail.post.commentCount}"
            )
            SocialActionMetric(
                icon = Icons.Rounded.QuestionMark,
                text = "${stringResource(R.string.express_stat_guess)} ${detail.post.guessCount}"
            )
        }
    }
}

@Composable
private fun ExpressNoteCard(
    post: ExpressPost,
    onClick: () -> Unit
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = post.nickname,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "\u2192",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = post.targetName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.size(8.dp))
            LingnanStatusTag(
                text = if (post.canGuess) {
                    stringResource(R.string.express_can_guess)
                } else {
                    stringResource(R.string.express_cannot_guess)
                },
                tone = if (post.canGuess) LingnanTagTone.PRIMARY else LingnanTagTone.NEUTRAL
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = post.contentPreview,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = FontFamily.Serif,
                fontSize = 16.sp,
                lineHeight = 27.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LingnanStatusTag(
                text = expressGenderLabel(post.selfGender),
                tone = LingnanTagTone.NEUTRAL
            )
            LingnanStatusTag(
                text = expressGenderLabel(post.targetGender),
                tone = LingnanTagTone.NEUTRAL
            )
            Text(
                text = "${stringResource(R.string.express_stat_matched)} ${post.correctGuessCount}/${post.guessCount}",
                style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = post.publishTime,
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
private fun expressGenderLabel(gender: ExpressGender): String {
    return when (gender) {
        ExpressGender.MALE -> stringResource(R.string.express_gender_male)
        ExpressGender.FEMALE -> stringResource(R.string.express_gender_female)
        ExpressGender.SECRET -> stringResource(R.string.express_gender_secret)
    }
}
