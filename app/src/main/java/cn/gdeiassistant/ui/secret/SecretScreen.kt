package cn.gdeiassistant.ui.secret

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.SecretComment
import cn.gdeiassistant.model.SecretDetail
import cn.gdeiassistant.model.SecretPost
import cn.gdeiassistant.ui.components.EditorialPullQuote
import cn.gdeiassistant.ui.components.EditorialTag
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.ActionTile
import cn.gdeiassistant.ui.components.BadgePill
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.MetricChip
import cn.gdeiassistant.ui.components.NativeAudioPlayerCard
import cn.gdeiassistant.ui.components.SectionCard
import cn.gdeiassistant.ui.components.StatusBanner
import cn.gdeiassistant.ui.components.TwoPaneScreen
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.withTabularNumbers
import cn.gdeiassistant.ui.util.GdeiWindowWidthClass
import cn.gdeiassistant.ui.util.rememberGdeiWindowWidthClass
import kotlinx.coroutines.flow.collectLatest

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
        val pendingPostId = selectedPostId
        if (pendingPostId != null) {
            // Window shrank below the expanded bucket: fall back to route navigation.
            LaunchedEffect(pendingPostId) {
                selectedPostId = null
                navController.navigate(Routes.secretDetail(pendingPostId))
            }
        }
        LazyScreen(
            title = stringResource(R.string.secret_title),
            onBack = navController::popBackStack,
            actions = {
                IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.secret_refresh))
                }
            }
        ) {
            secretListItems(
                state = state,
                onOpenProfile = { navController.navigate(Routes.SECRET_PROFILE) },
                onOpenPublish = { navController.navigate(Routes.SECRET_PUBLISH) },
                onOpenPost = { postId -> navController.navigate(Routes.secretDetail(postId)) }
            )
        }
    } else {
        val detailViewModel: SecretDetailViewModel = hiltViewModel()
        TwoPaneScreen(
            title = stringResource(R.string.secret_title),
            onBack = navController::popBackStack,
            actions = {
                IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.secret_refresh))
                }
            },
            listPane = {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    secretListItems(
                        state = state,
                        onOpenProfile = { navController.navigate(Routes.SECRET_PROFILE) },
                        onOpenPublish = { navController.navigate(Routes.SECRET_PUBLISH) },
                        onOpenPost = { postId -> selectedPostId = postId }
                    )
                }
            },
            detailPane = {
                val postId = selectedPostId
                if (postId == null) {
                    EmptyState(
                        icon = Icons.Rounded.AutoStories,
                        category = EmptyCategory.Community,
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
    onOpenProfile: () -> Unit,
    onOpenPublish: () -> Unit,
    onOpenPost: (String) -> Unit
) {
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionTile(
                title = stringResource(R.string.secret_my_posts_title),
                subtitle = stringResource(R.string.secret_my_posts_subtitle),
                icon = Icons.Rounded.Person,
                onClick = onOpenProfile,
                tint = MaterialTheme.colorScheme.primary,
                emphasized = true,
                modifier = Modifier.weight(1f)
            )
            ActionTile(
                title = stringResource(R.string.secret_publish_title),
                subtitle = stringResource(R.string.secret_publish_subtitle),
                icon = Icons.AutoMirrored.Rounded.NoteAdd,
                onClick = onOpenPublish,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f)
            )
        }
    }
    if (!state.error.isNullOrBlank()) {
        item {
            StatusBanner(
                title = stringResource(R.string.load_failed),
                body = state.error.orEmpty(),
                icon = Icons.Rounded.AutoStories,
            )
        }
    }
    when {
        state.isLoading && state.posts.isEmpty() -> item { SecretLoadingPane() }
        state.posts.isEmpty() -> item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                EmptyState(
                    icon = Icons.Rounded.AutoStories,
                    category = EmptyCategory.Community,
                    message = stringResource(R.string.secret_empty),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        else -> {
            items(state.posts, key = { it.id }) { post ->
                SecretPostCard(
                    post = post,
                    onClick = { onOpenPost(post.id) }
                )
            }
        }
    }
}

@Composable
fun SecretDetailScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: SecretDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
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

    LazyScreen(
        title = stringResource(R.string.secret_detail_title),
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.secret_refresh))
            }
        }
    ) {
        secretDetailItems(
            state = state,
            viewModel = viewModel,
            commentText = commentText,
            onCommentChange = { commentText = it }
        )
    }
}

