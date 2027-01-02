package cn.gdeiassistant.ui.messages

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.InteractionMessage
import cn.gdeiassistant.model.newsSourceLabel
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanUnderlineTabs
import cn.gdeiassistant.ui.components.ReloadForTranslation
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.components.TwoPaneScreen
import cn.gdeiassistant.ui.components.scenery.LingnanPageHeader
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.social.ChatPane
import cn.gdeiassistant.ui.social.ChatViewModel
import cn.gdeiassistant.ui.social.ConversationListViewModel
import cn.gdeiassistant.ui.social.conversationItems
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import cn.gdeiassistant.ui.util.GdeiWindowWidthClass
import cn.gdeiassistant.ui.util.rememberGdeiWindowWidthClass
import kotlinx.coroutines.flow.collectLatest

private const val FeedPreviewSize = 3

/** Private chats, interactions and notices, one tab each. */
@Composable
fun MessagesScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: MessagesViewModel = hiltViewModel()
    ReloadForTranslation(viewModel::refresh)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val conversationsViewModel: ConversationListViewModel = hiltViewModel()
    val conversations by conversationsViewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasResumedOnce by remember { mutableStateOf(false) }
    var openConversation by rememberSaveable { mutableStateOf<String?>(null) }
    val showsChats = state.selectedTab == MessagesFilterTab.PRIVATE_CHATS
    val isTwoPane = showsChats && rememberGdeiWindowWidthClass() == GdeiWindowWidthClass.Expanded

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (hasResumedOnce) viewModel.refresh() else hasResumedOnce = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(conversationsViewModel, showsChats) {
        if (showsChats) conversationsViewModel.onVisible(true)
        onDispose { if (showsChats) conversationsViewModel.onVisible(false) }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is MessagesEvent.ShowMessage ->
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val actions: @Composable RowScope.() -> Unit = {
        IconButton(onClick = { navController.navigate(Routes.SOCIAL_SEARCH) }) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = stringResource(R.string.social_search_title),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        IconButton(
            onClick = {
                viewModel.refresh()
                if (showsChats) conversationsViewModel.refresh()
            },
            enabled = !state.isLoading
        ) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = stringResource(R.string.schedule_refresh),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
    val tabs: LazyListScope.() -> Unit = {
        item {
            LingnanUnderlineTabs(
                labels = MessagesFilterTab.entries.map { stringResource(it.labelRes) },
                counts = listOf(state.dmUnreadCount, state.unreadCount, 0),
                selectedIndex = state.selectedTab.ordinal,
                onSelect = { viewModel.selectTab(MessagesFilterTab.entries[it]) }
            )
        }
    }

    if (isTwoPane) {
        TwoPaneScreen(
            title = stringResource(R.string.tab_messages),
            actions = actions,
            listPane = {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)
                ) {
                    tabs()
                    conversationItems(
                        state = conversations,
                        onRetry = conversationsViewModel::refresh,
                        onOpen = { openConversation = it },
                        onLoadMore = conversationsViewModel::loadMore
                    )
                }
            },
            detailPane = {
                val conversationId = openConversation
                if (conversationId == null) {
                    EmptyState(
                        message = stringResource(R.string.two_pane_empty_hint),
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val chatViewModel: ChatViewModel = hiltViewModel()
                    ChatPane(viewModel = chatViewModel, conversationId = conversationId)
                }
            }
        )
        return
    }

    openConversation?.let { conversationId ->
        // Window shrank below the expanded bucket: fall back to route navigation.
        LaunchedEffect(conversationId) {
            openConversation = null
            navController.navigate(Routes.socialChat(conversationId))
        }
    }
    LazyScreen(
        title = "",
        actions = actions,
        verticalArrangement = Arrangement.Top
    ) {
        item { LingnanPageHeader(title = stringResource(R.string.tab_messages)) }
        item { Box(Modifier.size(12.dp)) }
        tabs()
        when (state.selectedTab) {
            MessagesFilterTab.PRIVATE_CHATS -> conversationItems(
                state = conversations,
                onRetry = conversationsViewModel::refresh,
                onOpen = { navController.navigate(Routes.socialChat(it)) },
                onLoadMore = conversationsViewModel::loadMore
            )
            MessagesFilterTab.INTERACTIONS -> interactionItems(
                state = state,
                onRetry = viewModel::refresh,
                onMarkAllRead = viewModel::markAllRead,
                onViewAll = { navController.navigate(Routes.INTERACTION_LIST) },
                onOpen = { item ->
                    viewModel.markMessageRead(item.id)
                    navController.openInteractionMessage(item)
                }
            )
            MessagesFilterTab.NOTICES -> noticeItems(
                state = state,
                navController = navController,
                onRetry = viewModel::refresh
            )
        }
    }
}

