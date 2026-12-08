package cn.gdeiassistant.ui.social

import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import cn.gdeiassistant.model.DmPolicy
import cn.gdeiassistant.model.SocialRelationshipKind
import cn.gdeiassistant.ui.components.EmptyCategory
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.navigation.Routes
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SocialRelationListScreen(navController: NavHostController) {
    val viewModel: SocialRelationListViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val title = when (state.kind) {
        SocialRelationshipKind.FOLLOWING -> stringResource(R.string.social_list_following)
        SocialRelationshipKind.FOLLOWERS -> stringResource(R.string.social_list_followers)
        SocialRelationshipKind.FRIENDS -> stringResource(R.string.social_list_friends)
    }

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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.social_profile_actions_title),
                title = title
            )
        }
        when {
            !state.error.isNullOrBlank() && state.items.isEmpty() -> {
                item {
                    TradeErrorState(
                        message = state.error,
                        retryLabel = stringResource(R.string.grade_retry),
                        onRetry = viewModel::refresh,
                        icon = Icons.Rounded.PersonSearch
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
                            icon = Icons.Rounded.PersonSearch,
                            category = EmptyCategory.Community,
                            message = stringResource(R.string.social_list_empty_title),
                            supporting = stringResource(R.string.social_list_empty_body),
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
                            onRetry = viewModel::refresh
                        )
                    }
                }
                items(state.items, key = { it.id }) { user ->
                    SocialUserRow(user = user, onClick = { navController.navigate(Routes.socialUser(user.id)) })
                }
                if (state.hasMore) {
                    item {
                        GhostButton(
                            text = stringResource(R.string.social_load_more),
                            onClick = viewModel::loadMore,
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
}

@Composable
fun SocialBlockListScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: SocialBlockListViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            if (event is SocialUiEvent.ShowMessage) {
                Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.social_blocks_entry_subtitle),
                title = stringResource(R.string.social_blocks_title)
            )
        }
        when {
            !state.error.isNullOrBlank() && state.items.isEmpty() -> {
                item {
                    TradeErrorState(
                        message = state.error,
                        retryLabel = stringResource(R.string.grade_retry),
                        onRetry = viewModel::refresh,
                        icon = Icons.Rounded.PersonSearch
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
                            icon = Icons.Rounded.PersonSearch,
                            category = EmptyCategory.Community,
                            message = stringResource(R.string.social_blocks_empty_title),
                            supporting = stringResource(R.string.social_blocks_empty_body),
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
                            onRetry = viewModel::refresh
                        )
                    }
                }
                items(state.items, key = { it.id }) { user ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SocialUserAvatar(user = user, size = 40.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.nickname,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = user.introduction ?: stringResource(R.string.social_no_introduction),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { viewModel.unblock(user.id) }) {
                                Text(stringResource(R.string.social_action_unblock))
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                if (state.hasMore) {
                    item {
                        GhostButton(
                            text = stringResource(R.string.social_load_more),
                            onClick = viewModel::loadMore,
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
}

@Composable
fun SocialDmPrivacyScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: SocialDmPrivacyViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            if (event is SocialUiEvent.ShowMessage) {
                Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        showLoadingPlaceholder = state.isLoading && !state.isLoaded,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading && !state.isSaving) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.social_dm_privacy_subtitle),
                title = stringResource(R.string.social_dm_privacy_title)
            )
        }
        if (!state.isLoaded && !state.isLoading) {
            item {
                TradeErrorState(
                    message = state.error,
                    retryLabel = stringResource(R.string.grade_retry),
                    onRetry = viewModel::refresh,
                    icon = Icons.Rounded.Lock
                )
            }
        }
        if (state.isLoaded) {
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
                Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
                    DmPolicy.entries.forEach { policy ->
                        val selected = state.dmPolicy == policy
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = { viewModel.select(policy) }
                                    )
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = null
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dmPolicyTitle(policy),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = dmPolicyBody(policy),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    TintButton(
                        text = stringResource(R.string.profile_privacy_save_action),
                        onClick = viewModel::save,
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun dmPolicyTitle(policy: DmPolicy): String = when (policy) {
    DmPolicy.ALL -> stringResource(R.string.social_dm_policy_all)
    DmPolicy.FOLLOWING -> stringResource(R.string.social_dm_policy_following)
    DmPolicy.MUTUAL -> stringResource(R.string.social_dm_policy_mutual)
    DmPolicy.NONE -> stringResource(R.string.social_dm_policy_none)
}

@Composable
private fun dmPolicyBody(policy: DmPolicy): String = when (policy) {
    DmPolicy.ALL -> stringResource(R.string.social_dm_policy_all_desc)
    DmPolicy.FOLLOWING -> stringResource(R.string.social_dm_policy_following_desc)
    DmPolicy.MUTUAL -> stringResource(R.string.social_dm_policy_mutual_desc)
    DmPolicy.NONE -> stringResource(R.string.social_dm_policy_none_desc)
}
