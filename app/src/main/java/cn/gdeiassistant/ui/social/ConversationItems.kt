package cn.gdeiassistant.ui.social

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.gdeiassistant.R
import cn.gdeiassistant.model.ChatMessageType
import cn.gdeiassistant.model.Conversation
import cn.gdeiassistant.ui.components.CountBadge
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.theme.withTabularNumbers

/** Conversation rows with their loading, failure and empty states. */
internal fun LazyListScope.conversationItems(
    state: ConversationListUiState,
    onRetry: () -> Unit,
    onOpen: (String) -> Unit,
    onLoadMore: () -> Unit
) {
    if (!state.error.isNullOrBlank()) item {
        TradeRetryBanner(
            message = state.error,
            retryLabel = stringResource(R.string.grade_retry),
            onRetry = onRetry,
            modifier = Modifier.padding(top = 12.dp)
        )
    } else if (state.items.isEmpty()) item {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp),
            contentAlignment = Alignment.Center
        ) {
            if (state.isLoading) {
                CircularProgressIndicator()
            } else {
                EmptyState(
                    message = stringResource(R.string.social_conversations_empty_title),
                    supporting = stringResource(R.string.social_conversations_empty_body)
                )
            }
        }
    }
    items(state.items, key = { it.id }) { conversation ->
        ConversationRow(conversation = conversation, onClick = { onOpen(conversation.id) })
    }
    if (state.hasMore) item {
        GhostButton(
            text = stringResource(R.string.social_load_more),
            onClick = onLoadMore,
            enabled = !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        )
    }
}

@Composable
private fun ConversationRow(conversation: Conversation, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("social.conversation.${conversation.peer.id}")
                .clickable(role = Role.Button, onClick = onClick)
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
                    CountBadge(conversation.unreadCount, Modifier.align(Alignment.TopEnd))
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