/** Detail pane hosted inside the two-pane secret layout; binds the shared detail ViewModel to [postId]. */
@Composable
private fun SecretDetailPane(
    viewModel: SecretDetailViewModel,
    postId: String
) {
    LaunchedEffect(postId) {
        viewModel.bindPost(postId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var commentText by rememberSaveable { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
    when {
        state.isLoading -> item { SecretLoadingPane() }
        !state.error.isNullOrBlank() -> item {
            StatusBanner(
                title = stringResource(R.string.load_failed),
                body = state.error.orEmpty(),
                icon = Icons.Rounded.AutoStories,
            )
        }
        state.detail == null -> item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                EmptyState(
                    icon = Icons.Rounded.AutoStories,
                    category = EmptyCategory.LoadError,
                    message = stringResource(R.string.secret_detail_missing),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        else -> {
            val detail = requireNotNull(state.detail)
            item { SecretDetailHero(detail = detail) }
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
                ActionTile(
                    title = if (detail.post.isLiked) {
                        stringResource(R.string.secret_unlike_action)
                    } else {
                        stringResource(R.string.secret_like_action)
                    },
                    subtitle = stringResource(
                        R.string.secret_like_count_value,
                        detail.post.likeCount
                    ),
                    icon = Icons.Rounded.Favorite,
                    onClick = viewModel::toggleLike,
                    tint = MaterialTheme.colorScheme.tertiary,
                    emphasized = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                SectionCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.secret_content_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(14.dp))
                    Text(
                        text = detail.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            item {
                SectionCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.secret_comment_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(14.dp))
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = onCommentChange,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        placeholder = {
                            Text(text = stringResource(R.string.secret_comment_placeholder))
                        }
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(12.dp))
                    Button(
                        onClick = {
                            viewModel.submitComment(commentText)
                            onCommentChange("")
                        },
                        enabled = !state.isSubmittingComment && commentText.isNotBlank()
                    ) {
                        Text(text = stringResource(R.string.secret_comment_send))
                    }
                }
            }
            item {
                SectionCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.secret_comment_list_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(14.dp))
                    if (detail.comments.isEmpty()) {
                        Text(
                            text = stringResource(R.string.secret_comment_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        detail.comments.forEach { comment ->
                            SecretCommentRow(comment = comment)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SecretProfileScreen(navController: NavHostController) {
    val viewModel: SecretProfileViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyScreen(
        title = stringResource(R.string.secret_profile_title),
        onBack = navController::popBackStack,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.secret_refresh))
            }
        }
    ) {
        when {
            state.isLoading && state.items.isEmpty() -> item { SecretLoadingPane() }
            !state.error.isNullOrBlank() -> item {
                StatusBanner(
                    title = stringResource(R.string.load_failed),
                    body = state.error.orEmpty(),
                    icon = Icons.Rounded.Person,
                )
            }
            state.items.isEmpty() -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Person,
                        category = EmptyCategory.Community,
                        message = stringResource(R.string.secret_profile_empty),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                item {
                    SectionCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                    ) {
                        Text(
                            text = stringResource(R.string.secret_profile_subtitle),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                items(state.items, key = { it.id }) { post ->
                    SecretPostCard(
                        post = post,
                        onClick = { navController.navigate(Routes.secretDetail(post.id)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SecretDetailHero(detail: SecretDetail) {
    SectionCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        EditorialTag(
            text = if (detail.post.isVoice) {
                stringResource(R.string.secret_voice_badge)
            } else {
                stringResource(R.string.secret_text_badge)
            },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            borderColor = MaterialTheme.colorScheme.outlineVariant
        )
        Spacer(modifier = Modifier.size(16.dp))
        Text(
            text = detail.post.title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricChip(
                label = stringResource(R.string.secret_like_metric),
                value = detail.post.likeCount.toString(),
                modifier = Modifier.weight(1f)
            )
            MetricChip(
                label = stringResource(R.string.secret_comment_metric),
                value = detail.post.commentCount.toString(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SecretPostCard(
    post: SecretPost,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorialTag(
                    text = if (post.isVoice) {
                        stringResource(R.string.secret_voice_badge)
                    } else {
                        stringResource(R.string.secret_text_badge)
                    }
                )
                secretTimerText(post)?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            EditorialPullQuote(
                text = post.summary,
                accentColor = MaterialTheme.colorScheme.primary,
                maxLines = 3
            )
            Text(
                text = "${post.createdAt} · ${stringResource(R.string.secret_like_count_value, post.likeCount)} · ${stringResource(R.string.secret_comment_count_value, post.commentCount)}",
                style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HorizontalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SecretCommentRow(comment: SecretComment) {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = comment.authorName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = comment.createdAt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(6.dp))
        Text(
            text = comment.content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SecretLoadingPane() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.CircularProgressIndicator()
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
