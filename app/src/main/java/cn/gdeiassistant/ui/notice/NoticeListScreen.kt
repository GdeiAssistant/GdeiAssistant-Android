package cn.gdeiassistant.ui.notice

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.AnnouncementItem
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.HairlineListRow
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.ReloadForTranslation
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.components.scenery.LingnanPageHeader

@Composable
fun NoticeListScreen(
    navController: NavController,
    onOpenNotice: (AnnouncementItem) -> Unit
) {
    val viewModel: NoticeListViewModel = hiltViewModel()
    ReloadForTranslation(viewModel::load)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val markAllReadFailed = stringResource(R.string.messages_action_failed)

    LaunchedEffect(viewModel) {
        viewModel.markAllReadFailures.collect { message ->
            Toast.makeText(context, message ?: markAllReadFailed, Toast.LENGTH_LONG).show()
        }
    }
    // Also runs on return from a notice, which marks that notice read.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshUnreadCount() }

    LazyScreen(
        title = "",
        onBack = { navController.popBackStack() },
        showLoadingPlaceholder = state.isLoading && state.notices.isEmpty(),
        actions = {
            if (state.unreadCount > 0) {
                TextButton(onClick = viewModel::markAllRead) {
                    Text(stringResource(R.string.messages_mark_all_read))
                }
            }
            IconButton(
                onClick = {
                    viewModel.load()
                    viewModel.refreshUnreadCount()
                },
                enabled = !state.isLoading
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LingnanPageHeader(
                title = stringResource(R.string.home_system_notice_title)
            )
        }
        when {
            state.hasError && state.notices.isEmpty() -> item {
                TradeErrorState(
                    message = state.error,
                    retryLabel = stringResource(R.string.grade_retry),
                    onRetry = viewModel::load
                )
            }
            state.notices.isEmpty() && !state.isLoading -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    EmptyState(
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
                items(state.notices, key = { it.id }) { notice ->
                    HairlineListRow(
                        title = notice.title,
                        subtitle = notice.publishTime,
                        onClick = { onOpenNotice(notice) }
                    )
                }
            }
        }
    }
}
