package cn.gdeiassistant.ui.messages

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.AnnouncementItem
import cn.gdeiassistant.model.Festival
import cn.gdeiassistant.model.InteractionMessage
import cn.gdeiassistant.model.SchoolNews
import cn.gdeiassistant.model.newsSourceLabel
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.LingnanIconBadge
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.LingnanUnderlineTabs
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import cn.gdeiassistant.ui.theme.withTabularNumbers
import kotlinx.coroutines.flow.collectLatest

@Composable
fun MessagesScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: MessagesViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasResumedOnce by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (hasResumedOnce) {
                    viewModel.refresh()
                } else {
                    hasResumedOnce = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is MessagesEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val tabs = MessagesFilterTab.entries
    val tabLabels = listOf(
        stringResource(R.string.messages_tab_all),
        stringResource(R.string.messages_tab_notices),
        stringResource(R.string.messages_tab_interactions),
        stringResource(R.string.messages_tab_private)
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                MessagesPlaqueHeader(
                    isLoading = state.isLoading,
                    onRefresh = viewModel::refresh
                )
            }

            item {
                LingnanUnderlineTabs(
                    labels = tabLabels,
                    selectedIndex = tabs.indexOf(state.selectedTab).coerceAtLeast(0),
                    onSelect = { index -> tabs.getOrNull(index)?.let(viewModel::selectTab) }
                )
            }

            if (state.selectedTab == MessagesFilterTab.ALL) {
                item {
                    MessagesOverviewBar(state = state)
                }
            }

            if (state.selectedTab == MessagesFilterTab.ALL || state.selectedTab == MessagesFilterTab.PRIVATE_CHATS) {
                item {
                    PrivateChatEntryRow(
                        dmUnreadCount = state.dmUnreadCount,
                        onClick = { navController.navigate(Routes.SOCIAL_CONVERSATIONS) }
                    )
                }
            }

            if (state.selectedTab == MessagesFilterTab.ALL || state.selectedTab == MessagesFilterTab.NOTICES) {
                item {
                    AnnouncementSection(
                        items = state.announcementItems.take(3),
                        error = state.announcementError,
                        isLoading = state.isLoading,
                        onRetry = viewModel::refresh,
                        onOpenAll = { navController.navigate(Routes.NOTICE_LIST) },
                        onOpenItem = { item -> navController.navigate(Routes.noticeDetail(item.id)) }
                    )
                }
                item {
                    NewsSection(
                        items = state.newsItems.take(3),
                        error = state.newsError,
                        isLoading = state.isLoading,
                        onRetry = viewModel::refresh,
                        onOpenAll = { navController.navigate(Routes.NEWS) },
                        onOpenItem = { item -> navController.navigate(Routes.newsDetail(item.id)) }
                    )
                }
                state.festival?.let { festival ->
                    item {
                        FestivalCard(festival = festival)
                    }
                }
            }

            if (state.selectedTab == MessagesFilterTab.ALL || state.selectedTab == MessagesFilterTab.INTERACTIONS) {
                item {
                    InteractionSection(
                        items = state.interactionItems.take(3),
                        error = state.interactionError,
                        isLoading = state.isLoading,
                        unreadCount = state.unreadCount,
                        onRetry = viewModel::refresh,
                        onMarkRead = viewModel::markMessageRead,
                        onOpenItem = { item -> navController.openInteractionMessage(item) },
                        onMarkAllRead = viewModel::markAllRead,
                        onViewAll = { navController.navigate(Routes.INTERACTION_LIST) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MessagesPlaqueHeader(
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(R.string.messages_v4_eyebrow),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.messages_title),
                style = LingnanTypography.pageTitle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onRefresh, enabled = !isLoading) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.schedule_refresh),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun MessagesOverviewBar(state: MessagesUiState) {
    val totalUnread = (state.unreadCount + state.dmUnreadCount).coerceAtLeast(0)
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            OverviewStatColumn(
                label = stringResource(R.string.messages_metric_news),
                value = state.newsItems.size.toString(),
                modifier = Modifier.weight(1f)
            )
            OverviewStatColumn(
                label = stringResource(R.string.messages_system_notice_badge),
                value = state.announcementItems.size.toString(),
                modifier = Modifier.weight(1f)
            )
            OverviewStatColumn(
                label = stringResource(R.string.messages_metric_unread),
                value = totalUnread.toString(),
                valueColor = if (totalUnread > 0) {
                    MaterialTheme.extendedColors.warmAccent
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun OverviewStatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = LingnanTypography.sectionTitle.copy(fontSize = 19.sp).withTabularNumbers(),
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PrivateChatEntryRow(
    dmUnreadCount: Int,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MessagesBadgedIcon(
                icon = Icons.Rounded.ChatBubbleOutline,
                badgeCount = dmUnreadCount
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.social_conversations_title),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LingnanStatusTag(
                        text = stringResource(R.string.social_dm_badge),
                        tone = LingnanTagTone.PRIMARY
                    )
                }
                Text(
                    text = stringResource(R.string.social_messages_entry_subtitle),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun MessagesBadgedIcon(
    icon: ImageVector,
    badgeCount: Int,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Box(modifier = Modifier.size(40.dp)) {
        LingnanIconBadge(
            icon = icon,
            contentDescription = null,
            size = 38.dp,
            iconSize = 19.dp,
            containerColor = containerColor,
            contentColor = contentColor,
            modifier = Modifier.align(Alignment.BottomStart)
        )
        if (badgeCount > 0) {
            Surface(
                modifier = Modifier.align(Alignment.TopEnd),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.extendedColors.warmAccent,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp).withTabularNumbers(),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun InteractionSection(
    items: List<InteractionMessage>,
    error: String?,
    isLoading: Boolean,
    unreadCount: Int,
    onRetry: () -> Unit,
    onMarkRead: (String) -> Unit,
    onOpenItem: (InteractionMessage) -> Unit,
    onMarkAllRead: () -> Unit,
    onViewAll: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LingnanSectionTitle(
            title = stringResource(R.string.messages_interaction_title),
            meta = if (unreadCount > 0) "$unreadCount" else null,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (unreadCount > 0) {
                        TextButton(
                            onClick = onMarkAllRead,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.messages_mark_all_read),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    TextButton(
                        onClick = onViewAll,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_view_all),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        )
        SectionStateBody(
            isEmpty = items.isEmpty(),
            isLoading = isLoading,
            error = error,
            icon = Icons.Rounded.Bolt,
            emptyMessage = stringResource(R.string.messages_interaction_empty),
            onRetry = onRetry
        ) {
            items.forEach { item ->
                MessageFeedRow(
                    icon = Icons.Rounded.Bolt,
                    title = item.title,
                    body = item.content,
                    date = item.createdAt,
                    badge = interactionModuleLabel(item.module),
                    unreadDot = !item.isRead,
                    trailingStatus = if (item.isRead) {
                        stringResource(R.string.messages_read)
                    } else {
                        stringResource(R.string.messages_unread)
                    },
                    onClick = {
                        onMarkRead(item.id)
                        onOpenItem(item)
                    }
                )
            }
        }
    }
}

@Composable
private fun AnnouncementSection(
    items: List<AnnouncementItem>,
    error: String?,
    isLoading: Boolean,
    onRetry: () -> Unit,
    onOpenAll: () -> Unit,
    onOpenItem: (AnnouncementItem) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LingnanSectionTitle(
            title = stringResource(R.string.messages_system_notice_title),
            trailing = {
                TextButton(
                    onClick = onOpenAll,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_view_all),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
        SectionStateBody(
            isEmpty = items.isEmpty(),
            isLoading = isLoading,
            error = error,
            icon = Icons.Rounded.Campaign,
            emptyMessage = stringResource(R.string.messages_system_notice_empty),
            onRetry = onRetry
        ) {
            items.forEach { item ->
                MessageFeedRow(
                    icon = Icons.Rounded.Campaign,
                    title = item.title,
                    body = item.content.ifBlank { stringResource(R.string.article_detail_empty_body) },
                    date = item.publishTime,
                    badge = stringResource(R.string.messages_system_notice_badge),
                    onClick = { onOpenItem(item) }
                )
            }
        }
    }
}

@Composable
private fun NewsSection(
    items: List<SchoolNews>,
    error: String?,
    isLoading: Boolean,
    onRetry: () -> Unit,
    onOpenAll: () -> Unit,
    onOpenItem: (SchoolNews) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LingnanSectionTitle(
            title = stringResource(R.string.news_title),
            trailing = {
                TextButton(
                    onClick = onOpenAll,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_view_all),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
        SectionStateBody(
            isEmpty = items.isEmpty(),
            isLoading = isLoading,
            error = error,
            icon = Icons.Rounded.Newspaper,
            emptyMessage = stringResource(R.string.news_empty),
            onRetry = onRetry
        ) {
            items.forEach { item ->
                MessageFeedRow(
                    icon = Icons.Rounded.Newspaper,
                    title = item.title,
                    body = item.content.ifBlank { stringResource(R.string.article_detail_empty_body) },
                    date = item.publishDate,
                    badge = newsSourceLabel(item.type),
                    onClick = { onOpenItem(item) }
                )
            }
        }
    }
}

@Composable
private fun FestivalCard(festival: Festival) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LingnanIconBadge(
                icon = Icons.Rounded.Celebration,
                contentDescription = null,
                size = 38.dp,
                iconSize = 19.dp,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = festival.name.orEmpty(),
                style = LingnanTypography.sectionTitle,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        festival.description?.forEach { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun SectionStateBody(
    isEmpty: Boolean,
    isLoading: Boolean,
    error: String?,
    icon: ImageVector,
    emptyMessage: String,
    onRetry: () -> Unit,
    content: @Composable () -> Unit
) {
    when {
        !error.isNullOrBlank() && isEmpty -> {
            TradeErrorState(
                message = error,
                retryLabel = stringResource(R.string.grade_retry),
                onRetry = onRetry,
                icon = icon
            )
        }
        isEmpty && !isLoading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                EmptyState(
                    icon = icon,
                    category = EmptyCategory.Messages,
                    message = emptyMessage,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        else -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (!error.isNullOrBlank()) {
                    TradeRetryBanner(
                        message = error,
                        retryLabel = stringResource(R.string.grade_retry),
                        onRetry = onRetry,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                content()
            }
        }
    }
}

@Composable
private fun MessageFeedRow(
    icon: ImageVector,
    title: String,
    body: String,
    date: String,
    badge: String,
    unreadDot: Boolean = false,
    trailingStatus: String? = null,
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
            Box(modifier = Modifier.padding(top = 2.dp)) {
                LingnanIconBadge(
                    icon = icon,
                    contentDescription = null,
                    size = 36.dp,
                    iconSize = 18.dp,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (unreadDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(9.dp)
                            .background(MaterialTheme.extendedColors.warmAccent, CircleShape)
                    )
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
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = if (unreadDot) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = date,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp).withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LingnanStatusTag(
                        text = badge,
                        tone = LingnanTagTone.NEUTRAL
                    )
                    trailingStatus?.let { status ->
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unreadDot) {
                                MaterialTheme.extendedColors.warmAccent
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}
