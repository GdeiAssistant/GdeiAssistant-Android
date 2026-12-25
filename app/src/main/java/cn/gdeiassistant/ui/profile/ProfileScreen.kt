package cn.gdeiassistant.ui.profile

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cn.gdeiassistant.R
import cn.gdeiassistant.ui.components.EmptyState
import cn.gdeiassistant.ui.components.LazyScreen
import cn.gdeiassistant.ui.components.TradeErrorState
import cn.gdeiassistant.ui.components.TradeRetryBanner
import cn.gdeiassistant.ui.navigation.Routes
import kotlinx.coroutines.flow.collectLatest

internal enum class ProfileTextEditorField {
    Nickname,
    Bio
}

internal enum class ProfileSelectionEditorField {
    College,
    Major,
    Enrollment
}

@Composable
fun ProfileScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: ProfileViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
    val screenTitle = stringResource(R.string.profile_title)

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is ProfileEvent.ShowMessage ->
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow(Routes.PROFILE_AVATAR_REFRESH_FLAG, false)?.collectLatest { needsRefresh ->
            if (needsRefresh) {
                viewModel.refresh()
                savedStateHandle[Routes.PROFILE_AVATAR_REFRESH_FLAG] = false
            }
        }
    }

    LazyScreen(
        title = screenTitle,
        showLoadingPlaceholder = state.isLoading && state.profile == null,
        actions = {
            IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.schedule_refresh),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        when (val profile = state.profile) {
            null -> {
                if (!state.error.isNullOrBlank()) {
                    item {
                        TradeErrorState(
                            message = state.error,
                            retryLabel = stringResource(R.string.grade_retry),
                            onRetry = viewModel::refresh
                        )
                    }
                } else if (!state.isLoading) {
                    item {
                        ProfileEmptyCard()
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
                item {
                    ProfileAccountCard(
                        profile = profile,
                        state = state,
                        onOpenSettings = { navController.navigate(Routes.PROFILE_SETTINGS) },
                        onOpenAvatarManager = { navController.navigate(Routes.PROFILE_AVATAR) },
                        onOpenRelations = { userId, kind ->
                            navController.navigate(Routes.socialRelations(userId, kind))
                        },
                        onSaveNickname = viewModel::saveNickname,
                        onSaveBirthday = viewModel::saveBirthday,
                        onSaveCollege = viewModel::saveCollege,
                        onSaveMajor = viewModel::saveMajor,
                        onSaveEnrollment = viewModel::saveEnrollment,
                        onSaveBio = viewModel::saveBio,
                        onSaveLocation = viewModel::saveLocation
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileEmptyCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    ) {
        EmptyState(
            message = stringResource(R.string.profile_empty_title),
            supporting = stringResource(R.string.profile_empty_message),
            modifier = Modifier.fillMaxSize()
        )
    }
}
