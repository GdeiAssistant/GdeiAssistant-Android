package cn.gdeiassistant.ui.profile

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.GhostButton
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.LingnanPageHeader
import cn.gdeiassistant.ui.components.LingnanSectionTitle
import cn.gdeiassistant.ui.components.SurfaceCard
import cn.gdeiassistant.ui.components.TintButton
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.navigation.Routes
import cn.gdeiassistant.ui.theme.extendedColors
import kotlinx.coroutines.flow.collectLatest

@Composable
fun AvatarEditScreen(navController: NavHostController) {
    val viewModel: AvatarEditViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showRestoreConfirmation by rememberSaveable { mutableStateOf(false) }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        viewModel.selectImage(uri)
    }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is AvatarEditEvent.AvatarChanged -> {
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(Routes.PROFILE_AVATAR_REFRESH_FLAG, true)
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    LazyScreen(
        title = "",
        onBack = navController::popBackStack,
        showLoadingPlaceholder = state.isLoading && state.profile == null,
        actions = {
            IconButton(onClick = viewModel::load, enabled = !state.isLoading && !state.isSubmitting) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.profile_avatar_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            LingnanPageHeader(
                subtitle = stringResource(R.string.profile_title),
                title = stringResource(R.string.profile_avatar_title)
            )
        }
        item {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = state.previewModel,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "avatar-preview"
                ) { previewModel ->
                    ProfileAvatar(
                        imageModel = previewModel,
                        fallbackLabel = state.fallbackLabel,
                        size = 128.dp
                    )
                }
            }
        }

        if (!state.error.isNullOrBlank()) {
            item {
                TradeRetryBanner(
                    message = state.error,
                    retryLabel = stringResource(R.string.grade_retry),
                    onRetry = viewModel::load
                )
            }
        }

        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                LingnanSectionTitle(title = stringResource(R.string.profile_avatar_picker_title))
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.profile_avatar_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                GhostButton(
                    text = stringResource(R.string.profile_avatar_pick_action),
                    icon = Icons.Rounded.PhotoLibrary,
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    borderColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )
                AnimatedContent(
                    targetState = state.selectedImageUri != null,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "avatar-selected"
                ) { hasSelection ->
                    if (hasSelection) {
                        AvatarSelectionSummary(uri = state.selectedImageUri)
                    } else {
                        Spacer(modifier = Modifier.height(0.dp))
                    }
                }
                AnimatedContent(
                    targetState = state.selectedImageUri != null,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "avatar-upload-button"
                ) { hasSelection ->
                    if (hasSelection) {
                        TintButton(
                            text = stringResource(R.string.profile_avatar_upload_action),
                            icon = Icons.Rounded.CloudUpload,
                            onClick = viewModel::uploadSelectedAvatar,
                            enabled = state.canUpload,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Spacer(modifier = Modifier.height(0.dp))
                    }
                }
            }
        }

        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                LingnanSectionTitle(title = stringResource(R.string.profile_avatar_restore_title))
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.profile_avatar_restore_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                GhostButton(
                    text = stringResource(R.string.profile_avatar_restore_action),
                    icon = Icons.Rounded.RestoreFromTrash,
                    onClick = { showRestoreConfirmation = true },
                    enabled = state.canRestoreDefault,
                    borderColor = MaterialTheme.extendedColors.warmAccent,
                    contentColor = MaterialTheme.extendedColors.warmAccent,
                    modifier = Modifier.fillMaxWidth()
                )
                state.submitError?.takeIf(String::isNotBlank)?.let { errorMessage ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (showRestoreConfirmation) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirmation = false },
            title = { Text(text = stringResource(R.string.profile_avatar_restore_confirm_title)) },
            text = { Text(text = stringResource(R.string.profile_avatar_restore_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestoreConfirmation = false
                        viewModel.restoreDefaultAvatar()
                    }
                ) {
                    Text(text = stringResource(R.string.profile_avatar_restore_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirmation = false }) {
                    Text(text = stringResource(R.string.profile_info_cancel))
                }
            }
        )
    }
}

@Composable
private fun AvatarSelectionSummary(uri: Uri?) {
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = stringResource(
            R.string.profile_avatar_selected_file,
            uri?.lastPathSegment.orEmpty().ifBlank { stringResource(R.string.profile_avatar_selected_file_fallback) }
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(12.dp))
}
