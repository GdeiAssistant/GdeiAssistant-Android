package cn.gdeiassistant.ui.social

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.data.ReportModule
import cn.gdeiassistant.ui.report.ReportAction
import cn.gdeiassistant.model.SocialRelationship
import cn.gdeiassistant.model.SocialRelationshipKind
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.LingnanTypography
import cn.gdeiassistant.ui.theme.extendedColors
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SocialProfileScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: SocialProfileViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is SocialUiEvent.ShowMessage ->
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                is SocialUiEvent.OpenConversation ->
                    navController.navigate(Routes.socialChat(event.conversationId))
            }
        }
    }

    LazyScreen(
        title = stringResource(R.string.social_profile_title),
        onBack = navController::popBackStack,
        showLoadingPlaceholder = state.isLoading && state.user == null,
        actions = {
            state.user?.takeIf { it.relationship != SocialRelationship.SELF }?.let { user ->
                ReportAction(ReportModule.SOCIAL, user.id)
            }
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.schedule_refresh))
            }
        }
    ) {
        if (!state.error.isNullOrBlank() && state.user == null) {
            item {
                TradeErrorState(
                    message = state.error.orEmpty(),
                    retryLabel = stringResource(R.string.social_v4_retry),
                    onRetry = viewModel::refresh
                )
            }
        } else if (!state.error.isNullOrBlank() && state.user != null) {
            item {
                TradeRetryBanner(
                    message = state.error.orEmpty(),
                    retryLabel = stringResource(R.string.social_v4_retry),
                    onRetry = viewModel::refresh
                )
            }
        }
        state.user?.let { user ->
            item {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    LingnanStatusTag(text = relationshipLabel(user.relationship))
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SocialUserAvatar(user = user, size = 56.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                user.nickname,
                                style = LingnanTypography.cardTitle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = user.introduction ?: stringResource(R.string.social_no_introduction),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatChip(
                            label = stringResource(R.string.social_stat_following),
                            value = user.followingCount.toString(),
                            onClick = {
                                navController.navigate(
                                    Routes.socialRelations(user.id, SocialRelationshipKind.FOLLOWING)
                                )
                            }
                        )
                        StatChip(
                            label = stringResource(R.string.social_stat_followers),
                            value = user.followerCount.toString(),
                            onClick = {
                                navController.navigate(
                                    Routes.socialRelations(user.id, SocialRelationshipKind.FOLLOWERS)
                                )
                            }
                        )
                        StatChip(
                            label = stringResource(R.string.social_stat_friends),
                            value = user.friendCount.toString(),
                            onClick = {
                                navController.navigate(
                                    Routes.socialRelations(user.id, SocialRelationshipKind.FRIENDS)
                                )
                            }
                        )
                    }
                    if (user.relationship != SocialRelationship.SELF) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val follows = user.relationship == SocialRelationship.FOLLOWING ||
                                user.relationship == SocialRelationship.MUTUAL
                            val followLabel = followActionLabel(user.relationship)
                            val canFollow = !state.isActing && !user.blockedByMe
                            val messageLabel = stringResource(
                                if (user.canMessage) R.string.social_action_message
                                else R.string.social_action_message_disabled
                            )
                            val canMessage = !state.isActing && user.canMessage
                            // The next useful step is the filled one: follow first, then write.
                            if (follows) {
                                TintButton(messageLabel, viewModel::openOrCreateConversation, Modifier.weight(1f), enabled = canMessage)
                                GhostButton(followLabel, viewModel::toggleFollow, Modifier.weight(1f), enabled = canFollow)
                            } else {
                                TintButton(followLabel, viewModel::toggleFollow, Modifier.weight(1f), enabled = canFollow)
                                GhostButton(messageLabel, viewModel::openOrCreateConversation, Modifier.weight(1f), enabled = canMessage)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = viewModel::toggleBlock, enabled = !state.isActing) {
                            Text(
                                text = stringResource(
                                    if (user.blockedByMe) R.string.social_action_unblock
                                    else R.string.social_action_block
                                ),
                                color = MaterialTheme.extendedColors.warmAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
