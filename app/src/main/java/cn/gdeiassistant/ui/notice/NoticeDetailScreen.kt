package cn.gdeiassistant.ui.notice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.ReloadForTranslation
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.components.scenery.LingnanPageHeader
import cn.gdeiassistant.ui.theme.withTabularNumbers

@Composable
fun NoticeDetailScreen(
    navController: NavController
) {
    val viewModel: NoticeDetailViewModel = hiltViewModel()
    ReloadForTranslation(viewModel::refresh)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail
    val paragraphs = remember(detail?.content) {
        detail?.content
            ?.split("\n\n")
            ?.map(String::trim)
            ?.filter(String::isNotBlank)
            .orEmpty()
    }

    LazyScreen(
        title = "",
        onBack = { navController.popBackStack() },
        showLoadingPlaceholder = state.isLoading && detail == null,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { LingnanPageHeader(title = stringResource(R.string.notice_detail_title)) }
        when {
            !state.error.isNullOrBlank() && detail == null -> {
                item {
                    TradeErrorState(
                        message = state.error,
                        retryLabel = stringResource(R.string.grade_retry),
                        onRetry = viewModel::refresh
                    )
                }
            }
            detail == null && !state.isLoading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyState(
                            message = stringResource(R.string.notice_detail_not_found),
                            supporting = stringResource(R.string.notice_detail_not_found_support),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            detail != null -> {
                if (!state.error.isNullOrBlank()) {
                    item {
                        TradeRetryBanner(
                            message = state.error,
                            retryLabel = stringResource(R.string.grade_retry),
                            onRetry = viewModel::refresh
                        )
                    }
                }
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = detail.publishTime,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp).withTabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 23.sp,
                                lineHeight = 33.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                item {
                    val bodyParagraphs = paragraphs.ifEmpty {
                        listOf(detail.content.ifBlank { stringResource(R.string.article_detail_empty_body) })
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        bodyParagraphs.forEach { paragraph ->
                            Text(
                                text = paragraph,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 30.sp,
                                    fontWeight = FontWeight.Normal
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        }
    }
}
