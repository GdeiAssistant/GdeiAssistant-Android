package cn.gdeiassistant.ui.dating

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.DatingArea
import cn.gdeiassistant.model.DatingMyPost
import cn.gdeiassistant.model.DatingPickStatus
import cn.gdeiassistant.model.DatingReceivedPick
import cn.gdeiassistant.model.DatingSentPick
import cn.gdeiassistant.model.LocalizedProfileCatalog
import cn.gdeiassistant.ui.components.AppTopBar
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone
import cn.gdeiassistant.ui.components.LingnanUnderlineTabs
import cn.gdeiassistant.ui.components.RemoteAvatar
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeLoadingPane
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.withTabularNumbers
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatingCenterScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: DatingViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is DatingEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val tabEntries = DatingCenterTab.entries
    val tabLabels = tabEntries.map { datingTabLabel(it) }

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
                            contentDescription = stringResource(R.string.dating_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isLoading && state.hasAnyContent,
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
                        subtitle = stringResource(R.string.dating_title),
                        title = stringResource(R.string.dating_center_entry_title)
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.dating_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = state.receivedItems.size.toString(),
                                    style = LingnanTypography.cardTitle.withTabularNumbers(),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = stringResource(R.string.dating_metric_received),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = state.myPosts.size.toString(),
                                    style = LingnanTypography.cardTitle.withTabularNumbers(),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.dating_metric_posts),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                item {
                    LingnanUnderlineTabs(
                        labels = tabLabels,
                        selectedIndex = tabEntries.indexOf(state.selectedTab).coerceAtLeast(0),
                        onSelect = { index -> viewModel.selectTab(tabEntries[index]) }
                    )
                }
                when {
                    state.isLoading && !state.hasAnyContent -> {
                        item { TradeLoadingPane() }
                    }
                    state.isErrorState && !state.hasAnyContent -> {
                        item {
                            TradeErrorState(
                                message = state.error,
                                retryLabel = stringResource(R.string.social_v4_retry),
                                onRetry = viewModel::refresh,
                                icon = Icons.Rounded.Workspaces
                            )
                        }
                    }
                    else -> {
                        if (state.isErrorState) {
                            item(key = "dating_center_retry_banner") {
                                TradeRetryBanner(
                                    message = state.error,
                                    retryLabel = stringResource(R.string.social_v4_retry),
                                    onRetry = viewModel::refresh
                                )
                            }
                        }
                        when (state.selectedTab) {
                            DatingCenterTab.RECEIVED -> {
                                if (state.receivedItems.isEmpty()) {
                                    item { DatingEmptyState(message = stringResource(R.string.dating_received_empty)) }
                                } else {
                                    items(state.receivedItems, key = { it.id }) { item ->
                                        DatingReceivedCard(
                                            item = item,
                                            onAccept = { viewModel.updatePickState(item.id, DatingPickStatus.ACCEPTED) },
                                            onReject = { viewModel.updatePickState(item.id, DatingPickStatus.REJECTED) }
                                        )
                                    }
                                }
                            }
                            DatingCenterTab.SENT -> {
                                if (state.sentItems.isEmpty()) {
                                    item { DatingEmptyState(message = stringResource(R.string.dating_sent_empty)) }
                                } else {
                                    items(state.sentItems, key = { it.id }) { item ->
                                        DatingSentCard(item = item)
                                    }
                                }
                            }
                            DatingCenterTab.POSTS -> {
                                if (state.myPosts.isEmpty()) {
                                    item { DatingEmptyState(message = stringResource(R.string.dating_posts_empty)) }
                                } else {
                                    items(state.myPosts, key = { it.id }) { item ->
                                        DatingPostCard(
                                            item = item,
                                            onHide = { viewModel.hideProfile(item.id) }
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
}

@Composable
private fun DatingReceivedCard(
    item: DatingReceivedPick,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteAvatar(
                    imageModel = item.avatarUrl,
                    fallbackLabel = item.senderName,
                    size = 42.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.senderName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = item.time,
                        style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (item.status != DatingPickStatus.PENDING) {
                LingnanStatusTag(
                    text = datingStatusLabel(item.status),
                    tone = datingStatusTone(item.status)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = item.content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (item.status == DatingPickStatus.PENDING) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TintButton(
                    text = stringResource(R.string.dating_accept_action),
                    onClick = onAccept,
                    modifier = Modifier.weight(1f)
                )
                GhostButton(
                    text = stringResource(R.string.dating_reject_action),
                    onClick = onReject,
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                    contentColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DatingSentCard(item: DatingSentPick) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteAvatar(
                    imageModel = item.targetAvatarUrl,
                    fallbackLabel = item.targetName,
                    size = 42.dp
                )
                Text(
                    text = item.targetName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            LingnanStatusTag(
                text = datingStatusLabel(item.status),
                tone = datingStatusTone(item.status)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = item.content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (item.status == DatingPickStatus.ACCEPTED) {
            Spacer(modifier = Modifier.height(10.dp))
            item.targetQq?.takeIf { it.isNotBlank() }?.let { qq ->
                Text(
                    text = stringResource(R.string.dating_contact_qq, qq),
                    style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            item.targetWechat?.takeIf { it.isNotBlank() }?.let { wechat ->
                Text(
                    text = stringResource(R.string.dating_contact_wechat, wechat),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun DatingPostCard(
    item: DatingMyPost,
    onHide: () -> Unit
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteAvatar(
                    imageModel = item.imageUrl,
                    fallbackLabel = item.name,
                    size = 44.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${item.grade} · ${LocalizedProfileCatalog.localizeFacultyName(item.faculty)} · ${stringResource(R.string.dating_hometown_prefix, item.hometown)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = item.publishTime,
                        style = MaterialTheme.typography.labelSmall.withTabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            GhostButton(
                text = stringResource(R.string.dating_hide_action),
                onClick = onHide,
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                contentColor = MaterialTheme.colorScheme.error
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LingnanStatusTag(text = datingAreaLabel(item.area), tone = LingnanTagTone.PRIMARY)
            LingnanStatusTag(text = item.grade, tone = LingnanTagTone.NEUTRAL)
        }
    }
}

@Composable
private fun DatingEmptyState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
    ) {
        EmptyState(
            icon = Icons.Rounded.Person,
            category = EmptyCategory.Community,
            message = message,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun datingTabLabel(tab: DatingCenterTab): String {
    return when (tab) {
        DatingCenterTab.RECEIVED -> stringResource(R.string.dating_tab_received)
        DatingCenterTab.SENT -> stringResource(R.string.dating_tab_sent)
        DatingCenterTab.POSTS -> stringResource(R.string.dating_tab_posts)
    }
}

@Composable
private fun datingStatusLabel(status: DatingPickStatus): String {
    return when (status) {
        DatingPickStatus.PENDING -> stringResource(R.string.dating_status_pending)
        DatingPickStatus.ACCEPTED -> stringResource(R.string.dating_status_accepted)
        DatingPickStatus.REJECTED -> stringResource(R.string.dating_status_rejected)
    }
}

private fun datingStatusTone(status: DatingPickStatus): LingnanTagTone {
    return when (status) {
        DatingPickStatus.ACCEPTED -> LingnanTagTone.PRIMARY
        DatingPickStatus.REJECTED -> LingnanTagTone.KAPOK
        DatingPickStatus.PENDING -> LingnanTagTone.NEUTRAL
    }
}

@Composable
private fun datingAreaLabel(area: DatingArea): String {
    return when (area) {
        DatingArea.GIRL -> stringResource(R.string.dating_area_girl)
        DatingArea.BOY -> stringResource(R.string.dating_area_boy)
    }
}
