package cn.gdeiassistant.ui.social

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.ChatMessageType
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.components.TwoPaneScreen
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import cn.gdeiassistant.ui.util.GdeiWindowWidthClass
import cn.gdeiassistant.ui.util.rememberGdeiWindowWidthClass

@Composable
fun ConversationListScreen(navController: NavHostController) {
    val viewModel: ConversationListViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val widthClass = rememberGdeiWindowWidthClass()
    var selectedConversationId by rememberSaveable { mutableStateOf<String?>(null) }
    val isTwoPane = widthClass == GdeiWindowWidthClass.Expanded

    DisposableEffect(Unit) {
        viewModel.onVisible(true)
        onDispose { viewModel.onVisible(false) }
    }

    val actions: @Composable RowScope.() -> Unit = {
        IconButton(onClick = { navController.navigate(Routes.SOCIAL_SEARCH) }) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.social_search_title),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.schedule_refresh),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }

    if (!isTwoPane) {
        val pendingConversationId = selectedConversationId
        if (pendingConversationId != null) {
            // Window shrank below the expanded bucket: fall back to route navigation.
            LaunchedEffect(pendingConversationId) {
                selectedConversationId = null
                navController.navigate(Routes.socialChat(pendingConversationId))
            }
        }
        LazyScreen(
            title = "",
            onBack = navController::popBackStack,
            showLoadingPlaceholder = state.isLoading && state.items.isEmpty(),
            actions = actions,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            conversationListItems(
                state = state,
                showHeader = true,
                onRetry = viewModel::refresh,
                onOpenConversation = { conversationId -> navController.navigate(Routes.socialChat(conversationId)) },
                onLoadMore = viewModel::loadMore
            )
        }
    } else {
        val chatViewModel: ChatViewModel = hiltViewModel()
        TwoPaneScreen(
            title = stringResource(R.string.social_conversations_title),
            onBack = navController::popBackStack,
            actions = actions,
            listPane = {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    conversationListItems(
                        state = state,
                        showHeader = false,
                        onRetry = viewModel::refresh,
                        onOpenConversation = { conversationId -> selectedConversationId = conversationId },
                        onLoadMore = viewModel::loadMore
                    )
                }
            },
            detailPane = {
                val conversationId = selectedConversationId
                if (conversationId == null) {
                    EmptyState(
                        icon = Icons.Rounded.Chat,
                        category = EmptyCategory.Messages,
                        message = stringResource(R.string.two_pane_empty_hint),
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    ChatPane(viewModel = chatViewModel, conversationId = conversationId)
                }
            }
        )
    }
}

private fun LazyListScope.conversationListItems(
    state: ConversationListUiState,
    showHeader: Boolean,
    onRetry: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onLoadMore: () -> Unit
) {
    if (showHeader) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.social_conversations_subtitle, state.unreadTotal),
                title = stringResource(R.string.social_conversations_title)
            )
        }
    } else {
        item {
            Text(
                text = stringResource(R.string.social_conversations_subtitle, state.unreadTotal),
                style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }

    when {
        !state.error.isNullOrBlank() && state.items.isEmpty() -> {
            item {
                TradeErrorState(
                    message = state.error,
                    retryLabel = stringResource(R.string.grade_retry),
                    onRetry = onRetry,
                    icon = Icons.Rounded.Chat
                )
            }
        }
        state.items.isEmpty() && !state.isLoading -> {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Chat,
                        category = EmptyCategory.Messages,
                        message = stringResource(R.string.social_conversations_empty_title),
                        supporting = stringResource(R.string.social_conversations_empty_body),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        else -> {
            if (!state.error.isNullOrBlank()) {
                item {
                    TradeRetryBanner(
                        message = state.error,
                        retryLabel = stringResource(R.string.grade_retry),
                        onRetry = onRetry
                    )
                }
            }
            items(state.items, key = { it.id }) { conversation ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("social.conversation.${conversation.peer.id}")
                            .clickable(role = Role.Button) { onOpenConversation(conversation.id) }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(46.dp)) {
                            SocialUserAvatar(
                                user = conversation.peer,
                                size = 42.dp,
                                modifier = Modifier.align(Alignment.BottomStart)
                            )
                            if (conversation.unreadCount > 0) {
                                Surface(
                                    modifier = Modifier.align(Alignment.TopEnd),
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.extendedColors.warmAccent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ) {
                                    Text(
                                        text = if (conversation.unreadCount > 99) "99+" else conversation.unreadCount.toString(),
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp).withTabularNumbers(),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = conversation.peer.nickname,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 15.sp,
                                        fontWeight = if (conversation.unreadCount > 0) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (conversation.updatedAt.isNotBlank()) {
                                    Text(
                                        text = formatSocialTime(conversation.updatedAt),
                                        style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                            }
                            val last = conversation.lastMessage
                            val preview = when {
                                last == null -> stringResource(R.string.social_conversation_no_message)
                                last.type == ChatMessageType.IMAGE ->
                                    stringResource(R.string.social_message_image_summary)
                                else -> last.content
                            }
                            Text(
                                text = preview,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            if (state.hasMore) {
                item {
                    GhostButton(
                        text = stringResource(R.string.social_load_more),
                        onClick = onLoadMore,
                        enabled = !state.isLoading,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                }
            }
        }
    }
}