private fun LazyListScope.interactionItems(
    state: MessagesUiState,
    onRetry: () -> Unit,
    onMarkAllRead: () -> Unit,
    onViewAll: () -> Unit,
    onOpen: (InteractionMessage) -> Unit
) {
    feedState(
        isEmpty = state.interactionItems.isEmpty(),
        isLoading = state.isLoading,
        error = state.interactionError,
        emptyMessage = R.string.messages_interaction_empty,
        onRetry = onRetry
    )
    items(state.interactionItems.size) { index ->
        val item = state.interactionItems[index]
        FeedRow(
            title = item.title,
            body = item.content,
            date = item.createdAt,
            label = interactionModuleLabel(item.module),
            unread = !item.isRead,
            onClick = { onOpen(item) }
        )
    }
    if (state.interactionItems.isNotEmpty()) item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onViewAll, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(R.string.home_view_all))
            }
            if (state.unreadCount > 0) {
                TextButton(onClick = onMarkAllRead, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.messages_mark_all_read))
                }
            }
        }
    }
}

private fun LazyListScope.noticeItems(
    state: MessagesUiState,
    navController: NavHostController,
    onRetry: () -> Unit
) {
    state.festival?.takeIf { !it.name.isNullOrBlank() }?.let { festival ->
        item {
            Column(
                modifier = Modifier.padding(top = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LingnanSectionTitle(title = festival.name.orEmpty())
                festival.description?.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
    feedTitle(R.string.messages_system_notice_title) { navController.navigate(Routes.NOTICE_LIST) }
    feedState(
        isEmpty = state.announcementItems.isEmpty(),
        isLoading = state.isLoading,
        error = state.announcementError,
        emptyMessage = R.string.messages_system_notice_empty,
        onRetry = onRetry
    )
    items(state.announcementItems.size.coerceAtMost(FeedPreviewSize)) { index ->
        val item = state.announcementItems[index]
        FeedRow(
            title = item.title,
            body = item.content,
            date = item.publishTime,
            onClick = { navController.navigate(Routes.noticeDetail(item.id)) }
        )
    }
    feedTitle(R.string.news_title) { navController.navigate(Routes.NEWS) }
    feedState(
        isEmpty = state.newsItems.isEmpty(),
        isLoading = state.isLoading,
        error = state.newsError,
        emptyMessage = R.string.news_empty,
        onRetry = onRetry
    )
    items(state.newsItems.size.coerceAtMost(FeedPreviewSize)) { index ->
        val item = state.newsItems[index]
        FeedRow(
            title = item.title,
            body = item.content,
            date = item.publishDate,
            label = newsSourceLabel(item.type),
            onClick = { navController.navigate(Routes.newsDetail(item.id)) }
        )
    }
}

private fun LazyListScope.feedTitle(titleRes: Int, onViewAll: () -> Unit) = item {
    LingnanSectionTitle(
        title = stringResource(titleRes),
        modifier = Modifier.padding(top = 16.dp),
        trailing = {
            TextButton(onClick = onViewAll, contentPadding = PaddingValues(start = 12.dp)) {
                Text(stringResource(R.string.home_view_all), style = MaterialTheme.typography.bodyMedium)
            }
        }
    )
}

/** Failure or empty line of a feed; a failure keeps the rows that are already there. */
private fun LazyListScope.feedState(
    isEmpty: Boolean,
    isLoading: Boolean,
    error: String?,
    emptyMessage: Int,
    onRetry: () -> Unit
) {
    if (!error.isNullOrBlank()) item {
        TradeRetryBanner(
            message = error,
            retryLabel = stringResource(R.string.grade_retry),
            onRetry = onRetry,
            modifier = Modifier.padding(top = 12.dp)
        )
    } else if (isEmpty && !isLoading) item {
        Text(
            text = stringResource(emptyMessage),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 40.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FeedRow(
    title: String,
    body: String,
    date: String,
    onClick: () -> Unit,
    label: String? = null,
    unread: Boolean = false
) {
    val unreadText = stringResource(R.string.messages_unread)
    Column(
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (unread) contentDescription = unreadText }
    ) {
        Column(
            modifier = Modifier.padding(vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (unread) {
                    Box(
                        Modifier
                            .padding(end = 8.dp)
                            .size(7.dp)
                            .background(MaterialTheme.extendedColors.warmAccent, CircleShape)
                    )
                }
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (body.isNotBlank()) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = listOfNotNull(label, date.takeIf(String::isNotBlank)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}
