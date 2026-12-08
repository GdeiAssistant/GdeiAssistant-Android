package cn.gdeiassistant.ui.notice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.AnnouncementItem
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.StatusDot
import cn.gdeiassistant.ui.components.StatusDotTone
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner

@Composable
fun NoticeListScreen(
    navController: NavController,
    onOpenNotice: (AnnouncementItem) -> Unit
) {
    val viewModel: NoticeListViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyScreen(
        title = "",
        onBack = { navController.popBackStack() },
        showLoadingPlaceholder = state.isLoading && state.notices.isEmpty(),
        actions = {
            IconButton(onClick = viewModel::load, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.messages_system_notice_badge),
                title = stringResource(R.string.home_system_notice_title)
            )
        }
        when {
            state.hasError && state.notices.isEmpty() -> item {
                TradeErrorState(
                    message = state.error,
                    retryLabel = stringResource(R.string.grade_retry),
                    onRetry = viewModel::load,
                    icon = Icons.Rounded.Campaign
                )
            }
            state.notices.isEmpty() && !state.isLoading -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Campaign,
                        category = EmptyCategory.Messages,
                        message = stringResource(R.string.messages_system_notice_empty),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                if (state.hasError) {
                    item {
                        TradeRetryBanner(
                            message = state.error,
                            retryLabel = stringResource(R.string.grade_retry),
                            onRetry = viewModel::load
                        )
                    }
                }
                item {
                    LingnanSectionTitle(
                        title = stringResource(R.string.messages_system_notice_title),
                        meta = stringResource(R.string.home_notice_count, state.notices.size)
                    )
                }
                itemsIndexed(state.notices, key = { _, item -> item.id }) { index, notice ->
                    HairlineListRow(
                        title = notice.title,
                        subtitle = notice.publishTime,
                        leading = {
                            StatusDot(
                                tone = if (index == 0) StatusDotTone.KAPOK else StatusDotTone.PRIMARY
                            )
                        },
                        onClick = { onOpenNotice(notice) }
                    )
                }
            }
        }
    }
}
