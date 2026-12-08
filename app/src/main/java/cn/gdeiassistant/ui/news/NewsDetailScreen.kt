package cn.gdeiassistant.ui.news

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.newsSourceLabel
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.theme.withTabularNumbers

@Composable
fun NewsDetailScreen(
    navController: NavHostController
) {
    val context = LocalContext.current
    val webBrowserFailedText = stringResource(R.string.web_browser_failed)
    val viewModel: NewsDetailViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val detail = state.detail

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        }.onFailure {
            Toast.makeText(
                context,
                webBrowserFailedText,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        showLoadingPlaceholder = state.isLoading && detail == null,
        actions = {
            val sourceUrl = detail?.link
            if (!sourceUrl.isNullOrBlank()) {
                IconButton(onClick = { openExternalUrl(sourceUrl) }) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInBrowser,
                        contentDescription = stringResource(R.string.web_open_browser),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        when {
            !state.error.isNullOrBlank() && detail == null -> {
                item {
                    TradeErrorState(
                        message = state.error,
                        retryLabel = stringResource(R.string.grade_retry),
                        onRetry = viewModel::refresh,
                        icon = Icons.AutoMirrored.Rounded.Article
                    )
                }
            }
            detail == null && !state.isLoading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyState(
                            icon = Icons.AutoMirrored.Rounded.Article,
                            category = EmptyCategory.LoadError,
                            message = stringResource(R.string.article_detail_missing),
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
                            text = "${newsSourceLabel(detail.type)} · ${detail.publishDate}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp).withTabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = FontFamily.Serif,
                                fontSize = 23.sp,
                                lineHeight = 33.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                item {
                    Text(
                        text = detail.content.ifBlank { stringResource(R.string.article_detail_empty_body) },
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 16.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = newsSourceLabel(detail.type),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Serif),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End
                        )
                        Text(
                            text = detail.publishDate,
                            style = MaterialTheme.typography.bodySmall.withTabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End
                        )
                    }
                }
                if (!detail.link.isNullOrBlank()) {
                    item {
                        GhostButton(
                            text = stringResource(R.string.web_open_browser),
                            icon = Icons.Rounded.OpenInBrowser,
                            onClick = { openExternalUrl(detail.link) },
                            borderColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
