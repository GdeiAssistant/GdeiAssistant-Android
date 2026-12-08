package cn.gdeiassistant.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.model.AppLocaleSupport
import cn.gdeiassistant.model.ProfileLocationCatalog
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.theme.withTabularNumbers

@Composable
fun LoginRecordsScreen(navController: NavHostController) {
    val viewModel: LoginRecordsViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val locale = AppLocaleSupport.normalizeLocale(LocalConfiguration.current.locales[0].toLanguageTag())

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        showLoadingPlaceholder = state.isLoading && state.items.isEmpty(),
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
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
                subtitle = stringResource(R.string.profile_account_actions_title),
                title = stringResource(R.string.profile_login_records_title)
            )
        }
        when {
            state.hasError && state.items.isEmpty() -> item {
                TradeErrorState(
                    message = state.error,
                    retryLabel = stringResource(R.string.grade_retry),
                    onRetry = viewModel::refresh,
                    icon = Icons.Rounded.History
                )
            }
            state.items.isEmpty() && !state.isLoading -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    EmptyState(
                        icon = Icons.Rounded.History,
                        category = EmptyCategory.Messages,
                        message = stringResource(R.string.profile_login_records_empty),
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
                            onRetry = viewModel::refresh
                        )
                    }
                }
                items(state.items, key = { it.id }) { record ->
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = record.timeText,
                            style = MaterialTheme.typography.titleSmall.withTabularNumbers(),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LoginRecordLine(
                            label = stringResource(R.string.profile_login_ip),
                            value = record.ip
                        )
                        LoginRecordLine(
                            label = stringResource(R.string.profile_login_area),
                            value = ProfileLocationCatalog.localizeIpArea(record.area, locale)
                        )
                        LoginRecordLine(
                            label = stringResource(R.string.profile_login_device),
                            value = record.device
                        )
                        LoginRecordLine(
                            label = stringResource(R.string.profile_login_status),
                            value = stringResource(R.string.profile_login_status_success)
                        )
                    }
                }
            }
        }
    }
}
